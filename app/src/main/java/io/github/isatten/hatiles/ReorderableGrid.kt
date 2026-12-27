package io.github.isatten.hatiles

import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import java.util.UUID

/**
 * The buttons in rows as long as those of the widget, plus an empty slot to add another if it fits. Holding a card lifts it and,
 * while it is dragged, the others make room. Cards are placed by hand instead of in rows because
 * a card that changed rows would be created anew, and the drag would be lost.
 */
@Composable
fun ReorderableGrid(config: WidgetConfig, onMove: (Int, Int) -> Unit, onEdit: (ButtonConfig) -> Unit) {
    val buttons = config.buttons
    val perRow = config.perRow
    val gap = 8.dp
    // The picture and the margins, plus a line of text.
    val height = 98.dp + with(LocalDensity.current) { 26.sp.toDp() }
    val slots = if (config.isFull) buttons.size else buttons.size + 1
    val rows = (slots + perRow - 1) / perRow
    var dragged by remember { mutableStateOf<String?>(null) }
    var position by remember { mutableStateOf(Offset.Zero) }
    val haptics = LocalHapticFeedback.current
    val currentButtons by rememberUpdatedState(buttons)
    val move by rememberUpdatedState(onMove)

    BoxWithConstraints(Modifier.fillMaxWidth().height(height * rows + gap * (rows - 1))) {
        val width = (maxWidth - gap * (perRow - 1)) / perRow
        val density = LocalDensity.current
        val stepX = with(density) { (width + gap).toPx() }
        val stepY = with(density) { (height + gap).toPx() }
        val center = with(density) { Offset(width.toPx() / 2, height.toPx() / 2) }
        fun slot(index: Int) = Offset(index % perRow * stepX, index / perRow * stepY)

        buttons.forEachIndexed { index, button ->
            // Keyed so that the card being dragged survives the changes of order.
            key(button.id) {
                val lifted = dragged == button.id
                val resting by animateOffsetAsState(if (lifted) position else slot(index), if (lifted) snap() else spring())
                OutlinedCard(
                    { onEdit(button) },
                    Modifier.size(width, height).zIndex(if (lifted) 1f else 0f)
                        .offset { (if (lifted) position else resting).round() }
                        .graphicsLayer { if (lifted) { scaleX = 1.08f; scaleY = 1.08f; alpha = 0.9f } }
                        .pointerInput(button.id, stepX, stepY) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    position = slot(currentButtons.indexOfFirst { it.id == button.id })
                                    dragged = button.id
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragEnd = { dragged = null },
                                onDragCancel = { dragged = null },
                            ) { change, amount ->
                                change.consume()
                                position += amount
                                val middle = position + center
                                val column = (middle.x / stepX).toInt().coerceIn(0, perRow - 1)
                                val row = (middle.y / stepY).toInt().coerceAtLeast(0)
                                val from = currentButtons.indexOfFirst { it.id == button.id }
                                val to = (row * perRow + column).coerceAtMost(currentButtons.lastIndex)
                                if (from >= 0 && to != from) move(from, to)
                            }
                        },
                ) {
                    Column(Modifier.fillMaxSize().padding(8.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                        ButtonImage(button, Phase.CLOSED, stringResource(button.icon.label), Modifier.size(if (button.phone) 72.dp else 52.dp))
                        if (!button.phone) Text(
                            stringResource(if (button.car) R.string.only_car else R.string.hidden), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                        )
                        Text(button.name, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        if (slots > buttons.size) {
            OutlinedCard(
                { onEdit(ButtonConfig(UUID.randomUUID().toString(), "", IconKind.GARAGE, "")) },
                Modifier.size(width, height).offset { slot(buttons.size).round() },
            ) {
                Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                    Text("+", style = MaterialTheme.typography.displaySmall)
                    Text(stringResource(R.string.add))
                }
            }
        }
    }
}
