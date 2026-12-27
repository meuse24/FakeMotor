package info.meuse24.fakemotor

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.os.SystemClock
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Einmaliger ungefährer Ort für die Außentemperatur, meist aus WLAN und Mobilfunk. */
class RoughLocation(private val context: Context) {
    private val locations = context.getSystemService(LocationManager::class.java)

    fun isPermitted() = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

    /** Null ohne Freigabe oder wenn sich in kurzer Zeit kein Ort findet. */
    @SuppressLint("MissingPermission") // wird hier geprüft
    suspend fun find(): Position? {
        if (!isPermitted()) return null
        val location = try {
            recent() ?: providers().firstNotNullOfOrNull { withTimeoutOrNull(TIMEOUT_MILLIS) { current(it) } }
        } catch (_: SecurityException) {
            null // Freigabe gerade entzogen
        } ?: return null
        return Position(location.latitude, location.longitude, if (location.hasAltitude()) location.altitude else null)
    }

    /** Sparsame Quellen zuerst. GPS hilft, wenn es keine Ortung über WLAN und Mobilfunk gibt. */
    private fun providers(): List<String> {
        val fused = if (Build.VERSION.SDK_INT >= 31) LocationManager.FUSED_PROVIDER else null
        // Vor Android 12 verlangt GPS die genaue Freigabe.
        val gps = LocationManager.GPS_PROVIDER.takeIf {
            Build.VERSION.SDK_INT >= 31 || context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
        return listOfNotNull(fused, LocationManager.NETWORK_PROVIDER, gps)
            .filter { it in locations.allProviders && locations.isProviderEnabled(it) }
    }

    /** Ein Ort, den das Handy vor Kurzem ohnehin bestimmt hat. */
    @SuppressLint("MissingPermission")
    private fun recent(): Location? {
        val oldest = SystemClock.elapsedRealtimeNanos() - MAX_AGE_NANOS
        return providers().mapNotNull { locations.getLastKnownLocation(it) }
            .filter { it.elapsedRealtimeNanos >= oldest }
            .maxByOrNull { it.elapsedRealtimeNanos }
    }

    @SuppressLint("MissingPermission")
    private suspend fun current(provider: String): Location? =
        suspendCancellableCoroutine { waiting ->
            if (Build.VERSION.SDK_INT >= 30) {
                val cancel = CancellationSignal()
                waiting.invokeOnCancellation { cancel.cancel() }
                locations.getCurrentLocation(provider, cancel, context.mainExecutor) { if (waiting.isActive) waiting.resume(it) }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        if (waiting.isActive) waiting.resume(location)
                    }

                    // Vor Android 11 haben diese Methoden keine Vorgabe.
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit

                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                }
                waiting.invokeOnCancellation { locations.removeUpdates(listener) }
                @Suppress("DEPRECATION")
                locations.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }
        }

    private companion object {
        const val TIMEOUT_MILLIS = 20_000L
        const val MAX_AGE_NANOS = 30 * 60 * 1_000_000_000L
    }
}
