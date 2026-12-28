package info.meuse24.fakemotor

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Titelsong in Schleife, mit kurzem Ein- und Ausblenden. Er setzt dort fort, wo er zuletzt war.
 * Alle Aufrufe kommen vom Haupt-Thread, auch [scope] läuft dort.
 */
class ThemeSong(private val context: Context, private val scope: CoroutineScope) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener(::onFocusChange)
        .build()

    private var player: MediaPlayer? = null
    private var fade: Job? = null
    private var fadeLevel = 0f
    private var volume = 0f
    private var output = OutputChoice.SPEAKER
    private var wanted = false
    private var track = R.raw.theme_song
    private var targetTrack: Int? = null
    private val songs = mutableMapOf<Int, MediaPlayer>()

    /** Musik einer anderen App oder ein Anruf hat Vorrang. */
    private var yielding = false

    /** Beim Öffnen der App: Läuft schon andere Musik, bleibt der Titelsong still. */
    fun onForeground(engineSounding: Boolean) {
        yielding = !engineSounding && player?.isPlaying != true && audioManager.isMusicActive
    }

    fun update(wanted: Boolean, volume: Float, output: OutputChoice, sprint: Boolean) {
        track = if (sprint) R.raw.sprint_song else R.raw.theme_song
        this.wanted = wanted
        if (volume != this.volume) {
            this.volume = volume
            applyVolume()
        }
        if (output != this.output) {
            this.output = output
            applyOutput()
        }
        refresh()
    }

    private fun onFocusChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> yielding = false
            // Ist der Song ohnehin aus, etwa weil der Motor im Auto den Ton übernimmt, muss er niemandem weichen.
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> yielding = wanted
        }
        refresh()
    }

    private fun refresh() {
        val target = track.takeIf { wanted && !yielding }
        if (target == targetTrack) return
        targetTrack = target
        val previous = fade
        fade = scope.launch {
            previous?.cancelAndJoin()
            if (target == null) {
                fadeOut()
            } else {
                if (player != null && player !== songs[target]) {
                    fadeTo(0f, FADE_OUT_MILLIS)
                    player?.pause()
                }
                fadeIn(target)
            }
        }
    }

    private suspend fun fadeIn(resource: Int) {
        val song = songs[resource] ?: load(resource) ?: return
        if (targetTrack != resource) return
        player = song
        if (audioManager.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        applyOutput()
        applyVolume()
        song.start()
        fadeTo(1f, FADE_IN_MILLIS)
    }

    private suspend fun fadeOut() {
        fadeTo(0f, FADE_OUT_MILLIS)
        player?.let { if (it.isPlaying) it.pause() }
        // Nach einer Unterbrechung den Fokus behalten, sonst meldet das System das Ende nicht.
        if (!yielding) audioManager.abandonAudioFocusRequest(focus)
    }

    private suspend fun fadeTo(target: Float, fullMillis: Int) {
        val step = STEP_MILLIS.toFloat() / fullMillis
        while (fadeLevel != target) {
            fadeLevel = if (target > fadeLevel) minOf(target, fadeLevel + step) else maxOf(target, fadeLevel - step)
            applyVolume()
            delay(STEP_MILLIS)
        }
    }

    private suspend fun load(resource: Int): MediaPlayer? = withContext(NonCancellable) {
        val loaded = withContext(Dispatchers.IO) {
            val song = MediaPlayer()
            try {
                song.setAudioAttributes(attributes)
                context.resources.openRawResourceFd(resource).use { song.setDataSource(it) }
                song.isLooping = true
                song.prepare()
                song
            } catch (e: Exception) {
                Log.e("ThemeSong", "Titelsong lässt sich nicht laden", e)
                song.release()
                null
            }
        }
        loaded?.also { songs[resource] = it }
    }

    private fun applyVolume() {
        // Quadratisch klingt das Blenden gleichmäßiger als linear.
        val gain = volume * fadeLevel * fadeLevel
        player?.setVolume(gain, gain)
    }

    private fun applyOutput() {
        if (Build.VERSION.SDK_INT >= 28) player?.preferredDevice = audioManager.findOutput(output)
    }

    private companion object {
        const val FADE_IN_MILLIS = 500
        const val FADE_OUT_MILLIS = 300
        const val STEP_MILLIS = 15L
    }
}
