package io.github.isatten.hatiles

private const val MINUTE = 60_000L

/** Longest wait that can be set, in minutes. */
const val MAX_BLINK_AFTER = 24 * 60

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
    if (phase !in button.blinkWhen) return null
    // An open door is open whatever its key does; any other state needs all the sources to agree.
    val sources = if (doorOf(button, data.states) == Phase.OPEN) setOfNotNull(button.doorEntity) else button.sources
    val start = sources.maxOf { data.since[it] ?: 0 }
    val condition = button.blinkIf ?: return start + button.blinkAfter * MINUTE
    if (!condition.holds(data.states)) return null
    // The wait starts when everything is true at once.
    return maxOf(start, data.heldSince[condition] ?: data.since[condition.entity] ?: 0) + button.blinkAfter * MINUTE
}

/** The moments at which some button starts blinking, in order. */
fun blinkTimes(data: AppData): List<Long> =
    data.widgets.values.flatMap { it.buttons }.mapNotNull { blinkAt(it, data) }.distinct().sorted()
