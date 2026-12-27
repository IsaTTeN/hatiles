package io.github.isatten.hatiles

import kotlinx.serialization.Serializable

/** Rows of a widget. */
const val ROWS = 3

/** What the user can choose for the buttons in each row; the first one is the default. */
val ROW_SIZES = listOf(3, 4)

/**
 * NONE: the button has no state to show. UNKNOWN: it should have one, but we don't know it.
 * UNLOCKED is only for door locks: the key is off, but nobody gets in without pulling the latch.
 * An alarm is CLOSED while it is armed, and TRIGGERED also while it waits to be disarmed on entry.
 * An appliance is OPEN while it works, FINISHED when it is done and TRIGGERED if it has a problem.
 */
enum class Phase { OPEN, UNLOCKED, CLOSED, OPENING, CLOSING, UNKNOWN, NONE, TRIGGERED, FINISHED }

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
    /** Where it is offered: in Android Auto and in the widget. */
    val car: Boolean = true,
    val phone: Boolean = true,
    /** Pictures uploaded by the user, kept by [Images]; they replace those of [icon]. */
    val closedImage: String? = null,
    val openImage: String? = null,
    /** For door locks: the picture of the door closed with the key off. */
    val unlockedImage: String? = null,
    /** For lock icons: entity and service that close, when they are not those of [entity]. */
    val closeEntity: String? = null,
    val closeService: String? = null,
    /** For door locks: sensor that tells whether the door itself is open. */
    val doorEntity: String? = null,
    val doorInverted: Boolean = false,
    /** For door locks: whether a plain tap, as in the car, opens instead of locking. */
    val tapOpens: Boolean = false,
    /** States in which the icon blinks, each with its own rule. */
    val blink: Map<Phase, BlinkRule> = emptyMap(),
    /** Up to 0.15 a single rule served for every state. Only read, by [migrated]. */
    val blinkWhen: Set<Phase> = emptySet(),
    val blinkAfter: Int = 0,
    val blinkIf: Condition? = null,
    /** For alarms: the ways to arm to choose from, and whether disarming asks for what unlocks the phone. */
    val armModes: Set<ArmMode> = setOf(ArmMode.HOME, ArmMode.AWAY),
    val auth: Boolean = false,
) {
    /** Whether it has all it needs to be stored and used. */
    val isComplete: Boolean get() = entity.isNotEmpty() && name.isNotBlank()

    /** An alarm has a window of its own, which is the only way to act on it. */
    val alarm: Boolean get() = isAlarm(entity)
    /** Only shows a state: there is nothing to press. */
    val viewOnly: Boolean get() = isSensor(entity)
    /** Opens the Home Assistant app instead of asking anything of an entity. */
    val opensHome: Boolean get() = entity == UPDATES
    /** Its state tells what an appliance is doing, and not just whether it is on. */
    val tellsWork: Boolean get() = watched?.let(::domainOf) in WORKERS
    /** The lock of a door, where taking the key off and opening are different things. */
    val doorLock: Boolean get() = icon == IconKind.SMART_LOCK && !alarm && !viewOnly && !opensHome
    /** Opening and closing are different actions, each with its own picture in the overlay. */
    val twoWay: Boolean get() = !doorLock && !alarm && !viewOnly && (isLock(entity) || (icon.family == Family.LOCK && closeEntity != null))
    /** Of the entities of a door lock, the one that is a lock. */
    val lockEntity: String? get() = listOfNotNull(entity, closeEntity).firstOrNull(::isLock)
    /** Entity whose state the icon shows; null if none can tell it. */
    val watched: String? get() = entity.takeIf { alarm }
        ?: stateEntity
        ?: lockEntity.takeIf { doorLock }
        ?: listOfNotNull(entity, closeEntity.takeIf { twoWay }).firstOrNull { hasOwnState(icon, it) }
    /** Every entity that has to be read to know what to show. */
    val sources: Set<String> get() = setOfNotNull(watched, doorEntity.takeIf { doorLock })
}

/** One widget on the home screen: its buttons, in order. */
@Serializable
data class WidgetConfig(
    val buttons: List<ButtonConfig> = emptyList(),
    /** Only to tell the widgets apart in the app. */
    val name: String = "",
    /** One of [ROW_SIZES]. */
    val perRow: Int = ROW_SIZES.first(),
) {
    /** How many buttons fit. */
    val capacity: Int get() = perRow * ROWS
    val isFull: Boolean get() = buttons.size >= capacity
    val onPhone: List<ButtonConfig> get() = buttons.filter { it.phone }
}

/** What the button shows, given the last states read. */
fun phaseOf(button: ButtonConfig, states: Map<String, String>, offline: Boolean): Phase {
    if (button.sources.isEmpty()) return Phase.NONE
    if (offline) return Phase.UNKNOWN
    if (!button.doorLock) return read(button.watched, states, button.inverted && !button.alarm)
    val door = doorOf(button, states)
    val key = keyOf(button, states)
    return when {
        door == Phase.OPEN -> Phase.OPEN
        // Without its sensor, "closed" would be a guess; a door with the key on is closed anyway.
        door == Phase.UNKNOWN && key == Phase.UNLOCKED -> Phase.UNKNOWN
        else -> key
    }
}

/** Position of the key of a door lock: CLOSED if it is on; OPEN while it holds the latch. */
fun keyOf(button: ButtonConfig, states: Map<String, String>): Phase {
    val state = states[button.watched ?: return Phase.NONE]
    val phase = read(button.watched, states, button.inverted)
    return if (phase == Phase.OPEN && state != "open") Phase.UNLOCKED else phase
}

/** Position of the door according to its sensor; NONE if there is no sensor. */
fun doorOf(button: ButtonConfig, states: Map<String, String>): Phase =
    if (button.doorLock && button.doorEntity != null) read(button.doorEntity, states, button.doorInverted) else Phase.NONE

/** Kinds of entity whose state can be what an appliance is doing. */
private val WORKERS = setOf("sensor", "vacuum", "lawn_mower")

/** Integrations write the same states in their own way, as in `BSH.Common.EnumType.OperationState.Run`. */
fun plainState(state: String) = state.substringAfterLast('.').lowercase().replace(' ', '_').replace('-', '_')

val PAUSED = setOf("paused", "pause")
private val WORKING = PAUSED + setOf(
    "run", "running", "in_use", "active", "operating", "cleaning", "mowing", "wash", "washing", "main_wash", "prewash", "pre_wash", "soaking",
    "rinse", "rinsing", "spin", "spinning", "dry", "drying", "cooling", "steaming", "heating", "preheating", "cooking", "brewing", "detecting",
)
private val DONE = setOf("finish", "finished", "end", "ended", "program_ended", "complete", "completed", "done")
private val RESTING = setOf(
    "standby", "inactive", "ready", "stop", "stopped", "docked", "none", "power_off", "not_running", "initial", "waiting_to_start", "delayed_start", "delayedstart",
)
/** What heating and hot water are set to, which is their state while they are on. */
private val MODES = setOf("heat", "cool", "heat_cool", "auto", "fan_only", "eco", "electric", "gas", "heat_pump", "high_demand", "performance")

private fun read(entity: String?, states: Map<String, String>, inverted: Boolean): Phase {
    val state = states[entity]
    val domain = entity?.let(::domainOf)
    val phase = when (state?.let(::plainState)) {
        "on", "open", "unlocked" -> Phase.OPEN
        "off", "closed", "locked" -> Phase.CLOSED
        // Media players tell what they are doing instead of being just on or off.
        "playing", "buffering", "recording", "streaming", in WORKING, in MODES -> Phase.OPEN
        "idle" -> if (domain == "media_player") Phase.OPEN else Phase.CLOSED
        in RESTING -> Phase.CLOSED
        in DONE -> Phase.FINISHED
        "error", "fault", "failure", "problem" -> Phase.TRIGGERED
        "disarmed" -> Phase.OPEN
        "triggered", "pending" -> Phase.TRIGGERED
        "opening", "unlocking", "disarming" -> Phase.OPENING
        "closing", "locking", "arming", "returning" -> Phase.CLOSING
        else -> if (state?.startsWith("armed") == true) Phase.CLOSED else Phase.UNKNOWN
    }
    if (!inverted) return phase
    return when (phase) {
        Phase.OPEN -> Phase.CLOSED
        Phase.CLOSED -> Phase.OPEN
        Phase.OPENING -> Phase.CLOSING
        Phase.CLOSING -> Phase.OPENING
        else -> phase
    }
}

/** Never more than [perRow]; in rows of three, four look better as a square. */
fun columnsFor(count: Int, perRow: Int) = if (count == 4 && perRow == 3) 2 else count.coerceIn(1, perRow)

/** The list with the item at [from] taken to [to], shifting those in between. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }

/** The buttons with this one replaced, or added at the end if it is new. */
fun List<ButtonConfig>.with(button: ButtonConfig): List<ButtonConfig> =
    if (any { it.id == button.id }) map { if (it.id == button.id) button else it } else this + button
