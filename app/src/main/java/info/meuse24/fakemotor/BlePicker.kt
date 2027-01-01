package info.meuse24.fakemotor

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Intent
import android.location.LocationManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.AdapterChoice
import info.meuse24.fakemotor.core.AdapterScore
import info.meuse24.fakemotor.core.adapterKey
import info.meuse24.fakemotor.core.rankAdapters
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay

/** Foreground discovery only. Selecting a result disposes the scan before the GATT test. */
@SuppressLint("MissingPermission")
@Composable
internal fun AdapterPicker(
    paired: List<Pair<String, String>>, config: ObdConfig, history: List<AdapterScore>,
    select: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val found = remember { mutableStateMapOf<String, String>() }
    var scanning by remember {
        mutableStateOf(Build.VERSION.SDK_INT >= 31 &&
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == android.content.pm.PackageManager.PERMISSION_GRANTED)
    }
    var message by remember { mutableIntStateOf(0) }
    val legacy = Build.VERSION.SDK_INT < 31
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.isNotEmpty() && grants.values.all { it }) scanning = true
        else message = if (legacy) R.string.ble_location else R.string.obd_permission
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { scanning = false }
    if (scanning) {
        DisposableEffect(Unit) {
            var active = true
            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    if (!active) return
                    try {
                        val device = result.device
                        val name = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                            ?: device.name?.takeIf { it.isNotBlank() }
                        if (name != null || device.address !in found) found[device.address] = name.orEmpty()
                    } catch (_: SecurityException) {
                        message = R.string.obd_permission
                        scanning = false
                    }
                }
                override fun onScanFailed(errorCode: Int) {
                    if (active) {
                        message = R.string.ble_failed
                        scanning = false
                    }
                }
            }
            val scanner = try {
                context.getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner
                    ?.also { it.startScan(callback) }
            } catch (_: SecurityException) {
                message = R.string.obd_permission
                null
            } catch (_: IllegalStateException) { null }
            if (scanner == null) {
                if (message == 0) message = R.string.obd_f_bluetooth_off
                scanning = false
            }
            onDispose {
                active = false
                runCatching { scanner?.stopScan(callback) }
            }
        }
        LaunchedEffect(Unit) {
            delay(12_000)
            scanning = false
            if (found.isEmpty()) message = R.string.ble_empty
        }
    }
    if (legacy) Text(stringResource(R.string.ble_location), style = MaterialTheme.typography.bodySmall)
    OutlinedButton(onClick = {
        if (scanning) scanning = false else {
            found.clear()
            message = 0
            if (Build.VERSION.SDK_INT >= 31) {
                permissions.launch(arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT))
            } else {
                val manager = context.getSystemService(LocationManager::class.java)
                if (Build.VERSION.SDK_INT >= 28 && manager?.isLocationEnabled == false) {
                    message = R.string.ble_gps_off
                } else permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
            }
        }
    }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(if (scanning) R.string.ble_stop else R.string.ble_scan))
    }
    if (scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (message != 0) {
        if (message != R.string.ble_location) Text(stringResource(message))
        if (message == R.string.ble_gps_off) {
            TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }) {
                Text(stringResource(R.string.ble_gps))
            }
        } else if (message == R.string.ble_location || message == R.string.obd_permission) {
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    "package:${context.packageName}".toUri()))
            }) { Text(stringResource(R.string.obd_settings)) }
        }
    }
    val current = adapterKey(config.address, config.ble)
    val choices = rankAdapters(
        paired.map { (address, name) -> AdapterChoice(address, false, name) } +
            found.map { (address, name) -> AdapterChoice(address, true, name) },
        history, current,
    )
    var showOthers by remember { mutableStateOf(false) }
    @Composable fun Choice(item: AdapterChoice) {
        val score = history.firstOrNull { it.key == item.key }
        val name = when {
            item.vlink -> "Vgate · ${item.name}"
            item.name.isBlank() || item.name == item.address || item.name.equals("BLE", true) ->
                stringResource(R.string.obd_unnamed)
            else -> item.name
        }
        val transport = if (item.ble) "BLE" else "Classic"
        val status = mutableListOf<String>()
        if (item.key == current) status += stringResource(R.string.obd_saved_device)
        if (score != null) status += stringResource(R.string.obd_verified)
        if (item.key == choices.fastest) status += stringResource(R.string.obd_recommended)
        OutlinedButton(
            onClick = { scanning = false; select(item.address, item.ble) },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(name, color = MaterialTheme.colorScheme.onSurface)
                val period = score?.periodMs?.let { " · $it ms" }.orEmpty()
                Text("$transport · ${item.address.takeLast(5)}$period",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                if (status.isNotEmpty()) Text(status.joinToString(" · "), color = Lime, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    for (item in choices.primary) key(item.key) { Choice(item) }
    if (choices.others.isNotEmpty()) {
        TextButton(onClick = { showOthers = !showOthers }) {
            Text(if (showOthers) stringResource(R.string.obd_hide_others)
                else stringResource(R.string.obd_more_devices, choices.others.size))
        }
        if (showOthers) for (item in choices.others) key(item.key) { Choice(item) }
    }
}
