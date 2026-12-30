package info.meuse24.fakemotor

import android.app.KeyguardManager
import android.os.PowerManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeFalse
import info.meuse24.fakemotor.core.DriveMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Bedient die App am Handy, ohne Auto. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @Before
    fun open() {
        grantPermissions()
        openApp()
        onMain { model.change { it.copy(mode = DriveMode.DRIVE) } }
    }

    @After
    fun close() {
        onMain { model.stopEngine() }
        closeApp()
    }

    /** Die Sprachsuche öffnet die App noch einmal, während der Motor läuft. */
    @Test
    fun secondLaunchKeepsEngineRunning() {
        start()
        openApp("android.media.action.MEDIA_PLAY_FROM_SEARCH")
        Thread.sleep(2000)
        assertEquals("nur ein Fenster", 1, openActivities().size)
        assertTrue("Motor läuft weiter", model.controls.ignitionOn)
    }

    @Test
    fun startsAgainAfterAudioError() {
        awaitSilence()
        onMain {
            failAudio()
            model.refreshStatus()
            assertEquals("Test", model.status.error)
            model.change { it.copy(ignitionOn = true) }
            // Das nächste Bild kommt oft, bevor der neue Ton läuft.
            model.refreshStatus()
            assertTrue("Motor bleibt an", model.controls.ignitionOn)
        }
        await("läuft") { model.status.playing && model.status.error == null }
    }

    /** Der Ton bricht mitten im Lauf ab. */
    @Test
    fun audioErrorStopsEngineAndClearsReadout() {
        start()
        await("dreht") { model.status.rpm > 300f }
        onMain {
            failAudio()
            model.refreshStatus()
            assertFalse("Motor aus", model.controls.ignitionOn)
            assertEquals("Drehzahlmesser steht auf null", 0f, model.status.rpm, 0f)
        }
    }

    /** Nur auf einem Testgerät ohne PIN: Die Anzeige tatsächlich schlafen legen und wieder wecken. */
    @Test
    fun engineKeepsStreamingWithDisplayOff() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assumeFalse(context.getSystemService(KeyguardManager::class.java).isDeviceSecure)
        val power = context.getSystemService(PowerManager::class.java)
        val audio = hidden(model, "audio").get(model)!!
        val status = hidden(audio, "trackStatus")
        fun shell(command: String) {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(
                instrumentation.uiAutomation.executeShellCommand(command),
            ).use { it.readBytes() }
        }
        val original = model.controls
        try {
            for ((mode, sprint) in listOf(
                DriveMode.DRIVE to false, DriveMode.DRIVE to true,
                DriveMode.MANUAL to false, DriveMode.REAL to false,
            )) {
                onMain {
                    model.change { it.copy(mode = mode, scenario = null, settings = it.settings.copy(sprintEnabled = sprint)) }
                }
                start()
                await("Wiedergabedienst") { DriveService.isRunning }
                try {
                    shell("input keyevent KEYCODE_SLEEP")
                    await("Bildschirm aus") { !power.isInteractive && !hidden(model, "foreground").getBoolean(model) }
                    repeat(3) {
                        val before = status.get(audio)
                        Thread.sleep(1100)
                        val current = status.get(audio) as AudioStatus
                        assertFalse(power.isInteractive)
                        assertTrue("Audioblöcke in $mode, Sprint=$sprint", current !== before && current.playing)
                        assertTrue("Medienwiedergabe in $mode", songPlays() && DriveService.isRunning)
                    }
                } finally {
                    shell("input keyevent KEYCODE_WAKEUP")
                    shell("wm dismiss-keyguard")
                }
                await("Cockpit wieder aktiv") { hidden(model, "foreground").getBoolean(model) }
                assertTrue(model.controls.ignitionOn)
                onMain { model.stopEngine() }
                awaitSilence()
                await("Dienst beendet") { !DriveService.isRunning }
            }
        } finally {
            onMain { model.change { original.copy(ignitionOn = false) } }
        }
    }

    private fun start() {
        onMain { model.change { it.copy(ignitionOn = true) } }
        await("läuft") { model.status.playing }
    }
}
