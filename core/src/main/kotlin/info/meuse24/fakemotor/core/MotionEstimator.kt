package info.meuse24.fakemotor.core

import kotlin.math.abs
import kotlin.math.exp

/**
 * Schätzt die Bewegung: Die Beschleunigung schreibt das Tempo fort, das seltene und verspätete
 * GPS korrigiert es. Jeder GPS-Wert wird mit der Schätzung zum Zeitpunkt der Messung verglichen,
 * dadurch verfälscht die Verzögerung das Ergebnis nicht.
 *
 * Kommen keine Beschleunigungswerte, schreibt [advance] das Tempo allein aus dem GPS fort.
 */
class MotionEstimator : SensorListener {
    var launchPedal = 0f
        private set
    var loadHint = Float.NaN
        private set

    override fun onVehicleLoad(reading: ObdReading?, now: Long) {
        // 400 Nm als vorläufige Referenz für Volllast. Negatives Moment ist kein Gaswunsch.
        launchPedal = if (reading != null && reading.hasPedal(now)) reading.pedal!! else 0f
        loadHint = when {
            reading == null -> Float.NaN
            reading.hasTorque(now) -> (reading.torqueNm!! / 400f).coerceIn(0f, 1f)
            reading.hasPedal(now) -> reading.pedal!!
            else -> Float.NaN
        }
    }

    var speed = 0f // m/s
        private set
    var acceleration = 0f // m/s², geglättet
        private set
    var lateralAcceleration = 0f // m/s², geglättet
        private set

    /** Hangabtrieb in m/s², geglättet; bergauf positiv, null in der Ebene und ohne Beschleunigungswerte. */
    var slope = 0f
        private set
    private var measuredSlope = 0f

    /** Streckt die Glättung der Beschleunigung. */
    var smoothingFactor = 1f

    private var lastTime = -1L
    private var lastGpsTime = -1L
    private var firstTime = -1L

    /** Letztes GPS-Tempo in m/s, unverändert. */
    var gpsSpeed = 0f
        private set
    private var gpsSlope = 0f // m/s² zwischen den letzten GPS-Werten, geglättet
    private var gpsOnly = false
    private var lastAdvance = -1L
    private var bias = 0f
    private var pendingCorrection = 0f
    private var standing = true
    private var movingSeconds = 0f

    // Verlauf von Tempo samt noch ausstehender Korrektur, etwa 5 s bei 50 Hz
    private val historyTimes = LongArray(HISTORY)
    private val historySpeeds = FloatArray(HISTORY)
    private var written = 0

    override fun onAcceleration(timestampNanos: Long, x: Float, y: Float, z: Float) {
        val seconds = if (lastTime < 0) 0.02f else ((timestampNanos - lastTime) / 1e9f).coerceIn(0f, 0.2f)
        lastTime = timestampNanos
        if (firstTime < 0) firstTime = timestampNanos
        if (gpsOnly) {
            gpsOnly = false
            written = 0 // Der Verlauf stammt noch aus der Zeit davor.
            standing = speed <= 0f
        }

        // Ohne GPS wird der Beschleunigung nach einigen Sekunden immer weniger geglaubt, auch
        // wenn von Anfang an keines kam.
        val gpsAge = (timestampNanos - (if (lastGpsTime < 0) firstTime else lastGpsTime)) / 1e9f
        val trust = (1f - (gpsAge - 6f) / 10f).coerceIn(0f, 1f)
        val forward = (y - bias) * trust
        val smoothing = 1f - exp(-seconds / (0.15f * smoothingFactor))
        acceleration += (forward - acceleration) * smoothing
        lateralAcceleration += (x - lateralAcceleration) * smoothing
        slope += (measuredSlope - slope) * (1f - exp(-seconds / 1f))

        if (standing) {
            movingSeconds = if (acceleration > 0.35f) movingSeconds + seconds else 0f
            if (movingSeconds > 0.1f) {
                standing = false
                speed = acceleration * 0.2f // während der Erkennung bereits aufgebaut
            }
        }
        if (standing) {
            speed = 0f
            pendingCorrection = 0f
        } else {
            // Korrekturen gleiten ein, sonst springt die Drehzahl mit jedem GPS-Wert.
            val correction = pendingCorrection * (1f - exp(-seconds / 0.3f))
            pendingCorrection -= correction
            speed = (speed + forward * seconds + correction).coerceAtLeast(0f)
        }
        historyTimes[written % HISTORY] = timestampNanos
        historySpeeds[written % HISTORY] = speed + pendingCorrection
        written++
    }

    override fun onSlope(acceleration: Float) {
        measuredSlope = acceleration
    }

    override fun onGps(timestampNanos: Long, speedMps: Float) {
        updateSlope(timestampNanos, speedMps)
        lastGpsTime = timestampNanos
        gpsSpeed = speedMps
        if (gpsOnly) return
        val error = speedMps - speedAt(timestampNanos)
        if (standing) {
            // Falls ein sehr sanftes Anfahren unbemerkt blieb
            if (speedMps > 1.5f) {
                standing = false
                speed = speedMps
            }
            return
        }
        if (speedMps < 1f && speed < 1f && abs(acceleration) < 0.3f) {
            standing = true
            movingSeconds = 0f
            return
        }
        val correction = error * 0.45f
        pendingCorrection += correction
        bias = (bias - error * 0.03f).coerceIn(-0.5f, 0.5f)
        // Der Verlauf enthält die Korrektur ebenfalls, sonst würde sie doppelt angewandt.
        for (i in historySpeeds.indices) historySpeeds[i] += correction
    }

    private fun updateSlope(time: Long, speedMps: Float) {
        val seconds = (time - lastGpsTime) / 1e9f
        if (lastGpsTime < 0 || seconds > 3f) {
            gpsSlope = 0f
        } else if (seconds > 0f) {
            val slope = ((steady(speedMps) - steady(gpsSpeed)) / seconds).coerceIn(-12f, 12f)
            gpsSlope += (slope - gpsSlope) * (1f - exp(-seconds / 0.5f))
        }
    }

    /** Im Stand meldet GPS oft ein kleines Tempo. */
    private fun steady(speedMps: Float) = if (speedMps < 0.7f) 0f else speedMps

    fun hasGps(nowNanos: Long) = lastGpsTime >= 0 && nowNanos - lastGpsTime < 3_000_000_000L

    /** Nach jedem Abruf der Sensoren aufrufen. Tut nichts, solange Beschleunigungswerte kommen. */
    fun advance(nowNanos: Long) {
        if (lastTime >= 0 && nowNanos - lastTime < 200_000_000L) return
        if (!gpsOnly) {
            gpsOnly = true
            pendingCorrection = 0f
            lateralAcceleration = 0f
            measuredSlope = 0f
            slope = 0f
            lastAdvance = nowNanos
        }
        val seconds = ((nowNanos - lastAdvance) / 1e9f).coerceIn(0f, 0.2f)
        lastAdvance = nowNanos
        if (lastGpsTime < 0) return

        val age = (nowNanos - lastGpsTime) / 1e9f
        val known = steady(gpsSpeed)
        val slope = if (known > 0f && age < 2f) gpsSlope else 0f
        acceleration += (slope - acceleration) * (1f - exp(-seconds / (0.3f * smoothingFactor)))
        if (age > 10f) {
            // Im Tunnel bleibt das Tempo stehen. Wer langsam war, parkt vermutlich in einer Garage.
            if (speed < 30f / 3.6f) speed *= exp(-seconds / 3f)
        } else {
            val target = (known + gpsSlope * age.coerceIn(0f, 1.2f)).coerceAtLeast(0f)
            val wanted = if (known > 0f) target else 0f
            speed += slope * seconds + (wanted - speed - slope * seconds) * (1f - exp(-seconds / 0.35f))
        }
        if (speed < 0.1f) speed = 0f
    }

    private fun speedAt(time: Long): Float {
        var i = written - 1
        val oldest = maxOf(0, written - HISTORY)
        while (i > oldest && historyTimes[i % HISTORY] > time) i--
        return if (i < 0) speed else historySpeeds[i % HISTORY]
    }

    private companion object {
        const val HISTORY = 256
    }
}
