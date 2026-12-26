package io.github.isatten.hatiles

import kotlinx.serialization.Serializable

/** Something else that has to be true: that an entity is in a state or, if [not], that it is in any other. */
@Serializable
data class Condition(val entity: String, val state: String, val not: Boolean = false) {
    /** A state that is not known fulfils nothing, not even being another one. */
    fun holds(states: Map<String, String>): Boolean {
        val now = states[entity] ?: return false
        if (state.isBlank() || now in UNKNOWN_STATES) return false
        return now.equals(state.trim(), ignoreCase = true) != not
    }
}

private val UNKNOWN_STATES = setOf("unavailable", "unknown")
private val PLACES = setOf("person", "device_tracker")

/** Kinds of entity whose state is a date or a number, or never changes. */
private val POINTLESS = setOf("button", "input_button", "scene", "event", "zone", "number", "input_number")

fun canBeCondition(entity: Entity) = domainOf(entity.id) !in POINTLESS && entity.state.toDoubleOrNull() == null

/** What is most likely wanted of an entity: that a person is out, or that something is on. */
fun conditionOn(entity: Entity): Condition = when {
    domainOf(entity.id) in PLACES -> Condition(entity.id, "home", not = true)
    else -> Condition(entity.id, statesFor(entity.id, emptyList()).firstOrNull() ?: entity.state)
}

/** The usual states of an entity to choose from; [entities] tells its current one and the zones. */
fun statesFor(id: String, entities: List<Entity>): List<String> {
    val usual = when (domainOf(id)) {
        // A person is said to be in a zone by its name, but never in a passive one.
        in PLACES -> listOf("home", "not_home") + entities.filter { domainOf(it.id) == "zone" && it.id != "zone.home" && !it.passive }.map { it.name }
        "lock" -> listOf("locked", "unlocked")
        "cover", "valve" -> listOf("open", "closed")
        "alarm_control_panel" -> listOf("disarmed", "armed_home", "armed_away", "armed_night", "triggered")
        "sun" -> listOf("below_horizon", "above_horizon")
        "binary_sensor", "switch", "light", "input_boolean", "fan", "siren", "automation", "script", "schedule" -> listOf("on", "off")
        else -> emptyList()
    }
    return (usual + listOfNotNull(entities.find { it.id == id }?.state?.takeIf { it !in UNKNOWN_STATES })).distinct()
}
