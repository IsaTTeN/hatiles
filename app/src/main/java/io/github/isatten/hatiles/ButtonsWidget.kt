package io.github.isatten.hatiles

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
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
import androidx.glance.appwidget.AndroidRemoteViews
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
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import java.util.Date
import kotlinx.coroutines.withTimeoutOrNull

private val WHITE = ColorProvider(day = Color.White, night = Color.White)

/** Colours of the texts, which depend on what is behind them. */
private class Ink(val text: ColorProvider, val muted: ColorProvider, val pill: GlanceModifier)

private fun onBackground(theme: WidgetTheme) =
    Ink(text = WidgetColor.TEXT.on(theme), muted = WidgetColor.MUTED.on(theme), pill = GlanceModifier)

/** The colour of the wallpaper is unknown, so texts bring their own dark background. */
private val ON_WALLPAPER = Ink(
    text = WHITE, muted = WHITE,
    pill = GlanceModifier.background(ImageProvider(R.drawable.text_pill)).padding(horizontal = 6.dp),
)

/** Transparency, in percent, from which the wallpaper matters more than the background. */
private const val SEE_THROUGH = 40

/** Even without transparency, a hint of the wallpaper is let through. */
private const val OPAQUE = 0.93f

/** Height of the footer with texts of the normal size: enough to tap the gear and not a button. */
private val FOOTER = 24.dp
private val GEAR = 40.dp

suspend fun updateWidgets(context: Context) = ButtonsWidget().updateAll(context)

/** The widgets on the home screen, in the order that numbers those without a name. */
fun placedWidgets(context: Context): List<Int> =
    AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, ButtonsReceiver::class.java)).toList()

/** Entry point of the widget. Renaming it would remove the widgets already placed by the users. */
class ButtonsReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ButtonsWidget()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        Store.update { it.adopt(appWidgetIds.toList()) }
        Sync.schedule(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        Store.update { it.copy(widgets = it.widgets - appWidgetIds.toSet()) }
    }
}

/** Grid of up to 3 × 3 buttons that adapts to the size it is given. */
class ButtonsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            val data by Store.data.collectAsState()
            val notes by Home.notes.collectAsState()
            val clock by Home.clock.collectAsState()
            Content(widgetId, data, notes, maxOf(clock, System.currentTimeMillis()))
        }
    }
}

@Composable
private fun Content(widgetId: Int, data: AppData, notes: Map<String, Note>, now: Long) {
    val context = LocalContext.current
    val config = data.widgets[widgetId] ?: WidgetConfig()
    val buttons = config.onPhone
    val theme = data.widgetTheme
    val ink = if (data.transparency > SEE_THROUGH) ON_WALLPAPER else onBackground(theme)
    val frame = GlanceModifier.fillMaxSize()
        .background(
            ImageProvider(R.drawable.widget_background), alpha = if (buttons.isEmpty()) 1f else (1f - data.transparency / 100f) * OPAQUE,
            colorFilter = ColorFilter.tint(WidgetColor.BACKGROUND.on(theme)),
        )
        .padding(8.dp)
    if (buttons.isEmpty()) {
        Box(frame.clickable(actionStartActivity(WidgetConfigActivity.intent(context, widgetId))), Alignment.Center) {
            Text(context.getString(R.string.widget_empty), style = TextStyle(onBackground(theme).text, 14.sp, textAlign = TextAlign.Center))
        }
        return
    }
    val columns = columnsFor(buttons.size, config.perRow)
    val rows = buttons.chunked(columns)
    val size = LocalSize.current
    val scale = data.textSize.scale
    // Room taken by the texts, which also grow with the font size of the phone.
    val room = scale * context.resources.configuration.fontScale
    val footer = size.height >= 110.dp
    val cellWidth = (size.width - 16.dp) / columns
    val cellHeight = (size.height - 16.dp - (if (footer) FOOTER * room else 0.dp)) / rows.size
    Column(frame) {
        rows.forEach { row ->
            Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                row.forEach { button ->
                    val phase = phaseOf(button, data.states, data.offline)
                    Cell(
                        GlanceModifier.defaultWeight().fillMaxHeight(), widgetId, button,
                        phase, labelOf(button, phase, data.states), notes[button.id],
                        blinkAt(button, data).let { it != null && it <= now }, cellWidth, cellHeight, ink, theme, scale, room,
                    )
                }
                repeat(columns - row.size) { Spacer(GlanceModifier.defaultWeight()) }
            }
        }
        if (footer) Footer(data, ink, scale, room)
    }
}

/** When the states were last read, which tapping reads again, and a gear that opens the app. */
@Composable
private fun Footer(data: AppData, ink: Ink, scale: Float, room: Float) {
    val context = LocalContext.current
    val time = if (data.syncedAt == 0L) "–" else DateFormat.getTimeFormat(context).format(Date(data.syncedAt))
    val text = when {
        data.authFailed -> context.getString(R.string.note_auth)
        data.offline -> context.getString(R.string.footer_offline, time)
        else -> context.getString(R.string.footer_synced, time)
    }
    Row(GlanceModifier.fillMaxWidth().height(FOOTER * room)) {
        // Balances the gear so that the time stays centred, if there is room to spare.
        if (LocalSize.current.width >= 200.dp) Spacer(GlanceModifier.width(GEAR))
        Box(GlanceModifier.defaultWeight().fillMaxHeight().clickable(actionRunCallback<RefreshAction>()), Alignment.Center) {
            Text(text, ink.pill, TextStyle(ink.muted, 10.sp * scale, textAlign = TextAlign.Center), maxLines = 1)
        }
        Box(GlanceModifier.width(GEAR).fillMaxHeight().clickable(actionStartActivity(openApp(context))), Alignment.Center) {
            Box(ink.pill) {
                Image(
                    ImageProvider(R.drawable.ic_settings), context.getString(R.string.open_app),
                    GlanceModifier.size(16.dp * scale), colorFilter = ColorFilter.tint(ink.muted),
                )
            }
        }
    }
}

@Composable
private fun Cell(
    modifier: GlanceModifier, widgetId: Int, button: ButtonConfig, phase: Phase, label: Int?, note: Note?, blink: Boolean, width: Dp, height: Dp,
    ink: Ink, theme: WidgetTheme, scale: Float, room: Float,
) {
    val context = LocalContext.current
    val state = note?.label?.let(context::getString) ?: label?.let(context::getString)
    val showState = height >= 46.dp + 38.dp * room
    val tile = minOf(width - 8.dp, height - (if (showState) 38.dp else 22.dp) * room).coerceIn(28.dp, 104.dp)
    Column(modifier.clickable(actionOf(context, widgetId, button)), Alignment.Vertical.CenterVertically, Alignment.Horizontal.CenterHorizontally) {
        Box(
            GlanceModifier.size(tile).background(
                ImageProvider(R.drawable.tile), colorFilter = ColorFilter.tint(tileOf(button, phase, note).on(theme)),
            ),
            Alignment.Center,
        ) {
            if (blink && note == null) AndroidRemoteViews(RemoteViews(context.packageName, R.layout.blink), GlanceModifier.fillMaxSize())
            Image(
                Images.small(context, button, phase)?.let(::ImageProvider)
                    ?: ImageProvider(drawableOf(button, phase)),
                contentDescription = listOfNotNull(button.name, state).joinToString(", "),
                modifier = GlanceModifier.size(tile * 0.8f),
            )
            // Lock, light and switch icons have no neutral drawing: say it on top of them.
            if (phase == Phase.UNKNOWN) UnknownBadge()
        }
        val name = if (showState || note == null) button.name else state.orEmpty()
        Column(ink.pill, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, style = TextStyle(ink.text, 12.sp * scale, FontWeight.Medium, textAlign = TextAlign.Center), maxLines = 1)
            if (showState && state != null) {
                Text(state, maxLines = 1, style = TextStyle(ink.muted, 11.sp * scale, textAlign = TextAlign.Center))
            }
        }
        // Holds the place of the missing state so that the row stays aligned.
        if (showState && state == null) Text("", style = TextStyle(ink.muted, 11.sp * scale))
    }
}

@Composable
private fun UnknownBadge() {
    Box(GlanceModifier.fillMaxSize(), Alignment.TopEnd) {
        Box(GlanceModifier.size(20.dp).background(ImageProvider(R.drawable.badge_unknown)), Alignment.Center) {
            Text("?", style = TextStyle(WHITE, 13.sp, FontWeight.Bold))
        }
    }
}

/** Goes back to the main screen if the app was left on another one, instead of piling them up. */
private fun openApp(context: Context) = Intent(context, MainActivity::class.java)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

/** Protected buttons and alarms open the overlay; the rest act right away, and those that only show a state read it again. */
private fun actionOf(context: Context, widgetId: Int, button: ButtonConfig): Action =
    if (button.opensHome) actionStartActivity(Intent(context, OpenHomeActivity::class.java))
    else if (button.viewOnly) actionRunCallback<RefreshAction>()
    else if (button.hold || button.alarm) actionStartActivity(ConfirmActivity.intent(context, widgetId, button.id))
    else actionRunCallback<PressAction>(actionParametersOf(PressAction.WIDGET to widgetId, PressAction.BUTTON to button.id))

/** Background of an icon: green is safe, orange deserves a look, blue is in between or on its way. */
private fun tileOf(button: ButtonConfig, phase: Phase, note: Note?): WidgetColor = when {
    note == Note.SENDING || note == Note.SENT -> WidgetColor.TILE_BUSY
    note != null -> WidgetColor.TILE_ALERT
    phase == Phase.OPENING || phase == Phase.CLOSING || phase == Phase.UNLOCKED -> WidgetColor.TILE_BUSY
    phase == Phase.TRIGGERED -> WidgetColor.TILE_ALERT
    button.opensHome && phase == Phase.OPEN -> WidgetColor.TILE_ALERT
    button.opensHome && phase == Phase.CLOSED -> WidgetColor.TILE_BUSY
    phase == Phase.FINISHED -> WidgetColor.TILE_OK
    // Being at home with the alarm off is nothing to worry about.
    phase == Phase.OPEN && (button.alarm || button.icon.family == Family.ALARM) -> WidgetColor.TILE_NEUTRAL
    phase == Phase.OPEN -> if (button.icon.family.plain) WidgetColor.TILE_ON else WidgetColor.TILE_ALERT
    phase == Phase.CLOSED && (button.alarm || !button.icon.family.plain) -> WidgetColor.TILE_OK
    else -> WidgetColor.TILE_NEUTRAL
}

/** Tap on a button without protection. */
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

/** Tap on the footer. */
class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        LiveService.sync(context)
        withTimeoutOrNull(8_000) { Home.refresh(everything = true) }
    }
}
