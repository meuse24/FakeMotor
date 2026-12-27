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
    fun step(seconds: Float, nowNanos: Long, settings: DriveSettings) {
        motion.smoothingFactor = settings.smoothingFactor
        sensors.poll(nowNanos, motion)
        motion.advance(nowNanos)
        stateMachine.update(seconds, motion.speed, motion.acceleration, settings.brakeThreshold)
        drivetrain.update(seconds, motion, state, settings)
    }

    /** Setzt mitten in der Fahrt einen anderen Motor samt Getriebe ein. */
    fun changeProfile(next: EngineProfile) {
        drivetrain = Drivetrain(next, motion.speed)
    }

    /** Schaltwunsch des Fahrers: positiv hoch, negativ herunter. */
    fun requestShift(steps: Int) = drivetrain.requestShift(steps, motion.speed)
}
