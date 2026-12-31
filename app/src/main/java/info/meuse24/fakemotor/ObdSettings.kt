package info.meuse24.fakemotor

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.ObdStage
import info.meuse24.fakemotor.core.MebSignal
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import java.io.IOException
import java.time.LocalDateTime
import kotlin.math.roundToInt
import info.meuse24.fakemotor.core.ObdSensor
import info.meuse24.fakemotor.core.Obd
import info.meuse24.fakemotor.core.ObdBenchmark
import info.meuse24.fakemotor.core.ObdLog
import info.meuse24.fakemotor.core.ObdResult
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun obdLabel(model: EngineViewModel): String {
    val reading = model.obdReading
    if (model.obd.status != R.string.obd_active) return stringResource(model.obd.status)
    // Ohne neue Bluetooth-Antwort muss auch die Anzeige von allein ablaufen.
    val now by produceState(SystemClock.elapsedRealtimeNanos(), reading) {
        do {
            value = SystemClock.elapsedRealtimeNanos()
            val next = listOf(reading.speedTime, reading.pedalTime)
                .map { it + 900_000_001L }.filter { it > value }.minOrNull() ?: break
            delay((next - value) / 1_000_000L + 1)
        } while (true)
    }
    if (!reading.hasSpeed(now) && !reading.hasPedal(now)) return stringResource(R.string.obd_no_data)
    val speed = if (reading.hasSpeed(now)) stringResource(R.string.obd_speed) else "GPS"
    val pedal = reading.pedal
    val load = when {
        pedal != null && reading.hasPedal(now) -> stringResource(R.string.obd_pedal, (pedal * 100).roundToInt())
        else -> stringResource(R.string.obd_estimate)
    }
    return "OBD2 · $speed · $load"
}

@Composable
internal fun ObdSettings(model: EngineViewModel) {
    val context = LocalContext.current
    val config = model.obdConfig
    var devices by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var denied by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        denied = !allowed
        if (allowed) devices = context.obdDevices()
    }
    fun choose() {
        denied = false
        if (Build.VERSION.SDK_INT >= 31 && !context.canConnectObd()) {
            permission.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else devices = context.obdDevices()
    }

    SwitchRow(stringResource(R.string.obd_switch), config.enabled) { on ->
        if (on && (config.address.isEmpty() || !context.canConnectObd())) choose()
        else model.changeObd(config.copy(enabled = on))
    }
    if (denied) Text(stringResource(R.string.obd_permission))
    if (config.enabled) {
        Text(stringResource(R.string.obd_hint), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = ::choose, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.obd_adapter, config.address.takeLast(5)))
        }
        ChoiceRow(listOf(false, true), config.elroq, { model.changeObd(config.copy(elroq = it)) }) {
            Text(if (it) "Škoda Elroq" else "OBD2")
        }
        Text(stringResource(if (config.elroq) R.string.obd_elroq else R.string.obd_standard),
            style = MaterialTheme.typography.bodySmall)
        if (model.obd.status == R.string.obd_idle) {
            key(config.address, config.elroq) { ObdTestPanel(model, config) }
        } else Text(stringResource(R.string.obd_stop_live), style = MaterialTheme.typography.bodySmall)
    }
    devices?.let { paired ->
        AlertDialog(
            onDismissRequest = { devices = null },
            title = { Text(stringResource(R.string.obd_choose)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.obd_pair))
                    paired.forEach { (address, name) ->
                        TextButton(onClick = {
                            model.changeObd(config.copy(address = address, enabled = true))
                            devices = null
                        }) { Text("$name · ${address.takeLast(5)}") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { devices = context.obdDevices() }) { Text(stringResource(R.string.obd_refresh)) }
            },
            dismissButton = { TextButton(onClick = { devices = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}

/** Vollgas-Abgleich. Ohne ihn gilt der höchste mögliche Rohwert 255, den viele Autos nie erreichen. */
@Composable
private fun PedalCalibration(model: EngineViewModel, config: ObdConfig, enabled: Boolean) {
    var measuring by remember { mutableStateOf(false) }
    var value by remember { mutableStateOf<Float?>(null) }
    var message by remember { mutableIntStateOf(0) }
    if (measuring) LaunchedEffect(Unit) {
        try {
            val full = model.obd.measurePedal(config) { value = it }
            message = if (full == null) R.string.obd_full_missing else R.string.obd_full_done
            if (full != null) model.changeObd(config.copy(pedalFull = full))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            message = R.string.obd_full_failed
        } finally {
            measuring = false
        }
    }
    Text(
        if (config.pedalFull < 255f) stringResource(R.string.obd_full_range, config.pedalZero, config.pedalFull)
        else stringResource(R.string.obd_full_none), style = MaterialTheme.typography.bodySmall,
    )
    OutlinedButton(onClick = { message = 0; value = null; measuring = true },
        enabled = enabled && !measuring, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.obd_full))
    }
    if (measuring) Text(value?.let { stringResource(R.string.obd_full_now, it) } ?: stringResource(R.string.obd_full_connecting))
    if (message != 0) Text(stringResource(message))
}

@Composable
private fun ObdTestPanel(model: EngineViewModel, config: ObdConfig) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by rememberSaveable { mutableStateOf("") }
    var exportStatus by remember { mutableIntStateOf(0) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            exportStatus = try {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri)).bufferedWriter().use { it.write(report) }
                }
                R.string.obd_saved
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                R.string.obd_export_failed
            }
        }
    }
    var running by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val results = remember { mutableStateListOf<ObdResult>() }
    var benchmark by remember { mutableStateOf<ObdBenchmark?>(null) }
    var log by remember { mutableStateOf<ObdLog?>(null) }
    var time by remember { mutableStateOf(LocalDateTime.now()) }
    var extended by remember { mutableStateOf(config.elroq) }
    val current = log
    if (running && current != null) LaunchedEffect(current) {
        try {
            model.obd.test(config, current, extended, { if (log === current) results.add(it) }, { if (log === current) benchmark = it })
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        } finally {
            // Nach Abbruch und sofortigem Neustart läuft schon der nächste Test.
            if (log === current) running = false
        }
    }
    var details by remember(current) { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.obd_diag_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.obd_park), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.obd_diag_intro), style = MaterialTheme.typography.bodySmall)
            if (config.elroq) {
                androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = extended, onCheckedChange = { extended = it }, enabled = !running)
                    Text(stringResource(R.string.obd_probe_extended))
                }
                if (extended) Text(stringResource(R.string.obd_probe_extra_hint), style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = {
                if (!running) {
                    exportStatus = 0
                    results.clear()
                    benchmark = null
                    failed = false
                    time = LocalDateTime.now()
                    log = ObdLog(SystemClock::elapsedRealtime)
                } else log?.cancelled = true
                running = !running
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (running) android.R.string.cancel else R.string.obd_test))
            }
            if (running && current != null) {
                val progress by produceState(current.stage to 0, current) {
                    while (true) {
                        value = current.stage to current.probes().size
                        delay(200)
                    }
                }
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(when (progress.first) {
                    ObdStage.IDENTIFY -> stringResource(R.string.obd_diag_identify)
                    ObdStage.QUERIES -> stringResource(R.string.obd_diag_query, results.size, Obd.testRequests(config.elroq).size)
                    ObdStage.BENCHMARK -> stringResource(R.string.obd_measuring)
                    ObdStage.EXTRA -> stringResource(R.string.obd_probe_extra_running) + " ${progress.second}/${MebSignal.entries.size}"
                    ObdStage.DONE -> stringResource(R.string.obd_diag_result)
                    else -> stringResource(R.string.obd_diag_connect)
                }, style = MaterialTheme.typography.bodyMedium)
                if (progress.first.ordinal > ObdStage.IDENTIFY.ordinal) current.vehicle?.let { VehicleCard(it) }
            }
        }
    }
    if (failed) Text(stringResource(R.string.obd_test_failed))
    val selected = Obd.select(config.elroq, results.filter { it.value != null }.map { it.request })
    if (!running && current != null) {
        current.vehicle?.let { VehicleCard(it) }
        Text(stringResource(R.string.obd_diag_result), style = MaterialTheme.typography.titleMedium)
        for (request in selected) {
            val value = results.first { it.request == request }.value
            val label = if (request.sensor == ObdSensor.SPEED) R.string.obd_speed else R.string.obd_accelerator
            Text(stringResource(label) + " · " + context.obdValue(request.sensor, value), style = MaterialTheme.typography.titleSmall)
        }
        benchmark?.takeIf { b -> !b.lost && b.timings.any { it.count > 0 } }?.let {
            Text(stringResource(R.string.obd_diag_period, it.livePeriodMillis), color = MaterialTheme.colorScheme.primary)
        }
        val probes = current.probes()
        if (probes.isNotEmpty()) {
            Text(stringResource(R.string.obd_diag_extra, probes.values.count { it }, probes.size))
        }
        for (finding in current.findings(results, benchmark)) {
            Text("• " + stringResource(finding.text()), style = MaterialTheme.typography.bodyMedium)
        }
        if (!failed && !current.cancelled && current.stage == ObdStage.DONE && results.size == Obd.testRequests(config.elroq).size && selected.isNotEmpty()) {
            val zero = results.firstOrNull { it.request in selected && it.request.absolutePedal }?.value ?: 0f
            Button(onClick = {
                val samePedal = selected.firstOrNull { it.sensor == ObdSensor.PEDAL } == config.pedalRequest
                model.changeObd(config.copy(selected = selected, pedalZero = zero, pedalFull = if (samePedal) config.pedalFull else 255f))
             },
                modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.obd_apply)) }
        }
        OutlinedButton(onClick = {
            val text = context.obdReport(config, time, current, results, benchmark)
            scope.launch {
                exportStatus = try {
                    context.startActivity(Intent.createChooser(context.shareObdReport(obdReportName(time), text), null))
                    0
                } catch (_: IOException) {
                    R.string.obd_export_failed
                } catch (_: ActivityNotFoundException) {
                    R.string.obd_export_failed
                }
            }
        }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.obd_share)) }
        OutlinedButton(onClick = {
            report = context.obdReport(config, time, current, results, benchmark)
            export.launch(obdReportName(time))
        }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.obd_export)) }
        if (exportStatus != 0) Text(stringResource(exportStatus))
    }
    if (!running && current != null && results.isNotEmpty()) {
        if (current.probes().isNotEmpty()) {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Text(context.probeSummary(current), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        TextButton(onClick = { details = !details }) {
            Text(if (details) stringResource(R.string.obd_diag_hide) else stringResource(R.string.obd_diag_details, results.size))
        }
    }
    if (details && !running) {
        benchmark?.let { b ->
            Text(stringResource(R.string.obd_benchmark, b.seconds))
            if (b.lost) Text(stringResource(R.string.obd_benchmark_lost))
            for (t in b.timings) {
                val name = stringResource(if (t.request.sensor == ObdSensor.SPEED) R.string.obd_speed else R.string.obd_accelerator)
                Text(stringResource(R.string.obd_timing, name, t.meanMillis, t.maxMillis, b.rate(t), t.count - t.valid, t.count),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        for (result in results) {
            val request = result.request
            val label = stringResource(when (request.sensor) {
                ObdSensor.SPEED -> R.string.obd_speed
                ObdSensor.PEDAL -> R.string.obd_accelerator
            })
            val value = context.obdValue(request.sensor, result.value)
            Text((if (request in selected) "✓ " else "") + "$label · $value")
            Text("${request.bus.header} · ${request.command} · ${result.millis} ms · ${result.raw}",
                style = MaterialTheme.typography.bodySmall)
        }
    }
    if (config.selected.isNotEmpty()) {
        HorizontalDivider()
        Text(stringResource(R.string.obd_diag_active), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.obd_using, config.selected.joinToString { it.command }))
        TextButton(enabled = !running, onClick = { model.changeObd(config.copy(selected = emptyList(), pedalZero = 0f, pedalFull = 255f)) }) {
            Text(stringResource(R.string.obd_default))
        }
        if (config.pedalRequest != null) PedalCalibration(model, config, enabled = !running)
    }
}

@Composable
internal fun VehicleCard(vehicle: info.meuse24.fakemotor.core.ObdVehicle) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.obd_diag_vehicle), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary)
            LocalContext.current.vehicleLines(vehicle).forEachIndexed { index, line ->
                Text(line, style = if (index == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
