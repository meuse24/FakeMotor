package info.meuse24.fakemotor

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import info.meuse24.fakemotor.core.DriveExport
import info.meuse24.fakemotor.core.DriveField
import info.meuse24.fakemotor.core.driveDuration
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal fun Context.csvSeparator(): Char = getString(R.string.csv_separator).single()

internal data class RecordedDrive(val file: File, val bytes: Long, val active: Boolean) {
    fun label(): String = try {
        val date = LocalDateTime.parse(file.name.take(19), DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"))
        // Some Android 12 locales produce placeholder text with ofLocalizedDateTime.
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) +
            "  ·  " + date.format(DateTimeFormatter.ofPattern("HH:mm:ss"))
    } catch (_: DateTimeParseException) {
        file.name
    }

    suspend fun duration() = withContext(Dispatchers.IO) {
        try {
            driveDuration(file)
        } catch (_: IOException) {
            null
        }
    }
}

internal class RecordingFiles(private val context: Context) {
    private val cache get() = File(context.cacheDir, "drive-exports")

    fun cleanExports() {
        val expired = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        cache.listFiles()?.filter { it.extension in setOf("zip", "txt") && it.lastModified() < expired }?.forEach { it.delete() }
    }

    suspend fun list() = withContext(Dispatchers.IO) {
        val files = DriveRecording.folder(context).listFiles() ?: throw IOException("Storage unavailable")
        files.filter { it.extension == "csv" && it.isFile }
            .sortedByDescending { it.nameWithoutExtension }
            .map { RecordedDrive(it, it.length(), DriveRecording.isActive(it)) }
    }

    private fun finished(file: File) = file.parentFile == DriveRecording.folder(context) &&
        file.extension == "csv" && file.isFile && !DriveRecording.isActive(file)

    suspend fun delete(files: List<File>) = withContext(Dispatchers.IO) {
        files.count { !finished(it) || !it.delete() }
    }

    suspend fun share(files: List<File>, fields: Set<DriveField>): Intent = withContext(Dispatchers.IO) {
        if (!files.all(::finished)) throw IOException("Recording unavailable")
        cleanExports()
        cache.mkdirs()
        val zip = File.createTempFile("FakeMotor-", ".zip", cache)
        try {
            DriveExport(fields, context.csvSeparator()).write(files, zip) { ensureActive() }
            ensureActive()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.recordings", zip)
            Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("FakeMotor", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (e: Exception) {
            zip.delete()
            throw e
        }
    }
}
