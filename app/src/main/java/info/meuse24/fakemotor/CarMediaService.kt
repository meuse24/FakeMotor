package info.meuse24.fakemotor

import android.app.PendingIntent
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaDescription
import android.media.MediaMetadata
import android.media.browse.MediaBrowser.MediaItem
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.media.MediaBrowserService
import info.meuse24.fakemotor.core.DriveMode
import info.meuse24.fakemotor.core.EngineProfile

/**
 * Zeigt die Motoren in Android Auto wie die Titel eines Musikplayers. Ein Tippen startet den Motor in
 * „Live“, bei laufendem Motor wechselt es nur den Motor. Klang und Sensoren gehören dem [EngineViewModel].
 */
class CarMediaService : MediaBrowserService() {
    private val model get() = (application as FakeMotorApplication).model
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }
    private lateinit var session: MediaSession
    private var shown: Shown? = null

    /** Zeigt Android Auto scharf neben dem Namen und verschwommen als Hintergrund. */
    private var picture: Bitmap? = null
    private var focused = false
    private val createdMillis = SystemClock.elapsedRealtime()
    private val handler = Handler(Looper.getMainLooper())

    private data class Shown(val profile: EngineProfile, val running: Boolean, val text: String, val failed: Boolean)

    /** Ohne Fokus schaltet das Auto nicht auf den Ton des Handys um. */
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
        )
        .setOnAudioFocusChangeListener(::onFocusChange)
        .build()

    override fun onCreate() {
        super.onCreate()
        session = MediaSession(this, "FakeMotor")
        session.setCallback(controls)
        session.setSessionActivity(
            PendingIntent.getActivity(
                this, 0,
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            ),
        )
        session.isActive = true
        sessionToken = session.sessionToken
        model.onChanged = ::show
        show()
    }

    override fun onDestroy() {
        model.onChanged = null
        handler.removeCallbacks(stopWithoutMusic)
        // Handy abgesteckt: Sonst liefe der Motor über den Handylautsprecher weiter.
        if (model.startedFromCar) model.stopEngine()
        updateFocus(false)
        session.release()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        shown = null // Die Sprache kann gewechselt haben.
        show()
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot? {
        // Android fragt so nach zuletzt Gehörtem für die Schnelleinstellungen, dort gehört der Motor nicht hin.
        if (rootHints?.getBoolean(BrowserRoot.EXTRA_RECENT) == true) return null
        return BrowserRoot(ROOT, Bundle().apply { putInt(STYLE_PLAYABLE, STYLE_GRID) })
    }

    override fun onLoadChildren(parentId: String, result: Result<List<MediaItem>>) {
        result.sendResult(if (parentId == ROOT) EngineProfile.all.map(::item) else null)
    }

    private fun item(profile: EngineProfile) = MediaItem(
        MediaDescription.Builder()
            .setMediaId(profile.id)
            .setTitle(getString(profile.label))
            .setIconUri(Uri.parse("android.resource://$packageName/drawable/${resources.getResourceEntryName(profile.icon)}"))
            .build(),
        MediaItem.FLAG_PLAYABLE,
    )

    /** Kommt mehrmals pro Sekunde, das Auto erfährt nur von Änderungen. */
    private fun show() {
        val running = model.controls.ignitionOn
        updateFocus(running && model.startedFromCar)
        val failure = model.status.error ?: if (model.mayDriveLive()) null else getString(R.string.car_no_permission)
        val failed = !running && failure != null
        val now = Shown(model.controls.profile, running, if (failed) failure!! else stateText(running), failed)
        val before = shown
        if (now == before) return
        shown = now
        if (now.profile !== before?.profile) picture = picture(now.profile)
        if (now.profile !== before?.profile || now.text != before.text) {
            session.setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, now.profile.id)
                    .putString(MediaMetadata.METADATA_KEY_TITLE, getString(now.profile.label))
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, now.text)
                    .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, picture)
                    .build(),
            )
        }
        val state = PlaybackState.Builder().setActions(ACTIONS)
        when {
            failed -> state.setState(PlaybackState.STATE_ERROR, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
                .setErrorMessage(now.text)
            running -> state.setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
            else -> state.setState(PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
        }
        session.setPlaybackState(state.build())
    }

    private fun stateText(running: Boolean): String {
        val phone = model.phoneStatus
        return getString(
            when {
                !running -> R.string.engine_off
                model.controls.mode != DriveMode.REAL -> model.controls.mode.label
                !phone.gpsOn -> R.string.car_gps_off
                phone.fix == null -> R.string.car_gps_searching
                phone.isStale() -> R.string.car_gps_lost
                else -> R.string.notification_title
            },
        )
    }

    private fun picture(profile: EngineProfile): Bitmap {
        val bitmap = Bitmap.createBitmap(PICTURE_SIZE, PICTURE_SIZE, Bitmap.Config.ARGB_8888)
        getDrawable(profile.icon)?.run {
            setBounds(0, 0, PICTURE_SIZE, PICTURE_SIZE)
            draw(Canvas(bitmap))
        }
        return bitmap
    }

    /**
     * Den Ton nimmt entweder das Auto weg, etwa fürs Radio, oder eine Musik-App auf dem Handy. Neben der
     * Musik läuft der Motor weiter. Beim Radio geht er aus, damit danach ein Tippen auf „Start“ genügt.
     */
    private fun onFocusChange(change: Int) {
        handler.removeCallbacks(stopWithoutMusic)
        if (change == AudioManager.AUDIOFOCUS_LOSS) handler.postDelayed(stopWithoutMusic, MUSIC_START_MILLIS)
    }

    private val stopWithoutMusic = Runnable {
        val players = audioManager.activePlaybackConfigurations.count { it.audioAttributes.usage == AudioAttributes.USAGE_MEDIA }
        val own = if (model.status.playing) 1 else 0
        if (model.startedFromCar && players <= own) model.stopEngine()
    }

    private fun updateFocus(wanted: Boolean) {
        if (wanted == focused) return
        focused = wanted
        handler.removeCallbacks(stopWithoutMusic)
        if (wanted) audioManager.requestAudioFocus(focus) else audioManager.abandonAudioFocusRequest(focus)
    }

    private val controls = object : MediaSession.Callback() {
        override fun onPlay() {
            if (SystemClock.elapsedRealtime() - createdMillis < AUTOPLAY_MILLIS) return
            model.startFromCar(model.controls.profile)
        }

        override fun onPause() = model.stopEngine()
        override fun onStop() = model.stopEngine()
        override fun onSkipToNext() = skip(1)
        override fun onSkipToPrevious() = skip(-1)

        override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
            EngineProfile.all.firstOrNull { it.id == mediaId }?.let(model::startFromCar)
        }

        /** „Spiele V-Twin auf FakeMotor“; ohne passenden Namen startet der zuletzt gewählte Motor. */
        override fun onPlayFromSearch(query: String?, extras: Bundle?) {
            val wanted = query.orEmpty().simplified()
            val found = EngineProfile.all.firstOrNull {
                wanted.isNotEmpty() && wanted.contains(getString(it.label).simplified())
            }
            model.startFromCar(found ?: model.controls.profile)
        }
    }

    /** Wechselt den Motor, ohne einen ausgeschalteten zu starten. */
    private fun skip(step: Int) {
        val all = EngineProfile.all
        model.selectProfile(all[(all.indexOf(model.controls.profile) + step).mod(all.size)])
    }

    private fun String.simplified() = lowercase().filter { it.isLetterOrDigit() }

    private companion object {
        const val ROOT = "engines"
        const val PICTURE_SIZE = 512

        /**
         * „Musik automatisch starten“ von Android Auto schickt kurz nach dem Verbinden „Start“, ohne es zu
         * kennzeichnen. Der Motor soll beim Einsteigen aber nicht von selbst anspringen.
         */
        const val AUTOPLAY_MILLIS = 5000L

        /** So lange darf eine Musik-App brauchen, bis sie nach dem Umschalten spielt. */
        const val MUSIC_START_MILLIS = 2000L

        /** Vorgaben von Android Auto: abspielbare Einträge als Kacheln. */
        const val STYLE_PLAYABLE = "android.media.browse.CONTENT_STYLE_PLAYABLE_HINT"
        const val STYLE_GRID = 2

        const val ACTIONS = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP or
            PlaybackState.ACTION_PLAY_FROM_MEDIA_ID or PlaybackState.ACTION_PLAY_FROM_SEARCH or
            PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
    }
}
