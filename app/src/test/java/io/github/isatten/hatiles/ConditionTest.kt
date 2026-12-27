package io.github.isatten.hatiles

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConditionTest {
    private val out = Condition("person.me", "home", not = true)
    private val garage = ButtonConfig("g", "Garage", IconKind.GARAGE, "cover.g", blink = mapOf(Phase.OPEN to BlinkRule(5, out)))
    private val minute = 60_000L

    private fun data(button: ButtonConfig = garage) = AppData(widgets = mapOf(1 to WidgetConfig(listOf(button))), offline = false)
    private fun AppData.read(at: Long, vararg states: Pair<String, String>) = with(states.associate { (id, s) -> id to Reading(s, at) }, at)

    @Test fun holdsOnlyWhenTheStateIsKnown() {
        fun holds(condition: Condition, state: String?) = condition.holds(if (state == null) emptyMap() else mapOf("person.me" to state))
        assertEquals(true, holds(out, "not_home"))
        assertEquals(true, holds(out, "Work"))
        for (state in listOf("home", "unknown", "unavailable", null)) assertEquals(false, holds(out, state))
        assertEquals(true, holds(Condition("person.me", " work "), "Work"))
        assertEquals(false, holds(Condition("person.me", "", not = true), "Work"))
    }

    @Test fun waitStartsWhenEverythingIsTrue() {
        val open = data().read(0, "cover.g" to "open", "person.me" to "home")
        assertNull(blinkAt(garage, open))
        val left = open.read(60 * minute, "person.me" to "not_home")
        assertEquals(65 * minute, blinkAt(garage, left))
        assertNull(blinkAt(garage, left.read(62 * minute, "person.me" to "home")))
        assertNull(blinkAt(garage, left.read(62 * minute, "cover.g" to "closed")))
    }

    @Test fun goingFromOneZoneToAnotherIsStillBeingOut() {
        val left = data().read(0, "cover.g" to "open", "person.me" to "home").read(10 * minute, "person.me" to "not_home")
        val work = left.read(13 * minute, "person.me" to "Work")
        assertEquals(15 * minute, blinkAt(garage, work))
        // Coming back and leaving again does start over.
        val again = work.read(14 * minute, "person.me" to "home").read(20 * minute, "person.me" to "not_home")
        assertEquals(25 * minute, blinkAt(garage, again))
    }

    @Test fun eachStateHasItsOwnRule() {
        val alarm = ButtonConfig("a", "Alarm", IconKind.SHIELD, "alarm_control_panel.a", blink = mapOf(Phase.TRIGGERED to BlinkRule(), Phase.OPEN to BlinkRule(10, out)))
        val home = data(alarm).read(0, "alarm_control_panel.a" to "disarmed", "person.me" to "home")
        assertNull(blinkAt(alarm, home))
        assertEquals(minute, blinkAt(alarm, home.read(minute, "alarm_control_panel.a" to "triggered")))
        assertEquals(11 * minute, blinkAt(alarm, home.read(minute, "person.me" to "not_home")))
        assertNull(blinkAt(alarm, home.read(minute, "alarm_control_panel.a" to "armed_away", "person.me" to "not_home")))
    }

    @Test fun singleRuleOfOlderVersionsIsGivenToEachState() {
        fun old(entity: String) = Json.decodeFromString<ButtonConfig>(
            """{"id":"a","name":"a","icon":"SHIELD","entity":"$entity","blinkWhen":["TRIGGERED","OPEN"],"blinkAfter":10,"blinkIf":{"entity":"person.me","state":"home","not":true}}""",
        ).migrated()
        val rule = BlinkRule(10, out)
        assertEquals(mapOf(Phase.TRIGGERED to BlinkRule(), Phase.OPEN to rule), old("alarm_control_panel.a").blink)
        assertEquals(mapOf(Phase.TRIGGERED to rule, Phase.OPEN to rule), old("vacuum.a").blink)
        assertEquals(old("vacuum.a"), old("vacuum.a").migrated())
        assertEquals(emptySet<Phase>(), old("vacuum.a").blinkWhen)
    }

    @Test fun entityIsReadOnlyWhileItIsNeeded() {
        assertEquals(setOf("cover.g", "person.me"), data().watched)
        assertEquals(setOf("cover.g"), data(garage.copy(blink = emptyMap())).watched)
    }

    @Test fun conditionsSurviveBeingStored() {
        val json = Json { allowStructuredMapKeys = true }
        val left = data().read(minute, "cover.g" to "open", "person.me" to "not_home")
        assertEquals(left, json.decodeFromString<AppData>(json.encodeToString(left)))
    }

    @Test fun offersTheUsualStates() {
        val entities = listOf(
            Entity("zone.home", "Home", "1"), Entity("zone.work", "Work", "0"), Entity("zone.near", "Near home", "0", passive = true),
            Entity("person.me", "Me", "not_home"), Entity("select.mode", "Mode", "Eco"), Entity("sensor.t", "Temperature", "21.5"),
        )
        assertEquals(listOf("home", "not_home", "Work"), statesFor("person.me", entities))
        assertEquals(listOf("Eco"), statesFor("select.mode", entities))
        assertEquals(listOf("person.me", "select.mode"), entities.filter(::canBeCondition).map { it.id })
        assertEquals(out, conditionOn(entities[3]))
        assertEquals(Condition("light.a", "on"), conditionOn(Entity("light.a", "A", "off")))
        assertEquals(Condition("select.mode", "Eco"), conditionOn(entities[4]))
    }
}
