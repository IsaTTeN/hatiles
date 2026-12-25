package io.github.isatten.hatiles

import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Overlay with the hold-to-confirm ring. Widgets only receive plain taps from Android, so the
 * long press has to happen in a window of our own.
 */
class ConfirmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val path = intent.data?.pathSegments.orEmpty()
        val button = path.getOrNull(0)?.toIntOrNull()?.let { Store.data.value.button(it, path.getOrNull(1)) }
        if (button == null) {
            finish()
            return
        }
        setContent { AppTheme { Confirm(button) { finish() } } }
    }
}

@Composable
private fun Confirm(button: ButtonConfig, close: () -> Unit) {
    val context = LocalView.current.context.applicationContext
    val data by Store.data.collectAsState()
    val notes by Home.notes.collectAsState()
    var attempt by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    var fired by rememberSaveable { mutableStateOf(false) }
    var result by rememberSaveable { mutableStateOf<Note?>(null) }

    LaunchedEffect(attempt) {
        // Always decide on the current state, not on what the widget last drew.
        Home.refresh()
        ready = true
    }
    val note = notes[button.id]
    LaunchedEffect(note, fired) { if (fired && note != null) result = note }
    LaunchedEffect(result) {
        if (result == Note.SENT) {
            delay(1000)
            close()
        }
    }

    val phase = if (ready) phaseOf(button, data.states, data.offline) else Phase.UNKNOWN
    val blocked = ready && button.watched != null && data.offline
    val message = when {
        result != null -> stringResource(result!!.label)
        !ready -> stringResource(R.string.confirm_checking)
        blocked -> stringResource(if (data.authFailed) R.string.note_auth else R.string.note_offline)
        else -> stringResource(R.string.confirm_hold, button.holdMs / 1000f)
    }

    Box(
        Modifier.fillMaxSize().background(Color(0x99000000)).pointerInput(Unit) { detectTapGestures { close() } },
        Alignment.Center,
    ) {
        Surface(
            Modifier.padding(24.dp).widthIn(max = 360.dp).pointerInput(Unit) { detectTapGestures {} },
            shape = RoundedCornerShape(32.dp),
        ) {
            Column(
                Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally,
            ) {
                Text(button.name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                if (ready) labelOf(button.icon, phase)?.let {
                    Text(stringResource(it), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HoldRing(button, phase, enabled = ready && !blocked && !fired, busy = !ready || result == Note.SENDING, done = result == Note.SENT) {
                    fired = true
                    Home.press(context, button)
                }
                Text(message, textAlign = TextAlign.Center)
                val failed = blocked || (fired && result != null && result != Note.SENDING && result != Note.SENT)
                if (failed) TextButton({ fired = false; result = null; ready = false; attempt++ }) { Text(stringResource(R.string.retry)) }
                else TextButton(close) { Text(stringResource(R.string.cancel)) }
            }
        }
    }
}

@Composable
private fun HoldRing(button: ButtonConfig, phase: Phase, enabled: Boolean, busy: Boolean, done: Boolean, onComplete: () -> Unit) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableFloatStateOf(0f) }
    val track = MaterialTheme.colorScheme.surfaceVariant
    val color = if (done) Color(0xFF00A65A) else MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(220.dp).pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectTapGestures(onPress = {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                val holding = scope.launch {
                    // Timed by hand: Compose animations end at once when the user turns animations off.
                    val start = withFrameMillis { it }
                    while (progress < 1f) progress = withFrameMillis { (it - start) / button.holdMs.toFloat() }.coerceAtMost(1f)
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    onComplete()
                }
                try {
                    tryAwaitRelease()
                } finally {
                    // Also when the ring gets disabled halfway, which cancels this gesture.
                    holding.cancel()
                    if (progress < 1f) progress = 0f
                }
            })
        },
        Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val width = 14.dp.toPx()
            val corner = Offset(width / 2, width / 2)
            val area = Size(size.width - width, size.height - width)
            drawArc(track, 0f, 360f, false, corner, area, style = Stroke(width))
            val shown = if (done) 1f else progress
            if (shown > 0f) drawArc(color, -90f, 360f * shown, false, corner, area, style = Stroke(width, cap = StrokeCap.Round))
        }
        Image(painterResource(drawableOf(button.icon, phase)), stringResource(button.icon.label), Modifier.size(136.dp))
        if (busy) CircularProgressIndicator(Modifier.size(180.dp))
    }
    LaunchedEffect(enabled) { if (enabled) progress = 0f }
}
