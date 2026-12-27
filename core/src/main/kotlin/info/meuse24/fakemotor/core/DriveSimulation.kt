package info.meuse24.fakemotor.core

/**
 * Virtuelles Auto mit simulierten Sensoren, das eine [DriveChain] antreibt, in festen Schritten
 * von [STEP_SECONDS]. Gleicher [seed] und gleiche Bedienung ergeben exakt dieselbe Fahrt.
 */
class DriveSimulation(
    private var profile: EngineProfile,
    private val scenario: Scenario? = null,
    seed: Long = 1,
    var settings: DriveSettings = DriveSettings(),
) {
    val car = VirtualCar(profile.vehicle)
    var pedal = 0f
        private set
    var brake = 0f
        private set
    var gpsAvailable = true
        private set

    private val sensors = SimulatedSensors(car, seed)
    private val chain = DriveChain(profile, sensors)
    private val driver = ScenarioDriver()
    private var steps = 0L

    val motion: MotionEstimator get() = chain.motion
    val drivetrain: Drivetrain get() = chain.drivetrain
    val state: DriveState get() = chain.state

    /** Fertige Szenarien beginnen nach dem Ende von vorn. [manualPedal] gilt nur ohne Szenario. */
    fun step(manualPedal: Float, manualBrake: Float) {
        car.powerPs = settings.powerPs
        // Wer selbst fährt und nicht hochschaltet, wird nicht schneller.
        car.driveCut = settings.manualShift &&
            profile.gearing.rpm(car.speed, drivetrain.gear) > profile.redlineRpm
        var curvature = 0f
        if (scenario == null) {
            pedal = manualPedal
            brake = manualBrake
        } else {
            val time = steps * STEP_SECONDS % scenario.seconds
            driver.update(car, scenario, time)
            pedal = driver.pedal
            brake = driver.brake
            curvature = scenario.curvature(time)
            gpsAvailable = scenario.gpsAvailable(time)
        }
        car.step(STEP_SECONDS, pedal, brake, curvature)
        steps++
        sensors.errors = settings.sensorErrors
        sensors.gpsAvailable = gpsAvailable
        chain.step(STEP_SECONDS, steps * STEP_NANOS, settings)
    }

    /** Setzt mitten in der Fahrt einen anderen Motor samt Getriebe ein. */
    fun changeProfile(next: EngineProfile) {
        profile = next
        chain.changeProfile(next)
        car.vehicle = profile.vehicle
    }

    /** Schaltwunsch des Fahrers: positiv hoch, negativ herunter. */
    fun requestShift(steps: Int) = chain.requestShift(steps)

    companion object {
        const val STEP_SECONDS = 0.01f
        private const val STEP_NANOS = 10_000_000L
    }
}
