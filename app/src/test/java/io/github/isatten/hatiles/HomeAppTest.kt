package io.github.isatten.hatiles

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h900dp")
class HomeAppTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val home = openingHome(ButtonConfig("h", "", IconKind.HOME_ASSISTANT, ""), "Home Assistant")
    private val server = MockWebServer()
    private val fullReads = AtomicInteger()
    private var pending = "on"

    @Before fun setUp() {
        if (!WorkManager.isInitialized()) WorkManager.initialize(context, Configuration.Builder().build())
        Store.encrypt = { it }
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = when (request.url.encodedPath) {
                "/api/states" -> MockResponse(body = states()).also { fullReads.incrementAndGet() }
                "/api/" -> MockResponse(body = """{"message":"API running."}""")
                else -> MockResponse(body = """{"state":"open"}""")
            }
        }
        server.start()
    }

    @After fun tearDown() = server.close()

    private fun states() = """[{"entity_id":"update.core","state":"$pending","attributes":{"supported_features":13}},
        {"entity_id":"update.skipped","state":"off","attributes":{"supported_features":1}},
        {"entity_id":"update.only_told","state":"on","attributes":{"supported_features":16}},{"entity_id":"update.bare","state":"on"},
        {"entity_id":"cover.a","state":"closed"},{"entity_id":"light.x","state":"on"}]"""

    private fun data(vararg buttons: ButtonConfig) =
        AppData(server.url("/").toString().trimEnd('/'), token = "t", widgets = mapOf(7 to WidgetConfig(buttons.toList())))

    private fun phase() = Store.data.value.let { phaseOf(home, it.states, it.offline) }

    @Test fun tellsWhetherAnythingIsWaiting() = runBlocking {
        Store.update { data(home, ButtonConfig("a", "Garage", IconKind.GARAGE, "cover.a")) }
        assertEquals(Phase.UNKNOWN, phase())
        Home.refresh(everything = true)
        assertEquals(Phase.OPEN, phase())
        assertEquals(mapOf(UPDATES to "on", "update.core" to "on", "update.skipped" to "off", "cover.a" to "closed"), Store.data.value.states)
        assertEquals(setOf("update.core", "update.skipped", "cover.a"), Store.data.value.followed)

        // Not every refresh reads everything, unless it is asked for.
        pending = "off"
        val before = fullReads.get()
        Home.refresh()
        assertEquals(before, fullReads.get())
        assertEquals("open", Store.data.value.states["cover.a"])
        assertEquals(Phase.OPEN, phase())
        Home.refresh(everything = true)
        assertEquals(Phase.CLOSED, phase())

        Home.markFailed(java.io.IOException())
        assertEquals(Phase.UNKNOWN, phase())
    }

    @Test fun summaryFollowsEachUpdate() {
        val read = data(home).with(mapOf(UPDATES to Reading("off"), "update.a" to Reading("off"), "update.b" to Reading("off")), 100)
        val waiting = read.with(mapOf("update.a" to Reading("on", 150)), 200)
        assertEquals("on" to 200L, waiting.states[UPDATES] to waiting.since[UPDATES])
        val two = waiting.with(mapOf("update.b" to Reading("on")), 300)
        assertEquals("on" to 200L, two.states[UPDATES] to two.since[UPDATES])
        // One that no longer exists must not stay waiting forever.
        val gone = two.with(mapOf(UPDATES to Reading("off"), "update.b" to Reading("off")), 400)
        assertEquals(mapOf(UPDATES to "off", "update.b" to "off"), gone.states)
        // Without the button, nothing of this is kept.
        assertEquals(emptyMap<String, String>(), gone.copy(widgets = emptyMap()).with(emptyMap(), 500).states)
    }

    @Test fun isOnlyForThePhone() {
        assertEquals(emptyList<ButtonConfig>(), data(home.copy(car = true)).carButtons)
        assertFalse(home.hold)
        assertEquals(listOf(Phase.OPEN, Phase.CLOSED), blinkChoices(home))
        assertEquals(R.string.updates_on, labelOf(home, Phase.OPEN))
    }

    @Test fun opensTheAppOrElseTheWebsite() {
        val data = AppData("http://10.0.0.2:8123", "https://ha.example.org")
        assertEquals("https://ha.example.org", HomeApp.intent(context, data).dataString)
        assertEquals("http://10.0.0.2:8123", HomeApp.intent(context, data.copy(externalUrl = "")).dataString)
        Store.update { data }
        val screen = Robolectric.buildActivity(OpenHomeActivity::class.java).create().get()
        assertEquals("https://ha.example.org", shadowOf(screen).nextStartedActivity.dataString)
        assertTrue(screen.isFinishing)
        // Without the app there is no logo to take, and the drawing stands in for it.
        assertNull(HomeApp.logo(context, R.drawable.ic_home_assistant_open, 64))

        val name = "io.homeassistant.companion.android"
        val main = ComponentName(name, "$name.Launch")
        shadowOf(context.packageManager).apply {
            installPackage(PackageInfo().apply { packageName = name; applicationInfo = ApplicationInfo().apply { packageName = name } })
            addOrUpdateActivity(ActivityInfo().apply { packageName = name; this.name = main.className; exported = true })
            addIntentFilterForActivity(main, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
        }
        assertEquals(main, HomeApp.intent(context, data).component)
        assertNull(HomeApp.logo(context, R.drawable.ic_home_assistant_open, 64))
    }

    @Test fun findsWhatIsDrawn() {
        val bitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        assertNull(HomeApp.drawnIn(bitmap))
        for (x in 5..12) for (y in 3..8) bitmap.setPixel(x, y, Color.RED)
        assertEquals(Rect(5, 3, 13, 9), HomeApp.drawnIn(bitmap))
    }

    @Test fun choosingTheIconIsEnough() {
        Store.update { data() }
        ActivityScenario.launch<WidgetConfigActivity>(WidgetConfigActivity.intent(context, 7))
        compose.onNodeWithText("Add").performScrollTo().performClick()
        compose.onNodeWithText("Change icon").performScrollTo().performClick()
        compose.onNodeWithText("Search icon").performTextInput("assistant")
        compose.onAllNodesWithText("Apps").assertCountEquals(2)
        compose.onAllNodesWithText("Home Assistant").onFirst().performClick()
        compose.waitForIdle()
        val saved = Store.data.value.widgets.getValue(7).buttons.single()
        assertEquals(home.copy(id = saved.id), saved)
        compose.onNodeWithText("Show in Android Auto").assertDoesNotExist()
        compose.onNodeWithText("Protect against accidental taps").assertDoesNotExist()
        compose.onAllNodesWithText("Update waiting").onFirst().performScrollTo().assertIsDisplayed()
    }

    @Test fun canBecomeAnOrdinaryButtonAgain() {
        val free = leavingHome(home, "Home Assistant")
        assertEquals(ButtonConfig("h", "", IconKind.GARAGE, "", hold = false), free)
        assertEquals("Mine", leavingHome(home.copy(name = "Mine"), "Home Assistant").name)
    }
}
