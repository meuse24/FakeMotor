package info.meuse24.fakemotor.core

/** Uhr, zu der die Zeitstempel echter Sensoren gehören. Eigener Typ, damit kein Long verpackt wird. */
fun interface SensorClock {
    fun nanos(): Long
}

/**
 * Reicht Messwerte in Fahrzeugachsen ohne Sperren vom Sensor-Thread an den Audio-Thread weiter.
 * Genau ein Thread schreibt als [SensorListener], genau einer liest mit [poll].
 */
class SensorInbox : SensorSource, SensorListener {
    @Volatile var obd = ObdReading()
    private var lastSpeedTime = -1L
    private var backupTime = -1L
    private var backupSpeed = 0f
    private val times = LongArray(SIZE)
    private val speeds = FloatArray(SIZE)
    @Volatile private var written = 0
    private var read = 0

    private val motionTimes = LongArray(MOTIONS)
    private val motions = FloatArray(MOTIONS * 4)
    @Volatile private var motionsWritten = 0
    private var motionsRead = 0
    private var slope = 0f

    override fun onGps(timestampNanos: Long, speedMps: Float) {
        val slot = written % SIZE
        times[slot] = timestampNanos
        speeds[slot] = speedMps
        written++ // gibt den Eintrag für den Audio-Thread frei
    }

    override fun onSlope(acceleration: Float) {
        slope = acceleration
    }

    override fun onAcceleration(timestampNanos: Long, x: Float, y: Float, z: Float) {
        val slot = motionsWritten % MOTIONS
        motionTimes[slot] = timestampNanos
        motions[slot * 4] = x
        motions[slot * 4 + 1] = y
        motions[slot * 4 + 2] = z
        motions[slot * 4 + 3] = slope
        motionsWritten++
    }

    override fun poll(nowNanos: Long, listener: SensorListener) {
        val vehicle = obd
        val useSpeed = vehicle.hasSpeed(nowNanos)
        if (useSpeed && vehicle.speedTime > lastSpeedTime) {
            lastSpeedTime = vehicle.speedTime
            listener.onGps(lastSpeedTime, vehicle.speed!!)
        }
        listener.onVehicleLoad(if (vehicle.hasPedal(nowNanos)) vehicle else null, nowNanos)
        // Preserve a newer phone fix received while OBD still had priority.
        if (!useSpeed && backupTime > lastSpeedTime && nowNanos - backupTime in 0L until MAX_AGE_NANOS) {
            lastSpeedTime = backupTime
            listener.onGps(backupTime, backupSpeed)
        }
        val end = written
        // Bei stehendem Motor liest niemand; dann zählen nur die neuesten Werte.
        read = maxOf(read, end - SIZE / 2)
        while (read < end) {
            val slot = read++ % SIZE
            if (useSpeed && times[slot] > lastSpeedTime && times[slot] > backupTime) {
                backupTime = times[slot]
                backupSpeed = speeds[slot]
            } else if (!useSpeed && times[slot] > lastSpeedTime && nowNanos - times[slot] < MAX_AGE_NANOS) {
                lastSpeedTime = times[slot]
                listener.onGps(lastSpeedTime, speeds[slot])
            }
        }
        val motionEnd = motionsWritten
        motionsRead = maxOf(motionsRead, motionEnd - MOTIONS / 2)
        while (motionsRead < motionEnd) {
            val slot = motionsRead++ % MOTIONS
            if (nowNanos - motionTimes[slot] >= MAX_AGE_NANOS) continue
            listener.onSlope(motions[slot * 4 + 3])
            listener.onAcceleration(motionTimes[slot], motions[slot * 4], motions[slot * 4 + 1], motions[slot * 4 + 2])
        }
    }

    private companion object {
        const val SIZE = 16
        const val MOTIONS = 64 // gut 1 s
        const val MAX_AGE_NANOS = 5_000_000_000L
    }
}
