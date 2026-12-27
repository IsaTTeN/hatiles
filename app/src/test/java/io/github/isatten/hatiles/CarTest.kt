package io.github.isatten.hatiles

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.os.Looper
import androidx.car.app.OnDoneCallback
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.OnClickDelegate
import androidx.car.app.notification.CarAppExtender
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.TestCarContext
import androidx.car.app.testing.TestScreenManager
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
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
    @Volatile private var doorState = "off"
    private val nuki = ButtonConfig("n", "Nuki", IconKind.SMART_LOCK, "lock.nuki", doorEntity = "binary_sensor.door")
    private val car = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
    private val garage = ButtonConfig("g", "Garage", IconKind.GARAGE, "cover.garage")
    private val light = ButtonConfig("l", "Light", IconKind.LIGHT, "light.hall", hold = false)

    @Before fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.method == "POST") actions += request.url.encodedPath
                val state = if ("binary_sensor" in request.url.encodedPath) doorState else if ("lock." in request.url.encodedPath) "unlocked" else "closed"
                return MockResponse(body = """{"state":"$state"}""")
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

    @Test fun oneTapSendsEvenAProtectedButtonAndABounceIsIgnored() {
        val item = grid()[0]
        click(item.onClickDelegate)
        click(item.onClickDelegate)
        waitFor { actions.isNotEmpty() }
        click(item.onClickDelegate)
        settle()
        assertEquals(listOf("/api/services/cover/toggle"), actions)
    }

    @Test fun tapOnADoorLockLocksUnlessToldToOpen() {
        show(nuki)
        val item = grid()[0]
        assertEquals("Closed, unlocked", item.text.toString())
        click(item.onClickDelegate)
        waitFor { actions.isNotEmpty() }
        assertEquals(listOf("/api/services/lock/lock"), actions)
        show(nuki.copy(id = "o", tapOpens = true))
        click(grid()[0].onClickDelegate)
        waitFor { actions.size == 2 }
        assertEquals("/api/services/lock/open", actions.last())
    }

    @Test fun carDoesNotLockAnOpenDoor() {
        doorState = "on"
        show(nuki)
        click(grid()[0].onClickDelegate)
        waitFor { Home.notes.value["n"] == Note.DOOR_OPEN }
        assertEquals(emptyList<String>(), actions)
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

    @Test fun arrivalNoticeOpensTheAppInTheCar() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertEquals(true, CarAlert.show(context, null))
        val posted = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertEquals(true, CarAppExtender.isExtended(posted))
        val intent = CarAppExtender(posted).contentIntent!!
        assertEquals(true, shadowOf(intent).isBroadcast)
        // The car adds what it needs to open the app.
        assertEquals(false, intent.isImmutable)
        assertEquals("Open", CarAppExtender(posted).actions.single().title.toString())
        assertEquals(true, CarAppExtender(posted).largeIcon != null)
    }

    @Test fun arrivalNoticeIsRepeatedOnlyWhileItWaits() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager = context.getSystemService(NotificationManager::class.java)
        CarAlert.insist(context, "First", after = 0)
        assertEquals(1, manager.activeNotifications.size)
        val insisting = launch { CarAlert.insist(context, "Second", after = 200) }
        yield()
        assertEquals("Second", manager.activeNotifications.single().notification.extras.getString("android.title"))
        CarAlert.dismiss(context)
        insisting.join()
        assertEquals(0, manager.activeNotifications.size)
    }

    @Test fun hiddenButtonsStayOutOfTheCar() {
        show(garage.copy(car = false), light)
        assertEquals(listOf("Light"), grid().map { it.title.toString() })
    }

    @Test fun alarmOnlyShowsItsState() {
        show(ButtonConfig("a", "Alarm", IconKind.SHIELD, "alarm_control_panel.home"))
        assertEquals(null, grid()[0].onClickDelegate)
    }
}
