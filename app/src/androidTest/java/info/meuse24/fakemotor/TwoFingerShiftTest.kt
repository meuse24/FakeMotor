package info.meuse24.fakemotor

import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.graphics.PointF
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.MotionEvent.PointerCoords
import android.view.MotionEvent.PointerProperties
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import info.meuse24.fakemotor.core.DriveMode
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.StartPhase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Ein Finger hält das Gas, ein zweiter schaltet. Vorhandene Einstellungen werden wiederhergestellt. */
@RunWith(AndroidJUnit4::class)
class TwoFingerShiftTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val automation: UiAutomation = instrumentation.uiAutomation
    private val context = instrumentation.targetContext
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val powerKey = "power-${EngineProfile.ClassicV8.id}"
    private val manualBefore =
        if (prefs.contains("manualShift")) prefs.getBoolean("manualShift", false) else null
    private val tourBefore = prefs.all["cockpitTourSeen"] as? Boolean
    private val profileBefore = prefs.getString("profile", null)
    private val powerBefore = if (prefs.contains(powerKey)) prefs.getFloat(powerKey, 0f) else null

    @Before
    fun launch() {
        // Ein schwacher Motor wäre für den 3. Gang zu langsam, der Abwürgeschutz schaltet dann zurück.
        prefs.edit().remove(powerKey).putBoolean("cockpitTourSeen", true).commit()
        // Der Motor kann schon aus einem früheren Test geladen sein.
        instrumentation.runOnMainSync {
            val model = (context.applicationContext as FakeMotorApplication).model
            model.selectProfile(EngineProfile.ClassicV8)
            model.change { it.copy(mode = DriveMode.DRIVE, settings = it.settings.copy(manualShift = true)) }
        }
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
        await("Cockpit hat keinen Fensterfokus") {
            var focused = false
            onMain { focused = openActivities().any { it is MainActivity && it.hasWindowFocus() } }
            focused
        }
        checkNotNull(find(text(R.string.engine_start), 15_000)) { "Cockpit nach Splash nicht bereit" }
    }

    private fun startReady() {
        tap(checkNotNull(find(text(R.string.engine_start))) { "Starttaste fehlt" })
        await("Motor erreicht Leerlauf nicht") {
            model.status.playing && model.status.rpm >= EngineProfile.ClassicV8.idleRpm * .9f
        }
    }

    @After
    fun restore() {
        find(text(R.string.engine_stop), 500)?.let { tap(it) }
        SystemClock.sleep(300) // Das Stoppen speichert noch.
        val edit = prefs.edit().putString("profile", profileBefore)
        if (tourBefore == null) edit.remove("cockpitTourSeen") else edit.putBoolean("cockpitTourSeen", tourBefore)
        if (powerBefore == null) edit.remove(powerKey) else edit.putFloat(powerKey, powerBefore)
        if (manualBefore == null) edit.remove("manualShift") else edit.putBoolean("manualShift", manualBefore)
        edit.commit()
    }

    @Test
    fun startsInNeutralAndReturnsToNeutral() {
        startReady()
        assertTrue(find(context.getString(R.string.value_gear, "N")) != null)
        tap(find(text(R.string.shift_up))!!)
        assertTrue(find("− N") != null)
        tap(find(text(R.string.shift_down))!!)
        assertTrue(find(context.getString(R.string.value_gear, "N")) != null)
        tap(find(text(R.string.shift_up))!!)
        assertTrue(find(context.getString(R.string.value_gear, "1")) != null)
    }

    @Test
    fun sprintStopsEngineAndPlaysMusicUntilRestart() {
        val previous = model.themeSong
        val song = hidden(model, "song").get(model)!!
        fun musicMatches(playing: Boolean): Boolean {
            var matches = false
            onMain {
                val player = hidden(song, "player").get(song) as? android.media.MediaPlayer
                matches = player != null && player.isLooping && player.isPlaying == playing &&
                    hidden(song, "track").getInt(song) == R.raw.sprint_song
            }
            return matches
        }
        try {
            onMain { model.changeThemeSong(true) }
            tap(find(text(R.string.engine_start))!!)
            await("Motor läuft") { model.status.rpm > 300f }
            tap(find(text(R.string.main_menu))!!)
            tap(find(text(R.string.sprint_tab))!!)
            await("Sprint stoppt den Motor") { model.controls.sprintActive && !model.controls.ignitionOn && !model.status.playing }
            await("Menümusik") { musicMatches(true) }
            onMain {
                val player = hidden(song, "player").get(song) as android.media.MediaPlayer
                assertTrue("Sprint-Song statt Titelsong", player.duration in 59_000..65_000)
                player.seekTo(player.duration - 1500L, android.media.MediaPlayer.SEEK_CLOSEST)
            }
            fun position(): Int {
                var value = -1
                onMain {
                    val player = hidden(song, "player").get(song) as android.media.MediaPlayer
                    if (player.isPlaying) value = player.currentPosition
                }
                return value
            }
            await("Sprint-Song vor dem Loop-Ende") { position() > 55_000 }
            await("Sprint-Song läuft in Schleife") { position() in 1..4000 }
            tap(find(text(R.string.engine_start))!!)
            await("Musik endet beim Motorstart") { model.status.rpm > 300f && musicMatches(false) }
            tap(find(text(R.string.sprint_exit))!!)
            await("Beim Verlassen läuft der Motor weiter") { !model.controls.sprintActive && model.controls.ignitionOn }
        } finally {
            onMain {
                model.selectSprint(false)
                model.changeThemeSong(previous)
            }
        }
    }

    @Test
    fun lightsRejectEarlyShiftAndMeasureReaction() {
        val model = (context.applicationContext as FakeMotorApplication).model
        val before = model.controls.settings
        try {
            instrumentation.runOnMainSync {
                model.changeSettings { before.copy(sprintEnabled = true, sprintLights = true) }
            }
            startReady()
            val up = checkNotNull(find(text(R.string.shift_up))) { "Schaltwippe fehlt" }
            tap(find(text(R.string.lights_start))!!)
            await("Rotphase fehlt") { model.sprintReading?.phase == StartPhase.COUNTDOWN }
            tap(up)
            assertTrue(find(text(R.string.false_start)) != null)
            tap(find(text(R.string.sprint_retry))!!)
            tap(find(text(R.string.lights_start))!!)
            assertTrue(find(text(R.string.go_now)) != null)
            tap(find(text(R.string.shift_up))!!)
            await("Reaktion und erster Gang fehlen") {
                model.sprintReading?.reaction != null && model.status.drive?.gear == 1
            }
            instrumentation.runOnMainSync {
                assertTrue(model.sprintReading!!.reaction!! > 0)
                assertEquals(1, model.status.drive?.gear)
            }
        } finally {
            instrumentation.runOnMainSync { model.changeSettings { before } }
        }
    }

    @Test
    fun sprintStartsFinishesAndResets() = runSprint(SpeedUnit.KMH)

    @Test
    fun mphSprintStartsFinishesAndResets() = runSprint(SpeedUnit.MPH)

    private fun runSprint(unit: SpeedUnit) {
        val model = (context.applicationContext as FakeMotorApplication).model
        val before = model.controls.settings
        val records = context.getSharedPreferences("sprints", Context.MODE_PRIVATE)
        val savedTarget = SettingsStore(context).loadSprintTarget(unit)
        val setup = before.copy(
            manualShift = false, sprintEnabled = false, speedUnit = unit, sprintTarget = 20, sprintLights = false,
        )
        val key = model.controls.copy(settings = setup).configuredSprint().storageKey
        val previous = records.getString(key, null)
        val history = records.getString("top-$key", null)
        try {
            instrumentation.runOnMainSync {
                model.changeSpeedUnit(unit)
                assertEquals(savedTarget, model.controls.settings.sprintTarget)
                model.changeSettings { setup }
            }
            tap(find(text(R.string.main_menu))!!)
            tap(find(text(R.string.sprint_tab))!!)
            SystemClock.sleep(350)
            tap(find("0–20 ${unit.symbol}", prefix = true)!!)
            tap(find(text(android.R.string.ok))!!)
            startReady()
            tap(find(text(R.string.shift_up))!!)
            SystemClock.sleep(500)
            instrumentation.runOnMainSync {
                assertTrue(model.sprintLocked)
                model.changeSpeedUnit(if (unit == SpeedUnit.MPH) SpeedUnit.KMH else SpeedUnit.MPH)
                model.changeSettings { it.copy(powerPs = 700f) }
                assertEquals(setup.copy(sprintEnabled = true), model.controls.settings)
                assertTrue(model.controls.driveSettings.manualShift)
            }
            val gas = find(text(R.string.pedal_gas))!!.let { PointF(it.exactCenterX(), it.top + it.height() * .1f) }
            val start = SystemClock.uptimeMillis()
            send(start, MotionEvent.ACTION_DOWN, gas)
            try {
                await("Sprintziel nicht erreicht") { model.sprintReading?.result != null }
            } finally {
                send(start, MotionEvent.ACTION_UP, gas)
            }
            // Das Ergebnis muss nach dem Loslassen auch während des Feuerwerks stehen bleiben.
            SystemClock.sleep(1500)
            assertTrue(model.sprintReading?.result != null)
            tap(find(text(R.string.board))!!)
            assertTrue(find("0–20 ${unit.symbol}", prefix = true) != null)
            tap(find(text(android.R.string.cancel))!!)
            tap(find(text(R.string.sprint_analysis))!!)
            tap(find(text(android.R.string.ok))!!)
            tap(find(text(R.string.sprint_again))!!)
            SystemClock.sleep(500)
            instrumentation.runOnMainSync {
                assertEquals(0, model.sprintReading?.ticks)
                assertEquals(0, model.status.drive?.gear)
                assertTrue(model.sprintBest != null)
            }
            tap(find(text(R.string.sprint_exit))!!)
            assertTrue(find(text(R.string.main_menu)) != null)
            instrumentation.runOnMainSync {
                assertEquals(setup, model.controls.settings)
                if (before.speedUnit != unit) {
                    model.changeSpeedUnit(before.speedUnit)
                    assertEquals(before.sprintTarget, model.controls.settings.sprintTarget)
                    model.changeSpeedUnit(unit)
                    assertEquals(20, model.controls.settings.sprintTarget)
                }
            }
        } finally {
            instrumentation.runOnMainSync {
                model.changeSettings { setup.copy(sprintTarget = savedTarget) }
                model.changeSettings { before }
            }
            records.edit().putString(key, previous).putString("top-$key", history).commit()
        }
    }

    @Test
    fun cockpitControlsHaveSeparateTouchTargets() {
        val minimum = (48 * context.resources.displayMetrics.density).toInt()
        val targets = listOf(
            R.string.engine_start, R.string.pedal_brake, R.string.pedal_gas,
            R.string.shift_up, R.string.shift_down,
        ).map { id ->
            val label = text(id)
            val bounds = checkNotNull(find(label, touchTarget = true)) { "$label fehlt" }
            assertTrue("$label zu klein: $bounds", bounds.width() >= minimum && bounds.height() >= minimum)
            label to bounds
        }
        val bounds = targets.toMap()
        val brake = bounds.getValue(text(R.string.pedal_brake))
        val gas = bounds.getValue(text(R.string.pedal_gas))
        assertTrue("Gas rechts von Bremse", brake.right <= gas.left)
        for (shift in listOf(R.string.shift_up, R.string.shift_down)) {
            assertTrue("Schaltwippe links", bounds.getValue(text(shift)).right <= brake.left)
        }
        for ((index, target) in targets.withIndex()) {
            for (other in targets.drop(index + 1)) {
                assertTrue("$target überlappt $other", !Rect.intersects(target.second, other.second))
            }
        }
    }

    @Test
    fun pressureFollowsEachMetalPlate() {
        tap(find(text(R.string.engine_start))!!)
        val model = (context.applicationContext as FakeMotorApplication).model
        val header = (30 * context.resources.displayMetrics.density + .5f).toInt()
        for (gas in listOf(false, true)) {
            val bounds = find(text(if (gas) R.string.pedal_gas else R.string.pedal_brake))!!
            val area = bounds.height() - header
            val bottom = bounds.bottom - area * .08f
            val height = area * if (gas) .84f else .62f
            val point = PointF(bounds.exactCenterX(), bottom)
            val start = SystemClock.uptimeMillis()
            send(start, MotionEvent.ACTION_DOWN, point)
            try {
                // Richtungswechsel ohne Pause decken extrapolierte Zwischenwerte auf.
                for ((position, value) in listOf(
                    0f to 0f, .45f to .5f, .9f to 1f, .95f to 1f, 1f to 1f,
                    .225f to .25f, .675f to .75f, .45f to .5f,
                )) {
                    point.y = bottom - height * position
                    send(start, MotionEvent.ACTION_MOVE, point)
                    // Das animierte Cockpit hat nicht zwingend einen Leerlauf der UI-Queue.
                    var actual = Float.NaN
                    await("Pedal erreicht $value nicht") {
                        onMain { actual = if (gas) model.controls.pedal else model.controls.brake }
                        kotlin.math.abs(actual - value) <= .01f
                    }
                    assertEquals("Pedal bei $value", value, actual, .01f)
                }
            } finally {
                send(start, MotionEvent.ACTION_UP, point)
            }
            await("Pedal nach Loslassen nicht auf null") {
                (if (gas) model.controls.pedal else model.controls.brake) == 0f
            }
        }
    }

    @Test
    fun shiftsWhileGasIsHeld() {
        startReady()
        tap(find(text(R.string.shift_up))!!)
        assertTrue(find(context.getString(R.string.value_gear, "1")) != null)
        val pedal = text(R.string.pedal_gas)
        val gas = find(pedal)!!.let { PointF(it.exactCenterX(), it.top + it.height() * 0.1f) }
        val up = find(text(R.string.shift_up))!!.let { PointF(it.exactCenterX(), it.exactCenterY()) }

        val start = SystemClock.uptimeMillis()
        send(start, MotionEvent.ACTION_DOWN, gas)
        SystemClock.sleep(3000)
        repeat(2) {
            send(start, MotionEvent.ACTION_POINTER_DOWN or SECOND, gas, up)
            SystemClock.sleep(60)
            send(start, MotionEvent.ACTION_POINTER_UP or SECOND, gas, up)
            SystemClock.sleep(500)
        }
        // Bei losgelassenem Pedal zeigt es keine Prozentzahl.
        val gasHeld = find("$pedal\n100 %", 1000, prefix = true) != null
        val gear = find(context.getString(R.string.value_gear, 3), 1000)
        send(start, MotionEvent.ACTION_UP, gas)

        assertTrue("Gas blieb gehalten", gasHeld)
        assertTrue("3. Gang nach zweimal Hochschalten", gear != null)
        assertEquals("Pedal federt zurück", true, find("$pedal\n▲", 1000, prefix = true) != null)
    }

    private fun text(id: Int) = context.getString(id)

    private fun tap(target: Rect) {
        val point = PointF(target.exactCenterX(), target.exactCenterY())
        val start = SystemClock.uptimeMillis()
        send(start, MotionEvent.ACTION_DOWN, point)
        SystemClock.sleep(50)
        send(start, MotionEvent.ACTION_UP, point)
    }

    private fun send(start: Long, action: Int, vararg points: PointF) {
        val properties = Array(points.size) { i ->
            PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER }
        }
        val coordinates = Array(points.size) { i ->
            PointerCoords().apply { x = points[i].x; y = points[i].y; pressure = 1f; size = 1f }
        }
        val event = MotionEvent.obtain(
            start, SystemClock.uptimeMillis(), action, points.size, properties, coordinates,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0,
        )
        try {
            assertTrue("Touch $action an ${points.toList()} abgewiesen", automation.injectInputEvent(event, true))
        } finally {
            event.recycle()
        }
    }

    private fun find(
        label: String, timeoutMillis: Long = 8000, prefix: Boolean = false, touchTarget: Boolean = false,
    ): Rect? {
        val end = SystemClock.uptimeMillis() + timeoutMillis
        do {
            automation.rootInActiveWindow?.let { search(it, label, prefix) }?.let { node ->
                // Material-Buttons melden die Beschriftung als eigenes Kind.
                var target = node
                if (touchTarget) {
                    while (!target.isClickable && target.isEnabled) {
                        target = checkNotNull(target.parent) { "Keine Tippfläche für $label" }
                    }
                }
                return Rect().also(target::getBoundsInScreen)
            }
            SystemClock.sleep(100)
        } while (SystemClock.uptimeMillis() < end)
        return null
    }

    private fun search(node: AccessibilityNodeInfo, label: String, prefix: Boolean): AccessibilityNodeInfo? {
        fun matches(value: CharSequence?) =
            value != null && if (prefix) value.startsWith(label) else value.toString() == label
        // Der Zwischenspeicher bekommt geänderte Beschreibungen nicht zuverlässig mit.
        node.refresh()
        if (matches(node.contentDescription) || matches(node.text)) {
            return node
        }
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { search(it, label, prefix) }?.let { return it }
        }
        return null
    }

    private companion object {
        const val SECOND = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
    }
}
