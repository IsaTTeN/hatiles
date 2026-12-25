package io.github.isatten.hatiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelTest {
    private fun button(icon: IconKind, entity: String, stateEntity: String? = null, service: String? = null, inverted: Boolean = false) =
        ButtonConfig("1", "x", icon, entity, stateEntity, service, inverted = inverted)

    @Test fun relayDrivingAGarageIsTurnedOnAndShowsNoStateOfItsOwn() {
        val b = button(IconKind.GARAGE, "switch.relay")
        assertEquals("turn_on", resolveService(b, "off"))
        assertEquals(Phase.NONE, phaseOf(b, mapOf("switch.relay" to "off"), offline = false))
    }

    @Test fun garageStateComesFromItsSensor() {
        val b = button(IconKind.GARAGE, "switch.relay", "binary_sensor.door")
        assertEquals(Phase.OPEN, phaseOf(b, mapOf("switch.relay" to "off", "binary_sensor.door" to "on"), false))
        assertEquals(Phase.CLOSED, phaseOf(b.copy(inverted = true), mapOf("binary_sensor.door" to "on"), false))
    }

    @Test fun offlineNeverShowsAStaleState() {
        val b = button(IconKind.GARAGE, "cover.garage")
        assertEquals(Phase.UNKNOWN, phaseOf(b, mapOf("cover.garage" to "closed"), offline = true))
        assertEquals(Phase.UNKNOWN, phaseOf(b, mapOf("cover.garage" to "unavailable"), offline = false))
    }

    @Test fun lockTogglesOnlyFromAKnownState() {
        val b = button(IconKind.SMART_LOCK, "lock.front")
        assertEquals("unlock", resolveService(b, "locked"))
        assertEquals("lock", resolveService(b, "unlocked"))
        assertNull(resolveService(b, "jammed"))
        assertNull(resolveService(b, null))
        assertEquals("open", resolveService(b.copy(service = "open"), null))
    }

    @Test fun defaultsPerDomain() {
        assertEquals("toggle", resolveService(button(IconKind.LIGHT, "light.a"), "on"))
        assertEquals("toggle", resolveService(button(IconKind.GARAGE, "cover.a"), "open"))
        assertEquals("press", resolveService(button(IconKind.DOOR, "button.a"), null))
        assertEquals("toggle", resolveService(button(IconKind.LIGHT, "light.a", service = "press"), "on"))
    }

    @Test fun gridNeverExceedsThreeByThree() {
        for (n in 1..MAX_BUTTONS) {
            val columns = columnsFor(n)
            assert(columns <= 3 && (n + columns - 1) / columns <= 3)
        }
    }
}
