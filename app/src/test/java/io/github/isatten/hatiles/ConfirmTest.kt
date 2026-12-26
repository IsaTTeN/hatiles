package io.github.isatten.hatiles

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import java.io.File
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.core.net.toUri
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import java.util.concurrent.CopyOnWriteArrayList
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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ConfirmTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val server = MockWebServer()
    private val actions = CopyOnWriteArrayList<String>()
    @Volatile private var lockState = "locked"
    @Volatile private var doorState = "off"

    @Before fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "POST") actions += request.url.encodedPath
                val state = when (request.url.encodedPath.substringAfterLast('/').substringBefore('.')) {
                    "lock" -> lockState
                    "binary_sensor" -> doorState
                    else -> "closed"
                }
                return MockResponse(body = """{"state":"$state"}""")
            }
        }
        server.start()
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (!WorkManager.isInitialized()) WorkManager.initialize(context, Configuration.Builder().build())
        Store.encrypt = { it }
        Home.notes.value = emptyMap()
        val button = ButtonConfig("b", "Garage", IconKind.GARAGE, "cover.garage")
        val lock = ButtonConfig("k", "Front", IconKind.SMART_LOCK, "lock.front", doorEntity = "binary_sensor.door")
        val pair = ButtonConfig("p", "Back", IconKind.SMART_LOCK, "button.unlatch", closeEntity = "lock.back")
        val padlock = ButtonConfig("c", "Shed", IconKind.PADLOCK, "lock.shed")
        Store.update {
            AppData(server.url("/").toString().trimEnd('/'), token = "t", widgets = mapOf(7 to WidgetConfig(listOf(button, lock, pair, padlock))))
        }
    }

    @After fun tearDown() = server.close()

    private fun open(id: String = "b", state: String = "Closed") {
        ActivityScenario.launch<ConfirmActivity>(
            Intent(ApplicationProvider.getApplicationContext(), ConfirmActivity::class.java).setData("hatiles://button/7/$id".toUri()),
        )
        compose.waitUntil(10_000) { compose.onNodeWithText(state).isDisplayed() }
        compose.mainClock.autoAdvance = false
    }

    private fun holdFor(ms: Long, description: String = "Garage door") {
        val ring = compose.onNodeWithContentDescription(description)
        ring.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(ms)
        ring.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(500)
    }

    @Test fun windowFollowsTheTextSize() {
        Store.update { it.copy(textSize = TextSize.HUGE) }
        val intent = ConfirmActivity.intent(ApplicationProvider.getApplicationContext(), 7, "b")
        ActivityScenario.launch<ConfirmActivity>(intent).use { scenario ->
            scenario.onActivity { assertEquals(1.5f, it.resources.configuration.fontScale) }
        }
    }

    @Test fun releasingEarlySendsNothing() {
        open()
        holdFor(1_700)
        compose.mainClock.advanceTimeBy(3_000)
        Thread.sleep(500)
        assertEquals(emptyList<String>(), actions)
    }

    @Test fun losingTheConnectionHalfwaySendsNothing() {
        open()
        val ring = compose.onNodeWithContentDescription("Garage door")
        ring.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_000)
        Home.markFailed(java.io.IOException())
        compose.mainClock.advanceTimeBy(3_000)
        Thread.sleep(500)
        assertEquals(emptyList<String>(), actions)
    }

    @Test fun holdingLongEnoughSendsTheActionOnce() {
        open()
        holdFor(2_300)
        compose.waitUntil(10_000) { actions.isNotEmpty() }
        Thread.sleep(500)
        assertEquals(listOf("/api/services/cover/toggle"), actions)
    }

    private fun sent(): List<String> {
        compose.waitUntil(10_000) { actions.isNotEmpty() }
        Thread.sleep(500)
        return actions
    }

    @Test fun unlockedDoorIsLockedWithOneTap() {
        lockState = "unlocked"
        open("k", "Closed, unlocked")
        compose.onNodeWithText("Open door").assertIsDisplayed()
        compose.onNodeWithText("Unlock").assertDoesNotExist()
        holdFor(80, "Lock")
        assertEquals(listOf("/api/services/lock/lock"), sent())
    }

    @Test fun lockedDoorNeedsHoldingBothToOpenAndToUnlock() {
        open("k", "Locked")
        compose.onNodeWithText("Lock").assertDoesNotExist()
        holdFor(80, "Open door")
        holdFor(80, "Unlock")
        compose.mainClock.advanceTimeBy(3_000)
        Thread.sleep(500)
        assertEquals(emptyList<String>(), actions)
    }

    @Test fun lockedDoorIsOpenedByHolding() {
        open("k", "Locked")
        holdFor(2_300, "Open door")
        assertEquals(listOf("/api/services/lock/open"), sent())
    }

    @Test fun lockedDoorIsUnlockedByHolding() {
        open("k", "Locked")
        holdFor(2_300, "Unlock")
        assertEquals(listOf("/api/services/lock/unlock"), sent())
    }

    @Test fun openDoorCanNotBeLocked() {
        lockState = "unlocked"
        doorState = "on"
        open("k", "Open")
        compose.onNodeWithText("Close the door first").assertIsDisplayed()
        holdFor(80, "Lock")
        compose.mainClock.advanceTimeBy(3_000)
        Thread.sleep(500)
        assertEquals(emptyList<String>(), actions)
    }

    @Test fun doorOpenedAfterCheckingIsNotLockedEither() {
        lockState = "unlocked"
        open("k", "Closed, unlocked")
        doorState = "on"
        holdFor(80, "Lock")
        compose.waitUntil(10_000) { Home.notes.value["k"] == Note.DOOR_OPEN }
        assertEquals(emptyList<String>(), actions)
    }

    @Test fun padlockKeepsItsTwoActions() {
        open("c", "Locked")
        compose.onNodeWithText("Unlock").assertIsDisplayed()
        holdFor(80, "Close")
        assertEquals(listOf("/api/services/lock/lock"), sent())
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "es-w320dp-h640dp-xhdpi")
    fun lockWindowOffersBothOptions() {
        open("k", "Llave echada")
        compose.onNodeWithText("Abrir puerta").assertIsDisplayed()
        compose.onNodeWithText("Quitar llave").assertIsDisplayed()
        picture("window-lock")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun windowIsBlackFromTheStart() {
        ActivityScenario.launch<ConfirmActivity>(ConfirmActivity.intent(ApplicationProvider.getApplicationContext(), 7, "b")).use { scenario ->
            scenario.onActivity { activity ->
                val theme = activity.obtainStyledAttributes(intArrayOf(android.R.attr.windowIsTranslucent, android.R.attr.windowBackground))
                assertEquals(false, theme.getBoolean(0, false))
                assertEquals(android.graphics.Color.BLACK, theme.getColor(1, 0))
                theme.recycle()
            }
            assertEquals(android.graphics.Color.BLACK, compose.onRoot().captureToImage().asAndroidBitmap().getPixel(4, 4))
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "es-w320dp-h640dp-xhdpi")
    fun windowOfAnOpenDoor() {
        lockState = "unlocked"
        doorState = "on"
        open("k", "Abierta")
        compose.onNodeWithText("Cierra la puerta primero").assertIsDisplayed()
        picture("window-open")
    }

    private fun picture(name: String) = File("build/$name.png").outputStream().use {
        compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
    }

    @Test fun eachSideOfALockUsesItsOwnEntity() {
        open("p", "Locked")
        holdFor(2_300, "Open door")
        assertEquals(listOf("/api/services/button/press"), sent())
    }

    @Test fun theOtherSideToo() {
        lockState = "unlocked"
        open("p", "Closed, unlocked")
        holdFor(80, "Lock")
        assertEquals(listOf("/api/services/lock/lock"), sent())
    }
}
