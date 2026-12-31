package info.meuse24.fakemotor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Ersetzt in „Live“ die Pedale: Freigabe oder GPS-Empfang, darunter die Aufzeichnung. */
@Composable
internal fun RealDrivePanel(model: EngineViewModel, modifier: Modifier) {
    val phone = model.phoneStatus
    if (phone.permitted) AskForNotifications()
    BoxWithConstraints(modifier) {
        val height = maxHeight
        Column(Modifier.fillMaxWidth().height(height), verticalArrangement = Arrangement.SpaceEvenly) {
            if (height >= 174.dp && phone.permitted) {
                AccelerationPlot(model, Modifier.fillMaxWidth().height(minOf(112.dp, height - 120.dp)))
            }
            LiveControls(model)
        }
    }
}

@Composable
private fun LiveControls(model: EngineViewModel) {
    val phone = model.phoneStatus
    if (phone.permitted) {
        Row(
            Modifier.fillMaxWidth().height(48.dp).background(Panel, RoundedCornerShape(9.dp)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (model.obdConfig.enabled && model.controls.ignitionOn) {
                FitText(obdLabel(model), 14, Modifier.weight(1f), Mist)
            } else {
                FitText("GPS", 12, Modifier.weight(1f), Mist)
                FitText(if (phone.aligned) stringResource(R.string.sensors_active, phone.label()) else phone.label(), 15)
            }
        }
    } else PermissionButton(model)
    Row(
        Modifier.fillMaxWidth().height(48.dp).border(1.dp, Steel, RoundedCornerShape(9.dp))
            .toggleable(model.recordDrives, role = Role.Switch, onValueChange = model::changeRecordDrives)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val text = phone.recordingError
            ?: phone.recording?.let {
                if (model.obdConfig.enabled) stringResource(R.string.record_obd_running, phone.recordedKilobytes, phone.obdRows)
                else stringResource(R.string.recording_running, phone.recordedKilobytes)
            } ?: stringResource(if (model.obdConfig.enabled) R.string.record_obd else R.string.record_drives)
        FitText(text, 14, Modifier.weight(1f), if (phone.recordingError != null) Coral else Mist)
        Switch(model.recordDrives, onCheckedChange = null, Modifier.padding(start = 8.dp))
    }
}

/** Fragt einmal je App-Start. Ohne Freigabe läuft die Fahrt trotzdem, nur unsichtbar. */
@Composable
private fun AskForNotifications() {
    if (Build.VERSION.SDK_INT < 33) return
    val activity = LocalActivity.current ?: return
    var asked by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        val granted = activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted && !asked) {
            asked = true
            request.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun PermissionButton(model: EngineViewModel) {
    val location = rememberLocationRequest(model, precise = true)
    Button(onClick = location.ask, Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(9.dp)) {
        FitText(stringResource(if (location.refused) R.string.grant_location_settings else R.string.grant_location), 15, color = Ink)
    }
}
