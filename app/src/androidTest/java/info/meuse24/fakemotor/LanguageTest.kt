package info.meuse24.fakemotor

import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Deutsch bekommt deutsche Texte und den deutschen Titelsong, jede andere Sprache die englischen. */
@RunWith(AndroidJUnit4::class)
class LanguageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun resources(language: String) = context.createConfigurationContext(
        Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) },
    ).resources

    private fun content(language: String) = with(resources(language)) {
        getString(R.string.engine_start) to openRawResourceFd(R.raw.theme_song).use { it.length }
    }

    @Test
    fun onlyGermanGetsGermanTextAndSong() {
        val german = content("de-DE")
        val english = content("en-US")
        assertEquals("Motor starten", german.first)
        assertEquals("Start engine", english.first)
        assertNotEquals("Titelsongs", german.second, english.second)
        for (language in listOf("de-AT", "de-CH")) assertEquals(language, german, content(language))
        for (language in listOf("en-GB", "fr-FR", "it-IT", "ar")) assertEquals(language, english, content(language))
    }
}
