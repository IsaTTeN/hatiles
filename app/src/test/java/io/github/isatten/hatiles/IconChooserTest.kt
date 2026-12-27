package io.github.isatten.hatiles

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import java.io.File
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h1200dp")
class IconChooserTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val entities = """[
        {"entity_id":"switch.lavadora","state":"off","attributes":{"friendly_name":"Washing machine plug"}},
        {"entity_id":"sensor.dryer_state","state":"run","attributes":{"friendly_name":"Dryer"}},
        {"entity_id":"sensor.temperature","state":"21.5","attributes":{"friendly_name":"Temperature"}},
        {"entity_id":"light.garage","state":"off","attributes":{"friendly_name":"Garage"}}]"""

    @Before fun setUp() {
        if (!WorkManager.isInitialized()) WorkManager.initialize(context, Configuration.Builder().build())
        Store.encrypt = { it }
    }

    private fun label(icon: IconKind) = context.getString(icon.label)
    private fun button(icon: IconKind, entity: String, name: String = "") = ButtonConfig("a", name, icon, entity)

    private fun edit(button: ButtonConfig? = null, test: () -> Unit) = MockWebServer().use { server ->
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                MockResponse(body = if (request.url.encodedPath == "/api/states") entities else """{"state":"off"}""")
        }
        server.start()
        Store.update { AppData(server.url("/").toString().trimEnd('/'), token = "t", widgets = mapOf(7 to WidgetConfig(listOfNotNull(button)))) }
        ActivityScenario.launch<WidgetConfigActivity>(WidgetConfigActivity.intent(context, 7)).use { test() }
    }

    private fun saved() = compose.waitForIdle().let { Store.data.value.widgets.getValue(7).buttons.single() }

    private fun pickEntity(name: String) {
        compose.onNodeWithText("Add").performClick()
        compose.onNodeWithText("Entity to control").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Temperature").assertDoesNotExist()
        compose.onNodeWithText(name).performClick()
    }

    @Test fun searchIgnoresAccentsAndTakesTheCategoryToo() {
        val names = mapOf(IconKind.CAMERA to "Cámara", IconKind.WASHER to "Lavadora Electrodomésticos", IconKind.DISHWASHER to "Lavavajillas Electrodomésticos")
        fun find(text: String) = findIcons(text) { names[it] ?: "-" }
        assertEquals(listOf(IconKind.CAMERA), find("camara"))
        assertEquals(listOf(IconKind.WASHER, IconKind.DISHWASHER), find("lava"))
        assertEquals(listOf(IconKind.DISHWASHER), find("electro VAJI"))
        assertEquals(IconKind.entries, find(" "))
    }

    @Test fun suggestionsLookAtTheNameAndTheKind() {
        fun suggested(entity: String, name: String = "") = suggestedIcons(button(IconKind.GARAGE, entity, name), ::label)
        assertEquals(IconKind.DISHWASHER, suggested("switch.kitchen_dishwasher").first())
        assertEquals(IconKind.WATER_HEATER, suggested("switch.relay_3", "Water heater").first())
        assertEquals(IconKind.TV, suggested("media_player.salon").first())
        assertEquals(emptyList<IconKind>(), suggested("script.relax"))
        assertTrue(suggested("cover.main").first().family == Family.BARRIER)
    }

    @Test fun iconIsFoundBySearching() = edit(button(IconKind.GARAGE, "switch.a", "Laundry")) {
        compose.onNodeWithText("Laundry").performClick()
        compose.onAllNodesWithText("Change").onFirst().performClick()
        compose.onNodeWithText("Search icon").performTextInput("wash")
        compose.onNodeWithText("Dishwasher").assertIsDisplayed()
        compose.onNodeWithText("Garden gate").assertDoesNotExist()
        compose.onNodeWithText("Washing machine").performClick()
        assertEquals(IconKind.WASHER, saved().icon)
        compose.onNodeWithText("Search icon").assertDoesNotExist()
    }

    @Test fun categoryNarrowsTheChoice() = edit(button(IconKind.GARAGE, "switch.a", "Laundry")) {
        compose.onNodeWithText("Laundry").performClick()
        compose.onAllNodesWithText("Change").onFirst().performClick()
        compose.onAllNodesWithText("Security").onFirst().performClick()
        compose.onNodeWithText("Camera").assertIsDisplayed()
        compose.onNodeWithText("Shutter").assertDoesNotExist()
    }

    @Test fun newButtonGetsTheIconOfItsEntity() = edit {
        pickEntity("Washing machine plug")
        assertEquals(IconKind.WASHER to false, saved().let { it.icon to it.hold })
        assertEquals("toggle", openCommand(saved())?.service)
        // It is stored by now, but the form stays as it was until it is opened again.
        compose.onNodeWithText("Change icon").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Washing machine plug").performClick()
        compose.onNodeWithText("Change icon").assertDoesNotExist()
        compose.onNodeWithText("Icons").assertIsDisplayed()
    }

    @Test fun lightOfTheGarageIsALight() = edit {
        pickEntity("Garage")
        assertEquals(IconKind.LIGHT, saved().icon)
    }

    @Test fun sensorMakesAButtonThatOnlyShows() = edit {
        pickEntity("Dryer")
        assertEquals(IconKind.DRYER, saved().icon)
        compose.onNodeWithText("This entity only tells its state", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Protect against accidental taps").assertDoesNotExist()
        assertEquals(null, openCommand(saved()))
    }

    @Test fun appliancesTellWhatTheyAreDoing() {
        fun shown(entity: String, state: String, icon: IconKind = IconKind.WASHER): Pair<Phase, Int?> {
            val button = button(icon, entity)
            val states = mapOf(entity to state)
            return phaseOf(button, states, offline = false).let { it to labelOf(button, it, states) }
        }
        assertEquals(Phase.OPEN to R.string.state_running, shown("sensor.a", "BSH.Common.EnumType.OperationState.Run"))
        assertEquals(Phase.OPEN to R.string.state_paused, shown("sensor.a", "Pause"))
        assertEquals(Phase.FINISHED to R.string.state_finished, shown("sensor.a", "program_ended"))
        assertEquals(Phase.CLOSED to R.string.state_stopped, shown("sensor.a", "idle"))
        assertEquals(Phase.UNKNOWN to R.string.state_unknown, shown("sensor.a", "something new"))
        assertEquals(Phase.CLOSED to R.string.state_docked, shown("vacuum.a", "docked", IconKind.VACUUM))
        assertEquals(Phase.TRIGGERED to R.string.state_error, shown("vacuum.a", "error", IconKind.VACUUM))
        assertEquals(Phase.OPEN to R.string.power_on, shown("climate.a", "heat_cool", IconKind.AIR_CONDITIONER))
        assertEquals(Phase.OPEN to R.string.power_on, shown("media_player.a", "idle", IconKind.TV))
        assertEquals(Phase.OPEN to R.string.sensor_on, shown("binary_sensor.a", "on", IconKind.MOTION))
        assertEquals(Phase.OPEN to R.string.power_on, shown("switch.a", "on", IconKind.MOTION))
        assertEquals(Phase.FINISHED, blinkChoices(button(IconKind.WASHER, "sensor.a")).first())
        assertEquals(false, Phase.FINISHED in blinkChoices(button(IconKind.WASHER, "switch.a")))
    }

    @Test fun everyIconHasItsOwnNameAndPictures() {
        assertEquals(IconKind.entries.size, IconKind.entries.map(::label).toSet().size)
        assertEquals(IconKind.entries.size, IconKind.entries.map { it.closed }.toSet().size)
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "es-w400dp-h860dp-xhdpi")
    fun chooserInSpanish() = edit(button(IconKind.SMART_LOCK, "lock.puerta", "Puerta").copy(closedImage = "icon:DOOR_WOOD")) {
        compose.onNodeWithText("Puerta").performClick()
        File("build/state-icons.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onAllNodesWithText("Cambiar")[1].performClick()
        compose.onNodeWithText("Solo «", substring = true).performClick()
        compose.waitUntil(5_000) { compose.onNodeWithText("Buscar icono").isDisplayed() }
        File("build/icon-chooser.png").outputStream().use {
            compose.onNode(isDialog()).captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
