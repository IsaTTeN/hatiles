package io.github.isatten.hatiles

import android.os.Looper
import androidx.car.app.OnDoneCallback
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.OnClickDelegate
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.TestCarContext
import androidx.car.app.testing.TestScreenManager
import androidx.lifecycle.Lifecycle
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CarTest {
    private val server = MockWebServer()
    private val actions = CopyOnWriteArrayList<String>()
    private val car = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
    private val garage = ButtonConfig("g", "Garage", IconKind.GARAGE, "cover.garage")
    private val light = ButtonConfig("l", "Light", IconKind.LIGHT, "light.hall", hold = false)

    @Before fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "POST") actions += request.url.encodedPath
                return MockResponse(body = """{"state":"closed"}""")
            }
        }
        server.start()
        if (!WorkManager.isInitialized()) WorkManager.initialize(car, Configuration.Builder().build())
        Store.encrypt = { it }
        Home.notes.value = emptyMap()
        show(garage, light)
    }

    @After fun tearDown() = server.close()

    private fun show(vararg buttons: ButtonConfig) = Store.update {
        AppData(server.url("/").toString().trimEnd('/'), token = "t", widgets = mapOf(7 to WidgetConfig(buttons.toList())))
    }

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            assertTrue("Timed out", System.currentTimeMillis() < end)
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    private fun settle() = repeat(20) {
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(20)
    }

    private fun click(delegate: OnClickDelegate?) {
        delegate!!.sendClick(object : OnDoneCallback {})
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun grid(): List<GridItem> {
        val screen = CarGridScreen(car, 0)
        ScreenController(screen).moveToState(Lifecycle.State.STARTED)
        waitFor { !Store.data.value.offline }
        return (screen.onGetTemplate() as GridTemplate).singleList!!.items.map { it as GridItem }
    }

    @Test fun showsTheStateOfEachButton() {
        val items = grid()
        assertEquals(listOf("Garage", "Light"), items.map { it.title.toString() })
        assertEquals("Closed", items[0].text.toString())
    }

    @Test fun protectedButtonIsOnlySentAfterConfirming() {
        click(grid()[0].onClickDelegate)
        settle()
        assertEquals(emptyList<String>(), actions)
        val confirm = car.getCarService(TestScreenManager::class.java).screensPushed.last() as CarConfirmScreen
        ScreenController(confirm).moveToState(Lifecycle.State.STARTED)
        waitFor { (confirm.onGetTemplate() as MessageTemplate).actions.size == 2 }
        click((confirm.onGetTemplate() as MessageTemplate).actions[0].onClickDelegate)
        waitFor { actions.isNotEmpty() }
        settle()
        assertEquals(listOf("/api/services/cover/toggle"), actions)
    }

    @Test fun unprotectedButtonIsSentAtOnce() {
        click(grid()[1].onClickDelegate)
        waitFor { actions.isNotEmpty() }
        settle()
        assertEquals(listOf("/api/services/light/toggle"), actions)
    }

    @Test fun buttonsThatDoNotFitGoBehindMore() {
        val many = List(30) { garage.copy(id = "$it", name = "Door $it", entity = "cover.d$it") }
        show(*many.toTypedArray())
        val items = grid()
        assertEquals("More", items.last().title.toString())
        click(items.last().onClickDelegate)
        val next = car.getCarService(TestScreenManager::class.java).screensPushed.last() as CarGridScreen
        val first = (next.onGetTemplate() as GridTemplate).singleList!!.items.first() as GridItem
        assertEquals("Door ${items.size - 1}", first.title.toString())
    }

    @Test fun hiddenButtonsStayOutOfTheCar() {
        show(garage.copy(car = false), light)
        assertEquals(listOf("Light"), grid().map { it.title.toString() })
    }
}
