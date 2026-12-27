package io.github.isatten.hatiles

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** What an entity is being chosen for. */
private enum class Role { OPENS, CLOSES, STATE, DOOR, CONDITION }

/** Kinds of entity that can tell whether a door is open. */
private val DOOR_SENSORS = setOf("binary_sensor", "cover", "input_boolean")

/**
 * Form to edit a button, laid out by the column it is called from. It stores nothing: every
 * change goes to [onChange]. While [entities] is null they are still loading. A button being added
 * chooses its icon first; one that already exists just shows its pictures, to change any of them.
 */
@Composable
fun ButtonEditor(button: ButtonConfig, isNew: Boolean, entities: List<Entity>?, onChange: (ButtonConfig) -> Unit) {
    var picking by remember { mutableStateOf<Role?>(null) }
    // The state whose blinking is being set up.
    var blinking by rememberSaveable { mutableStateOf<Phase?>(null) }

    if (isNew) {
        IconPicker(button, onChange)
        OwnImages(button, onChange)
    } else {
        StateIcons(button, onChange)
    }
    if (button.opensHome) {
        EntityField(stringResource(R.string.action_entity), stringResource(R.string.home_assistant)) { picking = Role.OPENS }
        Text(stringResource(R.string.home_help), style = MaterialTheme.typography.bodySmall)
    } else if (button.alarm) AlarmActions(button, entities, onChange) { picking = it }
    else if (button.doorLock) DoorLockActions(button, entities, onChange) { picking = it }
    else if (!button.viewOnly && button.icon.family == Family.LOCK || isLock(button.entity)) LockActions(button, entities, onChange) { picking = it }
    else SingleAction(button, onChange) { picking = it }
    OutlinedTextField(
        button.name, { onChange(button.copy(name = it.take(40))) }, Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.name)) }, singleLine = true,
    )
    // A door lock already tells its state, unless it is made of other things.
    if (button.entity.isNotEmpty() && !button.alarm && !button.opensHome && (!button.doorLock || button.lockEntity == null || button.stateEntity != null)) {
        StateSource(button, onChange) { picking = Role.STATE }
    }
    BlinkOptions(button, entities, blinking, { blinking = it }, onChange) { picking = Role.CONDITION }
    if (button.viewOnly) Text(stringResource(R.string.view_only), style = MaterialTheme.typography.bodySmall)
    else if (!button.opensHome) HoldOptions(button, onChange)
    if (button.doorLock) TapAction(button, onChange)
    Toggle(stringResource(R.string.phone), button.phone) { onChange(button.copy(phone = it)) }
    if (!button.opensHome) Toggle(stringResource(R.string.car), button.car) { onChange(button.copy(car = it)) }

    Text(
        stringResource(if (button.isComplete) R.string.autosaved else R.string.incomplete), style = MaterialTheme.typography.bodySmall,
        color = if (button.isComplete) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
    )

    picking?.let { role ->
        RolePicker(role, button, blinking, entities, onDismiss = { picking = null }) {
            onChange(it)
            picking = null
        }
    }
}

/** The icon in use, which opens the choice of another. */
@Composable
private fun IconPicker(button: ButtonConfig, onChange: (ButtonConfig) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val home = stringResource(R.string.home_assistant)
    OutlinedCard({ choosing = true }, Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            DrawingImage(button.icon.closed, null, Modifier.size(64.dp))
            DrawingImage(button.icon.unlocked, null, Modifier.size(64.dp))
            Column {
                Text(stringResource(button.icon.label), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.change_icon), color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    if (choosing) IconChooser(stringResource(R.string.icon), button, button.icon, { choosing = false }) { icon ->
        choosing = false
        val free = leavingHome(button, home)
        onChange(
            if (icon == IconKind.HOME_ASSISTANT && free.entity.isEmpty()) openingHome(free.copy(icon = icon), home)
            // A new button is protected by default unless it is a light, a switch…
            else free.copy(icon = icon, hold = if (free.entity.isEmpty()) !icon.family.plain else free.hold),
        )
    }
}

@Composable
private fun SingleAction(button: ButtonConfig, onChange: (ButtonConfig) -> Unit, onPick: (Role) -> Unit) {
    EntityField(stringResource(R.string.action_entity), button.entity.ifEmpty { stringResource(R.string.choose) }) { onPick(Role.OPENS) }
    val services = servicesOf(button.entity)
    if (services.size > 1) Text(stringResource(R.string.action), style = MaterialTheme.typography.titleMedium)
    ServiceChips(services, openCommand(button)?.service) { onChange(button.copy(service = it)) }
}

/** An alarm: the ways to arm it that its window offers, and how disarming is protected. */
@Composable
private fun AlarmActions(button: ButtonConfig, entities: List<Entity>?, onChange: (ButtonConfig) -> Unit, onPick: (Role) -> Unit) {
    EntityField(stringResource(R.string.action_entity), button.entity) { onPick(Role.OPENS) }
    val modes = ArmMode.entries.filter { mode -> entities?.find { it.id == button.entity }?.let { it.features and mode.feature != 0 } ?: true }
    val offered = armModesOf(button, modes.sumOf { it.feature })
    if (modes.size > 1) {
        Text(stringResource(R.string.arm_modes), style = MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            modes.forEach { mode ->
                val chosen = mode in offered
                // One has to be left: there would be nothing to arm with.
                FilterChip(
                    chosen, { onChange(button.copy(armModes = (if (chosen) offered - mode else offered + mode).toSet())) },
                    { Text(stringResource(mode.action)) }, enabled = !chosen || offered.size > 1,
                )
            }
        }
    }
    Text(stringResource(R.string.alarm_help), style = MaterialTheme.typography.bodySmall)
    Toggle(stringResource(R.string.auth), button.auth) { onChange(button.copy(auth = it)) }
    if (button.auth && !PhoneLock.isSet(LocalContext.current)) Text(stringResource(R.string.auth_missing), color = MaterialTheme.colorScheme.error)
}

/** A lock opens and closes with separate actions, which may even belong to different entities. */
@Composable
private fun LockActions(button: ButtonConfig, entities: List<Entity>?, onChange: (ButtonConfig) -> Unit, onPick: (Role) -> Unit) {
    Text(stringResource(R.string.lock_open_title), style = MaterialTheme.typography.titleMedium)
    EntityField(stringResource(R.string.lock_open_entity), button.entity.ifEmpty { stringResource(R.string.choose) }) { onPick(Role.OPENS) }
    val unlatches = entities?.find { it.id == button.entity }?.unlatches ?: true
    ServiceChips(servicesOf(button.entity), openCommand(button)?.service, enabled = { it != UNLATCH || unlatches }) {
        onChange(button.copy(service = it))
    }

    Text(stringResource(R.string.lock_close_title), style = MaterialTheme.typography.titleMedium)
    val sameEntity = stringResource(if (isLock(button.entity)) R.string.state_same else R.string.choose)
    EntityField(stringResource(R.string.lock_close_entity), button.closeEntity ?: sameEntity) { onPick(Role.CLOSES) }
    closeCommand(button)?.let { command ->
        ServiceChips(closeServicesOf(command.entity), command.service) { onChange(button.copy(closeService = it)) }
    }
}

/** The lock of a door: what opens it, what turns the key and what tells if the door is open. */
@Composable
private fun DoorLockActions(button: ButtonConfig, entities: List<Entity>?, onChange: (ButtonConfig) -> Unit, onPick: (Role) -> Unit) {
    Text(stringResource(R.string.door_open), style = MaterialTheme.typography.titleMedium)
    EntityField(stringResource(R.string.lock_open_entity), button.entity.ifEmpty { stringResource(R.string.choose) }) { onPick(Role.OPENS) }
    if (isLock(button.entity)) {
        Toggle(stringResource(R.string.latch), button.service != "unlock") { onChange(button.copy(service = if (it) UNLATCH else "unlock")) }
        val unlatches = entities?.find { it.id == button.entity }?.unlatches ?: true
        Text(stringResource(if (unlatches) R.string.latch_help else R.string.latch_missing), style = MaterialTheme.typography.bodySmall)
    } else {
        ServiceChips(servicesOf(button.entity), openCommand(button)?.service) { onChange(button.copy(service = it)) }
    }

    Text(stringResource(R.string.key_on), style = MaterialTheme.typography.titleMedium)
    val sameEntity = stringResource(if (isLock(button.entity)) R.string.state_same else R.string.choose)
    EntityField(stringResource(R.string.key_entity), button.closeEntity ?: sameEntity) { onPick(Role.CLOSES) }
    closeCommand(button)?.let { command ->
        ServiceChips(closeServicesOf(command.entity), command.service) { onChange(button.copy(closeService = it)) }
    }

    Text(stringResource(R.string.door_state), style = MaterialTheme.typography.titleMedium)
    EntityField(stringResource(R.string.door_sensor), button.doorEntity ?: stringResource(R.string.state_none)) { onPick(Role.DOOR) }
    if (button.doorEntity != null) Toggle(stringResource(R.string.inverted), button.doorInverted) { onChange(button.copy(doorInverted = it)) }
    Text(stringResource(R.string.door_sensor_help), style = MaterialTheme.typography.bodySmall)
}

/** What a door lock does where there is no window to choose. */
@Composable
private fun TapAction(button: ButtonConfig, onChange: (ButtonConfig) -> Unit) {
    if (closeCommand(button) == null || (openCommand(button) ?: unlockCommand(button)) == null) return
    Text(stringResource(R.string.tap_title), style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(!button.tapOpens, { onChange(button.copy(tapOpens = false)) }, { Text(stringResource(R.string.key_on)) })
        FilterChip(button.tapOpens, { onChange(button.copy(tapOpens = true)) }, {
            Text(stringResource(if (openCommand(button) != null) R.string.door_open else R.string.key_off))
        })
    }
    Text(stringResource(if (button.tapOpens) R.string.tap_warning else R.string.tap_help), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun StateSource(button: ButtonConfig, onChange: (ButtonConfig) -> Unit, onPick: () -> Unit) {
    val source = when (val watched = button.watched) {
        null -> stringResource(R.string.state_none)
        button.stateEntity -> watched
        button.entity -> stringResource(R.string.state_same)
        else -> watched
    }
    EntityField(stringResource(R.string.state_entity), source, onPick)
    if (button.watched == null) Text(stringResource(R.string.state_none_help), style = MaterialTheme.typography.bodySmall)
    else Toggle(stringResource(R.string.inverted), button.inverted) { onChange(button.copy(inverted = it)) }
}

@Composable
private fun BlinkOptions(
    button: ButtonConfig, entities: List<Entity>?, expanded: Phase?, onExpand: (Phase?) -> Unit, onChange: (ButtonConfig) -> Unit, onPick: () -> Unit,
) {
    val choices = blinkChoices(button)
    if (choices.isEmpty()) return
    Text(stringResource(R.string.blink_title), style = MaterialTheme.typography.titleMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        choices.forEach { phase ->
            val chosen = phase in button.blink
            FilterChip(
                chosen, { onChange(button.copy(blink = if (chosen) button.blink - phase else button.blink + (phase to BlinkRule()))) },
                { Text(stringResource(labelOf(button, phase)!!)) },
            )
        }
    }
    if (choices.none(button.blink::contains)) return
    choices.forEach { phase ->
        val rule = button.blink[phase] ?: return@forEach
        val open = phase == expanded
        OutlinedCard({ onExpand(phase.takeIf { !open }) }, Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), Arrangement.spacedBy(4.dp)) {
                Text(stringResource(labelOf(button, phase)!!), style = MaterialTheme.typography.titleSmall)
                Text(summaryOf(rule))
                Text(stringResource(if (open) R.string.hide else R.string.change), color = MaterialTheme.colorScheme.primary)
            }
        }
        if (open) RuleEditor(rule, entities, { onChange(button.copy(blink = button.blink + (phase to it))) }, onPick)
    }
    Text(stringResource(R.string.blink_help), style = MaterialTheme.typography.bodySmall)
}

/** A rule in a few words, such as "After 10 min · Only if person.ana is not home". */
@Composable
private fun summaryOf(rule: BlinkRule): String {
    val wait = if (rule.after == 0) stringResource(R.string.blink_now) else stringResource(R.string.blink_wait, rule.after)
    val condition = rule.onlyIf ?: return "$wait · ${stringResource(R.string.blink_any)}"
    return "$wait · ${stringResource(if (condition.not) R.string.blink_unless else R.string.blink_only, condition.entity, condition.state)}"
}

/** How long a state has to last to blink, and what else has to be true. */
@Composable
private fun RuleEditor(rule: BlinkRule, entities: List<Entity>?, onChange: (BlinkRule) -> Unit, onPick: () -> Unit) {
    OutlinedTextField(
        if (rule.after == 0) "" else rule.after.toString(),
        { text -> onChange(rule.copy(after = (text.filter(Char::isDigit).take(4).toIntOrNull() ?: 0).coerceAtMost(MAX_BLINK_AFTER))) },
        Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.blink_after)) }, placeholder = { Text("0") }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
    BlinkCondition(rule.onlyIf, entities, { onChange(rule.copy(onlyIf = it)) }, onPick)
}

/** The other thing that has to be true for the icon to blink, if any. */
@Composable
private fun BlinkCondition(condition: Condition?, entities: List<Entity>?, onChange: (Condition) -> Unit, onPick: () -> Unit) {
    EntityField(stringResource(R.string.blink_if), condition?.entity ?: stringResource(R.string.blink_always), onPick)
    if (condition == null) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(!condition.not, { onChange(condition.copy(not = false)) }, { Text(stringResource(R.string.condition_is)) })
        FilterChip(condition.not, { onChange(condition.copy(not = true)) }, { Text(stringResource(R.string.condition_is_not)) })
    }
    OutlinedTextField(
        condition.state, { onChange(condition.copy(state = it.take(60))) }, Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.condition_state)) }, singleLine = true, isError = condition.state.isBlank(),
    )
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        statesFor(condition.entity, entities.orEmpty()).forEach { state ->
            FilterChip(state == condition.state, { onChange(condition.copy(state = state)) }, { Text(state) })
        }
    }
    Text(stringResource(R.string.condition_help), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun HoldOptions(button: ButtonConfig, onChange: (ButtonConfig) -> Unit) {
    val label = when {
        button.alarm -> R.string.hold_alarm
        button.twoWay || button.doorLock -> R.string.hold_lock
        else -> R.string.hold
    }
    Toggle(stringResource(label), button.hold) { onChange(button.copy(hold = it)) }
    if (button.twoWay) Text(stringResource(R.string.hold_lock_help), style = MaterialTheme.typography.bodySmall)
    if (button.alarm) Text(stringResource(R.string.hold_alarm_help), style = MaterialTheme.typography.bodySmall)
    if (button.doorLock) Text(stringResource(R.string.hold_door_help), style = MaterialTheme.typography.bodySmall)
    if (button.hold) {
        // In steps of half a second.
        Text(stringResource(R.string.hold_seconds, button.holdMs / 1000f))
        Slider(button.holdMs / 500f, { onChange(button.copy(holdMs = it.roundToInt() * 500)) }, valueRange = 1f..10f, steps = 8)
    }
}

/** Entity picker for one of the roles; answers with the button already changed. [blinking] is the state a condition is for. */
@Composable
private fun RolePicker(role: Role, button: ButtonConfig, blinking: Phase?, entities: List<Entity>?, onDismiss: () -> Unit, onPick: (ButtonConfig) -> Unit) {
    val none = when {
        role == Role.OPENS -> null
        role == Role.CONDITION -> stringResource(R.string.blink_always)
        role == Role.DOOR || (role == Role.CLOSES && !isLock(button.entity)) -> stringResource(R.string.state_none)
        else -> stringResource(R.string.state_default)
    }
    // Any entity can tell a state, but only some can be acted upon.
    val candidates = when (role) {
        Role.STATE -> entities
        Role.CONDITION -> entities?.filter(::canBeCondition)
        Role.DOOR -> entities?.filter { domainOf(it.id) in DOOR_SENSORS }
        Role.CLOSES -> entities?.filter { servicesOf(it.id).isNotEmpty() }
        // What can be pressed goes first; of the sensors, those that measure have no state to draw.
        Role.OPENS -> entities?.filter { servicesOf(it.id).isNotEmpty() || isAlarm(it.id) || (isSensor(it.id) && it.state.toDoubleOrNull() == null) }
            ?.sortedBy { isSensor(it.id) }?.let { listOf(Entity(UPDATES, stringResource(R.string.home_assistant), "")) + it }
    }
    val names = IconKind.entries.associateWith { stringResource(it.label) }
    val home = stringResource(R.string.home_assistant)
    EntityPicker(candidates, none, onDismiss) { entity ->
        onPick(
            when (role) {
                Role.STATE -> button.copy(stateEntity = entity?.id)
                Role.CONDITION -> blinking?.let { phase ->
                    val rule = button.blink[phase] ?: BlinkRule()
                    button.copy(blink = button.blink + (phase to rule.copy(onlyIf = entity?.let(::conditionOn))))
                } ?: button
                Role.DOOR -> button.copy(doorEntity = entity?.id, doorInverted = false)
                Role.CLOSES -> button.copy(closeEntity = entity?.id, closeService = null)
                Role.OPENS -> if (entity == null || entity.id == button.entity) button
                else if (entity.id == UPDATES) openingHome(button.copy(icon = iconFor(button, entity, names::getValue)), home)
                else {
                    val free = leavingHome(button, home)
                    val icon = iconFor(free, entity, names::getValue)
                    val hold = if (icon == free.icon) free.hold else !icon.family.plain
                    free.copy(icon = icon, hold = hold, entity = entity.id, name = free.name.ifBlank { entity.name.take(40) })
                        .let { it.copy(service = defaultFor(it, entity)) }
                }
            },
        )
    }
}

/** Kinds of entity that say little about what is behind them, such as the relay of a garage. */
private val GENERIC = setOf("cover", "switch", "input_boolean", "binary_sensor")

/** A new button gets the icon that suits its entity, unless one was already chosen. */
private fun iconFor(button: ButtonConfig, entity: Entity, label: (IconKind) -> String): IconKind {
    if (button.entity.isNotEmpty() || button.icon != IconKind.GARAGE) return button.icon
    val byKind = iconsOf(entity.id)
    // The name only decides among what makes sense: the light of the garage is a light.
    val named = iconsNamedIn("${entity.name} ${entity.id.substringAfter('.')}", label)
    return named.find { domainOf(entity.id) in GENERIC || byKind.isEmpty() || it in byKind }
        ?: byKind.firstOrNull().takeIf { domainOf(entity.id) !in GENERIC } ?: button.icon
}

/** A door lock that can not pull the latch must not offer to open the door. */
private fun defaultFor(button: ButtonConfig, entity: Entity) =
    if (button.doorLock && isLock(entity.id) && !entity.unlatches) "unlock" else null

/** Lets the user choose among the services of an entity, if there is more than one. */
@Composable
private fun ServiceChips(services: List<String>, current: String?, enabled: (String) -> Boolean = { true }, onPick: (String) -> Unit) {
    if (services.size < 2) return
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        services.forEach { FilterChip(it == current, { onPick(it) }, { Text(serviceLabel(it)) }, enabled = enabled(it)) }
    }
}

@Composable
private fun EntityField(label: String, value: String, onClick: () -> Unit) {
    OutlinedCard(onClick, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
fun serviceLabel(service: String) = stringResource(
    when (service) {
        "turn_on" -> R.string.service_turn_on
        "turn_off" -> R.string.service_turn_off
        "open_cover", "open_valve" -> R.string.service_open
        "close_cover", "close_valve" -> R.string.service_close
        "stop_cover" -> R.string.service_stop
        "lock" -> R.string.service_lock
        "unlock" -> R.string.service_unlock
        "open" -> R.string.service_unlatch
        "press" -> R.string.service_press
        "start", "start_mowing" -> R.string.service_start
        "return_to_base", "dock" -> R.string.service_dock
        "pause" -> R.string.service_pause
        "stop" -> R.string.service_stop
        else -> R.string.service_toggle
    },
)
