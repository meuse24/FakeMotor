package info.meuse24.fakemotor

import android.Manifest
import androidx.core.net.toUri
import info.meuse24.fakemotor.core.ObdBus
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
import info.meuse24.fakemotor.core.ObdTrial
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
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var extended by rememberSaveable { mutableStateOf(false) }
    var address by rememberSaveable { mutableStateOf("") }
    var ble by rememberSaveable { mutableStateOf(false) }
    var devices by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var denied by remember { mutableStateOf(false) }
    var changeDevice by rememberSaveable { mutableStateOf(false) }
    var enableOnly by rememberSaveable { mutableStateOf(false) }
    val results = remember { mutableStateListOf<ObdResult>() }
    var outcome by remember { mutableStateOf<ObdTrial?>(null) }
    var log by remember { mutableStateOf<ObdLog?>(null) }
    var time by remember { mutableStateOf(LocalDateTime.now()) }
    val current = log
    val benchmark = outcome?.benchmark
    val selected = outcome?.accepted.orEmpty()
    val idle = model.obd.status == R.string.obd_idle

    fun start(device: String, lowEnergy: Boolean) {
        ble = lowEnergy
        address = device
        exportStatus = 0
        results.clear()
        outcome = null
        time = LocalDateTime.now()
        log = ObdLog(SystemClock::elapsedRealtime)
        running = true
    }
    fun ready() {
        if (config.address.isEmpty() || changeDevice) devices = context.obdDevices()
        else if (enableOnly) model.changeObd(config.copy(enabled = true))
        else start(config.address, config.ble)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        denied = !context.canConnectObd()
        if (!denied) ready()
    }
    fun initiate(change: Boolean = false, enable: Boolean = false) {
        changeDevice = change
        enableOnly = enable
        denied = false
        if (Build.VERSION.SDK_INT >= 31 && (change || config.address.isEmpty())) {
            permission.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
        } else if (Build.VERSION.SDK_INT >= 31 && !context.canConnectObd()) {
            permission.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT))
        } else ready()
    }
    if (running && current != null) LaunchedEffect(current) {
        try {
            val meb = when (mode) { 1 -> true; 2 -> false; else -> null }
            val trial = model.obd.test(address, ble, meb, current, extended) {
                if (log === current) results.add(it)
            }
            if (log === current && !current.cancelled && current.stage == ObdStage.DONE) {
                outcome = trial
                model.applyObdTest(address, ble, trial)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (current.error == null) current.error = e.javaClass.simpleName
        } finally {
            if (log === current) {
                if (!current.cancelled && (outcome != null || current.error != null)) {
                    val trial = outcome
                    val tested = trial?.liveConfig(address, ble) ?: ObdConfig(address, trial?.meb ?: current.testingMeb, ble = ble)
                    model.lastObdReport = obdReportName(time) to context.obdReport(tested, time, current, results, trial?.benchmark)
                }
                running = false
            }
        }
    }
    if (!running && config.address.isNotEmpty()) {
        SwitchRow(stringResource(R.string.obd_switch) + " · " + config.transport, config.enabled) { on ->
            if (on) initiate(enable = true) else model.changeObd(config.copy(enabled = false))
        }
    }
    if (!idle && !running) Text(stringResource(R.string.obd_stop_live))
    if (denied) {
        Text(stringResource(R.string.obd_permission))
        TextButton(onClick = {
            context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                "package:${context.packageName}".toUri()))
        }) { Text(stringResource(R.string.obd_settings)) }
    }
    @Composable fun ProfileOptions() {
        Text(stringResource(R.string.obd_diag_intro), style = MaterialTheme.typography.bodySmall)
        ChoiceRow(listOf(0, 1, 2), mode, { mode = it }, showCheck = false) {
            Text(listOf("Auto", "MEB", "OBD2")[it])
        }
        if (mode == 1) Text(stringResource(R.string.obd_meb_hint), style = MaterialTheme.typography.bodySmall)
        if (mode == 2) Text(stringResource(R.string.obd_standard), style = MaterialTheme.typography.bodySmall)
        else {
            SwitchRow(stringResource(R.string.obd_probe_extended), extended) { extended = it }
            if (extended) Text(stringResource(R.string.obd_probe_extra_hint), style = MaterialTheme.typography.bodySmall)
        }
    }
    devices?.let { paired ->
        AlertDialog(
            onDismissRequest = { devices = null },
            title = { Text(stringResource(R.string.obd_choose)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.obd_pair))
                    var advanced by remember { mutableStateOf(false) }
                    SwitchRow(stringResource(R.string.obd_advanced), advanced) { advanced = it }
                    if (advanced) ProfileOptions()
                    val history = remember(config) { model.adapterHistory() }
                    AdapterPicker(paired, config, history) { device, lowEnergy ->
                        devices = null
                        start(device, lowEnergy)
                    }
                    TextButton(onClick = {
                        context.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
                    }) { Text(stringResource(R.string.obd_bluetooth)) }
                }
            },
            confirmButton = {
                TextButton(onClick = { devices = context.obdDevices() }) { Text(stringResource(R.string.obd_refresh)) }
            },
            dismissButton = { TextButton(onClick = { devices = null }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }

    var details by remember(current) { mutableStateOf(false) }
    var options by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.obd_park), style = MaterialTheme.typography.bodyMedium)
            if (config.address.isEmpty()) Text(stringResource(R.string.obd_discovery), style = MaterialTheme.typography.bodySmall)
            Button(enabled = idle || running, onClick = {
                if (running) {
                    log?.cancelled = true
                    running = false
                } else initiate()
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(when {
                    running -> android.R.string.cancel
                    config.address.isEmpty() -> R.string.obd_test
                    else -> R.string.obd_retest
                }))
            }
            if (running && current != null) {
                val progress by produceState(current.stage to 0, current) {
                    while (true) {
                        value = current.stage to current.probes().size
                        delay(200)
                    }
                }
                LinearProgressIndicator(Modifier.fillMaxWidth())
                if (progress.first >= ObdStage.IDENTIFY) {
                    Text(if (current.testingMeb) stringResource(R.string.obd_meb) else "OBD2")
                }
                Text(when (progress.first) {
                    ObdStage.IDENTIFY -> stringResource(R.string.obd_diag_identify)
                    ObdStage.QUERIES -> {
                        val count = results.count { (it.request.bus != ObdBus.AUTO) == current.testingMeb }
                        stringResource(R.string.obd_diag_query, count, Obd.testRequests(current.testingMeb).size)
                    }
                    ObdStage.BENCHMARK -> stringResource(R.string.obd_measuring)
                    ObdStage.EXTRA -> stringResource(R.string.obd_probe_extra_running) + " ${progress.second}/${MebSignal.entries.size}"
                    ObdStage.DONE -> stringResource(R.string.obd_diag_result)
                    else -> stringResource(R.string.obd_diag_connect)
                }, style = MaterialTheme.typography.bodyMedium)
                if (progress.first.ordinal > ObdStage.IDENTIFY.ordinal) current.vehicle?.let { VehicleCard(it) }
            }
        }
    }
    if (!running && current != null) {
        val trial = outcome
        val tested = trial?.liveConfig(address, ble) ?: ObdConfig(address, trial?.meb ?: current.testingMeb, ble = ble)
        val findings = current.findings(trial?.results ?: results, benchmark)
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tested.transport + " · " + context.testSummary(trial, current), style = MaterialTheme.typography.titleMedium)
                if (current.error?.contains("Unsupported BLE serial service") == true) {
                    Text(stringResource(R.string.ble_unsupported))
                } else if (!current.cancelled && (trial == null || results.none { it.value != null })) {
                    findings.firstOrNull()?.let { Text(stringResource(it.text())) }
                }
                current.vehicle?.takeIf { it.type != null }?.let { Text(context.vehicleLines(it).take(2).joinToString(" · ")) }
                benchmark?.let { Text(context.testRating(it), color = MaterialTheme.colorScheme.primary) }
            }
        }
    }
    val last = model.lastObdReport
    OutlinedButton(enabled = last != null && !running, onClick = {
        if (last != null) scope.launch {
            exportStatus = try {
                context.startActivity(Intent.createChooser(context.shareObdReport(last.first, last.second), null))
                0
            } catch (_: IOException) {
                R.string.obd_export_failed
            } catch (_: ActivityNotFoundException) {
                R.string.obd_export_failed
            }
        }
    }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.obd_share)) }
    if (exportStatus != 0) Text(stringResource(exportStatus))
    if (running || !idle) return
    if (last != null) {
        Text(last.first, style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { details = !details }) {
            Text(stringResource(if (details) R.string.obd_diag_hide else R.string.obd_show_report))
        }
        if (details) {
            OutlinedButton(onClick = {
                report = last.second
                export.launch(last.first)
            }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.obd_export)) }
            if (current == null || current.cancelled) Text(last.second, style = MaterialTheme.typography.bodySmall)
        }
    }
    if (details && current != null && !current.cancelled) {
        current.vehicle?.let { VehicleCard(it) }
        current.findings(outcome?.results ?: results, benchmark).forEach { Text("• " + stringResource(it.text())) }
        if (current.probes().isNotEmpty()) Text(context.probeSummary(current))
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
    if (config.address.isEmpty()) return
    TextButton(onClick = { options = !options }) {
        Text(stringResource(R.string.obd_options, config.transport, config.address.takeLast(5)))
    }
    if (options) {
        ProfileOptions()
        OutlinedButton(onClick = { initiate(change = true) }) {
            Text(stringResource(R.string.obd_adapter))
        }
    }
    if (config.enabled && !model.phoneStatus.permitted) {
        val location = rememberLocationRequest(model, precise = true)
        Text(stringResource(R.string.obd_hint), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = location.ask, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(if (location.refused) R.string.grant_location_settings else R.string.grant_location))
        }
    }
    if (options && config.selected.isNotEmpty()) {
        HorizontalDivider()
        Text(stringResource(R.string.obd_diag_active), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.obd_using, config.selected.joinToString { it.command }))
        TextButton(enabled = !running, onClick = { model.changeObd(config.copy(selected = emptyList(), pedalZero = 0f, pedalFull = 255f)) }) {
            Text(stringResource(R.string.obd_default))
        }
        if (config.enabled && config.pedalRequest != null) PedalCalibration(model, config, enabled = true)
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
