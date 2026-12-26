package io.github.isatten.hatiles

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/** What the thing behind an icon is; decides wording, colours and the default action. */
enum class Family { BARRIER, LOCK, ALARM, POWER }

/** The built-in icons, drawn by `tools/Icons.java`. Their names are stored: do not rename them. */
enum class IconKind(
    val family: Family,
    @param:StringRes val label: Int,
    @param:DrawableRes val closed: Int,
    @param:DrawableRes val open: Int,
    @param:DrawableRes val moving: Int = closed,
    @param:DrawableRes val unlocked: Int = open,
    @param:DrawableRes val triggered: Int = open,
) {
    GARAGE(Family.BARRIER, R.string.icon_garage, R.drawable.ic_garage_closed, R.drawable.ic_garage_open, R.drawable.ic_garage_moving),
    GARAGE_MODERN(Family.BARRIER, R.string.icon_garage_modern, R.drawable.ic_garage_modern_closed, R.drawable.ic_garage_modern_open, R.drawable.ic_garage_modern_moving),
    GATE(Family.BARRIER, R.string.icon_gate, R.drawable.ic_gate_closed, R.drawable.ic_gate_open, R.drawable.ic_gate_moving),
    GATE_MODERN(Family.BARRIER, R.string.icon_gate_modern, R.drawable.ic_gate_modern_closed, R.drawable.ic_gate_modern_open, R.drawable.ic_gate_modern_moving),
    GATE_SINGLE(Family.BARRIER, R.string.icon_gate_single, R.drawable.ic_gate_single_closed, R.drawable.ic_gate_single_open, R.drawable.ic_gate_single_moving),
    DOOR(Family.BARRIER, R.string.icon_door, R.drawable.ic_door_closed, R.drawable.ic_door_open, R.drawable.ic_door_moving),
    DOOR_WOOD(Family.BARRIER, R.string.icon_door_wood, R.drawable.ic_door_wood_closed, R.drawable.ic_door_wood_open, R.drawable.ic_door_wood_moving),
    SMART_LOCK(Family.LOCK, R.string.icon_smart_lock, R.drawable.ic_smartlock_closed, R.drawable.ic_door_open, unlocked = R.drawable.ic_smartlock_open),
    PADLOCK(Family.LOCK, R.string.icon_padlock, R.drawable.ic_padlock_closed, R.drawable.ic_padlock_open),
    SHIELD(
        Family.ALARM, R.string.icon_shield, R.drawable.ic_shield_closed, R.drawable.ic_shield_open, R.drawable.ic_shield_moving,
        triggered = R.drawable.ic_shield_triggered,
    ),
    ALARM_PANEL(
        Family.ALARM, R.string.icon_alarm_panel, R.drawable.ic_alarm_panel_closed, R.drawable.ic_alarm_panel_open, R.drawable.ic_alarm_panel_moving,
        triggered = R.drawable.ic_alarm_panel_triggered,
    ),
    SIREN(
        Family.ALARM, R.string.icon_siren, R.drawable.ic_siren_closed, R.drawable.ic_siren_open, R.drawable.ic_siren_moving,
        triggered = R.drawable.ic_siren_triggered,
    ),
    LIGHT(Family.POWER, R.string.icon_light, R.drawable.ic_light_closed, R.drawable.ic_light_open),
    SWITCH(Family.POWER, R.string.icon_switch, R.drawable.ic_switch_closed, R.drawable.ic_switch_open),
    COMPUTER(Family.POWER, R.string.icon_computer, R.drawable.ic_computer_closed, R.drawable.ic_computer_open),
    TV(Family.POWER, R.string.icon_tv, R.drawable.ic_tv_closed, R.drawable.ic_tv_open),
}

@DrawableRes
fun drawableOf(icon: IconKind, phase: Phase): Int = when (phase) {
    Phase.OPEN -> icon.open
    Phase.UNLOCKED -> icon.unlocked
    Phase.CLOSED -> icon.closed
    Phase.TRIGGERED -> icon.triggered
    else -> icon.moving
}

private const val BUILT_IN = "icon:"

/** How a built-in icon is stored where the name of an uploaded picture would go. */
fun referenceTo(icon: IconKind) = BUILT_IN + icon.name

/** The built-in icon a stored picture refers to, or null if it is an uploaded one. */
fun builtInOf(picture: String?): IconKind? =
    picture?.takeIf { it.startsWith(BUILT_IN) }?.let { name -> IconKind.entries.find { it.name == name.removePrefix(BUILT_IN) } }

private fun chosenPicture(button: ButtonConfig, phase: Phase): String? =
    if (phase == Phase.OPEN) button.openImage ?: button.closedImage else button.closedImage

/** Name of the uploaded picture to draw, if any. */
fun imageOf(button: ButtonConfig, phase: Phase): String? = chosenPicture(button, phase)?.takeIf { builtInOf(it) == null }

/**
 * The built-in drawing for a button, which may have borrowed another icon's. A borrowed icon
 * follows the state even when it was only chosen for the closed one: a door that is open must
 * never look closed, nor one that is just unlocked look open.
 */
@DrawableRes
fun drawableOf(button: ButtonConfig, phase: Phase): Int {
    val icon = builtInOf(chosenPicture(button, phase)) ?: return drawableOf(button.icon, phase)
    return when {
        phase == Phase.UNLOCKED && icon.family != Family.LOCK -> icon.closed
        phase == Phase.OPEN && icon.family == Family.LOCK -> if (button.doorLock && button.openImage == null) button.icon.open else icon.unlocked
        else -> drawableOf(icon, phase)
    }
}

/**
 * A door lock as drawn in its window, where the pictures tell the actions apart. Opening is shown
 * with the open door the user chose; the key always keeps its own drawings.
 */
fun forWindow(button: ButtonConfig): ButtonConfig = if (!button.doorLock) button else button.copy(
    closedImage = null,
    openImage = button.openImage ?: button.closedImage?.takeIf { builtInOf(it)?.family == Family.BARRIER },
)

/** The state in words. Without [states], the ways to arm an alarm are not told apart. */
@StringRes
fun labelOf(button: ButtonConfig, phase: Phase, states: Map<String, String> = emptyMap()): Int? = when {
    button.alarm || button.icon.family == Family.ALARM -> alarmLabel(phase, button.watched?.let(states::get))
    button.icon == IconKind.SMART_LOCK -> doorLockLabel(phase)
    else -> plainLabel(button.icon.family, phase)
}

@StringRes
private fun plainLabel(family: Family, phase: Phase): Int? = when (phase) {
    Phase.NONE -> null
    Phase.UNKNOWN -> R.string.state_unknown
    Phase.TRIGGERED -> R.string.alarm_triggered
    Phase.OPEN, Phase.UNLOCKED -> when (family) {
        Family.BARRIER, Family.ALARM -> R.string.state_open
        Family.LOCK -> R.string.state_unlocked
        Family.POWER -> R.string.power_on
    }
    Phase.CLOSED -> when (family) {
        Family.BARRIER, Family.ALARM -> R.string.state_closed
        Family.LOCK -> R.string.state_locked
        Family.POWER -> R.string.power_off
    }
    Phase.OPENING -> if (family == Family.LOCK) R.string.state_unlocking else R.string.state_opening
    Phase.CLOSING -> if (family == Family.LOCK) R.string.state_locking else R.string.state_closing
}

/** A door lock says what happens to the key and to the door, which are not the same. */
@StringRes
private fun doorLockLabel(phase: Phase): Int? = when (phase) {
    Phase.NONE -> null
    Phase.UNKNOWN -> R.string.state_unknown
    Phase.TRIGGERED -> R.string.alarm_triggered
    Phase.OPEN -> R.string.state_open
    Phase.UNLOCKED -> R.string.door_unlocked
    Phase.CLOSED -> R.string.door_locked
    Phase.OPENING, Phase.CLOSING -> R.string.door_turning
}
