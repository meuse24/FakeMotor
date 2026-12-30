package info.meuse24.fakemotor

import android.Manifest
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt
import info.meuse24.fakemotor.core.ObdSensor
import kotlinx.coroutines.CancellationException

@Composable
internal fun obdLabel(model: EngineViewModel): String {
    val reading = model.obdReading
    val now = SystemClock.elapsedRealtimeNanos()
    if (model.obd.status != R.string.obd_active) return stringResource(model.obd.status)
    val speed = if (reading.hasSpeed(now)) stringResource(R.string.obd_speed) else "GPS"
    val pedal = reading.pedal
    val load = when {
        reading.hasTorque(now) -> "${reading.torqueNm} Nm"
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

    Section(stringResource(R.string.obd_section))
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
        Text(obdLabel(model))
        if (model.obd.status == R.string.obd_idle) {
            key(config) { ObdTestPanel(model.obd, config) }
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

@Composable
private fun ObdTestPanel(connection: ObdConnection, config: ObdConfig) {
    var running by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val results = remember { mutableStateListOf<ObdConnection.Result>() }
    if (running) LaunchedEffect(Unit) {
        try {
            connection.test(config) { results.add(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        } finally {
            running = false
        }
    }
    OutlinedButton(onClick = {
        if (!running) {
            results.clear()
            failed = false
        }
        running = !running
    }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(if (running) android.R.string.cancel else R.string.obd_test))
    }
    if (failed) Text(stringResource(R.string.obd_test_failed))
    for (result in results) {
        val label = stringResource(when (result.sensor) {
            ObdSensor.SPEED -> R.string.obd_speed
            ObdSensor.PEDAL -> R.string.obd_accelerator
            ObdSensor.TORQUE -> R.string.obd_torque
            ObdSensor.RPM -> R.string.obd_rpm
        })
        val value = result.value?.let {
            when (result.sensor) {
                ObdSensor.SPEED -> "$it km/h"
                ObdSensor.PEDAL -> "${(it * 100f / 255).roundToInt()} %"
                ObdSensor.TORQUE -> "$it Nm"
                ObdSensor.RPM -> "$it rpm"
            }
        } ?: stringResource(R.string.obd_missing)
        Text("$label · $value")
        Text("${result.sensor.command(config.elroq)} · ${result.millis} ms · ${result.raw}",
            style = MaterialTheme.typography.bodySmall)
    }
}
