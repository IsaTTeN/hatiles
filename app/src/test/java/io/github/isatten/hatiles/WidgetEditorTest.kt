package io.github.isatten.hatiles

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h900dp")
class WidgetEditorTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        if (!WorkManager.isInitialized()) WorkManager.initialize(context, Configuration.Builder().build())
        val buttons = listOf("A", "B", "C", "D", "E").map { ButtonConfig(it, "Door $it", IconKind.DOOR, "cover.$it") }
        Store.update { AppData(widgets = mapOf(7 to WidgetConfig(buttons))) }
        ActivityScenario.launch<WidgetConfigActivity>(WidgetConfigActivity.intent(context, 7))
    }

    private fun saved(): WidgetConfig {
        compose.waitForIdle()
        return Store.data.value.widgets.getValue(7)
    }

    private fun drag(name: String, columns: Int, rows: Int) {
        val card = compose.onNodeWithText(name).performScrollTo()
        // A cell is about 125 x 132 dp here; the test display has a density of 1.
        card.performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(10) { moveBy(Offset(columns * 12.5f, rows * 13.2f)) }
            up()
        }
        compose.waitForIdle()
    }

    private fun order() = saved().buttons.joinToString("") { it.id }

    @Test fun dragToTheRight() { drag("Door A", 2, 0); assertEquals("BCADE", order()) }

    @Test fun dragToTheRowBelow() { drag("Door A", 1, 1); assertEquals("BCDEA", order()) }

    @Test fun dragBackwards() { drag("Door E", -1, -1); assertEquals("EABCD", order()) }

    @Test fun droppingOnTheEmptySlotGoesLast() { drag("Door C", 0, 1); assertEquals("ABDEC", order()) }

    @Test fun tapStillOpensTheButton() {
        compose.onNodeWithText("Door B").performScrollTo().performClick()
        compose.onNodeWithText("Entity to control").performScrollTo().assertIsDisplayed()
    }

    @Test fun nameIsSavedApartFromTheButtons() {
        compose.onNodeWithText("Widget name").performTextInput("Main screen widget")
        val config = saved()
        assertEquals("Main screen widget", config.name)
        assertEquals("Door A", config.buttons.first().name)
    }

    @Test fun buttonChangesAreStoredWithoutSaving() {
        compose.onNodeWithText("Door B").performScrollTo().performClick()
        compose.onNodeWithText("Name").performScrollTo().performTextReplacement("Cellar")
        assertEquals("Cellar", saved().buttons[1].name)
        compose.onNodeWithText("Name").performTextReplacement("")
        assertEquals("Cellar", saved().buttons[1].name)
    }

    @Test fun doorLockAsksForItsSensorAndItsTap() {
        val lock = ButtonConfig("N", "Nuki", IconKind.SMART_LOCK, "lock.nuki")
        Store.update { AppData(widgets = mapOf(8 to WidgetConfig(listOf(lock)))) }
        ActivityScenario.launch<WidgetConfigActivity>(WidgetConfigActivity.intent(context, 8))
        compose.onNodeWithText("Nuki").performScrollTo().performClick()
        compose.onNodeWithText("Door sensor (optional)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("State shown by the icon").assertDoesNotExist()
        compose.onAllNodesWithText("Open door").onLast().performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(true, Store.data.value.widgets.getValue(8).buttons.single().tapOpens)
    }

    @Test fun oneStateCanHaveAnotherIconAndLoseIt() {
        compose.onNodeWithText("Door B").performScrollTo().performClick()
        compose.onNodeWithText("Change icon").assertDoesNotExist()
        compose.onNodeWithText("Remove").assertDoesNotExist()
        compose.onAllNodesWithText("Change").onLast().performScrollTo().performClick()
        compose.onNodeWithText("Upload an image from the phone").assertIsDisplayed()
        compose.onNodeWithText("Only “Open”").performClick()
        compose.onAllNodesWithText("Swing garage").onLast().performClick()
        assertEquals(Triple(IconKind.DOOR, null, "icon:GATE"), saved().buttons[1].let { Triple(it.icon, it.closedImage, it.openImage) })
        compose.onNodeWithText("Remove").performScrollTo().performClick()
        assertEquals(null, saved().buttons[1].openImage)
    }

    @Test fun changingAllTheStatesForgetsTheirPictures() {
        val door = ButtonConfig("a", "Barrier", IconKind.DOOR, "cover.a", closedImage = "icon:TV", openImage = "icon:GATE")
        Store.update { AppData(widgets = mapOf(8 to WidgetConfig(listOf(door)))) }
        ActivityScenario.launch<WidgetConfigActivity>(WidgetConfigActivity.intent(context, 8))
        compose.onNodeWithText("Barrier").performScrollTo().performClick()
        compose.onAllNodesWithText("Change").onFirst().performScrollTo().performClick()
        compose.onAllNodesWithText("Swing garage").onLast().performClick()
        compose.waitForIdle()
        assertEquals(door.copy(icon = IconKind.GATE, closedImage = null, openImage = null), Store.data.value.widgets.getValue(8).buttons.single())
    }

    @Test fun blinkingHasItsStatesAndItsWait() {
        compose.onNodeWithText("Door B").performScrollTo().performClick()
        compose.onNodeWithText("Only after this many minutes").assertDoesNotExist()
        compose.onNodeWithText("Protect against accidental taps").performScrollTo()
        compose.onAllNodesWithText("Open").onLast().performClick()
        assertEquals(mapOf(Phase.OPEN to BlinkRule()), saved().buttons[1].blink)
        compose.onNodeWithText("Right away · Always").performScrollTo().performClick()
        compose.onNodeWithText("Only after this many minutes").performScrollTo().performTextInput("10x")
        assertEquals(mapOf(Phase.OPEN to BlinkRule(10)), saved().buttons[1].blink)
        compose.onNodeWithText("After 10 min · Always").performScrollTo().performClick()
        compose.onNodeWithText("Only after this many minutes").assertDoesNotExist()
    }

    @Test fun settingsOfAnOlderVersionAreConvertedOnStarting() {
        val old = """{"id":"a","name":"Door","icon":"DOOR","entity":"cover.a","blinkWhen":["OPEN"],"blinkAfter":7}"""
        context.getSharedPreferences("store", Context.MODE_PRIVATE).edit()
            .putString("data", """{"widgets":{"8":{"buttons":[$old]}},"spare":[{"buttons":[$old]}]}""").commit()
        Store.init(context)
        val expected = ButtonConfig("a", "Door", IconKind.DOOR, "cover.a", blink = mapOf(Phase.OPEN to BlinkRule(7)))
        assertEquals(listOf(expected, expected), Store.data.value.let { it.widgets.getValue(8).buttons + it.spare.single().buttons })
    }

    @Test fun backLeavesTheButtonWithItsChanges() {
        compose.onNodeWithText("Door B").performScrollTo().performClick()
        compose.onNodeWithText("Name").performScrollTo().performTextReplacement("Cellar")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Widget buttons").assertIsDisplayed()
        compose.onNodeWithText("Cellar").performScrollTo().assertIsDisplayed()
    }

    @Test fun buttonHiddenFromThePhoneIsStillEditable() {
        Store.update { AppData(widgets = mapOf(8 to WidgetConfig(listOf(ButtonConfig("H", "Barrier", IconKind.DOOR, "cover.h", phone = false))))) }
        ActivityScenario.launch<WidgetConfigActivity>(WidgetConfigActivity.intent(context, 8))
        compose.onNodeWithText("Only in the car").assertIsDisplayed()
        compose.onNodeWithText("Barrier").performScrollTo().performClick()
        compose.onNodeWithText("Show on the phone").performScrollTo().assertIsDisplayed()
    }

    private fun place(vararg ids: Int) {
        val info = AppWidgetProviderInfo().apply { provider = ComponentName(context, ButtonsReceiver::class.java) }
        ids.forEach { shadowOf(AppWidgetManager.getInstance(context)).addBoundWidget(it, info) }
    }

    @Test fun rowsOfFourHoldTwelveButtons() {
        compose.onNodeWithText("4").performClick()
        assertEquals(4, saved().perRow)
        // One row of four and another of one, so this goes from the first to the last.
        drag("Door A", 0, 1)
        assertEquals("BCDEA", order())
        Store.update { it.copy(widgets = mapOf(7 to WidgetConfig(List(12) { n -> ButtonConfig("$n", "Door $n", IconKind.DOOR, "cover.$n") }, perRow = 4))) }
        compose.onNodeWithText("Add").assertDoesNotExist()
        compose.onNodeWithText("3").assertIsNotEnabled()
        compose.onNodeWithText("To go back to 3 per row, leave no more than 9 buttons.").assertIsDisplayed()
    }

    @Test fun buttonGoesToAnotherWidget() {
        place(7, 8, 9)
        val nine = WidgetConfig(List(9) { ButtonConfig("$it", "n$it", IconKind.DOOR, "cover.n") }, "Garden")
        Store.update { it.copy(widgets = it.widgets + (9 to nine)) }
        val door = saved().buttons[1]
        compose.onNodeWithText("Door B").performScrollTo().performClick()
        compose.onNodeWithText("Move to another widget").performScrollTo().performClick()
        compose.onNodeWithText("Garden (full)").assertIsNotEnabled()
        compose.onNodeWithText("Widget 2").performClick()
        assertEquals("ACDE", order())
        assertEquals(listOf(door), Store.data.value.widgets.getValue(8).buttons)
        compose.onNodeWithText("Widget buttons").assertIsDisplayed()
        compose.onNodeWithText("Door B").assertDoesNotExist()
        // The screen goes on with what is stored, not with what it had.
        compose.onNodeWithText("Widget name").performScrollTo().performTextInput("Home")
        assertEquals("ACDE", order())
    }

    @Test fun movingNeedsAnotherWidget() {
        place(7)
        compose.onNodeWithText("Door B").performScrollTo().performClick()
        compose.onNodeWithText("Move to another widget").performScrollTo().performClick()
        compose.onNodeWithText("There is no other widget on the home screen. Add one first.").assertIsDisplayed()
    }

    @Test fun changesFromOutsideAreNotUndone() {
        compose.onNodeWithText("Door B").performScrollTo().performClick()
        Store.update { it.moveButton("B", 7, 8) }
        compose.waitForIdle()
        compose.onNodeWithText("Widget name").performTextInput("Home")
        assertEquals("ACDE", order())
    }

    @Test fun deletingAsksFirst() {
        compose.onNodeWithText("Door B").performScrollTo().performClick()
        compose.onNodeWithText("Delete").performScrollTo().performClick()
        assertEquals("ABCDE", order())
        compose.onAllNodesWithText("Delete").onLast().performClick()
        assertEquals("ACDE", order())
    }

    @Test fun emptyingTheWidgetAsksFirst() {
        compose.onNodeWithText("Empty widget").performScrollTo().performClick()
        assertEquals(5, saved().buttons.size)
        compose.onAllNodesWithText("Empty widget").onLast().performClick()
        assertEquals(WidgetConfig(), saved())
        compose.onNodeWithText("Empty widget").assertDoesNotExist()
    }
}
