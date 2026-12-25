package io.github.isatten.hatiles

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import androidx.compose.ui.graphics.Color
import java.util.Date
import kotlinx.coroutines.withTimeoutOrNull

private val TEXT = ColorProvider(day = Color(0xFF1B2530), night = Color(0xFFF2F5F8))
private val MUTED = ColorProvider(day = Color(0xFF52616F), night = Color(0xFFAFBCC8))

suspend fun updateWidgets(context: Context) = ButtonsWidget().updateAll(context)

class ButtonsReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ButtonsWidget()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        Sync.schedule(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        Store.update { it.copy(widgets = it.widgets - appWidgetIds.toSet()) }
    }
}

class ButtonsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            val data by Store.data.collectAsState()
            val notes by Home.notes.collectAsState()
            Content(widgetId, data, notes)
        }
    }
}

@Composable
private fun Content(widgetId: Int, data: AppData, notes: Map<String, Note>) {
    val context = LocalContext.current
    val buttons = data.widgets[widgetId]?.buttons.orEmpty()
    val frame = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_background)).padding(8.dp)
    if (buttons.isEmpty()) {
        Box(frame.clickable(actionStartActivity(WidgetConfigActivity.intent(context, widgetId))), Alignment.Center) {
            Text(context.getString(R.string.widget_empty), style = TextStyle(TEXT, 14.sp, textAlign = TextAlign.Center))
        }
        return
    }
    val columns = columnsFor(buttons.size)
    val rows = buttons.chunked(columns)
    val size = LocalSize.current
    val footer = size.height >= 110.dp
    val cellWidth = (size.width - 16.dp) / columns
    val cellHeight = (size.height - 16.dp - (if (footer) 18.dp else 0.dp)) / rows.size
    Column(frame) {
        rows.forEach { row ->
            Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                row.forEach { button ->
                    Cell(
                        GlanceModifier.defaultWeight().fillMaxHeight(), widgetId, button,
                        phaseOf(button, data.states, data.offline), notes[button.id], cellWidth, cellHeight,
                    )
                }
                repeat(columns - row.size) { Spacer(GlanceModifier.defaultWeight()) }
            }
        }
        if (footer) {
            val time = if (data.syncedAt == 0L) "–" else DateFormat.getTimeFormat(context).format(Date(data.syncedAt))
            val text = when {
                data.authFailed -> context.getString(R.string.note_auth)
                data.offline -> context.getString(R.string.footer_offline, time)
                else -> context.getString(R.string.footer_synced, time)
            }
            Text(
                text, maxLines = 1, style = TextStyle(MUTED, 10.sp, textAlign = TextAlign.Center),
                modifier = GlanceModifier.fillMaxWidth().padding(top = 2.dp).clickable(actionRunCallback<RefreshAction>()),
            )
        }
    }
}

@Composable
private fun Cell(
    modifier: GlanceModifier, widgetId: Int, button: ButtonConfig, phase: Phase, note: Note?, width: Dp, height: Dp,
) {
    val context = LocalContext.current
    val state = note?.label?.let(context::getString) ?: labelOf(button.icon, phase)?.let(context::getString)
    val showState = height >= 84.dp
    val tile = minOf(width - 8.dp, height - (if (showState) 38.dp else 22.dp)).coerceIn(28.dp, 104.dp)
    val onClick: Action = if (button.hold) {
        actionStartActivity(
            Intent(context, ConfirmActivity::class.java)
                // The data makes each button's PendingIntent distinct.
                .setData("hatiles://button/$widgetId/${button.id}".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
    } else {
        actionRunCallback<PressAction>(actionParametersOf(PressAction.WIDGET to widgetId, PressAction.BUTTON to button.id))
    }
    Column(modifier.clickable(onClick), Alignment.Vertical.CenterVertically, Alignment.Horizontal.CenterHorizontally) {
        Box(
            GlanceModifier.size(tile).background(ImageProvider(tileOf(button.icon, phase, note))),
            Alignment.Center,
        ) {
            Image(
                ImageProvider(drawableOf(button.icon, phase)),
                contentDescription = listOfNotNull(button.name, state).joinToString(", "),
                modifier = GlanceModifier.size(tile * 0.8f),
            )
            if (phase == Phase.UNKNOWN) {
                // Lock, light and switch icons have no neutral drawing: say it on top of them.
                Box(GlanceModifier.fillMaxSize(), Alignment.TopEnd) {
                    Box(GlanceModifier.size(20.dp).background(ImageProvider(R.drawable.badge_unknown)), Alignment.Center) {
                        Text("?", style = TextStyle(ColorProvider(Color.White, Color.White), 13.sp, FontWeight.Bold))
                    }
                }
            }
        }
        val name = if (showState || note == null) button.name else state.orEmpty()
        Text(name, maxLines = 1, style = TextStyle(TEXT, 12.sp, FontWeight.Medium, textAlign = TextAlign.Center))
        if (showState) {
            // Kept when empty so that the row stays aligned.
            Text(state.orEmpty(), maxLines = 1, style = TextStyle(MUTED, 11.sp, textAlign = TextAlign.Center))
        }
    }
}

@DrawableRes
private fun tileOf(icon: IconKind, phase: Phase, note: Note?): Int = when {
    note == Note.SENDING || note == Note.SENT -> R.drawable.tile_busy
    note != null -> R.drawable.tile_alert
    phase == Phase.OPENING || phase == Phase.CLOSING -> R.drawable.tile_busy
    phase == Phase.OPEN -> if (icon.family == Family.POWER) R.drawable.tile_on else R.drawable.tile_alert
    phase == Phase.CLOSED && icon.family != Family.POWER -> R.drawable.tile_ok
    else -> R.drawable.tile_neutral
}

class PressAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val button = Store.data.value.button(parameters[WIDGET] ?: return, parameters[BUTTON]) ?: return
        // A broadcast has about ten seconds; the action itself goes on in the application scope.
        withTimeoutOrNull(8_000) { Home.press(context.applicationContext, button)?.join() }
    }

    companion object {
        val WIDGET = ActionParameters.Key<Int>("widget")
        val BUTTON = ActionParameters.Key<String>("button")
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        LiveService.sync(context)
        withTimeoutOrNull(8_000) { Home.refresh() }
    }
}
