package info.meuse24.fakemotor

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import info.meuse24.fakemotor.core.*
import java.io.File
import java.time.LocalDateTime
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ObdReportTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val time = LocalDateTime.of(2026, 12, 31, 9, 30)

    private fun localized(language: String): Context =
        app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) })

    @Test fun automaticTestFallsBackAndSelectsOneCompleteProfile() = runBlocking {
        for (pair in listOf(true, false)) {
            var nanos = 0L
            val log = ObdLog { nanos / 1_000_000 }
            val adapter = ObdAdapter { command ->
                nanos += 60_000_000L
                when (command) {
                    "22F40D1" -> "62F40D00"
                    "22F4491" -> if (pair) "62F44925" else "NO DATA"
                    "010D" -> "410D00"
                    "015A" -> "415A00"
                    "0149" -> "414925"
                    else -> "OK"
                }
            }
            adapter.initialize()
            val trial = testProfiles(adapter, null, log, false, {}) { nanos }
            assertEquals(pair, trial.meb)
            assertEquals(2, trial.accepted.size)
            assertEquals(if (pair) 37f else 0f, trial.zero)
            assertEquals(if (pair) 1 else 2, log.trials.size)
            assertEquals(ObdStage.DONE, log.stage)
        }
    }

    @Test fun reportIsCompleteInBothLanguagesAndShareable() {
        var t = 0L
        val log = ObdLog { t }
        val adapter = ObdAdapter { command ->
            log.trace(command) {
                t += 40
                when (command) {
                    "22F40D1" -> "62F40D00\r"
                    "22F4491" -> "62F44926\r"
                    "22F45A1" -> "7F2231\r"
                    "ATRV" -> "12.9V\r"
                    else -> "OK\r"
                }
            }
        }
        adapter.initialize()
        log.note("ATRV", adapter.info("ATRV"))
        log.note("Bluetooth", "OBD 00:11:22:33:44:55")
        val results = Obd.testRequests(true).map { request ->
            val raw = adapter.read(request)
            ObdResult(request, request.decode(raw), 40, raw.trim())
        }
        val selected = Obd.select(true, results.filter { it.value != null }.map { it.request })
        log.muted = true
        val benchmark = ObdBenchmark.run(selected, 2_000_000_000L, { t * 1_000_000 }, adapter::read)
        log.muted = false
        log.vehicle = ObdAdapter { cmd ->
            log.trace(cmd) { if (cmd == "22F802") "62F80201544D424E48394E59305641313233343536" else "OK" }
        }.identify(true)
        log.probe(MebSignal.TORQUE, true)
        log.probe(MebSignal.CURRENT, false)
        log.stage = ObdStage.DONE
        val config = ObdConfig("00:11:22:33:44:55", true, true)
        for ((language, title) in listOf("de" to "ERGEBNIS", "en" to "RESULT")) {
            val report = localized(language).obdReport(config, time, log, results, benchmark)
            report.lines().forEach { Log.i("ObdReport", it) }
            assertTrue(title in report)
            assertTrue("2027" in report && "NY" in report && "Škoda" in report)
            assertFalse("544D42" in report || "123456" in report)
            assertTrue("22033B" in report && "221E3D" in report)
            assertFalse("222430" in report || "2215D1" in report)
            assertTrue("12.9V" in report)
            assertFalse("33:44:55" in report)
            assertFalse("%%" in report)
        }
        val report = app.obdReport(config, time, log, results, benchmark)
        val intent = runBlocking { app.shareObdReport(obdReportName(time), report) }
        try {
            assertEquals("text/plain", intent.type)
            assertNotEquals(0, intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
            @Suppress("DEPRECATION") val uri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)!!
            assertEquals(report, app.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() })
        } finally {
            File(app.cacheDir, "drive-exports/" + obdReportName(time)).delete()
        }
    }

    @Test fun failedConnectionStillYieldsReport() {
        val log = ObdLog { 0 }.also { it.stage = ObdStage.CONNECT; it.error = "IOException: closed" }
        val report = localized("de").obdReport(ObdConfig(), time, log, emptyList(), null)
        assertTrue("Keine Verbindung zum Adapter" in report)
        assertTrue("IOException: closed" in report)
    }
}
