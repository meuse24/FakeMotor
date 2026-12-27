package info.meuse24.fakemotor.core

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Rechnet Messwerte in Handyachsen in Fahrzeugachsen um. Das Handy darf beliebig, muss aber fest
 * im Auto sitzen.
 *
 * - Lage: Das Gyroskop dreht die Richtung nach oben mit; langsam zieht die gemessene Beschleunigung
 *   sie zurecht, nachdem Fahr- und Kurvenbeschleunigung abgezogen wurden.
 * - Fahrtrichtung: Sie ergibt sich beim Fahren aus dem Vergleich mit GPS-Tempo und Drehrate. Bis
 *   sie bekannt ist, kommt am [output] keine Beschleunigung an, dann gilt allein das GPS.
 *
 * Alle Aufrufe müssen aus demselben Thread kommen.
 */
class PhoneMount(private val output: SensorListener) {
    /** Die Fahrtrichtung ist bekannt, Beschleunigungswerte werden weitergegeben. */
    @Volatile var isAligned = false
        private set

    private val up = Vector() // nach oben, aktuell
    private val level = Vector() // nach oben auf ebener Straße, langsames Mittel
    private val forward = Vector()
    private val right = Vector()
    private val rate = Vector() // Gyroskop ohne Nullpunktfehler
    private val gyroBias = Vector()
    private var gravity = 9.81f

    private var seconds = 0f
    private var movingSeconds = 0f
    private var lastAcceleration = -1L
    private var lastGyro = -1L

    // Ruhe: geglättete Werte und Schwankung
    private val calm = Vector()
    private val calmRate = Vector()
    private var shake = 1f
    private var gyroShake = 1f
    private var stillSeconds = 0f
    private var wasStill = false // Lage und Nullpunkt des Gyroskops wurden schon im Stand gemessen

    private var gpsTime = -1L
    private var gpsSpeed = 0f
    private var gpsAcceleration = 0f
    private var yaw = 0f // Drehung nach rechts in rad/s, geglättet

    // Verlauf aufsummierter Werte, damit sich Mittel über jeden Zeitraum bilden lassen
    private val times = LongArray(HISTORY)
    private val sums = Array(4) { DoubleArray(HISTORY) }
    private val sum = DoubleArray(4)
    private var written = 0

    private var steady = 0f // Fahrbeschleunigung ohne Fahrbahnstöße
    private var quick = 0f

    // Laufende Regression: Beschleunigung = vorn · Fahrbeschleunigung + rechts · Kurvenbeschleunigung
    private var aa = 0f
    private var ll = 0f
    private var al = 0f
    private val byForward = Vector()
    private val byLateral = Vector()
    private val mean = FloatArray(4)

    fun reset() {
        isAligned = false
        seconds = 0f
        movingSeconds = 0f
        lastAcceleration = -1L
        lastGyro = -1L
        stillSeconds = 0f
        shake = 1f
        gyroShake = 1f
        wasStill = false
        gpsTime = -1L
        gpsSpeed = 0f
        gpsAcceleration = 0f
        yaw = 0f
        gyroBias.set(0f, 0f, 0f)
        rate.set(0f, 0f, 0f)
        written = 0
        sum.fill(0.0)
        forget()
    }

    private fun forget() {
        isAligned = false
        aa = 0f
        ll = 0f
        al = 0f
        byForward.set(0f, 0f, 0f)
        byLateral.set(0f, 0f, 0f)
        forward.set(0f, 0f, 0f)
        right.set(0f, 0f, 0f)
    }

    fun onGyroscope(timestampNanos: Long, x: Float, y: Float, z: Float) {
        val dt = if (lastGyro < 0) 0f else ((timestampNanos - lastGyro) / 1e9f).coerceIn(0f, 0.1f)
        lastGyro = timestampNanos
        val off = abs(x - calmRate.x) + abs(y - calmRate.y) + abs(z - calmRate.z)
        gyroShake += (off - gyroShake) * (1f - exp(-dt / 0.3f))
        calmRate.approach(x, y, z, 1f - exp(-dt / 0.5f))
        if (stillSeconds > 1f) gyroBias.approach(calmRate.x, calmRate.y, calmRate.z, 1f - exp(-dt / 1f))
        rate.set(x - gyroBias.x, y - gyroBias.y, z - gyroBias.z)
        // Dreht sich das Handy, dreht sich „oben“ aus seiner Sicht entgegengesetzt.
        up.set(
            up.x + (up.y * rate.z - up.z * rate.y) * dt,
            up.y + (up.z * rate.x - up.x * rate.z) * dt,
            up.z + (up.x * rate.y - up.y * rate.x) * dt,
        )
        yaw += (-rate.dot(up) - yaw) * (1f - exp(-dt / 0.2f))
    }

    /** Gemessene Beschleunigung samt Erdanziehung in m/s². */
    fun onAcceleration(timestampNanos: Long, x: Float, y: Float, z: Float) {
        val dt = if (lastAcceleration < 0) 0.02f else ((timestampNanos - lastAcceleration) / 1e9f).coerceIn(0f, 0.1f)
        lastAcceleration = timestampNanos
        if (seconds == 0f) {
            up.set(x, y, z)
            up.normalize()
            calm.set(x, y, z)
        }
        seconds += dt
        detectStill(dt, x, y, z)

        // Im Tunnel gilt der letzte GPS-Wert nicht weiter, sonst kippt die Lage um seinen Betrag.
        if (timestampNanos - gpsTime > GPS_GAP_NANOS) gpsAcceleration = 0f
        val lateral = gpsSpeed * yaw
        val still = stillSeconds > 1f
        // Am Anfang schnell ausrichten, später kaum noch. Im Stand ist die Messung reine Erdanziehung.
        if (still) wasStill = true
        val time = if (still) 1f else if (wasStill) 25f else seconds.coerceIn(1f, 25f)
        val k = 1f - exp(-dt / time)
        val a = if (still) 0f else gpsAcceleration
        val l = if (still) 0f else lateral
        up.approach(
            (x - forward.x * a - right.x * l) / gravity,
            (y - forward.y * a - right.y * l) / gravity,
            (z - forward.z * a - right.z * l) / gravity,
            k,
        )
        up.normalize()
        if (still) gravity += (calm.length() - gravity) * k

        // Auf ebener Strecke geht es im Mittel weder hinauf noch hinunter.
        if (gpsSpeed > 1.5f) movingSeconds += dt
        level.approach(up.x, up.y, up.z, 1f - exp(-dt / (seconds.coerceAtMost(20f) + movingSeconds).coerceIn(1f, 300f)))
        if (isAligned && level.dot(up) < 0.94f * level.length()) forget() // über 20°: Handy bewegt

        val lx = x - gravity * up.x
        val ly = y - gravity * up.y
        val lz = z - gravity * up.z
        sum[0] += (lx * dt).toDouble()
        sum[1] += (ly * dt).toDouble()
        sum[2] += (lz * dt).toDouble()
        sum[3] += (lateral * dt).toDouble()
        val slot = written++ % HISTORY
        times[slot] = timestampNanos
        for (i in 0..3) sums[i][slot] = sum[i]

        if (!isAligned) {
            steady = 0f
            return
        }
        val along = lx * forward.x + ly * forward.y + lz * forward.z
        // Kleine Schwankungen kommen von der Fahrbahn, deutliche vom Fahrer.
        quick += (along - quick) * (1f - exp(-dt / 0.1f))
        val clear = if (gpsSpeed < 1.5f) 1f else (abs(quick - steady) / CLEAR_CHANGE).coerceAtMost(1f)
        steady += (quick - steady) * (1f - exp(-dt / (CALM_SECONDS * (1f - clear) + 0.05f)))
        output.onSlope(gravity * up.dot(forward))
        output.onAcceleration(
            timestampNanos,
            lx * right.x + ly * right.y + lz * right.z,
            steady,
            lx * up.x + ly * up.y + lz * up.z,
        )
    }

    /** @param timestampNanos Zeitpunkt, zu dem das Tempo wirklich galt */
    fun onGps(timestampNanos: Long, speedMps: Float) {
        val interval = (timestampNanos - gpsTime) / 1e9f
        val speed = if (speedMps < 0.7f) 0f else speedMps
        if (gpsTime >= 0 && interval in 0.5f..2.5f) {
            gpsAcceleration = (speed - gpsSpeed) / interval
            if (speed > 1.5f && gpsSpeed > 1.5f && average(gpsTime, timestampNanos)) learn(gpsAcceleration)
        } else if (interval > 2.5f || gpsTime < 0) {
            gpsAcceleration = 0f
        } else {
            return // mehrere Werte pro Sekunde: zu dicht für eine brauchbare Beschleunigung
        }
        gpsTime = timestampNanos
        gpsSpeed = speed
    }

    private fun detectStill(dt: Float, x: Float, y: Float, z: Float) {
        val off = abs(x - calm.x) + abs(y - calm.y) + abs(z - calm.z)
        calm.approach(x, y, z, 1f - exp(-dt / 0.5f))
        shake += (off - shake) * (1f - exp(-dt / 0.3f))
        // Der Nullpunktfehler des Gyroskops ist noch unbekannt, daher zählt vor allem die Schwankung.
        val calmGyro = gyroShake < 0.05f && calmRate.length() < 0.06f
        stillSeconds = if (shake < 0.15f && calmGyro && gpsSpeed < 3f) stillSeconds + dt else 0f
    }

    /** Mittel der letzten Messwerte zwischen zwei Zeitpunkten nach [mean]. */
    private fun average(from: Long, to: Long): Boolean {
        val first = slotAt(from)
        val last = slotAt(to)
        if (first < 0 || last < 0 || first == last) return false
        val span = (times[last] - times[first]) / 1e9
        if (span < 0.3) return false
        for (i in 0..3) mean[i] = ((sums[i][last] - sums[i][first]) / span).toFloat()
        return true
    }

    private fun slotAt(time: Long): Int {
        var i = written - 1
        val oldest = maxOf(0, written - HISTORY)
        while (i >= oldest && times[i % HISTORY] > time) i--
        return if (i < oldest) -1 else i % HISTORY
    }

    private fun learn(acceleration: Float) {
        val lateral = mean[3]
        aa = aa * KEEP + acceleration * acceleration
        ll = ll * KEEP + lateral * lateral
        al = al * KEEP + acceleration * lateral
        byForward.scaleAndAdd(KEEP, mean, acceleration)
        byLateral.scaleAndAdd(KEEP, mean, lateral)

        // Kleinste Quadrate; der Zusatz hält die Lösung stabil, solange wenig bekannt ist.
        val p = aa + 0.5f
        val q = ll + 0.5f
        val det = p * q - al * al
        val fx = (byForward.x * q - byLateral.x * al) / det
        val fy = (byForward.y * q - byLateral.y * al) / det
        val fz = (byForward.z * q - byLateral.z * al) / det
        val rx = (byLateral.x * p - byForward.x * al) / det
        val ry = (byLateral.y * p - byForward.y * al) / det
        val rz = (byLateral.z * p - byForward.z * al) / det
        val size = level.length()
        val ux = level.x / size
        val uy = level.y / size
        val uz = level.z / size
        // Vorn ergibt sich auch aus rechts: vorn = oben × rechts
        forward.set(
            fx * aa + (uy * rz - uz * ry) * ll,
            fy * aa + (uz * rx - ux * rz) * ll,
            fz * aa + (ux * ry - uy * rx) * ll,
        )
        val vertical = forward.x * ux + forward.y * uy + forward.z * uz
        forward.set(forward.x - ux * vertical, forward.y - uy * vertical, forward.z - uz * vertical)
        val agreement = forward.length() / (aa + ll + 0.01f) // nahe 1, wenn die Messung zum GPS passt
        forward.normalize()
        right.set(
            forward.y * uz - forward.z * uy, forward.z * ux - forward.x * uz, forward.x * uy - forward.y * ux,
        )
        isAligned = if (isAligned) agreement > 0.35f else agreement > 0.6f && aa > 6f && movingSeconds > 20f
    }

    private class Vector {
        var x = 0f
        var y = 0f
        var z = 0f

        fun set(x: Float, y: Float, z: Float) {
            this.x = x
            this.y = y
            this.z = z
        }

        fun approach(x: Float, y: Float, z: Float, share: Float) =
            set(this.x + (x - this.x) * share, this.y + (y - this.y) * share, this.z + (z - this.z) * share)

        fun scaleAndAdd(keep: Float, v: FloatArray, factor: Float) =
            set(x * keep + v[0] * factor, y * keep + v[1] * factor, z * keep + v[2] * factor)

        fun dot(o: Vector) = x * o.x + y * o.y + z * o.z

        fun length() = sqrt(x * x + y * y + z * z)

        fun normalize() {
            val size = length()
            if (size > 1e-6f) set(x / size, y / size, z / size)
        }
    }

    companion object {
        /** So viel später als der Beschleunigungssensor zeigt GPS eine Änderung (Messfahrt Galaxy A53). */
        const val GPS_DELAY_NANOS = 500_000_000L

        /** GPS-Werte, deren Zeitstempel die Verzögerung schon teilweise enthält, nicht doppelt verschieben. */
        fun measuredAt(timestampNanos: Long, receivedNanos: Long) =
            minOf(timestampNanos, receivedNanos - GPS_DELAY_NANOS)

        /** Im Haus meldet GPS schon einmal 8 ± 8 km/h; ein so unsicheres Tempo gilt als Stillstand. */
        fun plausibleSpeed(speed: Float, accuracy: Float?) =
            if (accuracy != null && speed < 1.5f * accuracy) 0f else speed

        private const val GPS_GAP_NANOS = 2_500_000_000L

        // An der Messfahrt abgestimmt: Fahrzustand so ruhig wie mit GPS allein, Nachlauf 0,3 s
        private const val CLEAR_CHANGE = 0.6f // m/s²
        private const val CALM_SECONDS = 0.5f
        private const val HISTORY = 256 // rund 5 s
        private const val KEEP = 0.995f // je GPS-Wert, vergisst über einige Minuten
    }
}
