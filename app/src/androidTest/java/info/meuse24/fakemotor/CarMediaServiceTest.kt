package info.meuse24.fakemotor

import android.content.ComponentName
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import info.meuse24.fakemotor.core.DriveMode
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.EngineTemperatures
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Verbindet sich wie Android Auto. Motor, Tonausgabe und Titelsong werden wiederhergestellt. */
@RunWith(AndroidJUnit4::class)
class CarMediaServiceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private lateinit var profileBefore: EngineProfile
    private lateinit var outputBefore: OutputChoice
    private var songBefore = true
    private lateinit var browser: MediaBrowser
    private lateinit var car: MediaController
    private val other = OtherSound()

    @Before
    fun prepare() {
        grantPermissions()
        onMain {
            profileBefore = model.controls.profile
            outputBefore = model.output
            songBefore = model.themeSong
        }
        connect()
    }

    private fun connect() {
        val connected = CountDownLatch(1)
        onMain {
            browser = MediaBrowser(
                context, ComponentName(context, CarMediaService::class.java),
                object : MediaBrowser.ConnectionCallback() {
                    override fun onConnected() = connected.countDown()
                },
                null,
            )
            browser.connect()
        }
        assertTrue("verbunden", connected.await(5, TimeUnit.SECONDS))
        car = MediaController(context, browser.sessionToken)
    }

    private fun unplug() {
        onMain { browser.disconnect() }
        await("getrennt") { !model.carConnected }
    }

    @After
    fun restore() {
        other.release()
        onMain {
            model.stopEngine()
            browser.disconnect()
        }
        closeApp()
        onMain {
            model.selectProfile(profileBefore)
            model.selectOutput(outputBefore)
            model.changeThemeSong(songBefore)
        }
    }

    @Test
    fun listsAllEngines() {
        val loaded = CountDownLatch(1)
        var items = emptyList<MediaBrowser.MediaItem>()
        onMain {
            browser.subscribe(
                browser.root,
                object : MediaBrowser.SubscriptionCallback() {
                    override fun onChildrenLoaded(parentId: String, children: MutableList<MediaBrowser.MediaItem>) {
                        items = children
                        loaded.countDown()
                    }
                },
            )
        }
        assertTrue("Liste geladen", loaded.await(5, TimeUnit.SECONDS))
        assertEquals(EngineProfile.all.map { it.id }, items.map { it.mediaId })
        for (item in items) {
            val picture = context.contentResolver.openInputStream(item.description.iconUri!!)!!.use { it.readBytes() }
            assertTrue("Bild für ${item.mediaId}", picture.isNotEmpty())
        }
    }

    @Test
    fun startsSwitchesAndStops() {
        start()
        assertEquals(EngineProfile.VTwin.id, engineInCar())
        assertTrue("gehört dem Auto", model.belongsToCar)

        car.transportControls.skipToNext()
        await("nächster Motor") { engineInCar() == EngineProfile.Starship.id }
        car.transportControls.skipToNext()
        await("Tracer") { engineInCar() == EngineProfile.Tracer9.id }
        assertEquals(PlaybackState.STATE_PLAYING, car.playbackState?.state)

        car.transportControls.pause()
        await("steht") { car.playbackState?.state == PlaybackState.STATE_PAUSED && !model.controls.ignitionOn }
    }

    /** Android Auto schickt beim Verbinden von selbst „Start“ und wiederholt es nach 5 s. */
    @Test
    fun ignoresAutoplayAfterConnecting() {
        car.transportControls.play()
        SystemClock.sleep(5000)
        car.transportControls.play()
        SystemClock.sleep(1000)
        assertTrue("Motor bleibt aus", !model.controls.ignitionOn)
        car.transportControls.play()
        await("läuft") { model.controls.ignitionOn }
    }

    /** Gleich nach dem Verbinden ist die App beschäftigt und bearbeitet das erste „Start“ verspätet. */
    @Test
    fun ignoresAutoplayWhileBusy() {
        Handler(Looper.getMainLooper()).post { SystemClock.sleep(600) }
        val sent = SystemClock.elapsedRealtime()
        car.transportControls.play()
        SystemClock.sleep(sent + 5000 - SystemClock.elapsedRealtime())
        car.transportControls.play()
        SystemClock.sleep(1000)
        assertFalse("Motor bleibt aus", model.controls.ignitionOn)
    }

    /** Wie beim Umschalten aufs Radio: Der Ton ist weg, auf dem Handy spielt aber keine Musik. */
    @Test
    fun stopsWhenCarTakesTheSound() {
        start()
        other.take()
        await("steht") { car.playbackState?.state == PlaybackState.STATE_PAUSED && !model.controls.ignitionOn }
        other.release()
        start()
    }

    /** Mit offener App am Handy darf der Titelsong dem Radio den Ton nicht wegnehmen. */
    @Test
    fun radioKeepsPlayingWhileAppIsOpen() {
        onMain { model.changeThemeSong(true) }
        start()
        openApp()
        other.take()
        await("steht") { !model.controls.ignitionOn }
        awaitSilence()
        // Globale Playback-Konfigurationen enthalten auch fremde Musik und AudioTrack-Nachlauf.
        val song = hidden(model, "song").get(model)!!
        repeat(25) {
            SystemClock.sleep(100)
            assertTrue("Radio spielt weiter", other.hasFocus)
            onMain {
                val player = hidden(song, "player").get(song) as? MediaPlayer
                assertFalse("Titelsong bleibt still", player?.isPlaying == true)
            }
        }
    }

    @Test
    fun songReturnsAfterUnplugging() {
        unplug()
        onMain { model.changeThemeSong(true) }
        openApp()
        await("Titelsong") { songPlays() }
        connect()
        start()
        car.transportControls.pause()
        await("still") { !model.controls.ignitionOn && !songPlays() }
        unplug()
        await("Titelsong nach dem Abstecken") { songPlays() }
    }

    /** Neben der Musik läuft der Motor weiter. Erst wer ihn erneut antippt, holt den Ton zurück. */
    @Test
    fun tapBringsSoundBackAfterMusic() {
        start()
        val music = silentMusic()
        try {
            other.take()
            music.play()
            SystemClock.sleep(3500)
            assertTrue("Motor läuft neben der Musik", model.controls.ignitionOn)
            assertTrue("Musik behält den Ton", other.hasFocus)
        } finally {
            music.release()
        }
        car.transportControls.playFromMediaId(EngineProfile.VTwin.id, null)
        await("Motor hat den Ton") { !other.hasFocus }
        assertTrue("Motor läuft", model.controls.ignitionOn)
    }

    @Test
    fun tapMovesEngineFromPhoneToCar() {
        openApp()
        other.take()
        onMain { model.change { it.copy(mode = DriveMode.REAL, ignitionOn = true) } }
        await("läuft am Handy") { model.status.playing }
        assertTrue("Musik behält den Ton", other.hasFocus)
        car.transportControls.playFromMediaId(EngineProfile.VTwin.id, null)
        await("Motor hat den Ton") { model.belongsToCar && !other.hasFocus }
        unplug()
        await("steht") { !model.controls.ignitionOn }
    }

    @Test
    fun stopsWhenUnplugged() {
        start()
        unplug()
        await("steht") { !model.controls.ignitionOn && !DriveService.isRunning }
    }

    @Test
    fun stopsWhenUnpluggedAfterChoosingOutput() {
        start()
        onMain { model.selectOutput(OutputChoice.SPEAKER) }
        unplug()
        await("steht") { !model.controls.ignitionOn && !DriveService.isRunning }
    }

    /** Im Hintergrund rechnet bei stehendem Motor niemand mit, die Pause zählt trotzdem zum Auskühlen. */
    @Test
    fun engineCoolsDownWhileOff() {
        val controller = hidden(model, "temperatures").get(model) as TemperatureController
        val temperatures = hidden(controller, "engines").get(controller) as EngineTemperatures
        val temperature = temperatures[EngineProfile.VTwin]
        val before = EngineProfile.all.associateWith { temperatures[it].celsius to temperatures[it].outside }
        try {
            onMain {
                // Start und Messung im selben Main-Thread-Takt, bevor der Wetterabruf
                // den fest vorgegebenen Außenwert durch den aktuellen Standort ersetzt.
                controller.cancelRefresh()
                temperature.restore(90f, 20f)
                hidden(controller, "advancedMillis").setLong(controller, SystemClock.elapsedRealtime() - 128 * 60_000L)
                model.startFromCar(EngineProfile.VTwin)
                controller.cancelRefresh()
                assertTrue(model.controls.ignitionOn)
                assertEquals(25f, model.engineCelsius, 5f)
            }
        } finally {
            onMain {
                model.stopEngine()
                for ((profile, state) in before) temperatures[profile].restore(state.first, state.second)
                SettingsStore(context).saveTemperatures(temperatures)
            }
        }
    }

    @Test
    fun onlyKnownAppsMayConnect() {
        fun uid(name: String) = context.packageManager.getApplicationInfo(name, 0).uid
        val stranger = instrumentation.context.packageName
        assertFalse("fremde App", context.mayControlEngine(stranger, uid(stranger)))
        assertFalse("unbekannte App", context.mayControlEngine("info.meuse24.unknown", 99_999))
        assertTrue("Android Auto", context.mayControlEngine("com.google.android.projection.gearhead", 10_999))
        assertTrue("vorinstalliert", context.mayControlEngine("com.android.systemui", uid("com.android.systemui")))
        assertTrue("eigene App", context.mayControlEngine(context.packageName, Process.myUid()))
    }

    private fun start() {
        car.transportControls.playFromMediaId(EngineProfile.VTwin.id, null)
        await("läuft") {
            car.playbackState?.state == PlaybackState.STATE_PLAYING && model.status.playing && DriveService.isRunning
        }
    }

    private fun silentMusic(): AudioTrack {
        val samples = ShortArray(48_000)
        return AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(48_000).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
            .apply {
                write(samples, 0, samples.size)
                setLoopPoints(0, samples.size, -1)
            }
    }

    private fun engineInCar() = car.metadata?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID)
}
