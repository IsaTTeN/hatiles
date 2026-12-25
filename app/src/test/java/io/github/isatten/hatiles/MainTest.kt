package io.github.isatten.hatiles

import android.app.LocaleManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h2000dp")
class MainTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun aboutShowsTheInstalledVersion() {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        compose.onNodeWithText("HAtiles ${info.versionName} (build ${info.longVersionCode})").performScrollTo().assertIsDisplayed()
    }

    @Test fun languageCanBeChosenAndReset() {
        val manager = context.getSystemService(LocaleManager::class.java)
        compose.onNodeWithText("Español").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("es", manager.applicationLocales.toLanguageTags()) }
        compose.onNodeWithText("Phone’s").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("", manager.applicationLocales.toLanguageTags()) }
    }

    @Test fun textSizeLeavesTheAppAsItIs() {
        compose.onNodeWithText("Very large").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(TextSize.HUGE, Store.data.value.textSize)
        compose.activityRule.scenario.recreate()
        compose.activityRule.scenario.onActivity { assertEquals(1f, it.resources.configuration.fontScale) }
        Store.update { AppData() }
    }

    @Test fun widgetsOfABackupWaitInSight() {
        val button = ButtonConfig("a", "Garage", IconKind.GARAGE, "cover.a")
        Store.update { AppData(spare = listOf(WidgetConfig(listOf(button), "Main screen"))) }
        compose.onNodeWithText("Main screen").assertIsDisplayed()
        compose.onNodeWithText("Put on the home screen").assertIsDisplayed()
        Store.update { AppData() }
    }

    @Test fun urlFieldsShowWhatABackupBrought() {
        Store.update { AppData(localUrl = "http://restored:8123") }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("http://restored:8123").assertIsDisplayed()
        Store.update { AppData() }
    }
}
