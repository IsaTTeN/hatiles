package io.github.isatten.hatiles

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

const val DISARM = "alarm_disarm"

fun isAlarm(entity: String) = domainOf(entity) == "alarm_control_panel"

/** The ways to arm an alarm, as Home Assistant calls them. The names are stored: do not rename them. */
enum class ArmMode(
    val service: String,
    /** State of the panel once armed this way. */
    val state: String,
    /** Bit of `supported_features` that tells whether the panel has it. */
    val feature: Int,
    @param:StringRes val action: Int,
    @param:StringRes val armed: Int,
    @param:DrawableRes val picture: Int,
) {
    HOME("alarm_arm_home", "armed_home", 1, R.string.arm_home, R.string.armed_home, R.drawable.ic_arm_home),
    AWAY("alarm_arm_away", "armed_away", 2, R.string.arm_away, R.string.armed_away, R.drawable.ic_arm_away),
    NIGHT("alarm_arm_night", "armed_night", 4, R.string.arm_night, R.string.armed_night, R.drawable.ic_arm_night),
    VACATION("alarm_arm_vacation", "armed_vacation", 32, R.string.arm_vacation, R.string.armed_vacation, R.drawable.ic_arm_vacation),
    CUSTOM("alarm_arm_custom_bypass", "armed_custom_bypass", 16, R.string.arm_custom, R.string.armed_custom, R.drawable.ic_arm_custom),
}

enum class CodeKind { NUMBER, TEXT }

/** What a panel asks for and can do, as it tells itself; [code] is null if it asks for none. */
data class AlarmPanel(val code: CodeKind?, val codeToArm: Boolean, val features: Int)

/** The ways to arm that a button offers. A choice that the panel does not have is of no use. */
fun armModesOf(button: ButtonConfig, features: Int): List<ArmMode> {
    val supported = ArmMode.entries.filter { features and it.feature != 0 }
    return supported.filter { it in button.armModes }.ifEmpty { supported }
}

/** What an alarm is doing, in words. */
@StringRes
fun alarmLabel(phase: Phase, state: String?): Int? = when (phase) {
    Phase.NONE -> null
    Phase.UNKNOWN, Phase.FINISHED -> R.string.state_unknown
    Phase.OPEN, Phase.UNLOCKED -> R.string.alarm_disarmed
    Phase.CLOSED -> ArmMode.entries.find { it.state == state }?.armed ?: R.string.alarm_armed
    Phase.OPENING -> R.string.alarm_disarming
    Phase.CLOSING -> R.string.alarm_arming
    Phase.TRIGGERED -> if (state == "pending") R.string.alarm_pending else R.string.alarm_triggered
}
