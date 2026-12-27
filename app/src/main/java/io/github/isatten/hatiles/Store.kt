package io.github.isatten.hatiles

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.core.content.edit
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json

@Serializable
data class AppData(
    val localUrl: String = "",
    val externalUrl: String = "",
    @Transient val token: String = "",
    val live: Boolean = false,
    /** How much of the wallpaper shows through the background of the widgets, in percent. */
    val transparency: Int = 0,
    val textSize: TextSize = TextSize.NORMAL,
    val widgetTheme: WidgetTheme = WidgetTheme.SYSTEM,
    val widgets: Map<Int, WidgetConfig> = emptyMap(),
    /** Widgets of a restored backup that are not on the home screen, waiting to be placed. */
    val spare: List<WidgetConfig> = emptyList(),
    val states: Map<String, String> = emptyMap(),
    /** The last attempt to read the states failed, so [states] can't be trusted. */
    val offline: Boolean = true,
    /** Set until the settings change: insisting with a bad token can get the phone banned. */
    val authFailed: Boolean = false,
    val syncedAt: Long = 0,
    /** When each of [states] changed to what it is. */
    val since: Map<String, Long> = emptyMap(),
    val arrivals: List<Arrival> = emptyList(),
    /** Since when each condition holds. Someone who is out and goes from one zone to another is still out. */
    val heldSince: Map<Condition, Long> = emptyMap(),
) {
    val bases: List<String> get() = listOf(localUrl, externalUrl).filter { it.isNotEmpty() }
    val configured: Boolean get() = bases.isNotEmpty() && token.isNotEmpty()
    val watched: Set<String> get() = widgets.values.flatMap { it.buttons }.flatMap { it.sources }.toSet() + arrivals.map { it.entity } + conditions.map { it.entity }
    /** What to follow entity by entity: the updates are those found the last time all were read. */
    val followed: Set<String> get() = watched + states.keys.filter(::isUpdate) - UPDATES
    private val conditions: Set<Condition> get() =
        widgets.values.flatMap { it.buttons }.flatMap { it.blink.values }.mapNotNull { it.onlyIf }.toSet()
    /** Buttons for the car; one that is in several widgets appears once. */
    val carButtons: List<ButtonConfig> get() =
        widgets.values.flatMap { it.buttons }.filter { it.car && !it.opensHome }.distinctBy { listOf(it.entity, it.service, it.name) }

    /** Gives the restored widgets that are waiting to those of [placed] never set up, in order. */
    fun adopt(placed: Collection<Int>): AppData {
        val new = placed.filter { it !in widgets }.zip(spare).toMap()
        return if (new.isEmpty()) this else copy(widgets = widgets + new, spare = spare.drop(new.size))
    }

    /** The data with a button, and all its settings, taken to the end of another widget if it fits there. */
    fun moveButton(buttonId: String, from: Int, to: Int): AppData {
        val source = widgets[from] ?: return this
        val target = widgets[to] ?: WidgetConfig()
        val button = source.buttons.find { it.id == buttonId } ?: return this
        if (from == to || target.isFull) return this
        // Restoring a backup can leave copies of a button in several widgets.
        val moved = if (target.buttons.any { it.id == buttonId }) button.copy(id = UUID.randomUUID().toString()) else button
        return copy(widgets = widgets + (from to source.copy(buttons = source.buttons - button)) + (to to target.copy(buttons = target.buttons + moved)))
    }

    /** The data with the states just read of the entities that are in use. */
    fun with(readings: Map<String, Reading>, now: Long): AppData {
        val changes = readings.mapValues { (id, new) -> new.since ?: since[id].takeIf { states[id] == new.state } ?: now }
        val watched = watched
        fun matters(id: String) = id in watched || UPDATES in watched && isUpdate(id)
        // Along with the summary come all the updates there are, so the others are gone.
        val known = if (UPDATES in readings) states.filterKeys { !isUpdate(it) } else states
        var newStates = (known + readings.states()).filterKeys(::matters)
        var newSince = (since + changes).filterKeys(newStates::containsKey)
        if (UPDATES in newStates) {
            newStates = newStates + (UPDATES to updatesIn(newStates))
            if (newStates[UPDATES] != states[UPDATES]) newSince = newSince + (UPDATES to now)
        }
        val held = conditions.filter { it.holds(newStates) }.associateWith { heldSince[it] ?: newSince[it.entity] ?: now }
        return copy(states = newStates, since = newSince, heldSince = held)
    }

    /** The data as this version keeps it, whatever version stored it. */
    fun migrated(): AppData {
        fun WidgetConfig.migrated() = copy(buttons = buttons.map { it.migrated() })
        return copy(widgets = widgets.mapValues { it.value.migrated() }, spare = spare.map { it.migrated() })
    }

    fun button(widgetId: Int, buttonId: String?) = widgets[widgetId]?.buttons?.find { it.id == buttonId }
}

/** All persistent data, in memory and in private preferences; the token is encrypted. */
object Store {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; allowStructuredMapKeys = true }
    private val mutable = MutableStateFlow(AppData())
    private lateinit var prefs: SharedPreferences
    internal var encrypt: (String) -> String = TokenCipher::encrypt
    val data: StateFlow<AppData> = mutable.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences("store", Context.MODE_PRIVATE)
        val saved = prefs.getString("data", null)?.let {
            runCatching { json.decodeFromString<AppData>(it) }.onFailure { e -> Log.e("Store", "Unreadable data", e) }.getOrNull()
        } ?: AppData()
        val token = prefs.getString("token", null)?.let { runCatching { TokenCipher.decrypt(it) }.getOrNull() }.orEmpty()
        mutable.value = saved.migrated().copy(token = token)
    }

    @Synchronized
    fun update(change: (AppData) -> AppData) {
        val old = mutable.value
        val new = change(old)
        if (new == old) return
        mutable.value = new
        prefs.edit {
            putString("data", json.encodeToString(new))
            if (new.token != old.token) putString("token", encrypt(new.token))
        }
    }
}

/** AES-GCM with a key that never leaves the Android Keystore. */
private object TokenCipher {
    private const val ALIAS = "ha-token"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply { init(spec) }.generateKey()
    }

    fun encrypt(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.encodeToString(cipher.iv + cipher.doFinal(text.toByteArray()), Base64.NO_WRAP)
    }

    fun decrypt(text: String): String {
        val bytes = Base64.decode(text, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
        return String(cipher.doFinal(bytes, 12, bytes.size - 12))
    }
}
