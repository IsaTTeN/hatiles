package io.github.isatten.hatiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class ModelTest {
    private fun button(icon: IconKind, entity: String, stateEntity: String? = null, service: String? = null, inverted: Boolean = false) =
        ButtonConfig("1", "x", icon, entity, stateEntity, service, inverted = inverted)

    @Test fun relayDrivingAGarageIsTurnedOnAndShowsNoStateOfItsOwn() {
        val b = button(IconKind.GARAGE, "switch.relay")
        assertEquals("turn_on", openCommand(b)?.service)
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

    @Test fun lockOpensOrClosesOnlyFromAKnownState() {
        val b = button(IconKind.PADLOCK, "lock.front")
        val unlatch = b.copy(service = "open")
        assertEquals(Command("lock.front", "unlock"), resolveCommand(b, Phase.CLOSED))
        assertEquals(Command("lock.front", "open"), resolveCommand(unlatch, Phase.CLOSED))
        assertEquals(Command("lock.front", "lock"), resolveCommand(unlatch, Phase.OPEN))
        for (phase in listOf(Phase.UNKNOWN, Phase.OPENING, Phase.CLOSING, Phase.NONE)) assertNull(resolveCommand(unlatch, phase))
    }

    @Test fun lockCanOpenAndCloseWithDifferentEntities() {
        val b = button(IconKind.PADLOCK, "button.unlatch").copy(closeEntity = "lock.front")
        assertEquals("lock.front", b.watched)
        assertEquals(Command("button.unlatch", "press"), resolveCommand(b, Phase.CLOSED))
        assertEquals(Command("lock.front", "lock"), resolveCommand(b, Phase.OPEN))
        val relays = button(IconKind.PADLOCK, "switch.open", "binary_sensor.door").copy(closeEntity = "switch.close")
        assertEquals(Command("switch.open", "turn_on"), resolveCommand(relays, Phase.CLOSED))
        assertEquals(Command("switch.close", "turn_on"), resolveCommand(relays, Phase.OPEN))
        assertEquals(Command("switch.close", "toggle"), closeCommand(relays.copy(closeService = "toggle")))
        // Another kind of icon has a single action.
        assertNull(closeCommand(relays.copy(icon = IconKind.DOOR)))
    }

    private val nuki = button(IconKind.SMART_LOCK, "lock.nuki").copy(doorEntity = "binary_sensor.door")
    private fun at(lock: String, door: String) = mapOf("lock.nuki" to lock, "binary_sensor.door" to door)

    @Test fun unlockedDoorIsNotAnOpenDoor() {
        assertEquals(setOf("lock.nuki", "binary_sensor.door"), nuki.sources)
        assertEquals(Phase.CLOSED, phaseOf(nuki, at("locked", "off"), false))
        assertEquals(Phase.UNLOCKED, phaseOf(nuki, at("unlocked", "off"), false))
        assertEquals(Phase.OPEN, phaseOf(nuki, at("unlocked", "on"), false))
        assertEquals(Phase.OPEN, phaseOf(nuki, at("locked", "on"), false))
        assertEquals(Phase.UNLOCKED, phaseOf(nuki.copy(doorInverted = true), at("unlocked", "on"), false))
        assertEquals(Phase.UNKNOWN, phaseOf(nuki, at("unlocked", "off"), true))
        // A dead sensor can not say that the door is closed.
        assertEquals(Phase.UNKNOWN, phaseOf(nuki, at("unlocked", "unavailable"), false))
        assertEquals(Phase.CLOSED, phaseOf(nuki, at("locked", "unavailable"), false))
        assertEquals(Phase.UNLOCKED, phaseOf(nuki.copy(doorEntity = null), at("unlocked", ""), false))
    }

    @Test fun doorLockOffersWhatMakesSense() {
        assertEquals(listOf(Phase.OPEN, Phase.UNLOCKED), choicesOf(nuki, at("locked", "off")))
        assertEquals(listOf(Phase.OPEN, Phase.CLOSED), choicesOf(nuki, at("unlocked", "off")))
        assertEquals(listOf(Phase.OPEN, Phase.UNLOCKED, Phase.CLOSED), choicesOf(nuki, at("jammed", "off")))
        assertEquals(listOf(Phase.UNLOCKED), choicesOf(nuki.copy(service = "unlock"), at("locked", "off")))
        assertEquals(Command("lock.nuki", "open"), commandTo(nuki, Phase.OPEN))
        assertEquals(Command("lock.nuki", "unlock"), commandTo(nuki, Phase.UNLOCKED))
        assertEquals(Command("lock.nuki", "lock"), commandTo(nuki, Phase.CLOSED))
        val pair = nuki.copy(entity = "button.unlatch", closeEntity = "lock.nuki")
        assertEquals(Command("button.unlatch", "press"), commandTo(pair, Phase.OPEN))
        assertEquals(Command("lock.nuki", "unlock"), commandTo(pair, Phase.UNLOCKED))
        // Something that only opens never pretends to lock.
        assertEquals(listOf(Phase.OPEN), choicesOf(pair.copy(closeEntity = null), emptyMap()))
    }

    @Test fun tapOnADoorLockDoesNotDependOnItsState() {
        for (phase in Phase.entries) {
            assertEquals(Command("lock.nuki", "lock"), resolveCommand(nuki, phase))
            assertEquals(Command("lock.nuki", "open"), resolveCommand(nuki.copy(tapOpens = true), phase))
        }
    }

    @Test fun keyIsNotTurnedWithTheDoorOpen() {
        val lock = closeCommand(nuki)!!
        assertEquals(true, wouldHitTheFrame(nuki, lock, at("unlocked", "on")))
        assertEquals(false, wouldHitTheFrame(nuki, lock, at("unlocked", "off")))
        assertEquals(false, wouldHitTheFrame(nuki, lock, at("unlocked", "unavailable")))
        assertEquals(false, wouldHitTheFrame(nuki, openCommand(nuki)!!, at("unlocked", "on")))
    }

    @Test fun borrowedIconFollowsTheState() {
        val door = ButtonConfig("a", "a", IconKind.DOOR, "cover.a", closedImage = referenceTo(IconKind.GARAGE))
        assertEquals(R.drawable.ic_garage_closed, drawableOf(door, Phase.CLOSED))
        assertEquals(R.drawable.ic_garage_open, drawableOf(door, Phase.OPEN))
        assertEquals(R.drawable.ic_garage_moving, drawableOf(door, Phase.OPENING))
        assertEquals(null, imageOf(door, Phase.CLOSED))
        val both = door.copy(openImage = referenceTo(IconKind.TV))
        assertEquals(R.drawable.ic_garage_closed, drawableOf(both, Phase.CLOSED))
        assertEquals(R.drawable.ic_tv_open, drawableOf(both, Phase.OPEN))
        // An uploaded picture still wins, and an icon that no longer exists falls back to the button's.
        assertEquals("x.png", imageOf(both.copy(openImage = "x.png"), Phase.OPEN))
        assertEquals(R.drawable.ic_door_closed, drawableOf(door.copy(closedImage = "icon:GONE"), Phase.CLOSED))
    }

    @Test fun borrowedIconNeverMakesAnUnlockedDoorLookOpen() {
        val lock = ButtonConfig("a", "a", IconKind.SMART_LOCK, "lock.a", closedImage = referenceTo(IconKind.DOOR_WOOD))
        assertEquals(R.drawable.ic_door_wood_closed, drawableOf(lock, Phase.UNLOCKED))
        assertEquals(R.drawable.ic_door_wood_open, drawableOf(lock, Phase.OPEN))
        val padlock = lock.copy(closedImage = referenceTo(IconKind.PADLOCK))
        assertEquals(R.drawable.ic_padlock_open, drawableOf(padlock, Phase.UNLOCKED))
        assertEquals(R.drawable.ic_door_open, drawableOf(padlock, Phase.OPEN))
    }

    @Test fun changingOneStateLeavesTheOthersAsTheyWere() {
        val states = listOf(Phase.CLOSED, Phase.UNLOCKED, Phase.OPEN)
        val pictures = listOf(null, "x.png", "icon:DOOR_WOOD", "icon:PADLOCK", "icon:GONE")
        // An icon that no longer exists is not a picture: it falls back to that of the button.
        fun shown(button: ButtonConfig, phase: Phase) = imageOf(button, phase)?.takeIf { it.endsWith(".png") } ?: drawableOf(button, phase)
        for (closed in pictures) for (open in pictures) for (unlocked in pictures) {
            val lock = ButtonConfig("a", "a", IconKind.SMART_LOCK, "lock.a", closedImage = closed, openImage = open, unlockedImage = unlocked)
            for (changed in states) for (picture in listOf(null, "y.png", "icon:WINDOW")) {
                val after = withPicture(lock, changed, picture)
                assertEquals(picture != null, hasOwnPicture(after, changed))
                for (other in states - changed) assertEquals("$lock $changed $picture", shown(lock, other), shown(after, other))
                if (picture == null) assertEquals(drawableOf(IconKind.SMART_LOCK, changed), shown(after, changed))
            }
        }
        val plain = ButtonConfig("a", "a", IconKind.DOOR, "cover.a")
        assertEquals(plain, withPicture(withPicture(plain, Phase.CLOSED, "x.png"), Phase.CLOSED, null))
        assertEquals(setOf("x.png"), listOf("x.png", null).mapNotNull { withPicture(plain, Phase.CLOSED, it).closedImage }.toSet())
    }

    @Test fun lockWindowOpensTheDoorTheUserChose() {
        val lock = ButtonConfig("a", "a", IconKind.SMART_LOCK, "lock.a")
        fun shown(button: ButtonConfig, phase: Phase) = forWindow(button).let { imageOf(it, phase) ?: drawableOf(it, phase) }
        val wood = referenceTo(IconKind.DOOR_WOOD)
        for (button in listOf(lock.copy(openImage = wood), lock.copy(closedImage = wood))) {
            assertEquals(R.drawable.ic_door_wood_open, shown(button, Phase.OPEN))
            assertEquals(R.drawable.ic_smartlock_open, shown(button, Phase.UNLOCKED))
            assertEquals(R.drawable.ic_smartlock_closed, shown(button, Phase.CLOSED))
        }
        assertEquals("x.png", shown(lock.copy(openImage = "x.png"), Phase.OPEN))
        assertEquals(R.drawable.ic_door_open, shown(lock.copy(closedImage = "x.png"), Phase.OPEN))
        assertEquals(R.drawable.ic_padlock_open, drawableOf(lock.copy(openImage = referenceTo(IconKind.PADLOCK)), Phase.OPEN))
    }

    @Test fun blinksOnlyAfterItsTimeInTheChosenState() {
        val garage = ButtonConfig("g", "g", IconKind.GARAGE, "cover.a", blink = mapOf(Phase.OPEN to BlinkRule(5)))
        val data = AppData(widgets = mapOf(1 to WidgetConfig(listOf(garage))), states = mapOf("cover.a" to "open"), since = mapOf("cover.a" to 1_000), offline = false)
        assertEquals(301_000L, blinkAt(garage, data))
        assertEquals(listOf(301_000L), blinkTimes(data))
        assertEquals(null, blinkAt(garage, data.copy(offline = true)))
        assertEquals(null, blinkAt(garage, data.copy(states = mapOf("cover.a" to "closed"))))
        assertEquals(null, blinkAt(garage.copy(blink = emptyMap()), data))
        assertEquals(emptyList<Phase>(), blinkChoices(ButtonConfig("b", "b", IconKind.DOOR, "button.a")))
    }

    @Test fun doorLockCountsFromTheChangeThatMatters() {
        val lock = ButtonConfig("n", "n", IconKind.SMART_LOCK, "lock.nuki", doorEntity = "binary_sensor.door", blink = mapOf(Phase.OPEN to BlinkRule(), Phase.UNLOCKED to BlinkRule()))
        val since = mapOf("lock.nuki" to 1_000L, "binary_sensor.door" to 9_000L)
        fun data(door: String) = AppData(states = at("unlocked", door), since = since, offline = false)
        assertEquals(9_000L, blinkAt(lock, data("off")))
        assertEquals(9_000L, blinkAt(lock, data("on")))
        assertEquals(1_000L, blinkAt(lock, data("on").copy(since = since + ("lock.nuki" to 20_000L) + ("binary_sensor.door" to 1_000L))))
    }

    @Test fun timeOfTheChangeIsKeptWhileTheStateIsTheSame() {
        val button = ButtonConfig("g", "g", IconKind.GARAGE, "cover.a")
        val empty = AppData(widgets = mapOf(1 to WidgetConfig(listOf(button))))
        val first = empty.with(mapOf("cover.a" to Reading("open"), "cover.other" to Reading("open")), 10)
        assertEquals(mapOf("cover.a" to 10L), first.since)
        assertEquals(10L, first.with(mapOf("cover.a" to Reading("open")), 20).since["cover.a"])
        assertEquals(20L, first.with(mapOf("cover.a" to Reading("closed")), 20).since["cover.a"])
        assertEquals(5L, first.with(mapOf("cover.a" to Reading("open", 5)), 20).since["cover.a"])
    }

    @Test fun arrivingIsAChangeThatHasJustHappened() {
        val helper = arrivalOf("input_boolean.near")
        val data = AppData(arrivals = listOf(helper, Arrival("person.me", "Near home")), states = mapOf("input_boolean.near" to "off", "person.me" to "not_home"))
        assertEquals(setOf("input_boolean.near", "person.me"), data.watched)
        fun arrival(id: String, state: String, since: Long? = null, from: AppData = data) = arrivalIn(from, mapOf(id to Reading(state, since)), 1_000_000)
        assertEquals(helper, arrival("input_boolean.near", "on"))
        assertEquals("person.me", arrival("person.me", "near home", 990_000)?.entity)
        assertEquals(null, arrival("person.me", "home"))
        assertEquals(null, arrival("input_boolean.near", "on", 100_000))
        assertEquals(null, arrival("input_boolean.near", "on", from = data.copy(states = mapOf("input_boolean.near" to "on"))))
        assertEquals(null, arrival("input_boolean.near", "on", from = data.copy(states = mapOf("input_boolean.near" to "unavailable"))))
        assertEquals(null, arrival("input_boolean.near", "on", from = data.copy(states = emptyMap())))
    }

    @Test fun defaultsPerDomain() {
        assertEquals("toggle", openCommand(button(IconKind.LIGHT, "light.a"))?.service)
        assertEquals("toggle", openCommand(button(IconKind.GARAGE, "cover.a"))?.service)
        assertEquals("press", openCommand(button(IconKind.DOOR, "button.a"))?.service)
        assertEquals("toggle", openCommand(button(IconKind.LIGHT, "light.a", service = "press"))?.service)
    }

    @Test fun televisionIsOnWhileItPlaysOrWaits() {
        val tv = button(IconKind.TV, "media_player.tv")
        for (state in listOf("on", "playing", "paused", "idle")) assertEquals(Phase.OPEN, phaseOf(tv, mapOf("media_player.tv" to state), false))
        for (state in listOf("off", "standby")) assertEquals(Phase.CLOSED, phaseOf(tv, mapOf("media_player.tv" to state), false))
        assertEquals("toggle", openCommand(tv)?.service)
    }

    @Test fun gridNeverExceedsItsRows() {
        for (perRow in ROW_SIZES) for (n in 1..perRow * ROWS) {
            val columns = columnsFor(n, perRow)
            assertTrue("$n in rows of $perRow", columns <= perRow && (n + columns - 1) / columns <= ROWS)
        }
        assertEquals(listOf(1, 2, 3, 2, 3), (1..5).map { columnsFor(it, 3) })
        assertEquals(listOf(1, 2, 3, 4, 4), (1..5).map { columnsFor(it, 4) })
    }

    @Test fun movingAButtonTakesAllItsSettings() {
        val a = button(IconKind.DOOR, "cover.a").copy(id = "a", name = "Door", openImage = "icon:GATE", blink = mapOf(Phase.OPEN to BlinkRule(5)))
        val b = a.copy(id = "b", name = "Other")
        val data = AppData(widgets = mapOf(1 to WidgetConfig(listOf(a, b), "One"), 2 to WidgetConfig(listOf(b), "Two", 4)))
        val moved = data.moveButton("a", 1, 2)
        assertEquals(mapOf(1 to WidgetConfig(listOf(b), "One"), 2 to WidgetConfig(listOf(b, a), "Two", 4)), moved.widgets)
        assertEquals(data.watched, moved.watched)
        // A copy of the same button keeps its place, and both can be told apart.
        val twice = data.moveButton("b", 1, 2).widgets.getValue(2).buttons
        assertEquals(listOf("Other", "Other"), twice.map { it.name })
        assertEquals(2, twice.map { it.id }.toSet().size)
        assertEquals(listOf(a), data.moveButton("a", 1, 3).widgets.getValue(3).buttons)
    }

    @Test fun buttonsAreNeverLostMovingThem() {
        val a = button(IconKind.DOOR, "cover.a").copy(id = "a")
        val full = WidgetConfig(List(9) { a.copy(id = "$it") })
        val data = AppData(widgets = mapOf(1 to WidgetConfig(listOf(a)), 2 to full))
        for (same in listOf(data.moveButton("a", 1, 2), data.moveButton("a", 1, 1), data.moveButton("x", 1, 3), data.moveButton("a", 5, 1))) assertEquals(data, same)
        val wider = data.copy(widgets = data.widgets + (2 to full.copy(perRow = 4)))
        assertEquals(10, wider.moveButton("a", 1, 2).widgets.getValue(2).buttons.size)
    }
}
