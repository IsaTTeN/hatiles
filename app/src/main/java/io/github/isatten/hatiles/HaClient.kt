package io.github.isatten.hatiles

import java.io.IOException
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Home Assistant answered that the token is not valid. */
class AuthException : IOException("Home Assistant rejected the token")

/** The request may have reached Home Assistant, but no answer came back. */
class UnconfirmedException(cause: IOException) : IOException(cause)

data class Entity(val id: String, val name: String, val state: String, val features: Int = 0, val passive: Boolean = false) {
    /** Only meaningful for locks: whether it can also pull the latch. */
    val unlatches: Boolean get() = features and 1 != 0
}

/** State of an entity and when it changed to it, in epoch milliseconds; null if not told. */
data class Reading(val state: String, val since: Long? = null)

fun Map<String, Reading>.states(): Map<String, String> = mapValues { it.value.state }

/** REST access to Home Assistant through the first of [bases] that answers. */
class HaClient(private val bases: List<String>, private val token: String) {

    /** Reads the given entities; returns the base URL that answered along with their states. */
    suspend fun states(ids: Collection<String>): Pair<String, Map<String, Reading>> = firstReachable { base ->
        if (ids.isEmpty()) get(base, "/api/")
        if (UPDATES in ids) statesAmongAll(base, ids) else ids.associateWith { state(base, it) }
    }

    /**
     * The given entities and every update, in a single request. As in the settings of Home Assistant,
     * updates that it only tells of but cannot install do not count.
     */
    private fun statesAmongAll(base: String, ids: Collection<String>): Map<String, Reading> {
        val found = Json.parseToJsonElement(get(base, "/api/states").second).jsonArray.map { it.jsonObject }
            .associateBy { it.getValue("entity_id").jsonPrimitive.content }
        val all = found.mapValues { readingIn(it.value) }
        val updates = all.filterKeys { isUpdate(it) && installs(found.getValue(it)) }
        return ids.associateWith { all[it] ?: Reading("unavailable") } + updates + (UPDATES to Reading(updatesIn(updates.states())))
    }

    private fun installs(update: JsonObject): Boolean {
        val features = (update["attributes"] as? JsonObject)?.get("supported_features") as? JsonPrimitive
        return (features?.intOrNull ?: 0) and 1 != 0
    }

    suspend fun entities(): List<Entity> = firstReachable { base ->
        Json.parseToJsonElement(get(base, "/api/states").second).jsonArray.map { item ->
            val o = item.jsonObject
            val id = o.getValue("entity_id").jsonPrimitive.content
            val attributes = o["attributes"] as? JsonObject
            val name = (attributes?.get("friendly_name") as? JsonPrimitive)?.contentOrNull
            val features = (attributes?.get("supported_features") as? JsonPrimitive)?.intOrNull ?: 0
            val passive = (attributes?.get("passive") as? JsonPrimitive)?.contentOrNull == "true"
            Entity(id, name ?: id, o.getValue("state").jsonPrimitive.content, features, passive)
        }
    }.second

    /** Asks an alarm how it works. */
    suspend fun panel(id: String): AlarmPanel = firstReachable { base ->
        val attributes = Json.parseToJsonElement(get(base, "/api/states/$id").second).jsonObject["attributes"] as? JsonObject
        fun value(name: String) = (attributes?.get(name) as? JsonPrimitive)?.contentOrNull
        val code = value("code_format")?.let { if (it == "number") CodeKind.NUMBER else CodeKind.TEXT }
        // Home Assistant takes a code for needed unless told otherwise.
        AlarmPanel(code, value("code_arm_required") != "false", value("supported_features")?.toIntOrNull() ?: 0)
    }.second

    /**
     * Calls a service exactly once. It is never retried or sent to another URL: repeating a
     * toggle would undo it.
     */
    suspend fun call(base: String, domain: String, service: String, entity: String, code: String? = null): Unit = withContext(Dispatchers.IO) {
        val json = buildJsonObject {
            put("entity_id", entity)
            if (code != null) put("code", code)
        }
        val body = json.toString().toRequestBody("application/json".toMediaType())
        val request = request(base, "/api/services/$domain/$service").post(body).build()
        val response = try {
            ACTION_HTTP.newCall(request).execute()
        } catch (e: IOException) {
            throw UnconfirmedException(e)
        }
        response.use {
            if (it.code == 401) throw AuthException()
            if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
        }
    }

    private suspend fun <T> firstReachable(block: (String) -> T): Pair<String, T> = withContext(Dispatchers.IO) {
        var failure: IOException? = null
        for (base in bases) {
            try {
                return@withContext base to block(base)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Anything else than Home Assistant may live at the local address of another network.
                if (failure !is AuthException) failure = e as? IOException ?: IOException(e)
            }
        }
        throw failure ?: IOException("No URL configured")
    }

    private fun state(base: String, id: String): Reading {
        val (code, body) = get(base, "/api/states/$id", allowNotFound = true)
        val json = Json.parseToJsonElement(body).jsonObject
        if (code == 404) {
            if ("message" !in json) throw IOException("HTTP 404")
            return Reading("unavailable")
        }
        return readingIn(json)
    }

    private fun readingIn(json: JsonObject): Reading {
        val since = (json["last_changed"] as? JsonPrimitive)?.contentOrNull?.let {
            try { OffsetDateTime.parse(it).toInstant().toEpochMilli() } catch (_: DateTimeParseException) { null }
        }
        return Reading(json.getValue("state").jsonPrimitive.content, since)
    }

    private fun get(base: String, path: String, allowNotFound: Boolean = false): Pair<Int, String> =
        READ_HTTP.newCall(request(base, path).build()).execute().use {
            val body = it.body.string()
            if (it.code == 401 && body.startsWith("401: Unauthorized")) throw AuthException()
            if (!it.isSuccessful && !(allowNotFound && it.code == 404)) throw IOException("HTTP ${it.code}")
            it.code to body
        }

    private fun request(base: String, path: String) =
        Request.Builder().url(base + path).header("Authorization", "Bearer $token")

    companion object {
        // No redirects: the token must only go to the configured addresses.
        val READ_HTTP: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
        private val ACTION_HTTP = READ_HTTP.newBuilder()
            .readTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()

        /** Canonical form of a typed URL: "" if blank, null if it is not valid. */
        fun normalizeUrl(text: String): String? {
            val trimmed = text.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            val url = if ("://" in trimmed) trimmed else "http://$trimmed"
            return url.takeIf { it.toHttpUrlOrNull() != null }
        }
    }
}
