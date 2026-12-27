package info.meuse24.fakemotor

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Spielt Stille mit der Kennung einer Navigationsansage ab. */
@RunWith(AndroidJUnit4::class)
class InterruptionsTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun navigationVoiceMakesEngineQuieter() {
        val manager = instrumentation.targetContext.getSystemService(AudioManager::class.java)
        val interruptions = Interruptions(manager)
        try {
            assertEquals("vorher", 1f, interruptions.level(), 0f)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder().setSampleRate(48_000).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(48_000 * 2 * 2)
                .build()
            track.write(ShortArray(48_000 * 2), 0, 48_000 * 2)
            track.play()
            waitFor(interruptions, Interruptions.DUCKED)
            track.release()
            waitFor(interruptions, 1f)
        } finally {
            interruptions.release()
        }
    }

    private fun waitFor(interruptions: Interruptions, level: Float) {
        val end = SystemClock.uptimeMillis() + 3000
        while (interruptions.level() != level && SystemClock.uptimeMillis() < end) SystemClock.sleep(20)
        assertEquals(level, interruptions.level(), 0f)
    }
}
