package info.meuse24.fakemotor.core

import java.io.File
import java.io.IOException
import java.util.zip.ZipFile
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DriveExportTest {
    @get:Rule val folder = TemporaryFolder()

    private val raw = """
        # FakeMotor-Fahrt 1, TestDevice, Android 8.1.0
        # start,Nanosekunden,UTC-Millisekunden
        start,5000000000,1799999999999
        gps,5500000000,5700000000,20.5,0.3,124,3,48.123,16.456,280,2,7,1800000000499
        beschleunigung,5800000000,1.5,2,-6.1E-4
        gyroskop,5900000000,4,5,6
        luftdruck,7900000000,900
        schwerkraft,8100000000,0,9,0
        magnetfeld,9000000000,7,8,9
    """.trimIndent()

    /** Expected export: German files use semicolons and decimal commas, but comments keep their points. */
    private fun String.withSeparator(target: Char) = if (target == ',') this else lines().joinToString("\n") {
        val line = it.replace(',', ';')
        if (line.startsWith("#")) line else line.replace('.', ',')
    }

    private fun drive() = folder.newFile("2026-12-29_10-20-30.csv").apply { writeText(raw) }

    private fun export(input: File, fields: Set<DriveField>, separator: Char = ','): String {
        val zip = folder.newFile()
        DriveExport(fields, separator).write(listOf(input), zip)
        return ZipFile(zip).use { it.getInputStream(it.getEntry("drive-1.csv")).bufferedReader().readText() }
    }

    @Test fun obdRowsUseRelativeTimeAndRespectExportChoice() {
        val file = drive()
        file.appendText("\n" + ObdSample(9_200_000_000L, "223DF8", 101, 50.5f, "rpm", 47).row())
        val data = export(file, DriveField.diagnostic, ';')
        assertTrue("obd;4200000000;223DF8;101;50,5;rpm;47" in data)
        assertFalse("48.123" in data || "1799999999999" in data)
        assertFalse("223DF8" in export(file, setOf(DriveField.SPEED)))
    }

    @Test fun driveAnalysisDetectsEarlyStopAndEvenMedian() {
        val file = drive()
        file.appendText("\nobd,10000000000,22033B,1,1.0,Nm,65\n" +
            "obd,11000000000,22033B,1,1.0,Nm,65\nobd,13000000000,22033B,2,2.0,Nm,72\n" +
            "gyroskop,54000000000,1,2,3")
        val result = DriveAnalysis.read(file)
        val torque = result.signals.single()
        assertEquals(1500L, torque.medianMs)
        assertEquals(41.0, result.silentSeconds(torque)!!, 0.01)
        assertEquals(0, result.gaps)
    }

    @Test fun driveAnalysisCountsOnlyGapsBetweenValidPrimaryValues() {
        val input = drive()
        input.appendText("""
            |
            |obd,5100000000,22F40D,0,0.0,km/h,35
            |obd,5200000000,223DF8,65534,,rpm,42
            |obd,5300000000,22033B,65526,-10.0,Nm,302
            |obd,6000000000,22F40D,2,2.0,km/h,35
            |obd,6400000000,22F40D,,,km/h,300
            |obd,6900000001,22F40D,5,5.0,km/h,40
            |obd,9000000000,22033B,20,20.0,Nm,72
        """.trimMargin())
        val result = DriveAnalysis.read(input)
        assertEquals(1, result.gaps)
        assertEquals(1, result.missing)
        assertEquals(3, result.primary.single().valid)
        assertEquals(0.75, result.primary.single().rate, 0.001)
        assertEquals(0, result.signals.first { it.signal == DriveSignal.RPM }.valid)
        assertEquals(-10.0, result.signals.first { it.signal == DriveSignal.TORQUE }.minimum!!, 0.01)
        val filtered = folder.newFile().apply { writeText(export(input, DriveField.diagnostic, ';')) }
        assertEquals(result, DriveAnalysis.read(filtered))
        val old = folder.newFile().apply { writeText(raw) }
        assertTrue(DriveAnalysis.read(old).signals.isEmpty())
    }

    @Test fun diagnosticsExcludeIdentifiersAndKeepReplayColumns() {
        val input = drive()
        assertEquals(4L, driveDuration(input))
        val data = export(input, DriveField.diagnostic)
        assertEquals(listOf("start,0,", "gps,500000000,700000000,20.5,0.3,,,,,,,,",
            "beschleunigung,800000000,1.5,2,-6.1E-4", "gyroskop,900000000,4,5,6"),
            data.lines().filter { it.isNotBlank() && !it.startsWith("#") })
        assertFalse(data.contains("TestDevice"))
        assertEquals(raw, input.readText())
    }

    @Test fun individualGpsGroupsDoNotLeakOtherFields() {
        val file = drive()
        for ((field, indexes) in mapOf(DriveField.SPEED to setOf(3, 4), DriveField.BEARING to setOf(5, 6),
            DriveField.POSITION to setOf(7, 8, 10), DriveField.ALTITUDE to setOf(9, 11))) {
            val data = export(file, setOf(field))
            val gps = data.lines().single { it.startsWith("gps,") }.split(',')
            assertEquals(13, gps.size)
            assertEquals(indexes, (3..12).filter { gps[it].isNotEmpty() }.toSet())
            assertFalse(data.contains("1799999999999"))
        }
        val sensor = export(file, setOf(DriveField.PRESSURE, DriveField.DEVICE, DriveField.DATE))
        assertTrue(sensor.contains("TestDevice") && sensor.contains("1799999999999"))
        assertTrue(sensor.contains("luftdruck,2900000000,900"))
        assertFalse(sensor.contains("gps,"))
    }

    @Test fun fullArchiveKeepsFilesIntactAndNamesNeutral() {
        val first = drive()
        val second = folder.newFile("another.csv").apply { writeText(raw + "\n") }
        val zip = folder.newFile()
        DriveExport(DriveField.all).write(listOf(first, second), zip)
        ZipFile(zip).use { archive ->
            assertEquals(2, archive.size())
            listOf(first, second).forEachIndexed { index, file ->
                val entry = archive.getEntry("drive-${index + 1}.csv")
                assertArrayEquals(file.readBytes(), archive.getInputStream(entry).readBytes())
            }
        }
    }

    @Test fun oldAndNewDrivesUseTheChosenDelimiterForEveryExport() {
        val file = drive()
        val diagnostics = export(file, DriveField.diagnostic)
        for (source in listOf(',', ';')) {
            file.writeText(raw.replace(',', source))
            assertEquals(4L, driveDuration(file))
            for (target in listOf(',', ';')) {
                assertEquals(raw.withSeparator(target), export(file, DriveField.all, target))
                assertEquals(diagnostics.withSeparator(target), export(file, DriveField.diagnostic, target))
            }
            assertEquals(raw.replace(',', source), file.readText())
        }
    }

    @Test fun germanExportUsesDecimalCommas() {
        val file = drive()
        val data = export(file, DriveField.diagnostic, ';').lines()
        assertTrue("gps;500000000;700000000;20,5;0,3;;;;;;;;" in data)
        assertTrue("beschleunigung;800000000;1,5;2;-6,1E-4" in data)
        // Longer than the copy buffer, so that lines are split between two reads.
        file.appendText("\n" + "gyroskop,9000000000,4.5,5,6\n".repeat(5000))
        assertEquals(file.readText().withSeparator(';'), export(file, DriveField.all, ';'))
    }

    @Test fun bothDiagnosticExportsReplayIdentically() {
        val file = drive()
        fun replay(separator: Char): String {
            val input = folder.newFile().apply { writeText(export(file, DriveField.diagnostic, separator)) }
            val output = folder.newFile()
            replayDrive(arrayOf(input.path, output.path))
            return output.readText()
        }
        val international = replay(',')
        assertTrue(international.isNotBlank())
        assertEquals(international, replay(';'))
    }

    @Test fun longRecordingUsesTailAndCanBeCancelled() {
        val file = drive()
        file.appendText("\n" + "gyroskop,9000000000,4,5,6\n".repeat(2000) + "gyroskop,99000000000,4,5,6\n")
        assertEquals(94L, driveDuration(file))
        var checks = 0
        assertThrows(InterruptedException::class.java) {
            DriveExport(DriveField.diagnostic).write(listOf(file), folder.newFile()) {
                if (++checks > 1) throw InterruptedException()
            }
        }
        file.writeText("# Unknown\nstart,42,123")
        assertThrows(IOException::class.java) { export(file, DriveField.diagnostic) }
    }
}
