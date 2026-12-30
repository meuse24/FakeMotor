package info.meuse24.fakemotor.core

import java.util.Random
import kotlin.math.abs

/**
 * Empfängt Sensorwerte. Einfache Zahlen statt Objekten, damit im Audio-Thread kein Speicher
 * angefordert wird. Zeitstempel geben den Zeitpunkt der Messung an, nicht den des Empfangs.
 */
interface SensorListener {
    fun onVehicleLoad(reading: ObdReading?, now: Long) = Unit

    fun onGps(timestampNanos: Long, speedMps: Float)

    /** Beschleunigung ohne Erdanziehung in m/s²; Fahrzeugachsen: x rechts, y vorn, z oben. */
    fun onAcceleration(timestampNanos: Long, x: Float, y: Float, z: Float)

    /** Hangabtrieb in m/s², bergauf positiv. */
    fun onSlope(acceleration: Float) = Unit
}

/** Gemeinsame Schnittstelle für simulierte und später echte Sensoren. */
interface SensorSource {
    /** Übergibt alle Werte, die bis [nowNanos] eingetroffen sind. */
    fun poll(nowNanos: Long, listener: SensorListener)
}

/** Einstellbare Fehler der simulierten Sensoren. */
data class SensorErrors(
    val gpsDelaySeconds: Float = 0.5f,
    val gpsNoiseMps: Float = 0.3f,
    val accelerationNoise: Float = 0.15f,
    val gpsEnabled: Boolean = true,
)

/** Misst das virtuelle Auto so ungenau und verzögert, wie es ein Handy täte. */
class SimulatedSensors(
    private val car: VirtualCar,
    seed: Long,
    var errors: SensorErrors = SensorErrors(),
) : SensorSource {
    var gpsAvailable = true

    private val random = Random(seed)
    private var nextGps = 0L
    private var nextAcceleration = 0L
    private var bump = 0f

    // Ringpuffer für gemessene, aber noch nicht eingetroffene GPS-Werte
    private val gpsTimes = LongArray(8)
    private val gpsSpeeds = FloatArray(8)
    private var gpsWritten = 0
    private var gpsRead = 0

    override fun poll(nowNanos: Long, listener: SensorListener) {
        if (nowNanos >= nextGps) {
            nextGps = nowNanos + 1_000_000_000L
            val noisy = abs(car.speed + gaussian() * errors.gpsNoiseMps)
            if (gpsAvailable && errors.gpsEnabled && gpsWritten - gpsRead < gpsTimes.size) {
                gpsTimes[gpsWritten % gpsTimes.size] = nowNanos
                gpsSpeeds[gpsWritten % gpsTimes.size] = noisy
                gpsWritten++
            }
        }
        val delay = (errors.gpsDelaySeconds * 1e9f).toLong()
        while (gpsRead < gpsWritten && gpsTimes[gpsRead % gpsTimes.size] + delay <= nowNanos) {
            val slot = gpsRead++ % gpsTimes.size
            listener.onGps(gpsTimes[slot], gpsSpeeds[slot])
        }
        if (nowNanos >= nextAcceleration) {
            nextAcceleration = nowNanos + 20_000_000L
            // Fahrbahnstöße: selten, vor allem senkrecht, stärker bei höherem Tempo
            if (random.nextFloat() < 0.01f) bump = gaussian() * (car.speed / 10f).coerceAtMost(3f)
            val noise = errors.accelerationNoise
            listener.onAcceleration(
                nowNanos,
                car.lateralAcceleration + gaussian() * noise,
                car.acceleration + gaussian() * noise + bump * 0.2f,
                gaussian() * noise + bump,
            )
            bump *= -0.6f
        }
    }

    private fun gaussian() = random.nextGaussian().toFloat()
}
