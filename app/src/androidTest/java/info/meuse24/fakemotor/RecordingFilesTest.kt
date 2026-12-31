package info.meuse24.fakemotor

import android.content.Context
import androidx.activity.compose.setContent
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.location.Location
import java.util.Locale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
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
    @Test fun analysisShowsGapsAndEarlyStop() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val file = File.createTempFile("quality", ".csv", instrumentation.targetContext.cacheDir)
        try {
            file.writeText("""
                start,0,0
                obd,1000000000,22F40D,20,20.0,km/h,30
                obd,2000000000,22F40D,30,30.0,km/h,20
                obd,3000000000,22033B,10,10.0,Nm,302
                gyroskop,44000000000,0,0,0
            """.trimIndent())
            grantPermissions()
            openApp()
            val activity = openActivities().filterIsInstance<MainActivity>().first()
            onMain {
                activity.setContent {
                    androidx.compose.foundation.layout.Column(Modifier.verticalScroll(rememberScrollState())) {
                        DriveQuality(RecordedDrive(file, file.length(), false), true)
                    }
                }
            }
            val label = activity.getString(R.string.quality_gaps, 1)
            val silent = activity.getString(R.string.quality_silent, 42.0)
            fun collect(node: android.view.accessibility.AccessibilityNodeInfo?, text: MutableList<String>) {
                if (node == null) return
                node.text?.let { text.add(it.toString()) }
                repeat(node.childCount) { collect(node.getChild(it), text) }
            }
            await("Analysis shows gap count and early stop") {
                val text = mutableListOf<String>()
                collect(instrumentation.uiAutomation.rootInActiveWindow, text)
                label in text && silent in text
            }
        } finally {
            closeApp()
            file.delete()
        }
    }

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
                recording.use {
                    it.obd(info.meuse24.fakemotor.core.ObdSample(41, "22033B", 65526, -10f, "Nm", 65))
                    it.gps(Location("gps").apply { speed = 5.5f }, 42L)
                }
                val lines = File(directory, recording.name).readLines()
                assertTrue(lines.any { it.startsWith("start$sep") })
                assertTrue("obd,41,22033B,65526,-10.0,Nm,65".replace(',', sep) in lines)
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
