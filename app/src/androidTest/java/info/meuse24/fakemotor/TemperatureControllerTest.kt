package info.meuse24.fakemotor

import android.content.Context
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import info.meuse24.fakemotor.core.EngineControls
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.EngineTemperatures
import kotlinx.coroutines.MainScope
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Nutzt eigene Dateien und fragt weder Standort noch Wetterdienst. */
@RunWith(AndroidJUnit4::class)
class TemperatureControllerTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val old = EngineProfile.SportV8
    private val new = EngineProfile.VTwin
    private var controls = EngineControls(profile = old, ignitionOn = true)
    private var published = 0

    private fun store() = SettingsStore(context, PREFIX)

    private fun controller() = TemperatureController(
        context, MainScope(), store(), controls.profile,
        controls = { controls }, status = { AudioStatus(rpm = 4000f, load = 0.8f) }, position = { null },
        onPublished = { published++ },
    )

    private fun engines(controller: TemperatureController) =
        hidden(controller, "engines").get(controller) as EngineTemperatures

    private fun TemperatureController.pass(minutes: Int) =
        hidden(this, "advancedMillis").setLong(this, SystemClock.elapsedRealtime() - minutes * 60_000L)

    @Before
    @After
    fun deleteTestFiles() {
        context.getSharedPreferences(PREFIX + "settings", Context.MODE_PRIVATE).edit().clear().commit()
        context.deleteSharedPreferences(PREFIX + "settings")
    }

    /** Die Zeit vor dem Wechsel heizt den alten Motor, die danach den neuen. */
    @Test
    fun switchingHeatsTheEngineThatWasRunning() = onMain {
        store().saveWeather(10f)
        val controller = controller()
        controller.pass(minutes = 5)
        controller.advance()
        controls = controls.copy(profile = new)
        val warm = controller.celsius(old)
        assertTrue("alter Motor warm: $warm", warm > 40f)
        assertEquals("neuer Motor kalt", 10f, controller.celsius(new), 0.2f)
        assertTrue("neuer Motor klingt kälter", controller.coldness(new) > controller.coldness(old))

        controller.pass(minutes = 5)
        controller.advance()
        assertTrue("neuer Motor heizt", controller.celsius(new) > 40f)
        assertTrue("alter Motor kühlt ab", controller.celsius(old) < warm)
    }

    @Test
    fun weatherMovesColdEnginesAndIsSaved() = onMain {
        store().saveWeather(10f)
        controls = controls.copy(ignitionOn = false)
        val controller = controller()
        engines(controller)[old].restore(90f, 10f)
        controller.applyOutside(-5f)
        assertEquals(-5f, controller.outsideCelsius)
        assertEquals("warmer Motor bleibt warm", 90f, controller.celsius(old), 0.2f)
        assertEquals("kalter Motor folgt", -5f, controller.celsius(new), 0.2f)
        assertEquals("Oberfläche informiert", 1, published)

        val restarted = controller()
        assertEquals(-5f, restarted.outsideCelsius)
        assertEquals(90f, restarted.celsius(old), 0.5f)
        assertEquals(-5f, restarted.celsius(new), 0.2f)
    }

    private companion object {
        const val PREFIX = "test-heat-"
    }
}
