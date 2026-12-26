package io.github.isatten.hatiles

import android.app.KeyguardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xhdpi")
class AlarmTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val server = MockWebServer()
    /** Each service called, with the code sent if there was one. */
    private val actions = CopyOnWriteArrayList<String>()
    @Volatile private var state = "disarmed"
    @Volatile private var codeFormat = "null"
    @Volatile private var codeToArm = false
    @Volatile private var goodCode: String? = null
    private val originalAsk = PhoneLock.ask

    @Before fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "POST") {
                    val code = Json.parseToJsonElement(request.body!!.utf8()).jsonObject["code"]?.jsonPrimitive?.content
                    actions += listOfNotNull(request.url.encodedPath.substringAfterLast('/'), code).joinToString(" ")
                    return MockResponse(code = if (code == goodCode) 200 else 400, body = "[]")
                }
                val attributes = """{"code_format":$codeFormat,"code_arm_required":$codeToArm,"supported_features":63}"""
                return MockResponse(body = """{"state":"$state","attributes":$attributes}""")
            }
        }
        server.start()
        if (!WorkManager.isInitialized()) WorkManager.initialize(context, Configuration.Builder().build())
        Store.encrypt = { it }
        Home.notes.value = emptyMap()
    }

    @After fun tearDown() {
        PhoneLock.ask = originalAsk
        server.close()
    }

    private fun open(shown: String, button: ButtonConfig = ButtonConfig("a", "Home", IconKind.SHIELD, "alarm_control_panel.home")) {
        Store.update { AppData(server.url("/").toString().trimEnd('/'), token = "t", widgets = mapOf(7 to WidgetConfig(listOf(button)))) }
        ActivityScenario.launch<ConfirmActivity>(ConfirmActivity.intent(context, 7, "a"))
        compose.waitUntil(10_000) { compose.onNodeWithText(shown).isDisplayed() }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun hold(ms: Long) {
        val ring = compose.onNodeWithContentDescription("Disarm")
        ring.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(ms)
        ring.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(500)
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.mainClock.advanceTimeBy(200)
    }

    private fun sent(): List<String> {
        compose.waitUntil(10_000) { actions.isNotEmpty() }
        Thread.sleep(300)
        return actions
    }

    private fun assertNothingSent() {
        compose.mainClock.advanceTimeBy(3_000)
        Thread.sleep(300)
        assertEquals(emptyList<String>(), actions)
    }

    private fun picture(name: String) = File("build/$name.png").outputStream().use {
        compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
    }

    @Test fun armsWithOneTapInTheWaysChosen() {
        open("Disarmed")
        compose.onNodeWithText("Arm home").assertIsDisplayed()
        compose.onNodeWithText("Arm night").assertDoesNotExist()
        compose.onNodeWithContentDescription("Arm away").performClick()
        assertEquals(listOf("alarm_arm_away"), sent())
    }

    @Test fun disarmsOnlyWhenHeldLongEnough() {
        state = "armed_home"
        open("Armed, home")
        compose.onNodeWithText("Arm away").assertDoesNotExist()
        hold(1_700)
        assertNothingSent()
        hold(2_300)
        assertEquals(listOf("alarm_disarm"), sent())
    }

    private val locked = ButtonConfig("a", "Home", IconKind.SHIELD, "alarm_control_panel.home", auth = true)

    @Test fun disarmsAfterTheFingerprintAndNotWithoutIt() {
        shadowOf(context.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        var asked = 0
        PhoneLock.ask = { _, _, _, answer -> answer(++asked == 2) }
        state = "armed_away"
        open("Armed, away", locked)
        hold(2_300)
        assertNothingSent()
        assertEquals(1, asked)
        hold(2_300)
        assertEquals(listOf("alarm_disarm"), sent())
    }

    @Test fun withoutAScreenLockTheFingerprintIsNotSkipped() {
        shadowOf(context.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(false)
        PhoneLock.ask = { _, _, _, answer -> answer(true) }
        state = "armed_away"
        open("Armed, away", locked)
        hold(2_300)
        compose.onNodeWithText("Set up a screen lock", substring = true).assertIsDisplayed()
        assertNothingSent()
    }

    @Test fun codeIsTypedToDisarmAndAWrongOneIsTold() {
        state = "armed_away"
        codeFormat = "\"number\""
        goodCode = "1204"
        open("Armed, away")
        compose.onNodeWithText("Disarm").assertIsNotEnabled()
        listOf("1", "2", "0", "5").forEach(::tap)
        tap("Disarm")
        compose.waitUntil(10_000) { Home.notes.value["a"] == Note.CODE_REJECTED }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Rejected. Check the code").assertIsDisplayed()
        tap("Retry")
        compose.waitUntil(10_000) { compose.mainClock.advanceTimeBy(50); compose.onNodeWithText("1").isDisplayed() }
        listOf("1", "2", "0", "4").forEach(::tap)
        tap("Disarm")
        compose.waitUntil(10_000) { actions.size == 2 }
        assertEquals(listOf("alarm_disarm 1205", "alarm_disarm 1204"), actions)
    }

    @Test fun codeIsAskedToArmOnlyIfThePanelNeedsIt() {
        codeFormat = "\"number\""
        open("Disarmed")
        compose.onNodeWithText("1").assertDoesNotExist()
    }

    @Test fun codeIsAskedToArmIfThePanelNeedsIt() {
        codeFormat = "\"number\""
        codeToArm = true
        goodCode = "7"
        open("Disarmed")
        compose.onNodeWithContentDescription("Arm home").assertIsNotEnabled()
        tap("7")
        compose.onNodeWithContentDescription("Arm home").performClick()
        assertEquals(listOf("alarm_arm_home 7"), sent())
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "es-w360dp-h740dp-xhdpi")
    fun windowToArm() {
        open("Desactivada")
        picture("window-alarm-arm")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "es-w360dp-h740dp-xhdpi")
    fun windowToDisarm() {
        state = "triggered"
        open("¡Alarma!")
        picture("window-alarm-disarm")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "es-w360dp-h740dp-xhdpi")
    fun windowWithKeypad() {
        state = "armed_home"
        codeFormat = "\"number\""
        open("Activada, en casa")
        listOf("1", "2", "3").forEach(::tap)
        picture("window-alarm-code")
    }

    @Test fun statesAndLabels() {
        val alarm = ButtonConfig("a", "Home", IconKind.PADLOCK, "alarm_control_panel.home")
        fun label(state: String) = mapOf(alarm.entity to state).let { labelOf(alarm, phaseOf(alarm, it, offline = false), it) }
        assertEquals(R.string.armed_night, label("armed_night"))
        assertEquals(R.string.alarm_armed, label("armed_new_mode"))
        assertEquals(R.string.alarm_disarmed, label("disarmed"))
        assertEquals(R.string.alarm_pending, label("pending"))
        assertEquals(R.string.alarm_triggered, label("triggered"))
        assertEquals(R.string.state_unknown, label("unavailable"))
        // An old setting of the button must not turn "armed" into "disarmed".
        assertEquals(Phase.CLOSED, phaseOf(alarm.copy(inverted = true), mapOf(alarm.entity to "armed_away"), offline = false))
    }

    @Test fun aPlainPressNeverActsOnAnAlarm() {
        for (icon in IconKind.entries) for (phase in Phase.entries) {
            val button = ButtonConfig("a", "Home", icon, "alarm_control_panel.home", service = DISARM, hold = false, tapOpens = true)
            assertEquals(null, resolveCommand(button, phase))
        }
    }

    @Test fun modesThatThePanelLacksAreNotOffered() {
        val button = ButtonConfig("a", "Home", IconKind.SHIELD, "alarm_control_panel.home")
        assertEquals(listOf(ArmMode.HOME, ArmMode.AWAY), armModesOf(button, 63))
        assertEquals(listOf(ArmMode.AWAY), armModesOf(button, 2 or 4))
        assertEquals(listOf(ArmMode.NIGHT), armModesOf(button, 4))
    }
}
