package io.github.isatten.hatiles

import android.content.Context
import android.content.Intent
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ConfirmTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val server = MockWebServer()
    private val actions = CopyOnWriteArrayList<String>()

    @Before fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "POST") actions += request.url.encodedPath
                return MockResponse(body = """{"state":"closed"}""")
            }
        }
        server.start()
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (!WorkManager.isInitialized()) WorkManager.initialize(context, Configuration.Builder().build())
        Store.encrypt = { it }
        Home.notes.value = emptyMap()
        val button = ButtonConfig("b", "Garage", IconKind.GARAGE, "cover.garage")
        Store.update {
            AppData(server.url("/").toString().trimEnd('/'), token = "t", widgets = mapOf(7 to WidgetConfig(listOf(button))))
        }
    }

    @After fun tearDown() = server.close()

    private fun open() {
        ActivityScenario.launch<ConfirmActivity>(
            Intent(ApplicationProvider.getApplicationContext(), ConfirmActivity::class.java).setData("hatiles://button/7/b".toUri()),
        )
        compose.waitUntil(10_000) { compose.onNodeWithText("Closed").isDisplayed() }
        compose.mainClock.autoAdvance = false
    }

    private fun holdFor(ms: Long) {
        val ring = compose.onNodeWithContentDescription("Garage door")
        ring.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(ms)
        ring.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(500)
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
}
