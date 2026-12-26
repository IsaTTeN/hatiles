package io.github.isatten.hatiles

import android.os.CancellationSignal
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val LONGEST_CODE = 32

/**
 * Window of an alarm. Arming takes one tap; disarming, holding or the code of the panel and, if the
 * button is set to, whatever unlocks the phone. [chosen] is the service that was asked for and
 * [before] the phase it was asked in, since the choices must not change while the panel does.
 */
@Composable
fun AlarmWindow(button: ButtonConfig, close: () -> Unit) {
    val context = LocalContext.current
    val data by Store.data.collectAsState()
    val notes by Home.notes.collectAsState()
    var attempt by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf<AlarmPanel?>(null) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var before by rememberSaveable { mutableStateOf<Phase?>(null) }
    var result by rememberSaveable { mutableStateOf<Note?>(null) }
    // Not saveable: that would write the code to the saved instance state.
    var code by remember { mutableStateOf("") }
    var asking by remember { mutableStateOf(false) }
    var noLock by remember { mutableStateOf(false) }
    val authTitle = stringResource(R.string.auth_title, button.name)
    val cancel = remember { CancellationSignal() }
    DisposableEffect(cancel) { onDispose(cancel::cancel) }

    LaunchedEffect(attempt) {
        Home.refresh()
        panel = Home.panel(button.entity)
        ready = true
    }
    val note = notes[button.id]
    LaunchedEffect(note, chosen) { if (chosen != null && note != null) result = note }
    LaunchedEffect(result) {
        if (result == Note.SENT) {
            delay(1000)
            close()
        }
    }

    val phase = if (ready) phaseOf(button, data.states, data.offline) else Phase.UNKNOWN
    val asked = before ?: phase
    val blocked = ready && phase == Phase.UNKNOWN
    val failed = blocked || (result != null && result != Note.SENDING && result != Note.SENT)

    fun circle(service: String): Circle = when {
        !ready || (asking && service == DISARM) -> Circle.BUSY
        chosen == null -> if (blocked) Circle.DISABLED else Circle.READY
        chosen != service -> Circle.DISABLED
        result == Note.SENT -> Circle.DONE
        else -> if (failed) Circle.DISABLED else Circle.BUSY
    }
    fun send(service: String) {
        if (chosen != null) return
        before = phase
        chosen = service
        Home.press(context.applicationContext, button, Command(button.entity, service, code.ifEmpty { null }))
        code = ""
    }
    fun disarm() {
        if (!button.auth) return send(DISARM)
        // Never go on without asking: the protection was turned on for a reason.
        noLock = !PhoneLock.isSet(context)
        if (noLock || asking) return
        asking = true
        PhoneLock.ask(context, authTitle, cancel) { passed ->
            asking = false
            if (passed) send(DISARM)
        }
    }
    fun retry() {
        chosen = null
        before = null
        result = null
        ready = false
        attempt++
    }

    val arming = asked == Phase.OPEN
    val codeKind = panel?.code?.takeIf { ready && asked != Phase.UNKNOWN && (!arming || panel?.codeToArm == true) }
    // Scrolling would take the finger away from the circle that has to be held.
    OverlayCard(close, scroll = codeKind != null) {
        Text(button.name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        if (ready) labelOf(button, phase, data.states)?.let {
            Text(
                stringResource(it), style = MaterialTheme.typography.titleMedium,
                color = if (phase == Phase.TRIGGERED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (codeKind != null && chosen == null) CodeField(codeKind, code) { code = it }
        val missingCode = codeKind != null && chosen == null && code.isEmpty()
        when {
            arming -> FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = 2,
            ) {
                armModesOf(button, panel?.features ?: 0).forEach { mode ->
                    val name = stringResource(mode.action)
                    LockSide(name, stringResource(R.string.lock_tap)) {
                        TapCircle(mode.picture, SIDE, name, if (missingCode) Circle.DISABLED else circle(mode.service)) { send(mode.service) }
                    }
                }
            }
            codeKind != null -> Button(::disarm, enabled = !missingCode && circle(DISARM) == Circle.READY) {
                Text(stringResource(R.string.alarm_disarm))
            }
            else -> {
                val name = stringResource(R.string.alarm_disarm)
                if (button.hold) HoldCircle(button, asked, 200.dp, name, circle(DISARM), ::disarm)
                else TapCircle(button, asked, 200.dp, name, circle(DISARM), ::disarm)
                if (ready && !blocked) Text(name, style = MaterialTheme.typography.titleMedium)
            }
        }

        val message = when {
            result != null -> stringResource(result!!.label)
            !ready -> stringResource(R.string.confirm_checking)
            noLock -> stringResource(R.string.auth_missing)
            blocked && data.offline -> stringResource(if (data.authFailed) R.string.note_auth else R.string.note_offline)
            !blocked && !arming && codeKind == null && button.hold -> stringResource(R.string.confirm_hold, button.holdMs / 1000f)
            else -> null
        }
        if (message != null) Text(message, textAlign = TextAlign.Center)
        if (failed) TextButton(::retry) { Text(stringResource(R.string.retry)) }
        else TextButton(close) { Text(stringResource(R.string.cancel)) }
    }
}

/** Where the code of the panel is typed. Numbers get large keys of their own instead of the phone's keyboard. */
@Composable
private fun CodeField(kind: CodeKind, code: String, onChange: (String) -> Unit) {
    if (kind == CodeKind.TEXT) {
        OutlinedTextField(
            code, { onChange(it.take(LONGEST_CODE)) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.alarm_code)) },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        return
    }
    val label = stringResource(R.string.alarm_code)
    Text(
        if (code.isEmpty()) label else "●".repeat(code.length), Modifier.semantics { contentDescription = "$label: ${code.length}" },
        style = MaterialTheme.typography.titleLarge, maxLines = 1,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("123", "456", "789", " 0<").forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { key ->
                    val size = Modifier.size(72.dp, 52.dp)
                    when (key) {
                        ' ' -> Spacer(size)
                        '<' -> {
                            val erase = stringResource(R.string.erase)
                            TextButton({ onChange(code.dropLast(1)) }, size.semantics { contentDescription = erase }) {
                                Text("⌫", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                        else -> FilledTonalButton({ onChange((code + key).take(LONGEST_CODE)) }, size, contentPadding = PaddingValues(0.dp)) {
                            Text(key.toString(), style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
    }
}
