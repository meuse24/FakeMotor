package info.meuse24.fakemotor

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** @param refused Android fragt nicht mehr, [ask] öffnet dann die Einstellungen der App */
internal class LocationRequest(val refused: Boolean, val ask: () -> Unit)

/** @param precise für „Echte Fahrt“; für die Außentemperatur reicht der ungefähre Standort */
@Composable
internal fun rememberLocationRequest(model: EngineViewModel, precise: Boolean): LocationRequest {
    val activity = LocalActivity.current
    val needed = if (precise) Manifest.permission.ACCESS_FINE_LOCATION else Manifest.permission.ACCESS_COARSE_LOCATION
    // Nach zweimaligem Ablehnen fragt Android nicht mehr, dann helfen nur die Einstellungen.
    var refused by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        refused = granted[needed] != true && activity?.shouldShowRequestPermissionRationale(needed) == false
        model.updatePhone()
        model.refreshOutside()
    }
    return LocationRequest(refused) {
        if (refused) {
            activity?.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)),
            )
        } else {
            // Android 12 verlangt, den genauen nur gemeinsam mit dem ungefähren zu erfragen.
            request.launch(setOf(needed, Manifest.permission.ACCESS_COARSE_LOCATION).toTypedArray())
        }
    }
}
