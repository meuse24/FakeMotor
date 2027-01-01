package info.meuse24.fakemotor

import android.content.res.Configuration
import android.media.MediaPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Android wählt Texte und beide Musikstücke gemeinsam nach Sprache aus. */
@RunWith(AndroidJUnit4::class)
class LanguageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun resources(language: String) = context.createConfigurationContext(
        Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) },
    ).resources

    private fun content(language: String) = with(resources(language)) {
        Triple(
            getString(R.string.engine_start),
            openRawResourceFd(R.raw.theme_song).use { it.length },
            openRawResourceFd(R.raw.sprint_song).use { it.length },
        )
    }

    @Test
    fun bothSprintTracksLoop() {
        for ((language, duration) in listOf("de-DE" to 59537, "en-US" to 64060)) {
            val player = MediaPlayer()
            try {
                resources(language).openRawResourceFd(R.raw.sprint_song).use { player.setDataSource(it) }
                player.prepare()
                assertEquals(language, duration.toDouble(), player.duration.toDouble(), 100.0)
                player.setVolume(0f, 0f)
                player.isLooping = true
                val positioned = CountDownLatch(1)
                player.setOnSeekCompleteListener { positioned.countDown() }
                player.seekTo(duration - 1500L, MediaPlayer.SEEK_CLOSEST)
                assertTrue("$language: Seek nicht abgeschlossen", positioned.await(5, TimeUnit.SECONDS))
                player.start()
                await("$language: Position vor Schleifenende") {
                    player.isPlaying && player.currentPosition > duration - 4000
                }
                await("$language: Schleife nicht neu gestartet") {
                    player.isPlaying && player.currentPosition in 1..4000
                }
            } finally {
                player.release()
            }
        }
    }

    @Test
    fun onlyGermanGetsGermanTextAndSong() {
        val german = content("de-DE")
        val english = content("en-US")
        assertEquals("Motor starten", german.first)
        assertEquals("Start engine", english.first)
        assertNotEquals("Titelsongs", german.second, english.second)
        assertNotEquals("Sprint-Songs", german.third, english.third)
        assertNotEquals("Deutsch", german.second, german.third)
        assertNotEquals("Englisch", english.second, english.third)
        for (language in listOf("de-AT", "de-CH")) assertEquals(language, german, content(language))
        for (language in listOf("en-GB", "fr-FR", "it-IT", "ar")) assertEquals(language, english, content(language))
    }
}
