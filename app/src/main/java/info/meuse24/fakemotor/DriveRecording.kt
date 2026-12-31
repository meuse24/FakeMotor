package info.meuse24.fakemotor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.location.Location
import android.os.Build
import android.os.SystemClock
import info.meuse24.fakemotor.core.ObdSample
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Schreibt eine echte Fahrt als CSV, eine Zeile je Messwert: Art, Zeitstempel, Werte. Die Achsen
 * sind die des Handys, nicht die des Autos. Alle Zeitstempel sind Nanosekunden seit dem
 * Einschalten des Handys. Nicht threadsicher.
 */
class DriveRecording private constructor(private val file: File, private val separator: Char) : Closeable {
    private val out = file.bufferedWriter()
    private val line = StringBuilder()
    private var written = 0L

    val name: String get() = file.name
    val kilobytes: Long get() = written / 1024

    init {
        line.append("# FakeMotor-Fahrt 1, ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n")
        line.append("# start,Nanosekunden,UTC-Millisekunden\n")
        line.append("# gps,Nanosekunden,empfangen,Tempo,Tempofehler,Richtung,Richtungsfehler,")
        line.append("Breite,Länge,Höhe,Fehler,Höhenfehler,UTC-Millisekunden (fehlende Werte leer)\n")
        line.append("# ${SENSORS.values.joinToString(" ")},Nanosekunden,Werte in Handyachsen\n")
        line.append(ObdSample.HEADER).append('\n')
        line.append("start,${SystemClock.elapsedRealtimeNanos()},${System.currentTimeMillis()}\n")
        writeLine()
    }

    fun gps(l: Location, receivedNanos: Long) {
        line.append("gps,").append(l.elapsedRealtimeNanos).append(',').append(receivedNanos)
        value(l.hasSpeed(), l.speed)
        value(l.hasSpeedAccuracy(), l.speedAccuracyMetersPerSecond)
        value(l.hasBearing(), l.bearing)
        value(l.hasBearingAccuracy(), l.bearingAccuracyDegrees)
        line.append(',').append(l.latitude).append(',').append(l.longitude).append(',')
        if (l.hasAltitude()) line.append(l.altitude)
        value(l.hasAccuracy(), l.accuracy)
        value(l.hasVerticalAccuracy(), l.verticalAccuracyMeters)
        line.append(',').append(l.time).append('\n')
        writeLine()
        // Einmal pro Sekunde sichern, damit ein Absturz höchstens die letzten Werte kostet
        out.flush()
    }

    fun obd(sample: ObdSample) {
        line.append(sample.row()).append('\n')
        writeLine()
    }

    fun sensor(event: SensorEvent) {
        line.append(SENSORS[event.sensor.type] ?: return).append(',').append(event.timestamp)
        for (value in event.values) line.append(',').append(value)
        line.append('\n')
        writeLine()
    }

    override fun close() {
        try {
            out.close()
        } finally {
            synchronized(Companion) { active.remove(file) }
        }
    }

    private fun value(present: Boolean, value: Float) {
        line.append(',')
        if (present) line.append(value)
    }

    private fun writeLine() {
        if (separator != ',') {
            for (i in line.indices) if (line[i] == ',') line[i] = separator
        }
        out.append(line)
        written += line.length
        line.setLength(0)
    }

    companion object {
        val SENSORS = mapOf(
            Sensor.TYPE_ACCELEROMETER to "beschleunigung",
            Sensor.TYPE_GYROSCOPE to "gyroskop",
            Sensor.TYPE_GRAVITY to "schwerkraft",
            Sensor.TYPE_MAGNETIC_FIELD to "magnetfeld",
            Sensor.TYPE_PRESSURE to "luftdruck",
        )

        private val active = mutableSetOf<File>()

        @Synchronized
        internal fun isActive(file: File) = file in active

        // Ein schneller Neustart darf die letzte Fahrt nicht überschreiben.
        @Synchronized
        fun start(context: Context): DriveRecording {
            val dir = folder(context)
            val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date())
            var file = File(dir, "$stamp.csv")
            var n = 1
            while (!file.createNewFile()) file = File(dir, "$stamp-${n++}.csv")
            return DriveRecording(file, context.csvSeparator()).also { active.add(file) }
        }

        internal fun folder(context: Context): File =
            context.getExternalFilesDir("fahrten") ?: throw IOException("Speicher nicht verfügbar")
    }
}
