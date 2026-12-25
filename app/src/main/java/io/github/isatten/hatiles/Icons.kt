package io.github.isatten.hatiles

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/** What the thing behind an icon is; decides wording, colours and the default action. */
enum class Family { BARRIER, LOCK, POWER }

/** The built-in icons, drawn by `tools/Icons.java`. Their names are stored: do not rename them. */
enum class IconKind(
    val family: Family,
    @param:StringRes val label: Int,
    @param:DrawableRes val closed: Int,
    @param:DrawableRes val open: Int,
    @param:DrawableRes val moving: Int = closed,
    @param:DrawableRes val unlocked: Int = open,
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
    else -> icon.moving
}

/** Name of the uploaded picture to draw, if any. */
fun imageOf(button: ButtonConfig, phase: Phase): String? =
    if (phase == Phase.OPEN) button.openImage ?: button.closedImage else button.closedImage

@StringRes
fun labelOf(icon: IconKind, phase: Phase): Int? = if (icon == IconKind.SMART_LOCK) doorLockLabel(phase) else when (phase) {
    Phase.NONE -> null
    Phase.UNKNOWN -> R.string.state_unknown
    Phase.OPEN, Phase.UNLOCKED -> when (icon.family) {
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

/** A door lock says what happens to the key and to the door, which are not the same. */
@StringRes
private fun doorLockLabel(phase: Phase): Int? = when (phase) {
    Phase.NONE -> null
    Phase.UNKNOWN -> R.string.state_unknown
    Phase.OPEN -> R.string.state_open
    Phase.UNLOCKED -> R.string.door_unlocked
    Phase.CLOSED -> R.string.door_locked
    Phase.OPENING, Phase.CLOSING -> R.string.door_turning
}
