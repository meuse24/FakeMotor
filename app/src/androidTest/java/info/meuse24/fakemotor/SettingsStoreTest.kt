package info.meuse24.fakemotor

import info.meuse24.fakemotor.settings.SessionSettings
import info.meuse24.fakemotor.sprint.SprintManager
import info.meuse24.fakemotor.core.SprintReading
import info.meuse24.fakemotor.core.StartPhase
import info.meuse24.fakemotor.sprint.SprintStore
import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import info.meuse24.fakemotor.core.Obd
import info.meuse24.fakemotor.core.ObdBenchmark
import info.meuse24.fakemotor.core.ObdResult
import info.meuse24.fakemotor.core.ObdTiming
import info.meuse24.fakemotor.core.ObdTrial
import info.meuse24.fakemotor.core.DriveSettings
import info.meuse24.fakemotor.core.DriveStyle
import info.meuse24.fakemotor.core.EngineControls
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.SensorErrors
import info.meuse24.fakemotor.core.SoundParameter
import info.meuse24.fakemotor.core.SprintKey
import info.meuse24.fakemotor.core.Workshop
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Nutzt eigene Dateien; die Einstellungen der App bleiben unberührt. */
@RunWith(AndroidJUnit4::class)
class SettingsStoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** Jeder Aufruf liest neu, wie nach einem Neustart. */
    private fun store() = SettingsStore(context, PREFIX)
    private fun sprints() = SprintStore(context, PREFIX)

    @Before
    @After
    fun deleteTestFiles() {
        val names = listOf("settings", "tuning", "sprints") + EngineProfile.all.map { "tuning-${it.id}" }
        names.map { PREFIX + it }.forEach {
            // Wartet auf noch laufende Schreibvorgänge, sonst taucht die Datei danach wieder auf.
            context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit()
            context.deleteSharedPreferences(it)
        }
    }

    @Test fun repeatedFramesSaveOnceAndKeepPreviousGhostUntilRestart() {
        val controls = EngineControls(ignitionOn = true, settings = DriveSettings(sprintEnabled = true, sprintTarget = 20))
        val key = checkNotNull(controls.sprintKey)
        val records = sprints()
        records.save(key, IntArray(key.target + 1) { it * 3 })
        val manager = SprintManager(records, controls)
        val times = IntArray(key.target + 1) { it * 2 }
        val finish = SprintReading(key, times.last(), key.target, 0, times, controls.sprintRestart,
            StartPhase.DRIVING, 0, 15, emptyList())
        repeat(30) { manager.observe(finish.copy()) }
        assertEquals(2, manager.history(key).size)
        assertEquals(15, manager.history(key).first().reaction)
        assertEquals(key.target * 3, manager.best!!.last())
        val next = controls.copy(sprintRestart = controls.sprintRestart + 1)
        manager.onControlsChanged(controls, next)
        assertEquals(times.last(), manager.best!!.last())
        assertNull(manager.reading(next, finish))
        assertSame(finish, manager.reading(controls, finish))
        manager.observe(finish.copy(result = times.copyOf(), restart = next.sprintRestart))
        assertEquals(3, manager.history(key).size)
    }

    @Test fun selectingSprintPreservesGearPreferenceAndReleasesPedals() {
        val before = EngineControls(ignitionOn = true, pedal = 1f, brake = .5f,
            settings = DriveSettings(manualShift = false))
        val manager = SprintManager(sprints(), before)
        val active = manager.select(before, true)
        assertEquals(false, active.ignitionOn)
        assertEquals(0f, active.pedal)
        assertEquals(0f, active.brake)
        assertEquals(true, active.sprintActive)
        assertEquals(false, manager.select(active, false).settings.manualShift)
    }

    @Test fun transientControlsSkipPreferencesButVolumeSurvivesRestart() {
        val session = SessionSettings(store())
        val initial = session.initialControls()
        val prefs = context.getSharedPreferences(PREFIX + "settings", Context.MODE_PRIVATE)
        val moving = initial.copy(brake = .8f, pedal = .3f)
        session.persistChanges(initial, moving)
        assertEquals(false, prefs.contains("volume"))
        session.persistChanges(moving, moving.copy(volume = .37f))
        val restored = SessionSettings(store()).initialControls()
        assertEquals(.37f, restored.volume)
        assertEquals(0f, restored.brake)
        assertEquals(0f, restored.pedal)
    }

    @Test fun switchingAdapterTransportClearsCalibrationButTogglingKeepsIt() {
        val config = ObdConfig("00:11:22:33:44:55", true, true, Obd.testRequests(true), 12f, 210f)
        store().saveObd(config)
        val session = SessionSettings(store())
        session.changeObd(config.copy(enabled = false))
        assertEquals(12f, store().loadObd().pedalZero)
        session.changeObd(config.copy(ble = true))
        assertEquals(emptyList<Any>(), session.obdConfig.selected)
        assertEquals(0f, store().loadObd().pedalZero)
        assertEquals(255f, store().loadObd().pedalFull)
    }

    @Test fun cockpitTourIsOffAfterFinishingOrSkipping() {
        assertEquals(true, store().needsCockpitTour())
        store().finishCockpitTour()
        assertEquals(false, store().needsCockpitTour())
    }

    @Test fun adapterHistoryKeepsLegacySelectionUntilReset() {
        val ble = ObdConfig("00:11:22:33:44:55", true, true, Obd.testRequests(true), ble = true)
        val classic = ble.copy(ble = false)
        store().saveObd(ble)
        assertNull(store().adapterHistory().single().periodMs)
        store().recordAdapter(classic, 276)
        store().saveObd(classic)
        store().recordAdapter(classic, 275)
        assertEquals(listOf(275, null), store().adapterHistory().map { it.periodMs })
        store().saveObd(ObdConfig())
        store().clearAdapterHistory()
        assertEquals(emptyList<Any>(), store().adapterHistory())
    }

    @Test fun quickTestReplacesCalibrationAndKeepsSettingsOnFailure() {
        val address = "00:11:22:33:44:55"
        val pedal = Obd.testRequests(true).last()
        val previous = ObdConfig(address, true, true, listOf(pedal), 37f, 201f)
        store().saveObd(previous)
        val results = listOf(ObdResult(pedal, 21f, 40, ""))
        val failed = ObdTrial(true, results, null)
        failed.liveConfig(address)?.let(store()::saveObd)
        assertEquals(previous, store().loadObd())
        val timing = ObdTiming(pedal, 10, 10, 40f, 40f, lowest = 21f, highest = 22f)
        val successful = failed.copy(benchmark = ObdBenchmark(listOf(timing), 1f, false))
        store().saveObd(checkNotNull(successful.liveConfig(address)))
        assertEquals(previous.copy(pedalZero = 21f, pedalFull = 255f), store().loadObd())
        store().saveObd(checkNotNull(successful.liveConfig(address, ble = true)))
        assertEquals(previous.copy(pedalZero = 21f, pedalFull = 255f, ble = true), store().loadObd())
    }

    @Test fun oldBrakeResponseReturnsOnceAfter096Only() {
        val prefs = context.getSharedPreferences(PREFIX + "settings", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("brakeDefault096", true).putFloat("brakeThreshold", -1.2f).commit()
        assertEquals(-1.5f, store().loadControls().settings.brakeThreshold, 0f)
        prefs.edit().putFloat("brakeThreshold", -1.2f).commit()
        assertEquals(-1.2f, store().loadControls().settings.brakeThreshold, 0f)
        prefs.edit().putBoolean("brakeDefault096", true).putFloat("brakeThreshold", -2f).commit()
        assertEquals(-2f, store().loadControls().settings.brakeThreshold, 0f)
    }

    @Test
    fun legacyHeatOnlyGoesToLastProfile() {
        val prefs = context.getSharedPreferences(PREFIX + "settings", Context.MODE_PRIVATE)
        val selected = EngineProfile.SportV8
        prefs.edit().putString("profile", selected.id).putFloat("engineCelsius", 90f)
            .putFloat("outsideCelsius", 10f).putLong("temperatureMillis", System.currentTimeMillis()).commit()
        val loaded = store().loadTemperatures(store().loadControls().profile)
        assertEquals(90f, loaded[selected].celsius, .1f)
        assertEquals(10f, loaded[EngineProfile.ClassicV8].celsius, .1f)
        val restored = store().loadTemperatures(EngineProfile.ClassicV8)
        assertEquals(90f, restored[selected].celsius, .1f)
        assertEquals(10f, restored[EngineProfile.ClassicV8].celsius, .1f)
    }

    @Test
    fun allEnginesRetainHeatAndCoolIndependently() {
        store().saveWeather(10f)
        val engines = store().loadTemperatures(EngineProfile.Starship)
        for (profile in EngineProfile.all) {
            assertEquals(10f, engines[profile].celsius, .01f)
            engines[profile].restore(90f, 10f)
        }
        store().saveTemperatures(engines)
        context.getSharedPreferences(PREFIX + "settings", Context.MODE_PRIVATE).edit()
            .putLong("temperatureMillis", System.currentTimeMillis() - 32 * 60_000L).commit()
        val loaded = store().loadTemperatures(EngineProfile.DieselPickup)
        assertEquals(30f, loaded[EngineProfile.Starship].celsius, .1f)
        assertEquals(50f, loaded[EngineProfile.VTwin].celsius, .1f)
        assertEquals(EngineProfile.all.size, EngineProfile.all.map { loaded[it].celsius }.distinct().size)
    }

    @Test
    fun emptyStoreGivesDefaults() {
        val loaded = store().loadControls()
        assertEquals(EngineControls().copy(tuning = loaded.tuning), loaded)
        SoundParameter.entries.forEach { assertEquals(1f, loaded.tuning[it], 0f) }
        assertEquals(OutputChoice.SPEAKER, store().loadOutput())
        assertEquals("Titelsong ab Werk an", true, store().loadThemeSong())
        assertEquals("Aufzeichnung ab Werk aus", false, store().loadRecordDrives())
        assertEquals(SpeedUnit.KMH, store().loadSpeedUnit())
        assertEquals(TemperatureUnit.CELSIUS, store().loadTemperatureUnit())
        assertNull(store().loadWeather())
    }

    @Test
    fun sprintUnitsKeepSeparateTargetsAndRecords() {
        val metric = EngineControls(settings = DriveSettings(sprintTarget = 100, sprintLights = true))
        store().save(metric, OutputChoice.SPEAKER)
        assertEquals(100, store().loadSprintTarget(SpeedUnit.MPH))
        val imperial = metric.copy(settings = metric.settings.copy(speedUnit = SpeedUnit.MPH, sprintTarget = 65))
        store().save(imperial, OutputChoice.SPEAKER)
        assertEquals(65, store().loadControls().settings.sprintTarget)
        assertEquals(100, store().loadSprintTarget(SpeedUnit.KMH))

        val kmh = metric.configuredSprint()
        val mph = kmh.copy(unit = SpeedUnit.MPH)
        sprints().save(kmh, IntArray(101) { it * 5 })
        assertNull(sprints().best(mph))
        sprints().save(mph, IntArray(101) { it * 9 })
        assertEquals(500, sprints().history(kmh).single().ticks)
        assertEquals(900, sprints().history(mph).single().ticks)
        assertEquals(mapOf(kmh to 500, mph to 900), sprints().rankings())
    }

    @Test
    fun sprintRecordsSurvivePowerChanges() {
        val controls = EngineControls(settings = DriveSettings(manualShift = true, sprintEnabled = true, sprintTarget = 100))
        val stock = controls.sprintKey!!
        val tuned = stock.copy(ps = 600f)
        store().save(controls, OutputChoice.SPEAKER)
        assertNull(store().loadControls().sprintKey)
        assertEquals(stock, store().loadControls().configuredSprint())
        sprints().save(stock, IntArray(101) { it * 5 })
        assertNull(sprints().best(tuned))
        sprints().save(tuned, IntArray(101) { it * 3 })
        sprints().save(stock, IntArray(101) { it * 6 })
        assertEquals(500, sprints().best(stock)!!.last())
        assertEquals(300, sprints().best(tuned)!!.last())
    }

    @Test
    fun legacyAndLightsKeepSeparateTopTen() {
        // Beide Startarten unabhängig vom Standard der aktuellen Version aufbauen.
        val key = EngineControls().configuredSprint().copy(lights = false)
        val lights = key.copy(lights = true)
        val prefs = context.getSharedPreferences(PREFIX + "sprints", Context.MODE_PRIVATE)
        fun times(scale: Int) = IntArray(key.target + 1) { it * scale }
        prefs.edit().putString(key.storageKey, times(5).joinToString(",")).commit()
        assertEquals(0L, sprints().history(key).single().date)
        for (scale in 20 downTo 6) sprints().save(key, times(scale))
        sprints().save(lights, times(4), 26)
        assertEquals((5..14).map { it * key.target }, sprints().history(key).map { it.ticks })
        assertEquals(26, sprints().history(lights).single().reaction)
        assertEquals(mapOf(key to 750, lights to 600), sprints().rankings())
    }

    @Test
    fun everySettingSurvivesRestart() {
        val changed = EngineControls(
            profile = EngineProfile.SportV8,
            volume = 0.3f,
            soundDelaySeconds = 0.2f,
            settings = DriveSettings(
                speedUnit = SpeedUnit.MPH,
                style = DriveStyle.SPORT, manualShift = true, powerPs = 750f, shiftStrength = 0.9f,
                shiftSound = 1.4f, response = 0.1f, brakeThreshold = -2.5f,
                sensorErrors = SensorErrors(1.5f, 1.2f, 0.7f, gpsEnabled = false),
            ),
        )
        store().save(changed, OutputChoice.WIRED)
        store().saveThemeSong(false)
        store().saveRecordDrives(true)
        store().saveTemperatureUnit(TemperatureUnit.FAHRENHEIT)
        store().saveWeather(-3.5f)
        val loaded = store().loadControls()
        assertEquals(changed.copy(tuning = loaded.tuning), loaded)
        assertEquals(OutputChoice.WIRED, store().loadOutput())
        assertEquals(false, store().loadThemeSong())
        assertEquals(true, store().loadRecordDrives())
        assertEquals("14.0 mph", SpeedUnit.MPH.precise(6.2586f).replace(',', '.'))
        assertEquals(SpeedUnit.MPH, store().loadSpeedUnit())
        assertEquals("−4 °F", store().loadTemperatureUnit().text(-20f))
        assertEquals(-3.5f, store().loadWeather())
    }

    /** Je Motor ein eigener Wert zwischen 0 und 2, nie der Standardwert 1. */
    private fun bass(index: Int) = 0.4f + index * 0.25f

    @Test
    fun powerAndTuningBelongToOneEngine() {
        val sport = EngineProfile.SportV8
        val diesel = EngineProfile.DieselPickup
        store().save(EngineControls(sport, settings = DriveSettings(powerPs = 900f)), OutputChoice.SPEAKER)
        EngineProfile.all.forEachIndexed { i, profile ->
            store().saveTuning(profile, SoundParameter.BASS, bass(i))
        }
        assertEquals(900f, store().loadPower(sport))
        assertNull(store().loadPower(diesel))
        EngineProfile.all.forEachIndexed { i, profile ->
            assertEquals(bass(i), store().loadTuning(profile)[SoundParameter.BASS], 0f)
        }

        store().resetTuning(sport)
        assertEquals(1f, store().loadTuning(sport)[SoundParameter.BASS], 0f)
        assertEquals(bass(2), store().loadTuning(diesel)[SoundParameter.BASS], 0f)
        store().resetPower()
        assertNull(store().loadPower(sport))
        assertSame("Motorwahl bleibt", sport, store().loadControls().profile)
    }

    @Test
    fun workshopAndSprintHistorySurviveRestart() {
        val profile = EngineProfile.Tracer9
        val setup = Workshop.Stage3
        val controls = EngineControls(profile, settings = DriveSettings(workshop = setup, sprintLights = true))
        store().save(controls, OutputChoice.SPEAKER)
        assertEquals(setup, store().loadControls().settings.workshop)
        assertEquals(Workshop.Stock, store().loadWorkshop(EngineProfile.VTwin))
        val key = controls.configuredSprint()
        sprints().save(key, IntArray(key.target + 1) { it * 5 })
        assertEquals(key.target * 5, sprints().rankings()[key])
        assertNull(sprints().best(key.copy(workshop = Workshop.Stock)))
        store().resetPower()
        assertEquals(Workshop.Stock, store().loadWorkshop(profile))
    }

    @Test
    fun oldPresetsMigrateAndSinglePartsKeepTheirPower() {
        val profile = EngineProfile.Tracer9
        val prefs = context.getSharedPreferences(PREFIX + "settings", Context.MODE_PRIVATE)
        val key = "workshop-${profile.id}"
        prefs.edit().putString("profile", profile.id).putString(key, "33333").commit()
        assertEquals(Workshop.Stage3, store().loadControls().settings.workshop)
        assertNull(store().loadPower(profile))
        prefs.edit().putString(key, "31203").commit()
        val migrated = store().loadControls()
        assertEquals(Workshop.Stock, migrated.settings.workshop)
        assertEquals(135f, migrated.powerPs, 0f)
        store().save(migrated.copy(settings = DriveSettings(workshop = Workshop.Stage2)), OutputChoice.SPEAKER)
        assertNull(store().loadPower(profile))
        assertEquals(135f, store().customPower(profile), 0f)
        prefs.edit().putString(key, "11100").putFloat("power-${profile.id}", 450f).commit()
        assertEquals(Workshop.Stock, store().loadControls().settings.workshop)
        assertEquals(450f, store().loadControls().powerPs, 0f)
    }

    @Test
    fun legacyWorkshopTimesAreReadOnlyAndNeverBecomeStageGhosts() {
        val prefs = context.getSharedPreferences(PREFIX + "sprints", Context.MODE_PRIVATE)
        val id = "v1-tracer-9-gt-plus-139.0-100-mph-w33333-lights"
        prefs.edit().putString(id, IntArray(101) { it * 5 }.joinToString(",")).commit()
        val key = SprintKey(EngineProfile.Tracer9, 139f, 100, true, SpeedUnit.MPH, Workshop.Stage3)
        assertNull(sprints().best(key))
        assertEquals(500, sprints().archived().single().ticks)
        sprints().save(key, IntArray(101) { it * 6 })
        assertEquals(mapOf(key to 600), sprints().rankings())
        assertEquals(id, sprints().archived().single().id)
    }

    private companion object {
        const val PREFIX = "test-"
    }
}
