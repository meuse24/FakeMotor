package info.meuse24.fakemotor

import androidx.test.ext.junit.runners.AndroidJUnit4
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

    private fun start() {
        onMain { model.change { it.copy(ignitionOn = true) } }
        await("läuft") { model.status.playing }
    }
}
