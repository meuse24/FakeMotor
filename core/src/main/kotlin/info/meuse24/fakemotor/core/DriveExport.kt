package info.meuse24.fakemotor.core

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.io.Writer
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class DriveField(val sensor: String? = null) {
    SPEED, ACCELERATION("beschleunigung"), GYROSCOPE("gyroskop"), OBD("obd"), GRAVITY("schwerkraft"),
    MAGNETIC("magnetfeld"), PRESSURE("luftdruck"), POSITION, BEARING, ALTITUDE, DATE, DEVICE;

    companion object {
        val diagnostic = setOf(SPEED, ACCELERATION, GYROSCOPE, OBD)
        val all = entries.toSet()
    }
}

/** Only read the header and tail, even for multi-hour recordings. */
fun driveDuration(file: File): Long? = RandomAccessFile(file, "r").use { input ->
    val start = generateSequence { input.readLine() }.take(8)
        .firstOrNull { it.startsWith("start,") || it.startsWith("start;") }
        ?.split(',', ';')?.getOrNull(1)?.toLongOrNull() ?: return null
    input.seek((input.length() - 8192).coerceAtLeast(0))
    if (input.filePointer > 0) input.readLine()
    val end = generateSequence { input.readLine() }.mapNotNull { line ->
        val cells = line.split(',', ';')
        cells.getOrNull(if (cells.first() == "gps") 2 else 1)?.toLongOrNull()
    }.maxOrNull() ?: return null
    (end - start).coerceAtLeast(0) / 1_000_000_000
}

/**
 * A semicolon export also uses decimal commas: with decimal points, a German Excel reads
 * 5.303157 as five million and 9.5 as a date. The recordings themselves always use points.
 */
class DriveExport(private val fields: Set<DriveField>, private val separator: Char = ',') {
    init {
        require(separator == ',' || separator == ';')
    }

    private val sensors = fields.mapNotNull { it.sensor }.toSet()
    private val gps = listOf(
        DriveField.SPEED, DriveField.SPEED, DriveField.BEARING, DriveField.BEARING,
        DriveField.POSITION, DriveField.POSITION, DriveField.ALTITUDE, DriveField.POSITION,
        DriveField.ALTITUDE, DriveField.DATE,
    )

    private fun decimals(value: String) = if (separator == ';') value.replace('.', ',') else value

    /** Keep the original column positions for replay. Never copy unknown rows into a filtered export. */
    fun write(files: List<File>, destination: File, checkCancelled: () -> Unit = {}) {
        require(files.isNotEmpty() && fields.isNotEmpty())
        ZipOutputStream(destination.outputStream().buffered()).use { zip ->
            val out = zip.bufferedWriter()
            files.forEachIndexed { index, file ->
                checkCancelled()
                zip.putNextEntry(ZipEntry("drive-${index + 1}.csv").apply { time = 315532800000L })
                if (fields == DriveField.all) {
                    file.inputStream().buffered().use { input ->
                        val buffer = ByteArray(65536)
                        val other = if (separator == ';') ','.code.toByte() else ';'.code.toByte()
                        val header = "# FakeMotor-Fahrt 1"
                        input.mark(64)
                        val prefix = ByteArray(header.length + 1)
                        val known = input.read(prefix) == prefix.size &&
                            String(prefix, Charsets.UTF_8).startsWith(header)
                        val convert = known && prefix.last() == other
                        val commaDecimals = known && separator == ';'
                        var lineStart = true
                        var comment = false
                        input.reset()
                        while (true) {
                            checkCancelled()
                            val size = input.read(buffer)
                            if (size < 0) break
                            // All replaced characters are single bytes in UTF-8. Preserve all line endings.
                            // Points in comments belong to the device name or Android version.
                            if (convert || commaDecimals) for (i in 0 until size) {
                                val byte = buffer[i]
                                if (lineStart) comment = byte == '#'.code.toByte()
                                lineStart = byte == '\n'.code.toByte()
                                if (convert && byte == other) buffer[i] = separator.code.toByte()
                                else if (commaDecimals && !comment && byte == '.'.code.toByte()) buffer[i] = ','.code.toByte()
                            }
                            zip.write(buffer, 0, size)
                        }
                    }
                } else filter(file, out, checkCancelled)
                out.flush()
                zip.closeEntry()
            }
        }
    }

    private fun filter(file: File, out: Writer, checkCancelled: () -> Unit) {
        val includeDate = DriveField.DATE in fields
        val includeGps = gps.dropLast(1).any { it in fields }
        var origin: Long? = null
        var rows = 0
        var source = separator
        file.forEachLine { raw ->
            if (++rows % 512 == 0) checkCancelled()
            if (rows == 1) source = if (raw.startsWith("# FakeMotor-Fahrt 1;")) ';' else ','
            val line = if (source == separator) raw else raw.replace(source, separator)
            val type = line.substringBefore(separator)
            when {
                rows == 1 -> {
                    if (!line.startsWith("# FakeMotor-Fahrt 1$separator")) throw IOException("Unknown recording format")
                    out.appendLine(if (DriveField.DEVICE in fields) line else "# FakeMotor-Fahrt 1")
                    out.appendLine("# Relative ns / UTC ms (optional)")
                    if (DriveField.OBD in fields) out.appendLine(ObdSample.HEADER.replace(',', separator))
                    if (includeGps) out.appendLine("# gps,ns,received,speed,accuracy,bearing,accuracy,lat,lon,alt,accuracy,altAccuracy,UTC".replace(',', separator))
                }
                type == "start" -> {
                    val cells = line.split(separator)
                    origin = cells.getOrNull(1)?.toLongOrNull() ?: throw IOException("Missing start")
                    out.appendLine("start${separator}0$separator" + if (includeDate) cells.getOrNull(2).orEmpty() else "")
                }
                type in sensors -> {
                    val start = origin ?: throw IOException("Missing start")
                    val values = line.substringAfter(separator)
                    val time = values.substringBefore(separator).toLongOrNull() ?: return@forEachLine
                    out.append(type).append(separator).append((time - start).toString()).append(separator)
                        .appendLine(decimals(values.substringAfter(separator)))
                }
                type == "gps" && includeGps -> {
                    val start = origin ?: throw IOException("Missing start")
                    val cells = line.split(separator)
                    if (cells.size != 13) return@forEachLine
                    val measured = cells[1].toLongOrNull() ?: return@forEachLine
                    val received = cells[2].toLongOrNull() ?: return@forEachLine
                    out.append("gps").append(separator).append((measured - start).toString())
                        .append(separator).append((received - start).toString())
                    gps.forEachIndexed { i, field ->
                        out.append(separator)
                        if (field in fields) out.append(decimals(cells[i + 3]))
                    }
                    out.appendLine()
                }
            }
        }
        if (origin == null) throw IOException("Missing start")
    }
}
