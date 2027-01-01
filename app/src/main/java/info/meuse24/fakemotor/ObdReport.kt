package info.meuse24.fakemotor

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import info.meuse24.fakemotor.core.Obd
import info.meuse24.fakemotor.core.ObdTrial
import info.meuse24.fakemotor.core.ObdVehicle
import info.meuse24.fakemotor.core.MebSignal
import info.meuse24.fakemotor.core.ObdBenchmark
import info.meuse24.fakemotor.core.ObdFinding
import info.meuse24.fakemotor.core.ObdLog
import info.meuse24.fakemotor.core.ObdResult
import info.meuse24.fakemotor.core.ObdSensor
import info.meuse24.fakemotor.core.explain
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun ObdFinding.text(): Int = when (this) {
    ObdFinding.CANCELLED -> R.string.obd_f_cancelled
    ObdFinding.NO_PERMISSION -> R.string.obd_permission
    ObdFinding.BLUETOOTH_OFF -> R.string.obd_f_bluetooth_off
    ObdFinding.NOT_PAIRED -> R.string.obd_f_not_paired
    ObdFinding.CONNECT_FAILED -> R.string.obd_f_connect_failed
    ObdFinding.ADAPTER_SILENT -> R.string.obd_f_adapter_silent
    ObdFinding.CONNECTION_LOST -> R.string.obd_f_connection_lost
    ObdFinding.NO_VEHICLE -> R.string.obd_f_no_vehicle
    ObdFinding.REFUSED -> R.string.obd_f_refused
    ObdFinding.SPEED_OK -> R.string.obd_f_speed_ok
    ObdFinding.SPEED_MISSING -> R.string.obd_f_speed_missing
    ObdFinding.PEDAL_OK -> R.string.obd_f_pedal_ok
    ObdFinding.PEDAL_MISSING -> R.string.obd_f_pedal_missing
    ObdFinding.SPEED_NOT_ZERO -> R.string.obd_f_speed_not_zero
    ObdFinding.PEDAL_NOT_ZERO -> R.string.obd_f_pedal_not_zero
    ObdFinding.MIXED_BUS -> R.string.obd_f_mixed_bus
    ObdFinding.SLOW -> R.string.obd_f_slow
    ObdFinding.REPLY_ERRORS -> R.string.obd_f_reply_errors
    ObdFinding.LOW_VOLTAGE -> R.string.obd_f_low_voltage
}

internal fun Context.obdValue(sensor: ObdSensor, value: Float?): String = when {
    value == null -> getString(R.string.obd_missing)
    sensor == ObdSensor.SPEED -> "${value.roundToInt()} km/h"
    else -> "${(value * 100f / 255).roundToInt()} % (${value.roundToInt()}/255)"
}

internal fun Context.vehicleLines(vehicle: ObdVehicle): List<String> = buildList {
    val type = vehicle.type
    add(when {
        type == null -> getString(R.string.obd_diag_unknown)
        type.likelyModel != null -> getString(R.string.obd_diag_likely, type.likelyModel)
        type.manufacturerCode == "TMB" -> "Škoda"
        type.manufacturerCode in setOf("WVW", "WVG", "1V2") -> "Volkswagen"
        type.manufacturerCode in setOf("WAU", "WA1") -> "Audi"
        type.manufacturerCode == "VSS" -> "SEAT / CUPRA"
        else -> "WMI · ${type.manufacturerCode}"
    })
    listOfNotNull(
        type?.typeCode?.let { getString(R.string.obd_diag_type, it) },
        type?.year?.let { getString(R.string.obd_diag_year, it) },
    ).joinToString(" · ").takeIf { it.isNotEmpty() }?.let { add(it) }
    fun detail(label: Int, value: String?) {
        if (value != null) add("${getString(label)} · $value")
    }
    detail(R.string.obd_diag_system, vehicle.system)
    detail(R.string.obd_diag_part, vehicle.part)
    detail(R.string.obd_diag_software, vehicle.software)
}

internal fun Context.probeSummary(log: ObdLog): String = buildString {
    val probes = log.probes()
    if (probes.isEmpty()) return@buildString
    append(getString(R.string.obd_probe_extra_info))
    for ((signal, found) in probes) {
        val label = when (signal) {
            MebSignal.STEERING -> R.string.obd_probe_steering
            MebSignal.TORQUE -> R.string.obd_probe_torque
            MebSignal.RPM -> R.string.obd_probe_rpm
            MebSignal.VOLTAGE -> R.string.obd_probe_voltage
            MebSignal.CURRENT -> R.string.obd_probe_current
        }
        appendLine()
        append(if (found) "✓ " else "– ")
        append("${getString(label)} · ${signal.command}")
    }
}

internal fun Context.testRating(b: ObdBenchmark): String {
    val grade = when {
        b.livePeriodMillis < 150 -> R.string.obd_excellent
        b.livePeriodMillis < 350 -> R.string.obd_very_good
        b.livePeriodMillis < 600 -> R.string.obd_good
        b.livePeriodMillis <= 900 -> R.string.obd_limited
        else -> R.string.obd_too_slow
    }
    return getString(grade) + " · " + getString(R.string.obd_diag_period, b.livePeriodMillis)
}

internal fun Context.testSummary(trial: ObdTrial?, log: ObdLog): String {
    if (log.cancelled) return getString(R.string.obd_f_cancelled)
    if (trial == null) return getString(R.string.obd_test_failed)
    if (trial.accepted.isEmpty()) return getString(R.string.obd_unchanged)
    val profile = if (trial.meb) getString(R.string.obd_meb) else "OBD2"
    val signals = trial.accepted.joinToString(" + ") {
        getString(if (it.sensor == ObdSensor.SPEED) R.string.obd_speed else R.string.obd_accelerator)
    }
    return getString(R.string.obd_applied, profile, signals)
}

/** Vollständiger Testbericht. Enthält weder Bluetooth-Adresse noch Standort. */
internal fun Context.obdReport(
    config: ObdConfig, time: LocalDateTime, log: ObdLog, results: List<ObdResult>, benchmark: ObdBenchmark?,
): String = buildString {
    fun section(title: Int) = append('\n').append(getString(title)).append("\n----------------------------------------\n")
    fun sensor(sensor: ObdSensor) = getString(if (sensor == ObdSensor.SPEED) R.string.obd_speed else R.string.obd_accelerator)
    val version = packageManager.getPackageInfo(packageName, 0).versionName
    appendLine(getString(R.string.obd_r_title))
    appendLine(time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))
    appendLine("FakeMotor $version · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
    appendLine(getString(R.string.obd_r_profile, if (config.elroq) getString(R.string.obd_meb) else "OBD2"))

    appendLine("Bluetooth · " + config.transport)
    if (config.pedalRequest != null) appendLine(getString(R.string.obd_full_range, config.pedalZero, config.pedalFull))

    log.vehicle?.let {
        section(R.string.obd_diag_vehicle)
        vehicleLines(it).forEach(::appendLine)
    }
    section(R.string.obd_r_summary)
    val trial = log.trials.find { it.meb == config.elroq && it.benchmark == benchmark }
    if (log.trials.isNotEmpty()) {
        appendLine(testSummary(trial?.takeIf { log.stage == info.meuse24.fakemotor.core.ObdStage.DONE }, log))
        log.trials.forEach { attempt ->
            val profile = if (attempt.meb) "MEB" else "OBD2"
            appendLine("$profile · " + (attempt.benchmark?.let { testRating(it) } ?: "–"))
            attempt.benchmark?.timings?.forEach {
                appendLine("  ${it.request.command} · ${it.valid}/${it.count} · ${it.lowest}…${it.highest}")
            }
        }
    }
    log.findings(trial?.results ?: results, benchmark).forEach { appendLine("• " + getString(it.text())) }
    appendLine(getString(R.string.obd_r_stage, log.stage.name))
    log.error?.let { appendLine(getString(R.string.obd_r_error, it)) }

    section(R.string.obd_r_adapter)
    log.notes().forEach { (key, value) -> appendLine("$key: $value") }

    section(R.string.obd_r_queries)
    val selected = config.selected
    if (results.isEmpty()) appendLine(getString(R.string.obd_r_none))
    for (r in results) {
        val q = r.request
        appendLine((if (q in selected) "✓ " else "– ") + "${sensor(q.sensor)} · ${q.command} · ${q.bus.name} ${q.bus.header} / ${q.bus.response.ifEmpty { "*" }}")
        appendLine("    ${obdValue(q.sensor, r.value)} · ${r.millis} ms · ${Obd.explain(r.raw)}")
    }

    benchmark?.let { b ->
        section(R.string.obd_r_benchmark)
        appendLine(getString(R.string.obd_benchmark, b.seconds))
        if (b.lost) appendLine(getString(R.string.obd_benchmark_lost))
        for (t in b.timings) {
            appendLine("${sensor(t.request.sensor)} · ${t.request.command}")
            appendLine("    " + getString(R.string.obd_r_times, t.minMillis, t.medianMillis, t.meanMillis, t.p95Millis, t.maxMillis))
            appendLine("    " + getString(R.string.obd_r_rate, b.rate(t), t.count - t.valid, t.count))
            if (t.lowest != null) appendLine("    " + getString(R.string.obd_r_range,
                obdValue(t.request.sensor, t.lowest), obdValue(t.request.sensor, t.highest)))
            t.errors.entries.sortedByDescending { it.value }.take(5).forEach { appendLine("    ${it.value} × ${it.key}") }
        }
        if (b.timings.any { it.count > 0 }) {
            appendLine(getString(R.string.obd_r_live, b.livePeriodMillis, 1000f / b.livePeriodMillis, Obd.LIVE_PAUSE_MILLIS))
        }
    }

    probeSummary(log).takeIf { it.isNotEmpty() }?.let {
        section(R.string.obd_probe_extended)
        appendLine(it)
    }
    section(R.string.obd_r_log)
    log.lines().forEach(::appendLine)
}.replace(Regex("(?i)(?:[0-9a-f]{2}:){5}[0-9a-f]{2}"), "[…]")

internal fun obdReportName(time: LocalDateTime) =
    "FakeMotor-OBD2-" + time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".txt"

/** Schreibt den Bericht in den Zwischenspeicher und gibt ihn zum Teilen frei. */
internal suspend fun Context.shareObdReport(name: String, report: String): Intent = withContext(Dispatchers.IO) {
    RecordingFiles(this@shareObdReport).cleanExports()
    val file = File(cacheDir, "drive-exports").apply { mkdirs() }.resolve(name)
    file.writeText(report)
    val uri = FileProvider.getUriForFile(this@shareObdReport, "$packageName.recordings", file)
    Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, name)
        clipData = ClipData.newRawUri("FakeMotor", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
