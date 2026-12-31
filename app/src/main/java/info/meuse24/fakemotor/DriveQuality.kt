package info.meuse24.fakemotor

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.DriveAnalysis
import info.meuse24.fakemotor.core.DriveSignal
import info.meuse24.fakemotor.core.SignalQuality
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

@Composable
internal fun DriveQuality(drive: RecordedDrive, selected: Boolean) {
    var analysis by remember(drive) { mutableStateOf<DriveAnalysis?>(null) }
    var failed by remember(drive) { mutableStateOf(false) }
    var expanded by remember(drive, selected) { mutableStateOf(selected) }
    LaunchedEffect(drive) {
        try {
            analysis = withContext(Dispatchers.IO) { DriveAnalysis.read(drive.file) { ensureActive() } }
        } catch (_: IOException) {
            failed = true
        }
    }
    val result = analysis
    if (result == null) {
        Text(stringResource(if (failed) R.string.quality_error else R.string.quality_loading),
            Modifier.padding(14.dp), color = Mist)
        return
    }
    if (result.signals.isEmpty()) {
        if (selected) Text(stringResource(R.string.quality_empty), Modifier.padding(14.dp), color = Mist)
        return
    }
    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HorizontalDivider()
        TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) {
            Text(stringResource(if (expanded) R.string.quality_less else R.string.quality_more), color = Lime)
        }
        Text(stringResource(R.string.quality_summary, result.primary.sumOf { it.valid }, result.missing, result.gaps),
            style = MaterialTheme.typography.bodyMedium)
        if (result.primary.size < 2) Text(stringResource(R.string.quality_partial), color = Mist)
        if (expanded) {
            Text(stringResource(R.string.quality_hint, result.seconds), color = Mist, style = MaterialTheme.typography.bodySmall)
            for (row in result.signals) {
                HorizontalDivider()
                SignalDetails(row)
                result.silentSeconds(row)?.let {
                    Text(stringResource(R.string.quality_silent, it), color = Coral, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun SignalDetails(row: SignalQuality) {
    val (label, unit) = when (row.signal) {
        DriveSignal.SPEED -> R.string.obd_speed to "km/h"
        DriveSignal.PEDAL -> R.string.obd_accelerator to "%"
        DriveSignal.TORQUE -> R.string.obd_probe_torque to "Nm"
        DriveSignal.RPM -> R.string.obd_probe_rpm to "rpm"
        DriveSignal.STEERING -> R.string.obd_probe_steering to "°"
        DriveSignal.VOLTAGE -> R.string.obd_probe_voltage to "V"
    }
    Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
    Text(stringResource(R.string.quality_count, row.valid, row.attempts, row.rate))
    if (row.valid == 0) return
    Text(stringResource(R.string.quality_range, row.minimum!!, row.maximum!!, unit, row.firstSeconds!!, row.lastSeconds!!),
        color = Mist, style = MaterialTheme.typography.bodySmall)
    if (row.medianMs != null) {
        Text(stringResource(R.string.quality_interval, row.medianMs!!, row.maxMs!!), color = Mist,
            style = MaterialTheme.typography.bodySmall)
        if (row.signal.primary) Text(stringResource(R.string.quality_gaps, row.gaps),
            color = if (row.gaps > 0) Coral else Lime, style = MaterialTheme.typography.bodySmall)
    }
}
