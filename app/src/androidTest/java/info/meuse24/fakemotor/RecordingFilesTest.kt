package info.meuse24.fakemotor

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.location.Location
import java.util.Locale
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import info.meuse24.fakemotor.core.DriveField
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecordingFilesTest {
    @Test fun recordingMatchesAppLanguage() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = java.nio.file.Files.createTempDirectory(app.cacheDir.toPath(), "csv-test").toFile()
        try {
            for ((language, sep) in listOf("de-AT" to ';', "de-DE" to ';', "en-US" to ',', "fr-FR" to ',')) {
                val config = Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }
                val context = object : ContextWrapper(app.createConfigurationContext(config)) {
                    override fun getExternalFilesDir(type: String?) = directory
                }
                val recording = DriveRecording.start(context)
                recording.use { it.gps(Location("gps").apply { speed = 5.5f }, 42L) }
                val lines = File(directory, recording.name).readLines()
                assertTrue(lines.any { it.startsWith("start$sep") })
                val gps = lines.last().split(sep)
                assertEquals(13, gps.size)
                assertEquals("5.5", gps[3])
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun activeFilesAreProtectedAndOnlyZipIsShared() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = java.nio.file.Files.createTempDirectory(app.cacheDir.toPath(), "drive-test").toFile()
        val context = object : ContextWrapper(app) {
            override fun getExternalFilesDir(type: String?) = directory
        }
        try {
            runBlocking {
                val store = RecordingFiles(context)
                val first = DriveRecording.start(context)
                val csv = File(directory, first.name)
                first.use {
                    assertTrue(store.list().single().active)
                    assertEquals(1, store.delete(listOf(csv)))
                    try {
                        store.share(listOf(csv), DriveField.diagnostic)
                        fail("Active file was shared")
                    } catch (_: IOException) {
                        assertTrue(csv.exists())
                    }
                }
                DriveRecording.start(context).use { assertNotEquals(first.name, it.name) }
                val files = store.list().map { it.file }
                assertEquals(2, files.size)
                val send = store.share(files, DriveField.diagnostic)
                assertEquals(Intent.ACTION_SEND, send.action)
                assertEquals("application/zip", send.type)
                assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, send.flags)
                val uri = send.clipData!!.getItemAt(0).uri!!
                assertEquals("content", uri.scheme)
                assertEquals(app.packageName + ".recordings", uri.authority)
                ZipInputStream(context.contentResolver.openInputStream(uri)!!).use {
                    assertEquals("drive-1.csv", it.nextEntry.name)
                    assertTrue(String(it.readBytes()).contains("start${context.csvSeparator()}0${context.csvSeparator()}"))
                    assertEquals("drive-2.csv", it.nextEntry.name)
                }
                val zip = File(app.cacheDir, "drive-exports/" + uri.lastPathSegment)
                assertTrue(zip.setLastModified(1000L))
                store.cleanExports()
                assertFalse(zip.exists())
                assertEquals(0, store.delete(files))
                assertTrue(store.list().isEmpty())
            }
        } finally {
            directory.deleteRecursively()
        }
    }
}
