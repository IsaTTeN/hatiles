package io.github.isatten.hatiles

import kotlinx.serialization.Serializable

private const val MINUTE = 60_000L

/** Longest wait that can be set, in minutes. */
const val MAX_BLINK_AFTER = 24 * 60

/** When a state makes the icon blink: once it has lasted [after] minutes and, if given, while [onlyIf] holds. */
@Serializable
data class BlinkRule(val after: Int = 0, val onlyIf: Condition? = null)

/** Turns the single rule of older versions into one for each state. An alarm that goes off is never left waiting. */
fun ButtonConfig.migrated(): ButtonConfig = if (blinkWhen.isEmpty()) this else copy(
    blink = blinkWhen.associateWith { if (alarm && it == Phase.TRIGGERED) BlinkRule() else BlinkRule(blinkAfter, blinkIf) } + blink,
    blinkWhen = emptySet(), blinkAfter = 0, blinkIf = null,
)

/** States a button can be told to blink in; none if it has no state. */
fun blinkChoices(button: ButtonConfig): List<Phase> = when {
    button.sources.isEmpty() -> emptyList()
    button.tellsWork -> listOfNotNull(Phase.FINISHED.takeIf { button.watched?.let(::isSensor) == true }, Phase.TRIGGERED, Phase.OPEN, Phase.CLOSED)
    button.alarm -> listOf(Phase.TRIGGERED, Phase.OPEN, Phase.CLOSED)
    button.doorLock -> listOf(Phase.OPEN, Phase.UNLOCKED, Phase.CLOSED)
    else -> listOf(Phase.OPEN, Phase.CLOSED)
}

/** Moment from which the button blinks if nothing changes, maybe already past; null if it will not. */
fun blinkAt(button: ButtonConfig, data: AppData): Long? {
    val phase = phaseOf(button, data.states, data.offline)
    val rule = button.blink[phase] ?: return null
    // An open door is open whatever its key does; any other state needs all the sources to agree.
    val sources = if (doorOf(button, data.states) == Phase.OPEN) setOfNotNull(button.doorEntity) else button.sources
    val start = sources.maxOf { data.since[it] ?: 0 }
    val condition = rule.onlyIf ?: return start + rule.after * MINUTE
    if (!condition.holds(data.states)) return null
    // The wait starts when everything is true at once.
    return maxOf(start, data.heldSince[condition] ?: data.since[condition.entity] ?: 0) + rule.after * MINUTE
}

/** The moments at which some button starts blinking, in order. */
fun blinkTimes(data: AppData): List<Long> =
    data.widgets.values.flatMap { it.buttons }.mapNotNull { blinkAt(it, data) }.distinct().sorted()
