package info.meuse24.fakemotor.core

/**
 * Virtuelles Auto mit simulierten Sensoren, das eine [DriveChain] antreibt, in festen Schritten
 * von [STEP_SECONDS]. Gleicher [seed] und gleiche Bedienung ergeben exakt dieselbe Fahrt.
 */
class DriveSimulation(
    private var profile: EngineProfile,
    private val scenario: Scenario? = null,
    seed: Long = 1,
    settings: DriveSettings = DriveSettings(),
    restart: Int = 0,
) {
    val car = VirtualCar(profile.vehicle)
    val sprint = if (scenario == null && settings.manualShift && settings.sprintEnabled) {
        SprintChallenge(SprintKey(profile, settings.power(profile), settings.sprintTarget, settings.sprintLights, settings.speedUnit, settings.workshop), restart)
    } else null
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

    var settings: DriveSettings = settings
        set(value) {
            if (value.manualShift && !field.manualShift && car.speed == 0f && scenario == null) {
                requestShift(-drivetrain.gear)
            }
            field = value
        }

    init {
        if ((settings.manualShift || settings.autoNeutral) && scenario == null) requestShift(-1)
    }

    /** Fertige Szenarien beginnen nach dem Ende von vorn. [manualPedal] gilt nur ohne Szenario. */
    fun step(manualPedal: Float, manualBrake: Float) {
        val power = sprint?.key?.ps ?: settings.power(profile)
        if (car.powerPs != power) car.powerPs = power
        val ratio = drivetrain.rpm / profile.redlineRpm
        // Die normale Fahrt hat bereits eine Zugkraftkurve. Nur den Unterschied zur Serie aufschlagen.
        car.driveFactor = sprint?.output(car.speed, drivetrain)
            ?: (settings.workshop.outputAt(ratio) / Workshop.Stock.outputAt(ratio))
        // Wer selbst fährt und nicht hochschaltet, wird nicht schneller.
        car.neutral = if (settings.manualShift) drivetrain.neutral else settings.autoNeutral
        car.driveCut = settings.manualShift && !car.neutral &&
            profile.gearing.rpm(car.speed, drivetrain.gear) * settings.workshop.finalDriveFactor > profile.redlineRpm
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
        sprint?.step(car.speed)
        steps++
        sensors.errors = settings.sensorErrors
        sensors.gpsAvailable = gpsAvailable
        val gear = drivetrain.gear
        val rpm = drivetrain.rpm
        chain.step(STEP_SECONDS, steps * STEP_NANOS, settings, pedal)
        sprint?.observeGear(gear, drivetrain.gear, rpm, car.driveCut)
    }

    /** Setzt mitten in der Fahrt einen anderen Motor samt Getriebe ein. */
    fun changeProfile(next: EngineProfile) {
        profile = next
        chain.changeProfile(next)
        car.vehicle = profile.vehicle
    }

    /** Schaltwunsch des Fahrers: positiv hoch, negativ herunter. */
    fun requestShift(steps: Int) {
        val launch = sprint != null && !sprint.started && drivetrain.neutral && car.speed == 0f
        if (launch && steps > 0 && sprint?.allowLaunch() == false) return
        val gear = drivetrain.gear
        val rpm = drivetrain.rpm
        chain.requestShift(if (launch && steps > 0) 1 else steps)
        sprint?.observeGear(gear, drivetrain.gear, rpm, car.driveCut)
        if (launch && drivetrain.gear == 1) sprint?.start(rpm)
    }

    companion object {
        /** Vergleichslauf mit identischer Automatik und identischen Sensorfehlern für jede Abstimmung. */
        fun accelerationTime(profile: EngineProfile, setup: Workshop, ps: Float, target: Float): Float? {
            val sim = DriveSimulation(profile, settings = DriveSettings(powerPs = ps, workshop = setup))
            for (step in 1..6000) {
                sim.step(1f, 0f)
                if (sim.car.speed >= target) return step * STEP_SECONDS
            }
            return null
        }

        const val STEP_SECONDS = 0.01f
        private const val STEP_NANOS = 10_000_000L
    }
}
