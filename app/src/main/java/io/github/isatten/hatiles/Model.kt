package io.github.isatten.hatiles

import kotlinx.serialization.Serializable

const val MAX_BUTTONS = 9

/** NONE: the button has no state to show. UNKNOWN: it should have one, but we don't know it. */
enum class Phase { OPEN, CLOSED, OPENING, CLOSING, UNKNOWN, NONE }

/** One button, as configured by the user. */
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
    /** Pictures uploaded by the user, kept by [Images]; they replace those of [icon]. */
    val closedImage: String? = null,
    val openImage: String? = null,
    /** For lock icons: entity and service that close, when they are not those of [entity]. */
    val closeEntity: String? = null,
    val closeService: String? = null,
) {
    /** Whether it has all it needs to be stored and used. */
    val isComplete: Boolean get() = entity.isNotEmpty() && name.isNotBlank()

    /** Opening and closing are different actions, each with its own picture in the overlay. */
    val twoWay: Boolean get() = isLock(entity) || (icon.family == Family.LOCK && closeEntity != null)
    /** Entity whose state the icon shows; null if none can tell it. */
    val watched: String? get() = stateEntity ?: listOfNotNull(entity, closeEntity.takeIf { twoWay }).firstOrNull { hasOwnState(icon, it) }
}

/** One widget on the home screen: its buttons, in order. */
@Serializable
data class WidgetConfig(
    val buttons: List<ButtonConfig> = emptyList(),
    /** Only to tell the widgets apart in the app. */
    val name: String = "",
)

/** What the button shows, given the last states read. */
fun phaseOf(button: ButtonConfig, states: Map<String, String>, offline: Boolean): Phase {
    val watched = button.watched ?: return Phase.NONE
    if (offline) return Phase.UNKNOWN
    val phase = when (states[watched]) {
        "on", "open", "unlocked" -> Phase.OPEN
        "off", "closed", "locked" -> Phase.CLOSED
        // Media players tell what they are doing instead of being just on or off.
        "playing", "paused", "idle", "buffering" -> Phase.OPEN
        "standby" -> Phase.CLOSED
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

/** Never more than three per row; four look better as a square. */
fun columnsFor(count: Int) = when {
    count <= 1 -> 1
    count == 2 || count == 4 -> 2
    else -> 3
}

/** The list with the item at [from] taken to [to], shifting those in between. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

/** The buttons with this one replaced, or added at the end if it is new. */
fun List<ButtonConfig>.with(button: ButtonConfig): List<ButtonConfig> =
    if (any { it.id == button.id }) map { if (it.id == button.id) button else it } else this + button
