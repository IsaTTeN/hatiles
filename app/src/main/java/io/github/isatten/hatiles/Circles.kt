package io.github.isatten.hatiles

import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.launch

/** What a circle lets do and shows. */
enum class Circle { READY, DISABLED, BUSY, DONE }

// Measures of a circle, relative to its diameter.
private const val STROKE = 0.064f
private const val PICTURE = 0.62f
private const val SPINNER = 0.82f

private val SUCCESS = Color(0xFF00A65A)

/**
 * Picture inside a ring that fills while it is held; [onComplete] runs only if the finger stays
 * for the whole time set in the button.
 */
@Composable
fun HoldCircle(button: ButtonConfig, phase: Phase, size: Dp, description: String, state: Circle, onComplete: () -> Unit) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableFloatStateOf(0f) }
    val enabled = state == Circle.READY
    LaunchedEffect(enabled) { if (enabled) progress = 0f }

    val hold = Modifier.pointerInput(enabled) {
        if (!enabled) return@pointerInput
        detectTapGestures(onPress = {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val countdown = scope.launch {
                // Timed by hand: Compose animations end at once when the user turns animations off.
                val start = withFrameMillis { it }
                while (progress < 1f) progress = withFrameMillis { (it - start) / button.holdMs.toFloat() }.coerceAtMost(1f)
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onComplete()
            }
            try {
                tryAwaitRelease()
            } finally {
                // Also when the circle gets disabled halfway, which cancels this gesture.
                countdown.cancel()
                if (progress < 1f) progress = 0f
            }
        })
    }
    CircleFrame(size, state, if (state == Circle.DONE) 1f else progress, hold) { ButtonImage(button, phase, description, it) }
}

/** The same picture and ring for what needs no protection: a single tap. */
@Composable
fun TapCircle(button: ButtonConfig, phase: Phase, size: Dp, description: String, state: Circle, onTap: () -> Unit) =
    TapFrame(size, state, onTap) { ButtonImage(button, phase, description, it) }

@Composable
fun TapCircle(@DrawableRes picture: Int, size: Dp, description: String, state: Circle, onTap: () -> Unit) =
    TapFrame(size, state, onTap) { Image(painterResource(picture), description, it) }

@Composable
private fun TapFrame(size: Dp, state: Circle, onTap: () -> Unit, picture: @Composable (Modifier) -> Unit) {
    val tap = Modifier.clip(CircleShape).clickable(state == Circle.READY, onClick = onTap)
    CircleFrame(size, state, if (state == Circle.DONE) 1f else 0f, tap, picture)
}

@Composable
private fun CircleFrame(size: Dp, state: Circle, filled: Float, modifier: Modifier, picture: @Composable (Modifier) -> Unit) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val color = if (state == Circle.DONE) SUCCESS else MaterialTheme.colorScheme.primary
    Box(modifier.size(size).alpha(if (state == Circle.DISABLED) 0.4f else 1f), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = this.size.width * STROKE
            // Strokes are centred on their line: leave half of it inside.
            val corner = Offset(width / 2, width / 2)
            val area = Size(this.size.width - width, this.size.height - width)
            drawArc(track, 0f, 360f, false, corner, area, style = Stroke(width))
            if (filled > 0f) drawArc(color, -90f, 360f * filled, false, corner, area, style = Stroke(width, cap = StrokeCap.Round))
        }
        picture(Modifier.size(size * PICTURE))
        if (state == Circle.BUSY) CircularProgressIndicator(Modifier.size(size * SPINNER))
    }
}
