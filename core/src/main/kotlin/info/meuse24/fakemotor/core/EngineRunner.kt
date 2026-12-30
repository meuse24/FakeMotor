package info.meuse24.fakemotor.core

import kotlin.math.exp

enum class DriveMode {
    /** Das Pedal bewegt das virtuelle Auto; die Drehzahl folgt aus den simulierten Sensoren. */
    DRIVE,

    /** Das Handy misst die Fahrt; die Drehzahl folgt aus den echten Sensoren. */
    REAL,

    /** Drehzahl und Last werden direkt vorgegeben. */
    MANUAL,
    ;

    /** Es gibt Tempo, Gang und Fahrzustand. */
    val hasDrive: Boolean get() = this == DRIVE || this == REAL
}

/** Unveränderliche Bedienwerte; werden als Ganzes an den Audio-Thread übergeben. */
data class EngineControls(
    /** Muss aus [EngineProfile.all] stammen. */
    val profile: EngineProfile = EngineProfile.ClassicV8,
    val ignitionOn: Boolean = false,
    val mode: DriveMode = DriveMode.DRIVE,
    val pedal: Float = 0f,
    val brake: Float = 0f,
    /** Fertige Fahrt statt eigener Pedale; ein Wechsel beginnt wieder im Stand. */
    val scenario: Scenario? = null,
    val manualRpm: Float = 1500f,
    val manualLoad: Float = 0.5f,
    val volume: Float = 0.6f,
    val tuning: SoundTuning = SoundTuning(),
    val settings: DriveSettings = DriveSettings(),
    /** Fortlaufende Summe der Schaltwünsche: hoch +1, herunter −1. */
    val shiftRequests: Int = 0,
    val sprintRestart: Int = 0,
    val lightsRequest: Int = 0,
    val soundDelaySeconds: Float = 0f,
    /** Jede Erhöhung spielt einen Probe-Gangwechsel, auch bei ausgeschaltetem Motor. */
    val previewRequests: Int = 0,
    /** Wie kalt der Motor ist, siehe [EngineTemperature.coldness]; 0 klingt warmgelaufen. */
    val coldness: Float = 0f,
) {
    fun configuredSprint(): SprintKey {
        val ps = settings.power(profile)
        val target = settings.sprintTarget.coerceIn(5, profile.sprintLimit(ps, settings.speedUnit, settings.workshop))
        return SprintKey(profile, ps, target, settings.sprintLights, settings.speedUnit, settings.workshop)
    }
    val effectiveSound = settings.workshop.sound(tuning)
    val sprintActive get() = mode == DriveMode.DRIVE && scenario == null && settings.sprintEnabled
    val sprintKey = if (sprintActive) configuredSprint() else null
    /** Fertige und echte Fahrten schalten immer automatisch, sonst bliebe das Auto im 1. Gang. */
    val driveSettings: DriveSettings = when {
        (scenario != null || mode != DriveMode.DRIVE) && (settings.manualShift || settings.autoNeutral) ->
            settings.copy(manualShift = false, autoNeutral = false)
        sprintKey != null -> settings.copy(manualShift = true, autoNeutral = false, sprintTarget = sprintKey.target)
        else -> settings
    }
    val startingGear: Int get() = if (driveSettings.manualShift || driveSettings.autoNeutral) 0 else 1
}

/** Momentaufnahme der Fahrt für die Anzeige. */
data class DriveReadout(
    val speed: Float = 0f,
    /** Bei echten Fahrten das letzte GPS-Tempo. */
    val trueSpeed: Float = 0f,
    val acceleration: Float = 0f,
    val lateralAcceleration: Float = 0f,
    val gear: Int = 1,
    val state: DriveState = DriveState.IDLE,
    val pedal: Float = 0f,
    val brake: Float = 0f,
    val gpsAvailable: Boolean = true,
    val real: Boolean = false,
    val sprint: SprintReading? = null,
)

/**
 * Verbindet Bedienung, Fahrt, Motormodell und Klang. [render] läuft im Audio-Thread.
 *
 * @param phone Sensoren des Handys für [DriveMode.REAL], ihre Zeitstempel folgen [clock]
 */
class EngineRunner(
    private val sampleRate: Int,
    private val phone: SensorSource = SensorInbox(),
    private val clock: SensorClock = SensorClock(System::nanoTime),
) {
    @Volatile var controls = EngineControls()
    /** Zusätzliche Lautstärke 0–1, etwa leiser während einer Navigationsansage. */
    @Volatile var ducking = 1f
    @Volatile var rpm = 0f
        private set
    @Volatile var load = 0f
        private set

    /** Nur vorhanden, wenn [DriveMode.hasDrive] gilt und der Motor läuft. */
    @Volatile var drive: DriveReadout? = null
        private set

    /** Wahr, sobald der Motor aus und der Klang ausgeblendet ist. */
    @Volatile var isSilent = true
        private set

    private var profile = EngineProfile.ClassicV8
    private val engine = FreeRevEngine(profile)
    // Vorab angelegt, damit ein Motorwechsel den Audio-Thread nicht aufhält
    private val synths = EngineProfile.all.associateWith { EngineVoice.of(it, sampleRate) }
    private var synth = synths.getValue(profile)
    private var switchSeconds = 0f
    private val tyres = TyreSqueal(sampleRate)
    private val startSignal = StartSignal(sampleRate)
    private val fireworks = FireworkSound(sampleRate)
    @Volatile private var celebrated: IntArray? = null

    fun celebrate(record: IntArray) {
        celebrated = record
    }

    private var tyreGain = 0f
    private val delay = SoundDelay(sampleRate)
    private var silentSeconds = 0f
    private var handledLights = 0
    private var handledShiftRequests = 0
    private var heardDrivetrain: Drivetrain? = null
    private var heardShifts = 0
    @Volatile private var handledPreviews = 0
    @Volatile private var preview: ShiftPreview? = null

    /** Ein Probe-Gangwechsel läuft oder steht an; dafür muss die Tonausgabe laufen. */
    val previewPending: Boolean get() = preview != null || controls.previewRequests != handledPreviews
    private var simulation: DriveSimulation? = null
    private var simulatedScenario: Scenario? = null
    private var realChain: DriveChain? = null
    private var pendingSeconds = 0f
    private var stepsUntilReadout = 0

    fun render(out: FloatArray, frames: Int) {
        var done = 0
        while (done < frames) {
            val count = minOf(BLOCK, frames - done)
            step(count / sampleRate.toFloat())
            synth.render(out, done, count)
            // Bei echten Fahrten quietschen höchstens die eigenen Reifen.
            val car = simulation?.car
            tyres.mix(out, done, count, car?.tyreSlip ?: 0f, car?.speed ?: 0f, tyreGain)
            delay.process(out, done, count, controls.soundDelaySeconds)
            // Die simulierte Bluetooth-Verzögerung darf die Reaktionszeit nicht verfälschen.
            startSignal.mix(out, done, count, simulation?.sprint, tyreGain)
            val result = drive?.sprint?.result
            fireworks.mix(out, done, count, if (result === celebrated) result else null, tyreGain)
            done += count
        }
    }

    private fun step(seconds: Float) {
        val c = controls
        val switched = switchProfile(c.profile, seconds)
        engine.update(seconds, c.ignitionOn, 0f)
        val running = engine.phase == FreeRevEngine.Phase.RUNNING
        if (!running || c.mode != DriveMode.DRIVE) simulation = null
        if (!running || c.mode != DriveMode.REAL) realChain = null
        val drivetrain = when {
            running && c.mode == DriveMode.DRIVE -> drive(seconds, c)
            running && c.mode == DriveMode.REAL -> driveReal(seconds, c)
            else -> null
        }
        if (drivetrain == null) drive = null

        var wantedRpm = engine.rpm
        var wantedLoad = engine.load
        var maxChange = 15_000f / profile.inertia * c.settings.workshop.revResponse
        if (running && c.mode == DriveMode.MANUAL) {
            wantedRpm = c.manualRpm.coerceIn(profile.idleRpm, profile.redlineRpm)
            wantedLoad = c.manualLoad.coerceIn(0f, 1f)
            maxChange = 8_000f
        } else if (drivetrain != null && drivetrain.rpm > engine.rpm - 30f) {
            // Direkt nach dem Anspringen überwiegt noch das kurze Hochdrehen des Motors.
            wantedRpm = drivetrain.rpm
            wantedLoad = drivetrain.load
        }
        if (c.mode != DriveMode.MANUAL) wantedRpm = maxOf(wantedRpm, fastIdle(seconds, running, c.coldness))
        val sample = updatePreview(seconds, c)
        if (sample != null) {
            // Aus dem Stillstand beginnt die Probe direkt bei ihrer Drehzahl.
            if (rpm < 1f) rpm = sample.rpm
            wantedRpm = sample.rpm
            wantedLoad = sample.load
        }
        // Glättet die 10-ms-Schritte der Fahrt und Wechsel zwischen den Betriebsarten.
        val smoothed = rpm + (wantedRpm - rpm) * (1f - exp(-seconds / 0.012f))
        rpm = if (switched) wantedRpm else approach(rpm, smoothed, maxChange * seconds)
        load = wantedLoad

        if (previewEnded && !c.ignitionOn && engine.rpm <= 0f) rpm = 0f // ist bereits ausgeblendet
        val stopped = sample == null && !c.ignitionOn && engine.rpm <= 0f && rpm < 1f
        if (stopped) rpm = 0f
        // Beim Abstellen klingt der Motor mit der Drehzahl aus.
        val fade = when {
            c.ignitionOn -> 1f
            sample != null -> if (sample.isEnding) 0f else 1f
            else -> (rpm / profile.idleRpm).coerceAtMost(1f)
        }
        val volume = c.volume.coerceIn(0f, 1f)
        // Vor einem Motorwechsel blendet der bisherige Motor mit seiner eigenen Abstimmung aus.
        val leaving = c.profile !== profile
        if (!leaving) synth.setTuning(c.effectiveSound)
        synth.setColdness(if (running) c.coldness else 0f)
        synth.setTargets(rpm, load, if (leaving) 0f else volume * volume * fade * ducking)
        tyreGain = volume * volume * ducking
        // Verzögerter Ton muss erst noch ausklingen.
        silentSeconds = if (stopped) silentSeconds + seconds else 0f
        isSilent = silentSeconds > SoundDelay.MAX_SECONDS + 0.1f
    }

    private var fastIdleExtra = 0f

    /** Erhöhte Leerlaufdrehzahl des kalten Motors oder 0; setzt erst nach dem Hochdrehen beim Start ein. */
    private fun fastIdle(seconds: Float, running: Boolean, coldness: Float): Float {
        if (!running) fastIdleExtra = 0f
        else if (fastIdleExtra > 0f || engine.rpm >= profile.idleRpm) {
            fastIdleExtra = approach(fastIdleExtra, profile.idleRpm * FAST_IDLE * coldness, 400f * seconds)
        }
        return if (fastIdleExtra > 0f) profile.idleRpm + fastIdleExtra else 0f
    }

    /** Wahr in dem Schritt, in dem der neue Motor übernimmt; er ist dann noch stumm. */
    private fun switchProfile(wanted: EngineProfile, seconds: Float): Boolean {
        if (wanted === profile) {
            switchSeconds = 0f
            return false
        }
        switchSeconds += seconds
        if (rpm > 0f && switchSeconds < SWITCH_SECONDS) return false
        switchSeconds = 0f
        profile = wanted
        fastIdleExtra = 0f
        synth = synths.getValue(wanted)
        engine.changeProfile(wanted)
        simulation?.changeProfile(wanted)
        realChain?.changeProfile(wanted)
        return true
    }

    private fun drive(seconds: Float, c: EngineControls): Drivetrain {
        val current = simulation?.takeIf {
            val race = it.sprint
            // Nicht zu c.sprintKey vereinfachen: Beim Motorwechsel nennt der schon den neuen Motor, während hier
            // noch der alte ausblendet. Die Simulation entstünde dann in jedem Block neu.
            simulatedScenario == c.scenario && if (race == null) !c.sprintActive else
                c.sprintActive && race.restart == c.sprintRestart && race.key.profile === profile &&
                    race.key.ps == c.settings.power(profile) && race.key.workshop == c.settings.workshop &&
                    race.key.unit == c.settings.speedUnit &&
                    race.key.target == c.driveSettings.sprintTarget && race.key.lights == c.settings.sprintLights
        } ?: DriveSimulation(profile, c.scenario, settings = c.driveSettings, restart = c.sprintRestart)
            .also {
                simulation = it
                simulatedScenario = c.scenario
                pendingSeconds = 0f
                stepsUntilReadout = 0
                handledLights = c.lightsRequest
                handledShiftRequests = c.shiftRequests
            }
        current.settings = c.driveSettings
        if (handledLights != c.lightsRequest) {
            handledLights = c.lightsRequest
            current.sprint?.arm()
        }
        if (c.shiftRequests != handledShiftRequests) {
            if (c.driveSettings.manualShift) current.requestShift(c.shiftRequests - handledShiftRequests)
            handledShiftRequests = c.shiftRequests
        }
        pendingSeconds += seconds
        while (pendingSeconds >= DriveSimulation.STEP_SECONDS) {
            pendingSeconds -= DriveSimulation.STEP_SECONDS
            current.step(c.pedal, c.brake)
            val race = current.sprint
            if (stepsUntilReadout-- <= 0 || (race != null &&
                    (race.phase != drive?.sprint?.phase || race.lamps != drive?.sprint?.lamps))) {
                stepsUntilReadout = 4 // 20-mal pro Sekunde, Ampelwechsel sofort
                publish(current)
            }
        }
        soundShift(seconds, current.drivetrain, c.driveSettings)
        return current.drivetrain
    }

    /** Die Schritte zählt der Ton, das Alter der Messwerte bestimmt aber die Uhr der Sensoren. */
    private fun driveReal(seconds: Float, c: EngineControls): Drivetrain {
        val current = realChain ?: DriveChain(profile, phone).also {
            realChain = it
            pendingSeconds = 0f
            stepsUntilReadout = 0
        }
        pendingSeconds += seconds
        while (pendingSeconds >= DriveSimulation.STEP_SECONDS) {
            pendingSeconds -= DriveSimulation.STEP_SECONDS
            val now = clock.nanos()
            current.step(DriveSimulation.STEP_SECONDS, now, c.driveSettings)
            if (stepsUntilReadout-- <= 0) {
                stepsUntilReadout = 4
                publish(current, now)
            }
        }
        soundShift(seconds, current.drivetrain, c.driveSettings)
        return current.drivetrain
    }

    /** Zeit seit Beginn der Fahrt; unendlich, wenn der erste Gang schon eingelegt ist. */
    private var firstGearSeconds = 0f

    /** Kurz nach dem Anspringen, spätestens beim Gasgeben rastet hörbar der erste Gang ein. */
    private fun engageFirstGear(seconds: Float, drivetrain: Drivetrain, settings: DriveSettings) {
        if (drivetrain.neutral) firstGearSeconds = Float.POSITIVE_INFINITY
        if (firstGearSeconds.isInfinite()) return
        firstGearSeconds += seconds
        if (firstGearSeconds < FIRST_GEAR_SECONDS && drivetrain.load <= 0.2f) return
        firstGearSeconds = Float.POSITIVE_INFINITY
        if (preview == null && drivetrain.gear == 1) synth.engageFirstGear(settings)
    }

    private fun soundShift(seconds: Float, drivetrain: Drivetrain, settings: DriveSettings) {
        if (drivetrain !== heardDrivetrain) {
            heardDrivetrain = drivetrain
            heardShifts = 0
            firstGearSeconds = 0f
        }
        engageFirstGear(seconds, drivetrain, settings)
        if (drivetrain.shiftCount == heardShifts) return
        heardShifts = drivetrain.shiftCount
        if (preview == null) {
            if (drivetrain.shiftedUp && drivetrain.gear == 1) {
                // N → 1: Kein vorheriger Gang, der ausgerückt werden müsste.
                synth.engageFirstGear(settings)
            } else {
                synth.startShift(drivetrain.shiftedUp, drivetrain.shiftPower, drivetrain.shiftSeconds, settings)
            }
        }
    }

    private var previewEnded = false

    private fun updatePreview(seconds: Float, c: EngineControls): ShiftPreview? {
        previewEnded = false
        if (c.previewRequests != handledPreviews) {
            preview = ShiftPreview(profile, c.settings)
            handledPreviews = c.previewRequests
        }
        val current = preview ?: return null
        if (current.advance(seconds)) {
            synth.startShift(up = true, power = ShiftPreview.LOAD, seconds = current.shiftSeconds, settings = c.settings)
        }
        if (!current.isOver) return current
        preview = null
        previewEnded = true
        return null
    }

    private fun publish(s: DriveSimulation) {
        drive = DriveReadout(
            speed = if (s.sprint == null) s.motion.speed else s.car.speed,
            sprint = s.sprint?.reading(),
            trueSpeed = s.car.speed,
            acceleration = s.motion.acceleration,
            lateralAcceleration = s.motion.lateralAcceleration,
            gear = s.drivetrain.gear,
            state = s.state,
            pedal = s.pedal,
            brake = s.brake,
            gpsAvailable = s.gpsAvailable,
        )
    }

    private fun publish(chain: DriveChain, nowNanos: Long) {
        drive = DriveReadout(
            speed = chain.motion.speed,
            trueSpeed = chain.motion.gpsSpeed,
            acceleration = chain.motion.acceleration,
            lateralAcceleration = chain.motion.lateralAcceleration,
            gear = chain.drivetrain.gear,
            state = chain.state,
            gpsAvailable = chain.motion.hasGps(nowNanos),
            real = true,
        )
    }

    private companion object {
        const val BLOCK = 64
        const val SWITCH_SECONDS = 0.12f
        const val FIRST_GEAR_SECONDS = 1.2f
        const val FAST_IDLE = 0.4f
    }
}
