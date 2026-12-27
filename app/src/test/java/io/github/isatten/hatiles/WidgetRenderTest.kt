package io.github.isatten.hatiles

import android.app.Application
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.ViewFlipper
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws the real widget; the pictures are left in build/widget-*.png to look at. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WidgetRenderTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val buttons = listOf(
        ButtonConfig("1", "Garaje", IconKind.GARAGE, "cover.a"),
        ButtonConfig("2", "Cochera", IconKind.GATE, "cover.b"),
        ButtonConfig("3", "Entrada", IconKind.DOOR, "switch.c", "binary_sensor.c"),
        ButtonConfig("4", "Nuki", IconKind.SMART_LOCK, "lock.d"),
        ButtonConfig("5", "Trastero", IconKind.PADLOCK, "lock.e"),
        ButtonConfig("6", "Salón", IconKind.LIGHT, "light.f", hold = false),
        ButtonConfig("7", "Riego", IconKind.SWITCH, "switch.g", hold = false),
        ButtonConfig("8", "Portal", IconKind.DOOR, "button.h"),
        ButtonConfig("9", "Jardín", IconKind.GATE, "cover.i"),
    )
    private lateinit var last: Bitmap
    private lateinit var lastRoot: View
    private val states = mutableMapOf(
        "cover.a" to "closed", "cover.b" to "open", "binary_sensor.c" to "on", "lock.d" to "locked", "lock.e" to "unlocked", "lock.f" to "unlocked", "binary_sensor.off" to "off",
        "light.f" to "on", "switch.g" to "off", "cover.i" to "opening",
    )

    private fun texts(view: View): List<String> = when (view) {
        is TextView -> listOf(view.text.toString())
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun render(file: String, count: Int, width: Int, height: Int, offline: Boolean = false, transparency: Int = 0, from: List<ButtonConfig> = buttons, size: TextSize = TextSize.NORMAL, theme: WidgetTheme = WidgetTheme.SYSTEM, perRow: Int = 3): List<String> {
        Store.update { AppData(widgets = mapOf(5 to WidgetConfig(from.take(count), perRow = perRow)), transparency = transparency, textSize = size, widgetTheme = theme, states = states, offline = offline, syncedAt = 1) }
        val info = AppWidgetProviderInfo().apply { provider = ComponentName(context, ButtonsReceiver::class.java) }
        shadowOf(AppWidgetManager.getInstance(context)).addBoundWidget(5, info)
        val views = runBlocking {
            ButtonsWidget().compose(context, GlanceAppWidgetManager(context).getGlanceIdBy(5), size = DpSize(width.dp, height.dp))
        }
        val density = context.resources.displayMetrics.density
        val root = views.apply(context, FrameLayout(context))
        val w = (width * density).toInt()
        val h = (height * density).toInt()
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bitmap))
        File("build").mkdirs()
        File("build/widget-$file.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        last = bitmap
        lastRoot = root
        return texts(root)
    }

    @Test @Config(qualifiers = "es-xhdpi") fun nineButtons() {
        val texts = render("nine", 9, 330, 400)
        assertTrue(texts.toString(), texts.containsAll(buttons.map { it.name } + listOf("Cerrada", "Abierta", "Abriendo…", "Encendido")))
    }

    /** Width of the coloured square behind the icon of that button. */
    private fun tileWidth(description: String): Int {
        val found = arrayListOf<View>()
        lastRoot.findViewsWithText(found, description, View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
        return (found.single().parent as View).width
    }

    /** The size of the widget on a real phone, where the height is what limits the icons. */
    @Test @Config(qualifiers = "es-xxhdpi") fun rowsOfFourKeepTheSizeOfTheIcons() {
        val twelve = buttons + listOf("Patio", "Ático", "Bodega").mapIndexed { i, name -> ButtonConfig("x$i", name, IconKind.LIGHT, "light.f") }
        render("rows-of-three", 9, 328, 305)
        val before = tileWidth("Garaje, Cerrada")
        val texts = render("rows-of-four", 12, 328, 305, from = twelve, perRow = 4)
        assertTrue(texts.toString(), texts.containsAll(twelve.map { it.name }))
        assertEquals(before, tileWidth("Garaje, Cerrada"))
        render("one-row-of-four", 4, 328, 130, perRow = 4)
    }

    @Test @Config(qualifiers = "es-night-xhdpi") fun nineButtonsAtNight() { render("night", 9, 330, 400) }

    /** Where the background shows, between two tiles and the edge. */
    private fun background() = Color.luminance(last.getPixel(last.width / 2, 10))

    @Test @Config(qualifiers = "es-xhdpi") fun backgroundCanDifferFromALightPhone() {
        val modern = listOf(IconKind.GATE_SINGLE, IconKind.GARAGE_MODERN, IconKind.SMART_LOCK, IconKind.LIGHT)
            .mapIndexed { i, icon -> ButtonConfig("m$i", "Modern", icon, listOf("cover.a", "cover.a", "lock.d", "light.f")[i]) }
        render("modern-light", 4, 330, 330, from = modern, size = TextSize.LARGE)
        assertTrue(background() > 0.7f)
        render("modern-dark", 4, 330, 330, from = modern, size = TextSize.LARGE, theme = WidgetTheme.DARK)
        assertTrue(background() < 0.1f)
    }

    @Test @Config(qualifiers = "es-night-xhdpi") fun backgroundCanDifferFromADarkPhone() {
        render("night-system", 4, 330, 330)
        assertTrue(background() < 0.1f)
        render("night-light", 4, 330, 330, theme = WidgetTheme.LIGHT)
        assertTrue(background() > 0.7f)
    }

    @Test @Config(qualifiers = "es-xhdpi") fun veryLargeText() {
        val texts = render("huge", 9, 330, 400, size = TextSize.HUGE)
        assertTrue(texts.toString(), "Garaje" in texts && "Cerrada" in texts)
    }

    @Test @Config(qualifiers = "es-xhdpi") fun smallWidget() { render("small", 3, 250, 110) }

    @Test @Config(qualifiers = "es-xhdpi") fun gearOpensTheApp() {
        render("narrow", 2, 120, 270)
        val found = arrayListOf<View>()
        lastRoot.findViewsWithText(found, "Abrir HAtiles", View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
        val target = generateSequence(found.single()) { it.parent as? View }.first { it.hasOnClickListeners() }
        assertTrue("${target.width} x ${target.height}", target.width >= 80 && target.height >= 48)
        target.performClick()
        assertEquals(MainActivity::class.java.name, shadowOf(context as Application).nextStartedActivity.component?.className)
    }

    @Test @Config(qualifiers = "es-xhdpi") fun homeAssistantButtonOpensItAndTellsOfUpdates() {
        val home = openingHome(ButtonConfig("h", "", IconKind.HOME_ASSISTANT, ""), "Home Assistant")
        assertTrue("Sin datos" in render("home-unknown", 1, 120, 150, from = listOf(home)))
        val found = arrayListOf<View>()
        lastRoot.findViewsWithText(found, "Home Assistant, Sin datos", View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
        generateSequence(found.single()) { it.parent as? View }.first { it.hasOnClickListeners() }.performClick()
        assertEquals(OpenHomeActivity::class.java.name, shadowOf(context as Application).nextStartedActivity.component?.className)
        states[UPDATES] = "on"
        assertTrue("Por actualizar" in render("home-updates", 1, 120, 150, from = listOf(home)))
        states[UPDATES] = "off"
        assertTrue("Al día" in render("home-fine", 1, 120, 150, from = listOf(home)))
    }

    @Test @Config(qualifiers = "es-xhdpi") fun offlineShowsNoState() {
        val texts = render("offline", 6, 330, 270, offline = true)
        assertTrue(texts.toString(), "Cerrada" !in texts && "Sin datos" in texts)
    }

    @Test @Config(qualifiers = "es-xhdpi") fun doorLockHasThreeStates() {
        val locks = listOf("lock.d", "lock.e", "lock.f").mapIndexed { i, id ->
            ButtonConfig("n$i", "Nuki", IconKind.SMART_LOCK, id, doorEntity = if (i == 2) "binary_sensor.c" else "binary_sensor.off")
        }
        val texts = render("locks", 3, 330, 150, from = locks)
        assertTrue(texts.toString(), texts.containsAll(listOf("Llave echada", "Cerrada sin llave", "Abierta")))
    }

    @Test @Config(qualifiers = "es-xhdpi") fun fullyTransparentBackground() {
        render("transparent", 9, 330, 400, transparency = 100)
        assertEquals(0, Color.alpha(last.getPixel(last.width / 2, 6)))
        render("opaque", 9, 330, 400)
        assertTrue(Color.alpha(last.getPixel(last.width / 2, 6)) > 200)
    }

    @Test @Config(qualifiers = "es-xhdpi") fun onlyTheButtonThatIsDueBlinks() {
        fun flippers(view: View): Int = (if (view is ViewFlipper) 1 else 0) +
            if (view is ViewGroup) (0 until view.childCount).sumOf { flippers(view.getChildAt(it)) } else 0
        // Open since 1970, so any wait is over, except for the last one, which is closed.
        val due = buttons.take(4).map { it.copy(blink = mapOf(Phase.OPEN to BlinkRule(60))) }
        render("blink", 4, 330, 270, from = due)
        assertEquals(2, flippers(lastRoot))
        render("blink-none", 4, 330, 270)
        assertEquals(0, flippers(lastRoot))
    }

    @Test @Config(qualifiers = "es-xhdpi") fun buttonsOnlyForTheCarLeaveNoGap() {
        val texts = render("car-only", 3, 330, 150, from = buttons.take(3).map { it.copy(phone = it.id != "2") })
        assertTrue(texts.toString(), "Garaje" in texts && "Entrada" in texts && "Cochera" !in texts)
    }

    @Test @Config(qualifiers = "es-xhdpi") fun borrowedIconIsDrawnInEveryState() {
        fun pixels(button: ButtonConfig): IntArray {
            render("borrowed", 1, 160, 160, from = listOf(button))
            return IntArray(last.width * last.height).also { last.getPixels(it, 0, last.width, 0, 0, last.width, last.height) }
        }
        for (entity in listOf("cover.a", "cover.b", "cover.i", "button.h")) {
            val garage = ButtonConfig("b", "Garaje", IconKind.GARAGE, entity)
            val before = pixels(garage)
            val borrowed = pixels(garage.copy(closedImage = referenceTo(IconKind.DOOR_WOOD)))
            assertTrue(entity, !before.contentEquals(borrowed))
            assertTrue(entity, borrowed.contentEquals(pixels(garage.copy(icon = IconKind.DOOR_WOOD))))
        }
    }

    @Test @Config(qualifiers = "es-xhdpi") fun uploadedPictureReplacesTheIcon() {
        val file = File(context.cacheDir, "big.png")
        val big = Bitmap.createBitmap(1200, 600, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
        file.outputStream().use { big.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val name = runBlocking { Images.import(context, Uri.fromFile(file)) }
        val stored = Images.load(context, name, 512)!!
        assertEquals(512 to 256, stored.width to stored.height)
        val modern = listOf(IconKind.GARAGE_MODERN, IconKind.GATE_MODERN, IconKind.GATE_SINGLE)
            .mapIndexed { i, icon -> ButtonConfig("m$i", "Moderno", icon, listOf("cover.a", "cover.b", "cover.i")[i]) }
        render("own", 4, 330, 270, from = listOf(buttons[0].copy(closedImage = name)) + modern)
        val pixels = IntArray(last.width * last.height).also { last.getPixels(it, 0, last.width, 0, 0, last.width, last.height) }
        assertTrue(pixels.count { it == Color.MAGENTA } > 1000)
    }

    @Test fun unreadableFileIsRejected() {
        val file = File(context.cacheDir, "bad.png").apply { writeText("not an image") }
        assertThrows(IOException::class.java) { runBlocking { Images.import(context, Uri.fromFile(file)) } }
    }
}
