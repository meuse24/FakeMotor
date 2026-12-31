package info.meuse24.fakemotor

import android.content.ActivityNotFoundException
import android.content.Intent
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.DriveField
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
internal fun Recordings(model: EngineViewModel, modifier: Modifier, diagnostics: @Composable (@Composable () -> Unit) -> Unit) {
    val context = LocalContext.current
    val storage = remember(context) { RecordingFiles(context.applicationContext) }
    var open by rememberSaveable { mutableStateOf(false) }
    var drives by remember { mutableStateOf<List<RecordedDrive>?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var unavailable by remember { mutableStateOf(false) }
    val phone = model.phoneStatus
    LaunchedEffect(phone.recording, refresh, open) {
        try {
            drives = storage.list()
            unavailable = false
        } catch (_: IOException) {
            drives = null
            unavailable = true
        }
    }
    val entries = drives.orEmpty()
    val size = entries.sumOf { if (it.active) maxOf(it.bytes, phone.recordedKilobytes * 1024) else it.bytes }
    val summary = when {
        unavailable -> stringResource(R.string.drives_unavailable)
        drives == null -> stringResource(R.string.drives_loading)
        else -> stringResource(R.string.drives_summary, entries.size, Formatter.formatFileSize(context, size))
    }
    if (!open) {
        diagnostics {
            Card(onClick = { open = true }, modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Panel)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.drives_title), color = Lime, style = MaterialTheme.typography.titleMedium)
                        Text(summary, color = Mist)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Lime)
                }
            }
        }
        return
    }

    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(setOf<File>()) }
    val available = remember(entries) { entries.filterNot { it.active }.map { it.file } }
    val chosen = remember(available, selected) { available.filter { it in selected } }
    var deleting by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<Job?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var error by remember { mutableIntStateOf(0) }
    fun close() { open = false }
    BackHandler { close() }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxSize().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = ::close) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.screen_diagnostics))
                }
                Text(stringResource(R.string.drives_title), style = MaterialTheme.typography.titleLarge)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(summary, Modifier.weight(1f), color = Mist)
                if (available.isNotEmpty()) {
                    val all = chosen.size == available.size
                    TextButton(onClick = { selected = if (all) emptySet() else available.toSet() }) {
                        Text(stringResource(if (all) R.string.drives_clear else R.string.drives_all))
                    }
                }
            }
            if (unavailable) TextButton(onClick = { refresh++ }) { Text(stringResource(R.string.drives_retry)) }
            if (drives?.isEmpty() == true) Text(stringResource(R.string.drives_empty), Modifier.padding(vertical = 24.dp))
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries, key = { it.file.name }) { drive ->
                    val checked = !drive.active && drive.file in selected
                    val duration by produceState<Long?>(null, drive) {
                        if (!drive.active) value = drive.duration()
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = if (checked) Steel else Panel)) {
                        Row(Modifier.fillMaxWidth().toggleable(checked, enabled = !drive.active, role = Role.Checkbox) {
                            selected = if (it) selected + drive.file else selected - drive.file
                        }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(drive.label(), style = MaterialTheme.typography.titleMedium)
                                if (drive.active) Text(stringResource(R.string.recording_running, phone.recordedKilobytes), color = Lime)
                                else Text((duration?.let { DateUtils.formatElapsedTime(it) } ?: "–") +
                                    "  ·  " + Formatter.formatFileSize(context, drive.bytes), color = Mist)
                            }
                            if (!drive.active) Checkbox(checked, onCheckedChange = null)
                        }
                        if (!drive.active && (drive.file == available.firstOrNull() || (checked && chosen.size == 1))) {
                            DriveQuality(drive, checked && chosen.size == 1)
                        }
                    }
                }
            }
            if (available.isNotEmpty()) {
                Text(stringResource(R.string.drives_selected, chosen.size), Modifier.padding(top = 8.dp), color = Mist)
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { deleting = true }, enabled = chosen.isNotEmpty(), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Delete, null)
                        Text(stringResource(R.string.drives_delete), Modifier.padding(start = 4.dp))
                    }
                    Button(onClick = { sharing = true }, enabled = chosen.isNotEmpty(), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Share, null)
                        Text(stringResource(R.string.drives_share), Modifier.padding(start = 4.dp))
                    }
                }
            }
        }
    }

    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text(stringResource(R.string.drives_delete_title)) },
        text = { Text(stringResource(R.string.drives_confirm, chosen.size, Formatter.formatFileSize(context,
            entries.filter { it.file in selected && !it.active }.sumOf { it.bytes }))) },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.cancel)) } },
        confirmButton = {
            TextButton(onClick = {
                deleting = false
                busy = scope.launch {
                    try {
                        if (storage.delete(chosen) > 0) error = R.string.drives_delete_error
                    } catch (_: IOException) {
                        error = R.string.drives_delete_error
                    } finally {
                        selected = emptySet()
                        refresh++
                        busy = null
                    }
                }
            }) { Text(stringResource(R.string.drives_delete), color = Coral) }
        },
    )
    if (sharing) ShareOptions(chosen.size, { sharing = false }) { fields ->
        sharing = false
        exporting = true
        busy = scope.launch {
            try {
                val intent = storage.share(chosen, fields)
                context.startActivity(Intent.createChooser(intent, null))
            } catch (_: IOException) {
                error = R.string.drives_export_error
            } catch (_: ActivityNotFoundException) {
                error = R.string.drives_export_error
            } finally {
                exporting = false
                busy = null
            }
        }
    }
    if (busy != null) AlertDialog(
        onDismissRequest = {},
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.drives_busy))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            if (exporting) TextButton(onClick = { busy?.cancel() }) { Text(stringResource(R.string.cancel)) }
        },
    )
    if (error != 0) AlertDialog(
        onDismissRequest = { error = 0 }, text = { Text(stringResource(error)) },
        confirmButton = { TextButton(onClick = { error = 0 }) { Text(stringResource(android.R.string.ok)) } },
    )
}

@Composable
private fun ShareOptions(count: Int, close: () -> Unit, share: (Set<DriveField>) -> Unit) {
    var fields by remember { mutableStateOf(DriveField.diagnostic) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.drives_export, count)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(fields == DriveField.diagnostic, { fields = DriveField.diagnostic },
                        label = { Text(stringResource(R.string.screen_diagnostics)) })
                    FilterChip(fields == DriveField.all, { fields = DriveField.all },
                        label = { Text(stringResource(R.string.drives_full)) })
                }
                Text(stringResource(R.string.drives_custom), color = Mist)
                for (field in DriveField.entries) {
                    if (field == DriveField.POSITION) Section(stringResource(R.string.drives_sensitive))
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(field in fields, role = Role.Checkbox) {
                        fields = if (it) fields + field else fields - field
                    }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(field in fields, null)
                        Text(stringResource(field.label()), Modifier.padding(start = 10.dp))
                    }
                }
            }
        },
        confirmButton = {
            Column {
                val gps = DriveField.POSITION in fields
                Text(stringResource(if (gps) R.string.drives_with_gps else R.string.drives_no_gps),
                    color = if (gps) Coral else Mist, style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = close) { Text(stringResource(R.string.cancel)) }
                    Button(onClick = { share(fields) }, enabled = fields.isNotEmpty()) { Text(stringResource(R.string.drives_zip)) }
                }
            }
        },
    )
}

private fun DriveField.label() = when (this) {
    DriveField.OBD -> R.string.field_obd
    DriveField.SPEED -> R.string.field_speed
    DriveField.ACCELERATION -> R.string.field_acceleration
    DriveField.GYROSCOPE -> R.string.field_gyroscope
    DriveField.GRAVITY -> R.string.field_gravity
    DriveField.MAGNETIC -> R.string.field_magnetic
    DriveField.PRESSURE -> R.string.field_pressure
    DriveField.POSITION -> R.string.field_position
    DriveField.BEARING -> R.string.field_bearing
    DriveField.ALTITUDE -> R.string.field_altitude
    DriveField.DATE -> R.string.field_date
    DriveField.DEVICE -> R.string.field_device
}
