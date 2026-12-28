package info.meuse24.fakemotor

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import info.meuse24.fakemotor.core.DriveSettings
import info.meuse24.fakemotor.core.DriveStyle
import info.meuse24.fakemotor.core.EngineControls
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.SensorErrors
import info.meuse24.fakemotor.core.SoundParameter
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
    fun sprintRecordsSurvivePowerChanges() {
        val controls = EngineControls(settings = DriveSettings(manualShift = true, sprintEnabled = true, sprintTarget = 100))
        val stock = controls.sprintKey!!
        val tuned = stock.copy(ps = 600f)
        store().save(controls, OutputChoice.SPEAKER)
        assertEquals(stock, store().loadControls().sprintKey)
        store().saveSprint(stock, IntArray(101) { it * 5 })
        assertNull(store().best(tuned))
        store().saveSprint(tuned, IntArray(101) { it * 3 })
        store().saveSprint(stock, IntArray(101) { it * 6 })
        assertEquals(500, store().best(stock)!!.last())
        assertEquals(300, store().best(tuned)!!.last())
    }

    @Test
    fun everySettingSurvivesRestart() {
        val changed = EngineControls(
            profile = EngineProfile.SportV8,
            volume = 0.3f,
            soundDelaySeconds = 0.2f,
            settings = DriveSettings(
                style = DriveStyle.SPORT, manualShift = true, powerPs = 750f, shiftStrength = 0.9f,
                shiftSound = 1.4f, response = 0.1f, brakeThreshold = -2.5f,
                sensorErrors = SensorErrors(1.5f, 1.2f, 0.7f, gpsEnabled = false),
            ),
        )
        store().save(changed, OutputChoice.WIRED)
        store().saveThemeSong(false)
        store().saveRecordDrives(true)
        store().saveSpeedUnit(SpeedUnit.MPH)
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

    private companion object {
        const val PREFIX = "test-"
    }
}
