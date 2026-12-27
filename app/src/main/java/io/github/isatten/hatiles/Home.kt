package io.github.isatten.hatiles

import android.content.Context
import androidx.annotation.StringRes
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What is happening with the last press of a button. */
enum class Note(@param:StringRes val label: Int) {
    SENDING(R.string.note_sending),
    SENT(R.string.note_sent),
    UNCONFIRMED(R.string.note_unconfirmed),
    OFFLINE(R.string.note_offline),
    AUTH(R.string.note_auth),
    REJECTED(R.string.note_rejected),
    UNKNOWN_STATE(R.string.note_unknown_state),
    DOOR_OPEN(R.string.note_door_open),
    CODE_REJECTED(R.string.note_code_rejected),
}

/** Reads states and runs actions, keeping [Store] and [notes] up to date. */
object Home {
    /** Outlives the screens, so that closing one doesn't cut an action short. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val notes = MutableStateFlow<Map<String, Note>>(emptyMap())
    /** Moves on when a button has to start blinking: nothing else would redraw it. */
    val clock = MutableStateFlow(0L)
    private const val UPDATES_EVERY = 10 * 60_000L
    @Volatile private var updatesReadAt = 0L
    val arrivals = MutableSharedFlow<Arrival>(extraBufferCapacity = 4)

    fun client(data: AppData = Store.data.value) = HaClient(data.bases, data.token)

    fun applyStates(readings: Map<String, Reading>) {
        val now = System.currentTimeMillis()
        var arrival: Arrival? = null
        Store.update {
            arrival = arrivalIn(it, readings, now)
            it.with(readings, now).copy(offline = false, authFailed = false, syncedAt = now)
        }
        arrival?.let(arrivals::tryEmit)
    }

    fun markFailed(e: IOException) = Store.update { it.copy(offline = true, authFailed = it.authFailed || e is AuthException) }

    /** Reads the states again. Looking for updates means reading them all, so it is not done every time unless [everything] is. */
    suspend fun refresh(everything: Boolean = false) {
        val data = Store.data.value
        if (!data.configured || data.authFailed || data.watched.isEmpty()) return
        val now = System.currentTimeMillis()
        val recent = UPDATES in data.states && now - updatesReadAt in 0..UPDATES_EVERY
        val ids = if (recent && !everything) data.watched - UPDATES else data.watched
        try {
            applyStates(client(data).states(ids).second)
            if (UPDATES in ids) updatesReadAt = now
        } catch (e: IOException) {
            markFailed(e)
        }
    }

    /** What an alarm asks for, or null if it could not be read. */
    suspend fun panel(entity: String): AlarmPanel? {
        if (Store.data.value.authFailed) return null
        return try {
            client().panel(entity)
        } catch (e: IOException) {
            markFailed(e)
            null
        }
    }

    /** Runs the button's action in the background; does nothing if it is already being sent. */
    fun press(context: Context, button: ButtonConfig, command: Command? = null): Job? {
        var accepted = false
        notes.update {
            accepted = it[button.id] != Note.SENDING
            it + (button.id to Note.SENDING)
        }
        if (!accepted) return null
        return scope.launch {
            val result = send(button, command)
            notes.update { it + (button.id to result) }
            if (result == Note.SENT || result == Note.UNCONFIRMED) Sync.followUp(context)
            scope.launch {
                delay(if (result == Note.SENT) 1500 else 5000)
                notes.update { if (it[button.id] == result) it - button.id else it }
            }
        }
    }

    private suspend fun send(button: ButtonConfig, wanted: Command?): Note {
        val data = Store.data.value
        val client = client(data)
        val (base, readings) = try {
            client.states(button.sources.ifEmpty { setOf(button.entity) })
        } catch (e: IOException) {
            markFailed(e)
            return if (e is AuthException) Note.AUTH else Note.OFFLINE
        }
        Store.update { it.with(readings, System.currentTimeMillis()) }
        val states = readings.states()
        val command = wanted ?: resolveCommand(button, phaseOf(button, states, offline = false)) ?: return Note.UNKNOWN_STATE
        if (wouldHitTheFrame(button, command, states)) return Note.DOOR_OPEN
        return try {
            client.call(base, domainOf(command.entity), command.service, command.entity, command.code)
            Note.SENT
        } catch (_: UnconfirmedException) {
            Note.UNCONFIRMED
        } catch (_: AuthException) {
            Note.AUTH
        } catch (_: IOException) {
            // Home Assistant does not tell a wrong code from any other refusal.
            if (command.code != null) Note.CODE_REJECTED else Note.REJECTED
        }
    }
}
