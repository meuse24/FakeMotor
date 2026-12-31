package info.meuse24.fakemotor

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import info.meuse24.fakemotor.core.PhoneMount
import info.meuse24.fakemotor.core.ObdSample
import info.meuse24.fakemotor.core.SensorInbox
import info.meuse24.fakemotor.core.SpeedFilter
import java.io.IOException

/** Letzter GPS-Wert mit Tempo. */
data class GpsFix(
    val timestampNanos: Long,
    val speed: Float, // m/s
    val speedAccuracy: Float?, // m/s
    val accuracy: Float?, // m
    val delayMillis: Long,
)

data class PhoneStatus(
    val permitted: Boolean = false,
    val gpsOn: Boolean = true,
    val fix: GpsFix? = null,
    /** Letzter Ort, auch ohne Tempo. */
    val position: Position? = null,
    /** Lage und Fahrtrichtung sind bekannt, der Beschleunigungssensor wirkt mit. */
    val aligned: Boolean = false,
    /** Dateiname der laufenden Aufzeichnung. */
    val recording: String? = null,
    val obdRows: Long = 0,
    val recordedKilobytes: Long = 0,
    val recordingError: String? = null,
)

/**
 * GPS und Bewegungssensoren des Handys. [PhoneMount] rechnet sie in Fahrzeugachsen um, über
 * [inbox] gehen sie an den Motor. Magnetfeld, Luftdruck und Schwerkraft werden nur aufgezeichnet.
 */
class PhoneSensors(private val context: Context) {
    val inbox = SensorInbox()

    @Volatile var status = PhoneStatus()
        private set

    private val locations = context.getSystemService(LocationManager::class.java)
    private val sensors = context.getSystemService(SensorManager::class.java)

    // Rückrufe und Schreiben laufen in einem eigenen Thread, damit weder Ton noch Anzeige warten.
    private val thread = HandlerThread("phone-sensors").apply { start() }
    private val handler = Handler(thread.looper)

    // Nur vom Haupt-Thread benutzt
    private var listening = false
    private var wantsRecording = false

    // Nur im Sensor-Thread benutzt
    private val mount = PhoneMount(inbox)
    private val filter = SpeedFilter()
    private var recording: DriveRecording? = null

    fun isPermitted() = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

    fun update(active: Boolean, recording: Boolean) {
        val permitted = isPermitted()
        val listen = active && permitted && LocationManager.GPS_PROVIDER in locations.allProviders
        if (permitted != status.permitted) handler.post { status = status.copy(permitted = permitted) }
        if (listen != listening) {
            listening = listen
            handler.post { if (listen) startGps() else stopGps() }
        }
        val record = recording && listen
        if (record != wantsRecording) {
            wantsRecording = record
            handler.post { if (record) startRecording() else stopRecording() }
        }
    }

    @SuppressLint("MissingPermission") // update() prüft die Freigabe
    private fun startGps() {
        status = status.copy(gpsOn = locations.isProviderEnabled(LocationManager.GPS_PROVIDER), fix = null, position = null, aligned = false)
        mount.reset() // Das Handy kann inzwischen anders stehen.
        filter.reset()
        // Ohne Gyroskop lässt sich die Lage nicht verfolgen, dann bleibt es beim GPS.
        if (sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null) DRIVING_SENSORS.forEach { register(mountListener, it) }
        try {
            locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, gpsListener, thread.looper)
        } catch (e: SecurityException) {
            Log.w("PhoneSensors", "Standortfreigabe fehlt", e)
        }
    }

    private fun stopGps() {
        locations.removeUpdates(gpsListener)
        sensors.unregisterListener(mountListener)
        status = status.copy(fix = null, position = null, aligned = false)
    }

    fun recordObd(file: String, sample: ObdSample) {
        handler.post {
            if (recording?.name == file) record {
                obd(sample)
                status = status.copy(obdRows = status.obdRows + 1, recordedKilobytes = kilobytes)
            }
        }
    }

    private fun startRecording() {
        val started = try {
            DriveRecording.start(context)
        } catch (e: IOException) {
            fail(e)
            return
        }
        recording = started
        status = status.copy(recording = started.name, obdRows = 0, recordedKilobytes = 0, recordingError = null)
        DriveRecording.SENSORS.keys.forEach { register(recordListener, it) }
    }

    private fun register(listener: SensorEventListener, type: Int) {
        sensors.getDefaultSensor(type)?.let { sensors.registerListener(listener, it, SENSOR_PERIOD_MICROS, handler) }
    }

    private fun stopRecording() {
        sensors.unregisterListener(recordListener)
        val finished = recording ?: return
        recording = null
        try {
            finished.close()
            status = status.copy(recording = null)
        } catch (e: IOException) {
            fail(e)
        }
    }

    /** Eine misslungene Aufzeichnung darf die Fahrt nicht stören. */
    private fun fail(e: IOException) {
        Log.e("PhoneSensors", "Aufzeichnung fehlgeschlagen", e)
        sensors.unregisterListener(recordListener)
        try {
            recording?.close()
        } catch (_: IOException) {
        }
        recording = null
        status = status.copy(recording = null, recordingError = context.getString(R.string.recording_failed))
    }

    private inline fun record(write: DriveRecording.() -> Unit) {
        try {
            recording?.write()
        } catch (e: IOException) {
            fail(e)
        }
    }

    private val gpsListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val received = SystemClock.elapsedRealtimeNanos()
            record {
                gps(location, received)
                status = status.copy(recordedKilobytes = kilobytes)
            }
            status = status.copy(
                position = Position(location.latitude, location.longitude, if (location.hasAltitude()) location.altitude else null),
            )
            if (!location.hasSpeed()) return
            val measured = PhoneMount.measuredAt(location.elapsedRealtimeNanos, received)
            val speedAccuracy = if (location.hasSpeedAccuracy()) location.speedAccuracyMetersPerSecond else null
            filter.check(measured, location.speed, speedAccuracy)?.let { speed ->
                mount.onGps(measured, speed)
                inbox.onGps(measured, speed)
            }
            status = status.copy(
                fix = GpsFix(
                    location.elapsedRealtimeNanos,
                    location.speed,
                    speedAccuracy,
                    if (location.hasAccuracy()) location.accuracy else null,
                    (received - location.elapsedRealtimeNanos) / 1_000_000,
                ),
                aligned = mount.isAligned,
            )
        }

        override fun onProviderEnabled(provider: String) {
            status = status.copy(gpsOn = true)
        }

        override fun onProviderDisabled(provider: String) {
            status = status.copy(gpsOn = false)
        }

        // Vor Android 10 ruft das System diese Methode noch auf.
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    private val mountListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val (x, y, z) = event.values
            if (event.sensor.type == Sensor.TYPE_GYROSCOPE) mount.onGyroscope(event.timestamp, x, y, z)
            else mount.onAcceleration(event.timestamp, x, y, z)
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    }

    private val recordListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) = record { sensor(event) }
        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    }

    private companion object {
        val DRIVING_SENSORS = listOf(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE)
        const val SENSOR_PERIOD_MICROS = 20_000 // 50-mal pro Sekunde
    }
}
