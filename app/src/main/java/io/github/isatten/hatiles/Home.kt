package io.github.isatten.hatiles

import android.content.Context
import androidx.annotation.StringRes
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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
}

/** Reads states and runs actions, keeping [Store] and [notes] up to date. */
object Home {
    /** Outlives the screens, so that closing one doesn't cut an action short. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val notes = MutableStateFlow<Map<String, Note>>(emptyMap())

    fun client(data: AppData = Store.data.value) = HaClient(data.bases, data.token)

    fun applyStates(states: Map<String, String>) = Store.update {
        it.copy(
            states = (it.states + states).filterKeys(it.watched::contains),
            offline = false, authFailed = false, syncedAt = System.currentTimeMillis(),
        )
    }

    fun markFailed(e: IOException) = Store.update { it.copy(offline = true, authFailed = it.authFailed || e is AuthException) }

    suspend fun refresh() {
        val data = Store.data.value
        if (!data.configured || data.authFailed || data.watched.isEmpty()) return
        try {
            applyStates(client(data).states(data.watched).second)
        } catch (e: IOException) {
            markFailed(e)
        }
    }

    /** Runs the button's action in the background; does nothing if it is already being sent. */
    fun press(context: Context, button: ButtonConfig): Job? {
        var accepted = false
        notes.update {
            accepted = it[button.id] != Note.SENDING
            it + (button.id to Note.SENDING)
        }
        if (!accepted) return null
        return scope.launch {
            val result = send(button)
            notes.update { it + (button.id to result) }
            if (result == Note.SENT || result == Note.UNCONFIRMED) Sync.followUp(context)
            scope.launch {
                delay(if (result == Note.SENT) 1500 else 5000)
                notes.update { if (it[button.id] == result) it - button.id else it }
            }
        }
    }

    private suspend fun send(button: ButtonConfig): Note {
        val data = Store.data.value
        val client = client(data)
        val (base, states) = try {
            client.states(setOfNotNull(button.entity, button.watched))
        } catch (e: IOException) {
            markFailed(e)
            return if (e is AuthException) Note.AUTH else Note.OFFLINE
        }
        Store.update { it.copy(states = it.states + states.filterKeys(it.watched::contains)) }
        val service = resolveService(button, states[button.entity]) ?: return Note.UNKNOWN_STATE
        return try {
            client.call(base, domainOf(button.entity), service, button.entity)
            Note.SENT
        } catch (_: UnconfirmedException) {
            Note.UNCONFIRMED
        } catch (_: AuthException) {
            Note.AUTH
        } catch (_: IOException) {
            Note.REJECTED
        }
    }
}

/** Refreshes that don't depend on the live service. */
object Sync {
    fun schedule(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "refresh", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES).build(),
        )
    }

    /** After an action, watches the door move until it has had time to finish. */
    fun followUp(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            "follow-up", ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<FollowUpWorker>().build(),
        )
    }
}

class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        LiveService.sync(applicationContext)
        Home.refresh()
        updateWidgets(applicationContext)
        return Result.success()
    }
}

class FollowUpWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        for (seconds in listOf(1, 3, 6, 10, 15, 25)) {
            delay(seconds * 1000L)
            Home.refresh()
        }
        updateWidgets(applicationContext)
        return Result.success()
    }
}
