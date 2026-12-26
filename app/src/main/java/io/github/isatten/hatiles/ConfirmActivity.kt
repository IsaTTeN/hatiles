package io.github.isatten.hatiles

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.coroutines.delay

/**
 * Overlay with the hold-to-confirm ring. Widgets only receive plain taps from Android, so the
 * long press has to happen in a window of our own.
 */
class ConfirmActivity : ComponentActivity() {
    /** The window is part of using the widget, so its texts are as large as the widget's. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        val phone = newBase.resources.configuration.fontScale
        // Only what is set here is overridden; the rest keeps following the phone.
        applyOverrideConfiguration(Configuration().apply { fontScale = phone * Store.data.value.textSize.scale })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The background is black in both themes, so the icons of the bars are always light.
        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT).let { enableEdgeToEdge(it, it) }
        val path = intent.data?.pathSegments.orEmpty()
        val button = path.getOrNull(0)?.toIntOrNull()?.let { Store.data.value.button(it, path.getOrNull(1)) }
        if (button == null) {
            finish()
            return
        }
        setContent { AppTheme { if (button.alarm) AlarmWindow(button, ::finish) else Confirm(button, ::finish) } }
    }

    companion object {
        fun intent(context: Context, widgetId: Int, buttonId: String): Intent = Intent(context, ConfirmActivity::class.java)
            // As data instead of extras, which would not tell the PendingIntents of two buttons apart.
            .setData("hatiles://button/$widgetId/$buttonId".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}

/**
 * Checks the current state, lets the user act and tells how it went. [chosen] is the phase that
 * was asked for, so that in a lock only that circle shows the progress, and [offered] what there
 * was to choose from then, which must not change while the lock moves.
 */
@Composable
private fun Confirm(button: ButtonConfig, close: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val data by Store.data.collectAsState()
    val notes by Home.notes.collectAsState()
    var attempt by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf<Phase?>(null) }
    var offered by rememberSaveable { mutableStateOf<ArrayList<Phase>?>(null) }
    var result by rememberSaveable { mutableStateOf<Note?>(null) }

    LaunchedEffect(attempt) {
        // Always decide on the current state, not on what the widget last drew.
        Home.refresh()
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
    val blocked = ready && button.sources.isNotEmpty() && data.offline
    val failed = blocked || (result != null && result != Note.SENDING && result != Note.SENT)

    val choices = offered ?: choicesOf(button, data.states)

    fun circle(side: Phase): Circle = when {
        !ready -> Circle.BUSY
        chosen == null -> if (blocked) Circle.DISABLED else Circle.READY
        chosen != side -> Circle.DISABLED
        result == Note.SENT -> Circle.DONE
        else -> if (failed) Circle.DISABLED else Circle.BUSY
    }
    fun press(side: Phase, command: Command?) {
        if (chosen != null) return
        chosen = side
        offered = ArrayList(choices)
        Home.press(context, button, command)
    }
    fun retry() {
        chosen = null
        offered = null
        result = null
        ready = false
        attempt++
    }

    OverlayCard(close) {
        Text(button.name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        if (ready) labelOf(button, phase)?.let {
            Text(stringResource(it), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (choices.isNotEmpty()) {
            val drawn = forWindow(button)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = 2,
            ) {
                choices.forEach { side ->
                    val command = commandTo(button, side) ?: return@forEach
                    val name = choiceLabel(button, side, command)
                    if (side == Phase.CLOSED) {
                        // Securing needs no protection, but it has to be possible.
                        val doorOpen = ready && chosen == null && wouldHitTheFrame(button, command, data.states)
                        LockSide(name, stringResource(if (doorOpen) R.string.note_door_open else R.string.lock_tap)) {
                            TapCircle(drawn, side, SIDE, name, if (doorOpen) Circle.DISABLED else circle(side)) { press(side, command) }
                        }
                    } else {
                        LockSide(name, stringResource(R.string.lock_hold, button.holdMs / 1000f)) {
                            HoldCircle(drawn, side, SIDE, name, circle(side)) { press(side, command) }
                        }
                    }
                }
            }
        } else {
            HoldCircle(button, phase, 220.dp, stringResource(button.icon.label), circle(chosen ?: phase)) { press(phase, null) }
        }

        val message = when {
            result != null -> stringResource(result!!.label)
            !ready -> stringResource(R.string.confirm_checking)
            blocked -> stringResource(if (data.authFailed) R.string.note_auth else R.string.note_offline)
            // Each side of a lock already says how to press it.
            choices.isEmpty() -> stringResource(R.string.confirm_hold, button.holdMs / 1000f)
            else -> null
        }
        if (message != null) Text(message, textAlign = TextAlign.Center)
        if (failed) TextButton(::retry) { Text(stringResource(R.string.retry)) }
        else TextButton(close) { Text(stringResource(R.string.cancel)) }
    }
}

/** Card on a black background; tapping outside closes it. */
@Composable
fun OverlayCard(close: () -> Unit, scroll: Boolean = false, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { close() } }.safeDrawingPadding(),
        Alignment.Center,
    ) {
        Surface(
            // Takes its own taps, which otherwise would go through to the background.
            Modifier.padding(16.dp).widthIn(max = 360.dp).pointerInput(Unit) { detectTapGestures {} },
            shape = RoundedCornerShape(32.dp),
        ) {
            Column(
                (if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(horizontal = 20.dp, vertical = 24.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally,
            ) { content() }
        }
    }
}

/** Width of each side of a lock: both fit in the narrowest phones. */
val SIDE = 120.dp

@Composable
private fun choiceLabel(button: ButtonConfig, side: Phase, command: Command): String = when {
    button.doorLock -> stringResource(
        when (side) {
            Phase.OPEN -> R.string.door_open
            Phase.UNLOCKED -> R.string.key_off
            else -> R.string.key_on
        },
    )
    side == Phase.CLOSED -> stringResource(R.string.service_close)
    // "Unlock" or "Unlatch" say more than "Open", but only locks have them.
    isLock(command.entity) -> serviceLabel(command.service)
    else -> stringResource(R.string.service_open)
}

/** One of the things that can be asked of a lock or an alarm: its picture, its name and how to press it. */
@Composable
fun LockSide(name: String, how: String, picture: @Composable () -> Unit) {
    Column(Modifier.width(SIDE), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        picture()
        Text(name, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(how, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
    }
}
