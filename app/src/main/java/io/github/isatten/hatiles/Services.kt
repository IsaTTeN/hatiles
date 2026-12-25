package io.github.isatten.hatiles

/** A call to a Home Assistant service on one entity. */
data class Command(val entity: String, val service: String)

/** The part of an entity id before the dot, which tells what kind of thing it is. */
fun domainOf(entity: String) = entity.substringBefore('.')

fun isLock(entity: String) = domainOf(entity) == "lock"

/** Service that also pulls the latch, so that the door can be pushed open. Not every lock has it. */
const val UNLATCH = "open"

private val ON_OFF = listOf("toggle", "turn_on", "turn_off")

/** What can be asked of each kind of entity; the first service is the default. */
private val SERVICES = mapOf(
    "cover" to listOf("toggle", "open_cover", "close_cover", "stop_cover"),
    "valve" to listOf("toggle", "open_valve", "close_valve"),
    "lock" to listOf("unlock", UNLATCH),
    "switch" to ON_OFF,
    "light" to ON_OFF,
    "input_boolean" to ON_OFF,
    "fan" to ON_OFF,
    "siren" to ON_OFF,
    "media_player" to ON_OFF,
    "remote" to ON_OFF,
    "script" to listOf("turn_on"),
    "scene" to listOf("turn_on"),
    "button" to listOf("press"),
    "input_button" to listOf("press"),
)

/** Things that are run or pressed: their state is a date, not a position. */
private val STATELESS = setOf("script", "scene", "button", "input_button")

/** Services that can be chosen for an entity; empty if it can not be acted upon. */
fun servicesOf(entity: String): List<String> = SERVICES[domainOf(entity)].orEmpty()

/**
 * A relay that is off says nothing about whether the door it drives is closed, so a door or
 * lock icon only trusts a relay's state if the user picks it explicitly as the state entity.
 */
fun hasOwnState(icon: IconKind, entity: String): Boolean = when (domainOf(entity)) {
    in STATELESS -> false
    "cover", "valve", "lock" -> true
    else -> icon.family == Family.POWER
}

/** A relay behind a door is pulsed; toggling it could leave it on. */
fun defaultService(icon: IconKind, entity: String): String? {
    val services = servicesOf(entity)
    return if (services === ON_OFF && icon.family != Family.POWER) "turn_on" else services.firstOrNull()
}

/** Services that can close with an entity; the ones that open a lock are left out. */
fun closeServicesOf(entity: String): List<String> = if (isLock(entity)) listOf("lock") else servicesOf(entity)

/** What the button does or, if it is two-way, what opens. */
fun openCommand(button: ButtonConfig): Command? {
    val services = servicesOf(button.entity)
    val service = button.service?.takeIf { it in services }
        ?: services.find { button.twoWay && it.startsWith("open_") }
        ?: defaultService(button.icon, button.entity)
    return service?.let { Command(button.entity, it) }
}

/** What closes a two-way button; null if there is still nothing chosen for it. */
fun closeCommand(button: ButtonConfig): Command? {
    if (!button.twoWay) return null
    val entity = button.closeEntity ?: button.entity
    val services = closeServicesOf(entity)
    val service = button.closeService?.takeIf { it in services }
        ?: services.find { it.startsWith("close_") }
        ?: services.find { it == "turn_off" && entity == button.entity }
        ?: services.find { it == "turn_on" }
        ?: services.firstOrNull()
    return service?.let { Command(entity, it) }
}

/** The action of a plain press, or null when it depends on a state that is not known. */
fun resolveCommand(button: ButtonConfig, phase: Phase): Command? = when {
    !button.twoWay -> openCommand(button)
    phase == Phase.CLOSED -> openCommand(button)
    phase == Phase.OPEN -> closeCommand(button)
    else -> null
}
