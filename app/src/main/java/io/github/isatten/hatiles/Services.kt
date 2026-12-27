package io.github.isatten.hatiles

/** A call to a Home Assistant service on one entity; [code] is the one typed for an alarm. */
data class Command(val entity: String, val service: String, val code: String? = null)

/** The part of an entity id before the dot, which tells what kind of thing it is. */
fun domainOf(entity: String) = entity.substringBefore('.')

/** Things that tell something and take no orders. */
fun isSensor(entity: String) = domainOf(entity).let { it == "sensor" || it == "binary_sensor" }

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
    "climate" to ON_OFF,
    "humidifier" to ON_OFF,
    "water_heater" to listOf("turn_on", "turn_off"),
    "camera" to listOf("turn_on", "turn_off"),
    "vacuum" to listOf("start", "return_to_base", "pause", "stop"),
    "lawn_mower" to listOf("start_mowing", "dock", "pause"),
    "script" to listOf("turn_on"),
    "scene" to listOf("turn_on"),
    "button" to listOf("press"),
    "input_button" to listOf("press"),
)

/** Things that are run or pressed: their state is a date, not a position. */
private val STATELESS = setOf("script", "scene", "button", "input_button")

/** Services that can be chosen for an entity; empty if it can not be acted upon, or not with a simple press as an alarm. */
fun servicesOf(entity: String): List<String> = SERVICES[domainOf(entity)].orEmpty()

/**
 * A relay that is off says nothing about whether the door it drives is closed, so a door or
 * lock icon only trusts a relay's state if the user picks it explicitly as the state entity.
 */
fun hasOwnState(icon: IconKind, entity: String): Boolean = when (domainOf(entity)) {
    in STATELESS -> false
    "cover", "valve", "lock", "binary_sensor", "sensor", "update" -> true
    else -> icon.family.plain
}

/** A relay behind a door is pulsed; toggling it could leave it on. */
fun defaultService(icon: IconKind, entity: String): String? {
    val services = servicesOf(entity)
    return if (services === ON_OFF && !icon.family.plain) "turn_on" else services.firstOrNull()
}

/** Services that can close with an entity; the ones that open a lock are left out. */
fun closeServicesOf(entity: String): List<String> = if (isLock(entity)) listOf("lock") else servicesOf(entity)

/** What the button does or, if it is two-way, what opens. */
fun openCommand(button: ButtonConfig): Command? {
    // Taking the key off does not open a door: a lock without a latch to pull can not do it.
    if (button.doorLock && isLock(button.entity)) return Command(button.entity, UNLATCH).takeIf { button.service != "unlock" }
    val services = servicesOf(button.entity)
    val service = button.service?.takeIf { it in services }
        ?: services.find { (button.twoWay || button.doorLock) && it.startsWith("open_") }
        ?: defaultService(button.icon, button.entity)
    return service?.let { Command(button.entity, it) }
}

/** What closes a two-way button or turns the key of a door lock; null if there is nothing chosen for it. */
fun closeCommand(button: ButtonConfig): Command? {
    val entity = when {
        button.doorLock -> button.closeEntity ?: button.entity.takeIf(::isLock) ?: return null
        button.twoWay -> button.closeEntity ?: button.entity
        else -> return null
    }
    val services = closeServicesOf(entity)
    val service = button.closeService?.takeIf { it in services }
        ?: services.find { it.startsWith("close_") }
        ?: services.find { it == "turn_off" && entity == button.entity }
        ?: services.find { it == "turn_on" }
        ?: services.firstOrNull()
    return service?.let { Command(entity, it) }
}

/** Takes the key off a door lock without opening the door. */
fun unlockCommand(button: ButtonConfig): Command? = button.lockEntity?.takeIf { button.doorLock }?.let { Command(it, "unlock") }

/** What takes a door lock or a two-way button to a phase. */
fun commandTo(button: ButtonConfig, phase: Phase): Command? = when (phase) {
    Phase.OPEN -> openCommand(button)
    Phase.UNLOCKED -> unlockCommand(button)
    Phase.CLOSED -> closeCommand(button)
    else -> null
}

/** What makes sense to offer in the overlay for a button with several actions; empty for the rest. */
fun choicesOf(button: ButtonConfig, states: Map<String, String>): List<Phase> {
    if (button.twoWay) return listOf(Phase.OPEN, Phase.CLOSED).takeIf { closeCommand(button) != null }.orEmpty()
    if (!button.doorLock) return emptyList()
    val key = when (keyOf(button, states)) {
        Phase.CLOSED, Phase.CLOSING -> listOf(Phase.UNLOCKED)
        Phase.OPEN, Phase.UNLOCKED, Phase.OPENING -> listOf(Phase.CLOSED)
        // Such as when it is jammed: either may be the way out.
        else -> listOf(Phase.UNLOCKED, Phase.CLOSED)
    }
    return (listOf(Phase.OPEN) + key).filter { commandTo(button, it) != null }
}

/** Turning the key with the door open would leave the bolt out, to hit the frame. */
fun wouldHitTheFrame(button: ButtonConfig, command: Command, states: Map<String, String>) =
    button.doorLock && command == closeCommand(button) && doorOf(button, states) == Phase.OPEN

/** What a plain tap does to a door lock. It never depends on the state: that is how doors get opened by mistake. */
private fun tapCommand(button: ButtonConfig): Command? {
    val open = openCommand(button) ?: unlockCommand(button)
    return if (button.tapOpens) open else closeCommand(button) ?: open
}

/** The action of a plain press, or null when it depends on a state that is not known. */
fun resolveCommand(button: ButtonConfig, phase: Phase): Command? = when {
    button.doorLock -> tapCommand(button)
    !button.twoWay -> openCommand(button)
    phase == Phase.CLOSED -> openCommand(button)
    phase == Phase.OPEN -> closeCommand(button)
    else -> null
}
