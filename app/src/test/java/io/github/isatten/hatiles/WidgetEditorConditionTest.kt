package io.github.isatten.hatiles

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "es-w400dp-h900dp-xhdpi")
class WidgetEditorConditionTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun conditionIsChosenAndStored() = MockWebServer().use { server ->
        val entities = """[{"entity_id":"person.ana","state":"home","attributes":{"friendly_name":"Ana"}},
            {"entity_id":"zone.work","state":"0","attributes":{"friendly_name":"Trabajo","passive":false}}]"""
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) =
                MockResponse(body = if (request.url.encodedPath == "/api/states") entities else """{"state":"home"}""")
        }
        server.start()
        val context: Context = ApplicationProvider.getApplicationContext()
        if (!WorkManager.isInitialized()) WorkManager.initialize(context, Configuration.Builder().build())
        Store.encrypt = { it }
        val button = ButtonConfig("a", "Panel", IconKind.SHIELD, "alarm_control_panel.a", blink = mapOf(Phase.TRIGGERED to BlinkRule(), Phase.OPEN to BlinkRule(10)))
        Store.update { AppData(server.url("/").toString().trimEnd('/'), token = "t", widgets = mapOf(7 to WidgetConfig(listOf(button)))) }
        fun saved() = compose.waitForIdle().let { Store.data.value.widgets.getValue(7).buttons.single().blink }.also { assertEquals(BlinkRule(), it[Phase.TRIGGERED]) }.getValue(Phase.OPEN).onlyIf

        ActivityScenario.launch<WidgetConfigActivity>(WidgetConfigActivity.intent(context, 7)).use {
            compose.onNodeWithText("Panel").performClick()
            compose.onNodeWithText("Tras 10 min · Siempre").performScrollTo().performClick()
            compose.onNodeWithText("Y solo si…").performScrollTo().performClick()
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Ana").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Ana").performClick()
            assertEquals(Condition("person.ana", "home", not = true), saved())
            compose.waitUntil(10_000) { "person.ana" in Store.data.value.states }
            compose.onNodeWithText("Los estados se escriben", substring = true).performScrollTo()
            File("build/blink-condition.png").outputStream().use {
                compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            compose.onNodeWithText("Trabajo").performScrollTo().performClick()
            compose.onNodeWithText("Es").performScrollTo().performClick()
            assertEquals(Condition("person.ana", "Trabajo"), saved())
            compose.onNodeWithText("Y solo si…").performScrollTo().performClick()
            compose.onNodeWithText("Sin otra condición").performClick()
            assertEquals(null, saved())
        }
    }
}
