package io.github.isatten.hatiles

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import kotlinx.serialization.Serializable

const val MAX_BUTTONS = 9

/** What the thing behind an icon is; decides wording, colours and the default action. */
enum class Family { BARRIER, LOCK, POWER }

enum class IconKind(
    val family: Family,
    @param:StringRes val label: Int,
    @param:DrawableRes val closed: Int,
    @param:DrawableRes val open: Int,
    @param:DrawableRes val moving: Int = closed,
) {
    GARAGE(Family.BARRIER, R.string.icon_garage, R.drawable.ic_garage_closed, R.drawable.ic_garage_open, R.drawable.ic_garage_moving),
    GATE(Family.BARRIER, R.string.icon_gate, R.drawable.ic_gate_closed, R.drawable.ic_gate_open, R.drawable.ic_gate_moving),
    DOOR(Family.BARRIER, R.string.icon_door, R.drawable.ic_door_closed, R.drawable.ic_door_open, R.drawable.ic_door_moving),
    SMART_LOCK(Family.LOCK, R.string.icon_smart_lock, R.drawable.ic_smartlock_closed, R.drawable.ic_smartlock_open),
    PADLOCK(Family.LOCK, R.string.icon_padlock, R.drawable.ic_padlock_closed, R.drawable.ic_padlock_open),
    LIGHT(Family.POWER, R.string.icon_light, R.drawable.ic_light_closed, R.drawable.ic_light_open),
    SWITCH(Family.POWER, R.string.icon_switch, R.drawable.ic_switch_closed, R.drawable.ic_switch_open),
}

/** NONE: the button has no state to show. UNKNOWN: it should have one, but we don't know it. */
enum class Phase { OPEN, CLOSED, OPENING, CLOSING, UNKNOWN, NONE }

@Serializable
data class ButtonConfig(
    val id: String,
    val name: String,
    val icon: IconKind,
    /** Entity the action is sent to. */
    val entity: String,
    /** Entity the state is read from, when it is not [entity]. */
    val stateEntity: String? = null,
    /** Service to call, or null for the default of the icon and domain. */
    val service: String? = null,
    val hold: Boolean = true,
    val holdMs: Int = 2000,
    val inverted: Boolean = false,
    /** Also offered in Android Auto. */
    val car: Boolean = true,
) {
    val watched: String? get() = stateEntity ?: entity.takeIf { hasOwnState(icon, it) }
}

@Serializable
data class WidgetConfig(val buttons: List<ButtonConfig> = emptyList())

fun domainOf(entity: String) = entity.substringBefore('.')

/** Virtual service: lock or unlock depending on the current state. */
const val LOCK_TOGGLE = "toggle"

private val ON_OFF = listOf("toggle", "turn_on", "turn_off")
private val SERVICES = mapOf(
    "cover" to listOf("toggle", "open_cover", "close_cover", "stop_cover"),
    "valve" to listOf("toggle", "open_valve", "close_valve"),
    "lock" to listOf(LOCK_TOGGLE, "unlock", "lock", "open"),
    "switch" to ON_OFF,
    "light" to ON_OFF,
    "input_boolean" to ON_OFF,
    "fan" to ON_OFF,
    "siren" to ON_OFF,
    "script" to listOf("turn_on"),
    "scene" to listOf("turn_on"),
    "button" to listOf("press"),
    "input_button" to listOf("press"),
)
private val STATELESS = setOf("script", "scene", "button", "input_button")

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

fun defaultService(icon: IconKind, entity: String): String? {
    val services = servicesOf(entity)
    return if (services === ON_OFF && icon.family != Family.POWER) "turn_on" else services.firstOrNull()
}

/** The service to call now, or null when it depends on a state that is not known. */
fun resolveService(button: ButtonConfig, entityState: String?): String? {
    val service = button.service?.takeIf { it in servicesOf(button.entity) }
        ?: defaultService(button.icon, button.entity)
    if (domainOf(button.entity) != "lock" || service != LOCK_TOGGLE) return service
    return when (entityState) {
        "locked" -> "unlock"
        "unlocked", "open" -> "lock"
        else -> null
    }
}

fun phaseOf(button: ButtonConfig, states: Map<String, String>, offline: Boolean): Phase {
    val watched = button.watched ?: return Phase.NONE
    if (offline) return Phase.UNKNOWN
    val phase = when (states[watched]) {
        "on", "open", "unlocked" -> Phase.OPEN
        "off", "closed", "locked" -> Phase.CLOSED
        "opening", "unlocking" -> Phase.OPENING
        "closing", "locking" -> Phase.CLOSING
        else -> Phase.UNKNOWN
    }
    if (!button.inverted) return phase
    return when (phase) {
        Phase.OPEN -> Phase.CLOSED
        Phase.CLOSED -> Phase.OPEN
        Phase.OPENING -> Phase.CLOSING
        Phase.CLOSING -> Phase.OPENING
        else -> phase
    }
}

@DrawableRes
fun drawableOf(icon: IconKind, phase: Phase): Int = when (phase) {
    Phase.OPEN -> icon.open
    Phase.CLOSED -> icon.closed
    else -> icon.moving
}

@StringRes
fun labelOf(icon: IconKind, phase: Phase): Int? = when (phase) {
    Phase.NONE -> null
    Phase.UNKNOWN -> R.string.state_unknown
    Phase.OPEN -> when (icon.family) {
        Family.BARRIER -> R.string.state_open
        Family.LOCK -> R.string.state_unlocked
        Family.POWER -> R.string.power_on
    }
    Phase.CLOSED -> when (icon.family) {
        Family.BARRIER -> R.string.state_closed
        Family.LOCK -> R.string.state_locked
        Family.POWER -> R.string.power_off
    }
    Phase.OPENING -> if (icon.family == Family.LOCK) R.string.state_unlocking else R.string.state_opening
    Phase.CLOSING -> if (icon.family == Family.LOCK) R.string.state_locking else R.string.state_closing
}

/** Never more than three per row; four look better as a square. */
fun columnsFor(count: Int) = when {
    count <= 1 -> 1
    count == 2 || count == 4 -> 2
    else -> 3
}
