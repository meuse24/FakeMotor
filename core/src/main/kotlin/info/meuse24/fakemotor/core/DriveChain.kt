package info.meuse24.fakemotor.core

/**
 * Weg von den Sensorwerten bis zu Gang, Drehzahl und Last: Schätzung, Fahrzustand, Getriebe.
 * Woher die Werte stammen, ob simuliert oder gemessen, weiß nur [sensors].
 */
class DriveChain(profile: EngineProfile, private val sensors: SensorSource) {
    val motion = MotionEstimator()
    var drivetrain = Drivetrain(profile)
        private set
    val state: DriveState get() = stateMachine.state

    private val stateMachine = DriveStateMachine()

    /** Rechnet um [seconds] weiter; [nowNanos] gehört zur selben Uhr wie die Zeitstempel der Sensoren. */
    fun step(seconds: Float, nowNanos: Long, settings: DriveSettings, pedal: Float = 0f) {
        motion.smoothingFactor = settings.smoothingFactor
        sensors.poll(nowNanos, motion)
        motion.advance(nowNanos)
        stateMachine.update(seconds, motion.speed, motion.acceleration, settings.brakeThreshold)
        drivetrain.update(seconds, motion, state, settings, pedal)
    }

    /** Setzt mitten in der Fahrt einen anderen Motor samt Getriebe ein. */
    fun changeProfile(next: EngineProfile) {
        val neutral = drivetrain.neutral
        drivetrain = Drivetrain(next, if (neutral) 0f else motion.speed)
        if (neutral) drivetrain.requestShift(-1, 0f)
    }

    /** Schaltwunsch des Fahrers: positiv hoch, negativ herunter. */
    fun requestShift(steps: Int) = drivetrain.requestShift(steps, motion.speed)
}
