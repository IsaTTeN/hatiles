package io.github.isatten.hatiles

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/** What the thing behind an icon is; decides wording, colours and the default action. */
enum class Family {
    BARRIER, LOCK, ALARM, SENSOR, POWER;

    /** Whether it is just on or off, with nothing to be secured. */
    val plain: Boolean get() = this == POWER || this == SENSOR
}

/** Where to look for an icon, in the order shown. */
enum class Category(@param:StringRes val label: Int) {
    DOORS(R.string.category_doors), SECURITY(R.string.category_security), APPLIANCES(R.string.category_appliances),
    CLIMATE(R.string.category_climate), MEDIA(R.string.category_media), ENERGY(R.string.category_energy), APPS(R.string.category_apps),
}

/** The built-in icons, drawn by `tools/Icons.java`. Their names are stored: do not rename them. */
enum class IconKind(
    val family: Family,
    val category: Category,
    @param:StringRes val label: Int,
    @param:DrawableRes val closed: Int,
    @param:DrawableRes val open: Int,
    @param:DrawableRes val moving: Int = closed,
    @param:DrawableRes val unlocked: Int = open,
    @param:DrawableRes val triggered: Int = open,
) {
    GARAGE(
        Family.BARRIER, Category.DOORS, R.string.icon_garage, R.drawable.ic_garage_closed, R.drawable.ic_garage_open,
        moving = R.drawable.ic_garage_moving,
    ),
    GARAGE_MODERN(
        Family.BARRIER, Category.DOORS, R.string.icon_garage_modern, R.drawable.ic_garage_modern_closed, R.drawable.ic_garage_modern_open,
        moving = R.drawable.ic_garage_modern_moving,
    ),
    GATE(
        Family.BARRIER, Category.DOORS, R.string.icon_gate, R.drawable.ic_gate_closed, R.drawable.ic_gate_open,
        moving = R.drawable.ic_gate_moving,
    ),
    GATE_MODERN(
        Family.BARRIER, Category.DOORS, R.string.icon_gate_modern, R.drawable.ic_gate_modern_closed, R.drawable.ic_gate_modern_open,
        moving = R.drawable.ic_gate_modern_moving,
    ),
    GATE_SINGLE(
        Family.BARRIER, Category.DOORS, R.string.icon_gate_single, R.drawable.ic_gate_single_closed, R.drawable.ic_gate_single_open,
        moving = R.drawable.ic_gate_single_moving,
    ),
    GARDEN_GATE(
        Family.BARRIER, Category.DOORS, R.string.icon_garden_gate, R.drawable.ic_garden_gate_closed, R.drawable.ic_garden_gate_open,
        moving = R.drawable.ic_garden_gate_moving,
    ),
    DOOR(
        Family.BARRIER, Category.DOORS, R.string.icon_door, R.drawable.ic_door_closed, R.drawable.ic_door_open,
        moving = R.drawable.ic_door_moving,
    ),
    DOOR_WOOD(
        Family.BARRIER, Category.DOORS, R.string.icon_door_wood, R.drawable.ic_door_wood_closed, R.drawable.ic_door_wood_open,
        moving = R.drawable.ic_door_wood_moving,
    ),
    WINDOW(
        Family.BARRIER, Category.DOORS, R.string.icon_window, R.drawable.ic_window_closed, R.drawable.ic_window_open,
        moving = R.drawable.ic_window_moving,
    ),
    SHUTTER(
        Family.BARRIER, Category.DOORS, R.string.icon_shutter, R.drawable.ic_shutter_closed, R.drawable.ic_shutter_open,
        moving = R.drawable.ic_shutter_moving,
    ),
    AWNING(
        Family.BARRIER, Category.DOORS, R.string.icon_awning, R.drawable.ic_awning_closed, R.drawable.ic_awning_open,
        moving = R.drawable.ic_awning_moving,
    ),
    SMART_LOCK(
        Family.LOCK, Category.SECURITY, R.string.icon_smart_lock, R.drawable.ic_smartlock_closed, R.drawable.ic_door_open,
        unlocked = R.drawable.ic_smartlock_open,
    ),
    PADLOCK(Family.LOCK, Category.SECURITY, R.string.icon_padlock, R.drawable.ic_padlock_closed, R.drawable.ic_padlock_open),
    SHIELD(
        Family.ALARM, Category.SECURITY, R.string.icon_shield, R.drawable.ic_shield_closed, R.drawable.ic_shield_open,
        moving = R.drawable.ic_shield_moving, triggered = R.drawable.ic_shield_triggered,
    ),
    ALARM_PANEL(
        Family.ALARM, Category.SECURITY, R.string.icon_alarm_panel, R.drawable.ic_alarm_panel_closed, R.drawable.ic_alarm_panel_open,
        moving = R.drawable.ic_alarm_panel_moving, triggered = R.drawable.ic_alarm_panel_triggered,
    ),
    SIREN(
        Family.ALARM, Category.SECURITY, R.string.icon_siren, R.drawable.ic_siren_closed, R.drawable.ic_siren_open,
        moving = R.drawable.ic_siren_moving, triggered = R.drawable.ic_siren_triggered,
    ),
    CAMERA(Family.POWER, Category.SECURITY, R.string.icon_camera, R.drawable.ic_camera_closed, R.drawable.ic_camera_open),
    MOTION(Family.SENSOR, Category.SECURITY, R.string.icon_motion, R.drawable.ic_motion_closed, R.drawable.ic_motion_open),
    WASHER(Family.POWER, Category.APPLIANCES, R.string.icon_washer, R.drawable.ic_washer_closed, R.drawable.ic_washer_open),
    DRYER(Family.POWER, Category.APPLIANCES, R.string.icon_dryer, R.drawable.ic_dryer_closed, R.drawable.ic_dryer_open),
    DISHWASHER(Family.POWER, Category.APPLIANCES, R.string.icon_dishwasher, R.drawable.ic_dishwasher_closed, R.drawable.ic_dishwasher_open),
    FRIDGE(Family.POWER, Category.APPLIANCES, R.string.icon_fridge, R.drawable.ic_fridge_closed, R.drawable.ic_fridge_open),
    OVEN(Family.POWER, Category.APPLIANCES, R.string.icon_oven, R.drawable.ic_oven_closed, R.drawable.ic_oven_open),
    COFFEE(Family.POWER, Category.APPLIANCES, R.string.icon_coffee, R.drawable.ic_coffee_closed, R.drawable.ic_coffee_open),
    VACUUM(Family.POWER, Category.APPLIANCES, R.string.icon_vacuum, R.drawable.ic_vacuum_closed, R.drawable.ic_vacuum_open),
    WATER_HEATER(Family.POWER, Category.CLIMATE, R.string.icon_water_heater, R.drawable.ic_water_heater_closed, R.drawable.ic_water_heater_open),
    AIR_CONDITIONER(Family.POWER, Category.CLIMATE, R.string.icon_air_conditioner, R.drawable.ic_air_conditioner_closed, R.drawable.ic_air_conditioner_open),
    RADIATOR(Family.POWER, Category.CLIMATE, R.string.icon_radiator, R.drawable.ic_radiator_closed, R.drawable.ic_radiator_open),
    FAN(Family.POWER, Category.CLIMATE, R.string.icon_fan, R.drawable.ic_fan_closed, R.drawable.ic_fan_open),
    SPRINKLER(Family.POWER, Category.CLIMATE, R.string.icon_sprinkler, R.drawable.ic_sprinkler_closed, R.drawable.ic_sprinkler_open),
    TV(Family.POWER, Category.MEDIA, R.string.icon_tv, R.drawable.ic_tv_closed, R.drawable.ic_tv_open),
    SPEAKERS(Family.POWER, Category.MEDIA, R.string.icon_speakers, R.drawable.ic_speakers_closed, R.drawable.ic_speakers_open),
    SOUNDBAR(Family.POWER, Category.MEDIA, R.string.icon_soundbar, R.drawable.ic_soundbar_closed, R.drawable.ic_soundbar_open),
    CONSOLE(Family.POWER, Category.MEDIA, R.string.icon_console, R.drawable.ic_console_closed, R.drawable.ic_console_open),
    PROJECTOR(Family.POWER, Category.MEDIA, R.string.icon_projector, R.drawable.ic_projector_closed, R.drawable.ic_projector_open),
    COMPUTER(Family.POWER, Category.MEDIA, R.string.icon_computer, R.drawable.ic_computer_closed, R.drawable.ic_computer_open),
    LIGHT(Family.POWER, Category.ENERGY, R.string.icon_light, R.drawable.ic_light_closed, R.drawable.ic_light_open),
    FLOOR_LAMP(Family.POWER, Category.ENERGY, R.string.icon_floor_lamp, R.drawable.ic_floor_lamp_closed, R.drawable.ic_floor_lamp_open),
    LED_STRIP(Family.POWER, Category.ENERGY, R.string.icon_led_strip, R.drawable.ic_led_strip_closed, R.drawable.ic_led_strip_open),
    SWITCH(Family.POWER, Category.ENERGY, R.string.icon_switch, R.drawable.ic_switch_closed, R.drawable.ic_switch_open),
    PLUG(Family.POWER, Category.ENERGY, R.string.icon_plug, R.drawable.ic_plug_closed, R.drawable.ic_plug_open),
    CAR_CHARGER(Family.POWER, Category.ENERGY, R.string.icon_car_charger, R.drawable.ic_car_charger_closed, R.drawable.ic_car_charger_open),
    HOME_ASSISTANT(
        Family.POWER, Category.APPS, R.string.home_assistant, R.drawable.ic_home_assistant_closed, R.drawable.ic_home_assistant_open,
        moving = R.drawable.ic_home_assistant_moving,
    ),
}

/** The icons that suit a kind of entity, the most likely first; none if it can be anything. */
fun iconsOf(entity: String): List<IconKind> = when (domainOf(entity)) {
    "lock" -> listOf(IconKind.SMART_LOCK, IconKind.PADLOCK)
    "cover" -> listOf(IconKind.GARAGE, IconKind.SHUTTER, IconKind.GARDEN_GATE, IconKind.AWNING, IconKind.GARAGE_MODERN)
    "alarm_control_panel" -> listOf(IconKind.SHIELD, IconKind.ALARM_PANEL, IconKind.SIREN)
    "siren" -> listOf(IconKind.SIREN)
    "camera" -> listOf(IconKind.CAMERA)
    "media_player" -> listOf(IconKind.TV, IconKind.SPEAKERS, IconKind.SOUNDBAR, IconKind.CONSOLE, IconKind.PROJECTOR)
    "climate" -> listOf(IconKind.AIR_CONDITIONER, IconKind.RADIATOR)
    "water_heater" -> listOf(IconKind.WATER_HEATER)
    "fan" -> listOf(IconKind.FAN)
    "vacuum" -> listOf(IconKind.VACUUM)
    "valve" -> listOf(IconKind.SPRINKLER)
    "light" -> listOf(IconKind.LIGHT, IconKind.FLOOR_LAMP, IconKind.LED_STRIP)
    "switch", "input_boolean" -> listOf(IconKind.SWITCH, IconKind.PLUG, IconKind.LIGHT)
    "binary_sensor" -> listOf(IconKind.MOTION, IconKind.DOOR, IconKind.WINDOW)
    "update" -> listOf(IconKind.HOME_ASSISTANT)
    else -> emptyList()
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

private fun chosenPicture(button: ButtonConfig, phase: Phase): String? = when (phase) {
    Phase.OPEN -> button.openImage
    Phase.UNLOCKED -> button.unlockedImage
    else -> null
} ?: button.closedImage

/** The states of a button that have a picture of their own. */
fun picturedStates(button: ButtonConfig): List<Phase> =
    if (button.doorLock) listOf(Phase.CLOSED, Phase.UNLOCKED, Phase.OPEN) else listOf(Phase.CLOSED, Phase.OPEN)

/** What is drawn in a state, whether it was chosen for it or not, as it would be stored. */
private fun pictureIn(button: ButtonConfig, phase: Phase): String {
    val own = referenceTo(button.icon)
    val picture = chosenPicture(button, phase) ?: return own
    if (!picture.startsWith(BUILT_IN)) return picture
    val icon = builtInOf(picture) ?: return own
    val keepsDoor = phase == Phase.OPEN && button.doorLock && button.openImage == null && icon.family == Family.LOCK
    return if (keepsDoor) own else picture
}

/** The built-in icon a state is drawn with, or null if it is an uploaded picture. */
fun iconIn(button: ButtonConfig, phase: Phase): IconKind? = builtInOf(pictureIn(button, phase))

/** Whether a state is drawn with something else than the icon of the button. */
fun hasOwnPicture(button: ButtonConfig, phase: Phase) = pictureIn(button, phase) != referenceTo(button.icon)

/** Changes the picture of one state and of no other; null brings back that of the icon. */
fun withPicture(button: ButtonConfig, phase: Phase, picture: String?): ButtonConfig {
    val own = referenceTo(button.icon)
    val pictures = picturedStates(button).associateWith { if (it == phase) picture ?: own else pictureIn(button, it) }
    val closed = pictures.getValue(Phase.CLOSED).takeIf { it != own }
    // The other states follow the closed one unless told otherwise, so then they have to be told.
    fun other(state: Phase) = pictures[state]?.takeIf { closed != null || it != own }
    return button.copy(closedImage = closed, openImage = other(Phase.OPEN), unlockedImage = other(Phase.UNLOCKED))
}

/** Gives every state the drawings of an icon, forgetting any picture chosen before. */
fun withIcon(button: ButtonConfig, icon: IconKind) = button.copy(icon = icon, closedImage = null, openImage = null, unlockedImage = null)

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
        icon == button.icon -> drawableOf(icon, phase)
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
    unlockedImage = null,
    openImage = button.openImage ?: button.closedImage?.takeIf { builtInOf(it)?.family == Family.BARRIER },
)

/** The state in words. Without [states], the ways to arm an alarm are not told apart. */
@StringRes
fun labelOf(button: ButtonConfig, phase: Phase, states: Map<String, String> = emptyMap()): Int? = when {
    button.opensHome -> homeLabel(phase)
    button.alarm || button.icon.family == Family.ALARM -> alarmLabel(phase, button.watched?.let(states::get))
    button.icon == IconKind.SMART_LOCK -> doorLockLabel(phase)
    button.icon.family == Family.POWER && button.tellsWork -> workLabel(phase, button.watched?.let(states::get))
    // Only a sensor detects things; a switch with that icon is just on or off.
    button.icon.family == Family.SENSOR && button.watched?.let(::domainOf) != "binary_sensor" -> plainLabel(Family.POWER, phase)
    else -> plainLabel(button.icon.family, phase)
}

@StringRes
private fun homeLabel(phase: Phase): Int = when (phase) {
    Phase.OPEN -> R.string.updates_on
    Phase.CLOSED -> R.string.updates_off
    else -> R.string.state_unknown
}

@StringRes
private fun plainLabel(family: Family, phase: Phase): Int? = when (phase) {
    Phase.NONE -> null
    Phase.UNKNOWN -> R.string.state_unknown
    Phase.TRIGGERED -> R.string.state_error
    Phase.FINISHED -> R.string.state_finished
    Phase.OPEN, Phase.UNLOCKED -> when (family) {
        Family.BARRIER, Family.ALARM -> R.string.state_open
        Family.LOCK -> R.string.state_unlocked
        Family.SENSOR -> R.string.sensor_on
        Family.POWER -> R.string.power_on
    }
    Phase.CLOSED -> when (family) {
        Family.BARRIER, Family.ALARM -> R.string.state_closed
        Family.LOCK -> R.string.state_locked
        Family.SENSOR -> R.string.sensor_off
        Family.POWER -> R.string.power_off
    }
    Phase.OPENING -> if (family == Family.LOCK) R.string.state_unlocking else R.string.state_opening
    Phase.CLOSING -> if (family == Family.LOCK) R.string.state_locking else R.string.state_closing
}

/** An appliance says what it is doing rather than whether it is on. */
@StringRes
private fun workLabel(phase: Phase, state: String?): Int? = when (phase) {
    Phase.NONE -> null
    Phase.UNKNOWN -> R.string.state_unknown
    Phase.TRIGGERED -> R.string.state_error
    Phase.FINISHED -> R.string.state_finished
    Phase.CLOSING -> R.string.state_returning
    Phase.CLOSED -> when (state?.let(::plainState)) {
        "docked" -> R.string.state_docked
        "off" -> R.string.power_off
        else -> R.string.state_stopped
    }
    else -> if (state?.let(::plainState) in PAUSED) R.string.state_paused else R.string.state_running
}

/** A door lock says what happens to the key and to the door, which are not the same. */
@StringRes
private fun doorLockLabel(phase: Phase): Int? = when (phase) {
    Phase.NONE -> null
    Phase.UNKNOWN -> R.string.state_unknown
    Phase.TRIGGERED -> R.string.state_error
    Phase.FINISHED -> R.string.state_finished
    Phase.OPEN -> R.string.state_open
    Phase.UNLOCKED -> R.string.door_unlocked
    Phase.CLOSED -> R.string.door_locked
    Phase.OPENING, Phase.CLOSING -> R.string.door_turning
}
