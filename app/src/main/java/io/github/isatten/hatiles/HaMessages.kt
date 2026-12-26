package io.github.isatten.hatiles

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** The few messages used of Home Assistant's WebSocket API. */
object HaMessages {
    fun auth(token: String) = buildJsonObject {
        put("type", "auth")
        put("access_token", token)
    }.toString()

    fun subscribe(entities: Collection<String>) = buildJsonObject {
        put("id", 1)
        put("type", "subscribe_entities")
        putJsonArray("entity_ids") { entities.forEach { add(it) } }
    }.toString()

    /** States carried by a `subscribe_entities` event: a = added, c = changed, r = removed. */
    fun statesIn(message: JsonObject): Map<String, Reading> {
        val event = message["event"] as? JsonObject ?: return emptyMap()
        val states = mutableMapOf<String, Reading>()
        (event["a"] as? JsonObject)?.forEach { (id, value) -> stateIn(value.jsonObject)?.let { states[id] = it } }
        (event["c"] as? JsonObject)?.forEach { (id, value) ->
            (value.jsonObject["+"] as? JsonObject)?.let(::stateIn)?.let { states[id] = it }
        }
        (event["r"] as? JsonArray)?.forEach { states[(it as JsonPrimitive).content] = Reading("unavailable") }
        return states
    }

    /** s = state, lc = last changed, in seconds. */
    private fun stateIn(o: JsonObject): Reading? {
        val state = (o["s"] as? JsonPrimitive)?.contentOrNull ?: return null
        return Reading(state, (o["lc"] as? JsonPrimitive)?.doubleOrNull?.let { (it * 1000).toLong() })
    }
}
