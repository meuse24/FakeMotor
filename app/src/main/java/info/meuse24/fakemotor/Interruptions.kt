package info.meuse24.fakemotor

import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper

/**
 * Macht den Motor leiser, solange die Navigation spricht, und stumm bei Anrufen und Weckern. Der
 * Motor beansprucht dafür bewusst nicht den Audiofokus, sonst würde er laufende Musik beenden.
 */
class Interruptions(private val audioManager: AudioManager) {
    @Volatile private var playbackLevel = 1f

    private val callback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
            playbackLevel = configs.minOfOrNull { levelFor(it.audioAttributes.usage) } ?: 1f
        }
    }

    init {
        callback.onPlaybackConfigChanged(audioManager.activePlaybackConfigurations)
        audioManager.registerAudioPlaybackCallback(callback, Handler(Looper.getMainLooper()))
    }

    /** Lautstärke des Motors, 0–1. Fragt den Telefonzustand ab, daher nur wenige Male pro Sekunde aufrufen. */
    fun level(): Float = if (audioManager.mode == AudioManager.MODE_NORMAL) playbackLevel else 0f

    fun release() = audioManager.unregisterAudioPlaybackCallback(callback)

    companion object {
        const val DUCKED = 0.15f

        fun levelFor(usage: Int) = when (usage) {
            AudioAttributes.USAGE_VOICE_COMMUNICATION,
            AudioAttributes.USAGE_NOTIFICATION_RINGTONE,
            AudioAttributes.USAGE_ALARM,
            -> 0f
            AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE,
            AudioAttributes.USAGE_ASSISTANT,
            -> DUCKED
            else -> 1f
        }
    }
}
