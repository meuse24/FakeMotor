package info.meuse24.fakemotor

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import info.meuse24.fakemotor.core.EngineProfile
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Verbindet sich wie Android Auto. Der vorher gewählte Motor wird wiederhergestellt. */
@RunWith(AndroidJUnit4::class)
class CarMediaServiceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val model by lazy { (context.applicationContext as FakeMotorApplication).model }
    private lateinit var profileBefore: EngineProfile
    private lateinit var browser: MediaBrowser
    private lateinit var car: MediaController

    @Before
    fun connect() {
        val connected = CountDownLatch(1)
        instrumentation.runOnMainSync {
            profileBefore = model.controls.profile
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

    @After
    fun disconnect() = instrumentation.runOnMainSync {
        model.stopEngine()
        model.selectProfile(profileBefore)
        browser.disconnect()
    }

    @Test
    fun listsAllEngines() {
        val loaded = CountDownLatch(1)
        var items = emptyList<MediaBrowser.MediaItem>()
        instrumentation.runOnMainSync {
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
        assertTrue("Android wählt die Tonausgabe", model.startedFromCar)

        car.transportControls.skipToNext()
        await("nächster Motor") { engineInCar() == EngineProfile.Starship.id }
        assertEquals(PlaybackState.STATE_PLAYING, car.playbackState?.state)

        car.transportControls.pause()
        await("steht") { car.playbackState?.state == PlaybackState.STATE_PAUSED && !model.controls.ignitionOn }
    }

    /** Android Auto schickt beim Verbinden von selbst „Start“. */
    @Test
    fun ignoresAutoplayAfterConnecting() {
        grantLocation()
        car.transportControls.play()
        SystemClock.sleep(5500)
        assertTrue("Motor bleibt aus", !model.controls.ignitionOn)
        car.transportControls.play()
        await("läuft") { model.controls.ignitionOn }
    }

    /** Wie beim Umschalten aufs Radio: Der Ton ist weg, auf dem Handy spielt aber keine Musik. */
    @Test
    fun stopsWhenCarTakesTheSound() {
        start()
        val audio = context.getSystemService(AudioManager::class.java)
        val radio = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setOnAudioFocusChangeListener({ }, Handler(Looper.getMainLooper())).build()
        audio.requestAudioFocus(radio)
        await("steht") { car.playbackState?.state == PlaybackState.STATE_PAUSED && !model.controls.ignitionOn }
        audio.abandonAudioFocusRequest(radio)
        start()
    }

    @Test
    fun stopsWhenUnplugged() {
        start()
        instrumentation.runOnMainSync { browser.disconnect() }
        await("steht") { !model.controls.ignitionOn && !DriveService.isRunning }
    }

    private fun grantLocation() =
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.ACCESS_FINE_LOCATION)

    private fun start() {
        grantLocation()
        car.transportControls.playFromMediaId(EngineProfile.VTwin.id, null)
        await("läuft") {
            car.playbackState?.state == PlaybackState.STATE_PLAYING && model.status.playing && DriveService.isRunning
        }
    }

    private fun engineInCar() = car.metadata?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID)

    private fun await(what: String, condition: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + 8000
        while (!condition()) {
            assertTrue(what, SystemClock.uptimeMillis() < end)
            SystemClock.sleep(50)
        }
    }
}
