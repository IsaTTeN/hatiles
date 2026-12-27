package io.github.isatten.hatiles

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BackupTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val image = "01234567-89ab-cdef-0123-456789abcdef.png"
    private fun widget(name: String) = WidgetConfig(listOf(ButtonConfig(name, name, IconKind.TV, "switch.$name")), name)

    @Before fun setUp() {
        if (!WorkManager.isInitialized()) WorkManager.initialize(context, androidx.work.Configuration.Builder().build())
        Store.encrypt = { it }
        Store.update { AppData() }
    }

    private fun zip(vararg entries: Pair<String, ByteArray>) = ByteArrayOutputStream().also { output ->
        ZipOutputStream(output).use { zip -> entries.forEach { (name, bytes) -> zip.putNextEntry(ZipEntry(name)); zip.write(bytes) } }
    }.toByteArray()

    private fun restore(bytes: ByteArray, vararg placed: Int) = runBlocking { Backup.restore(context, ByteArrayInputStream(bytes), placed.toSet()) }

    @Test fun everythingButTheTokenComesBack() {
        val picture = Images.file(context, image).apply { parentFile?.mkdirs() }
        picture.outputStream().use { Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val home = widget("home").let { it.copy(buttons = it.buttons.map { b -> b.copy(closedImage = image, holdMs = 3000) }) }
        val original = AppData("http://ha:8123", "https://ha.example", "secret", true, 60, TextSize.HUGE, WidgetTheme.DARK, mapOf(3 to home))
        Store.update { original }
        val name = runBlocking { Backup.saveToAppFolder(context) }
        val file = Backup.list(context).single()
        assertEquals(name, file.name)
        ZipFile(file).use { zip -> zip.entries().asSequence().forEach { assertFalse("secret" in String(zip.getInputStream(it).readBytes())) } }

        picture.delete()
        Store.update { AppData() }
        restore(file.readBytes(), 3)
        assertEquals(original.copy(token = "", offline = true), Store.data.value)
        assertTrue(picture.exists())
    }

    @Test fun widgetsFindTheirPlaceAfterReinstalling() {
        val backup = BackupData(widgets = mapOf(3 to widget("a"), 4 to widget("b"), 5 to widget("c")))
        val merged = Backup.merge(AppData(widgets = mapOf(9 to widget("mine"))), backup, setOf(4, 8, 9))
        assertEquals(mapOf(9 to "mine", 4 to "b", 8 to "a"), merged.widgets.mapValues { it.value.name })
        assertEquals(listOf("c"), merged.spare.map { it.name })
    }

    @Test fun waitingWidgetsGoToTheNextOnesPlaced() {
        val data = AppData(widgets = mapOf(1 to WidgetConfig()), spare = listOf(widget("a"), widget("b")))
        // One that was emptied on purpose stays empty.
        val adopted = data.adopt(listOf(1, 6))
        assertEquals("a", adopted.widgets.getValue(6).name)
        assertEquals(emptyList<ButtonConfig>(), adopted.widgets.getValue(1).buttons)
        assertEquals(listOf("b"), adopted.spare.map { it.name })
        assertEquals(adopted, adopted.adopt(listOf(1, 6)))
    }

    @Test fun placingAWidgetFillsItWithTheOneWaiting() {
        Store.update { AppData(spare = listOf(widget("home"))) }
        ButtonsReceiver().onUpdate(context, AppWidgetManager.getInstance(context), intArrayOf(12))
        assertEquals("home", Store.data.value.widgets[12]?.name)
        assertEquals(emptyList<WidgetConfig>(), Store.data.value.spare)
    }

    @Test fun tokenIsOnlyKeptForTheSameServer() {
        val data = AppData(localUrl = "http://ha:8123", token = "secret")
        assertEquals("secret", Backup.merge(data, BackupData(localUrl = "http://ha:8123"), emptySet()).token)
        assertEquals("", Backup.merge(data, BackupData(localUrl = "http://other:8123"), emptySet()).token)
        assertEquals("", Backup.merge(data, BackupData(localUrl = "http://ha:8123", externalUrl = "https://other"), emptySet()).token)
    }

    @Test fun rowsOfFourComeBackAndOddOnesDoNot() {
        val twelve = WidgetConfig(List(12) { widget("w$it").buttons.single() }, "wide", 4)
        val merged = Backup.merge(AppData(), BackupData(widgets = mapOf(1 to twelve, 2 to twelve.copy(buttons = emptyList(), perRow = 0))), setOf(1, 2))
        assertEquals(twelve, merged.widgets[1])
        assertEquals(3, merged.widgets.getValue(2).perRow)
    }

    @Test fun badFilesChangeNothing() {
        val before = AppData(localUrl = "http://ha:8123", token = "secret", widgets = mapOf(1 to widget("a")))
        Store.update { before }
        val ok = "{}".toByteArray()
        for (bytes in listOf(
            "not a zip".toByteArray(), zip("other.txt" to ok), zip("settings.json" to "{".toByteArray()),
            zip("settings.json" to """{"format":99}""".toByteArray()), zip("settings.json" to """{"localUrl":"ftp://x"}""".toByteArray()),
            zip("settings.json" to ByteArray(2 shl 20)), zip("settings.json" to ok, "icons/$image" to "not a picture".toByteArray()),
        )) assertThrows(IOException::class.java) { restore(bytes, 1) }
        assertEquals(before, Store.data.value)
    }

    @Test fun borrowedIconsSurviveABackup() {
        val home = widget("home").let { it.copy(buttons = it.buttons.map { b -> b.copy(closedImage = "icon:TV", openImage = "icon:GONE") }) }
        val button = Backup.merge(AppData(), BackupData(widgets = mapOf(1 to home)), setOf(1)).widgets.getValue(1).buttons.first()
        assertEquals("icon:TV" to null, button.closedImage to button.openImage)
        assertEquals(emptySet<String>(), Images.usedBy(listOf(home)))
    }

    @Test fun blinkingOfAnOlderBackupIsConverted() {
        val old = """{"id":"a","name":"a","icon":"SHIELD","entity":"alarm_control_panel.a","blinkWhen":["TRIGGERED","OPEN"],"blinkAfter":99999}"""
        restore(zip("settings.json" to """{"widgets":{"1":{"buttons":[$old]}}}""".toByteArray()), 1)
        val button = Store.data.value.widgets.getValue(1).buttons.single()
        assertEquals(mapOf(Phase.TRIGGERED to BlinkRule(), Phase.OPEN to BlinkRule(MAX_BLINK_AFTER)), button.blink)
    }

    @Test fun picturesCanNotEscapeTheirFolder() {
        val evil = """{"widgets":{"1":{"buttons":[{"id":"x","name":"x","icon":"TV","entity":"switch.x","closedImage":"../../secret","holdMs":0}]}}}"""
        restore(zip("settings.json" to evil.toByteArray(), "icons/../evil.png" to ByteArray(3)), 1)
        val button = Store.data.value.widgets.getValue(1).buttons.single()
        assertNull(button.closedImage)
        assertEquals(500, button.holdMs)
        assertFalse(context.filesDir.resolve("evil.png").exists())
    }
}
