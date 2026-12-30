package info.meuse24.fakemotor.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp

/**
 * Automatikgetriebe eines Motorprofils.
 *
 * @param shiftTime Faktor auf die Dauer der Schaltvorgänge
 * @param slipRpm größter Schlupf von Wandler oder Kupplung beim Anfahren
 * @param lockRpm Drehzahl, ab der Motor und Getriebe ohne Schlupf verbunden sind
 */
class Gearing(
    val ratios: FloatArray,
    val finalDrive: Float,
    val wheelRadius: Float,
    val shiftTime: Float = 1f,
    val slipRpm: Float = 1500f,
    val lockRpm: Float = 2600f,
) {
    fun rpm(speed: Float, gear: Int): Float =
        speed / (2f * PI.toFloat() * wheelRadius) * ratios[gear - 1] * finalDrive * 60f
}

/**
 * Leitet aus der geschätzten Bewegung Gang, Drehzahl und Last des gedachten Motors ab.
 *
 * @param initialSpeed Tempo in m/s, falls der Motor während der Fahrt gewechselt wird
 */
class Drivetrain(private val profile: EngineProfile, initialSpeed: Float = 0f) {
    private val freeEngine = FreeRevEngine(profile)
    val neutral: Boolean get() = gear == 0
    var gear = 1
        private set
    var rpm = profile.idleRpm
        private set
    var load = IDLE_LOAD
        private set

    /** Zählt die Gangwechsel; die Werte darunter beschreiben den letzten. */
    var shiftCount = 0
        private set
    var shiftedUp = false
        private set
    var shiftPower = 0f
        private set
    var shiftSeconds = 0f
        private set
    val isShifting: Boolean get() = shiftRemaining > 0f

    private val gearing = profile.gearing
    private var workshop = Workshop.Stock
    private fun coupledSpeedRpm(speed: Float, gear: Int) = gearing.rpm(speed, gear) * workshop.finalDriveFactor
    private var shiftRemaining = 0f
    private var secondsInGear = 0f
    private var loadAdjustment = 0f
    private var demand = IDLE_LOAD // geglättete Last für die Schaltentscheidung

    private var limiterSeconds = 0f

    /** Bergab muss der Motor bremsen: Er läuft ohne Last und dreht in einem kleineren Gang höher. */
    var engineBraking = false
        private set
    private var descent = 0f // geglättete Verzögerung in m/s², die der Motor bergab aufbringen muss

    init {
        gear = cruisingGear(initialSpeed)
        rpm = coupledSpeedRpm(initialSpeed, gear).coerceIn(profile.idleRpm, profile.redlineRpm)
    }

    private fun cruisingGear(speed: Float): Int {
        var gear = 1
        val calmRpm = profile.idleRpm + 0.4f * (profile.redlineRpm - profile.idleRpm)
        while (gear < gearing.ratios.size && coupledSpeedRpm(speed, gear) > calmRpm) gear++
        return gear
    }

    /** Schaltwunsch des Fahrers: positiv hoch, negativ herunter. */
    fun requestShift(steps: Int, speed: Float) {
        var wanted = gear
        repeat(abs(steps)) {
            val next = wanted + (if (steps > 0) 1 else -1)
            // Herunterschalten nur, wenn der Motor dabei nicht überdreht
            if (next == 0 || next in 1..gearing.ratios.size &&
                (steps > 0 && wanted > 0 || coupledSpeedRpm(speed, next) < profile.redlineRpm * 0.97f)
            ) {
                wanted = next
            }
        }
        if (wanted == 0 && !neutral) disengage()
        else if (wanted != gear) shift(wanted, manualShiftSeconds(gearing))
    }

    private fun disengage() {
        freeEngine.disengage(rpm)
        gear = 0
        shiftRemaining = 0f
        limiterSeconds = 0f
        descent = 0f
        engineBraking = false
        demand = IDLE_LOAD
    }

    fun update(seconds: Float, motion: MotionEstimator, state: DriveState, settings: DriveSettings, pedal: Float = 0f) {
        workshop = settings.workshop
        val speed = motion.speed
        if (settings.autoNeutral && !settings.manualShift && !neutral) disengage()
        if (neutral) {
            if (settings.manualShift || settings.autoNeutral) {
                freeEngine.rev(seconds * settings.workshop.revResponse, pedal.coerceIn(0f, 1f))
                rpm = freeEngine.rpm
                load = freeEngine.load
                return
            }
            shift(cruisingGear(speed), automaticShiftSeconds(gearing, settings.shiftStrength))
        }
        updateEngineBraking(seconds, motion)
        val roadLoad = roadLoad(speed, motion.acceleration + motion.slope, state, settings.power(profile))
        val estimated = if (engineBraking && roadLoad < 0.2f) 0f else roadLoad
        // Bei aktivem Tempomat kann das Pedal ruhen, deshalb bleibt die Schätzung beteiligt.
        // Im Stand darf nur ein bewusst betätigtes Pedal Gas geben, kein Haltemoment am Berg.
        val launching = speed < 0.5f && motion.launchPedal > 0.05f
        val hint = when {
            launching -> motion.launchPedal
            speed < 0.5f -> Float.NaN
            else -> motion.loadHint
        }
        val adjustment = if (hint.isNaN()) 0f else (hint - estimated) * 0.65f
        val blend = if (hint.isNaN()) 0.3f else 0.08f
        loadAdjustment += (adjustment - loadAdjustment) * (1f - exp(-seconds / blend))
        val wantedLoad = (estimated + loadAdjustment).coerceIn(0f, 1f)
        // Mehr Gas wirkt schnell, weniger Gas erst nach und nach. Das verhindert Pendelschalten.
        val time = if (wantedLoad > demand) 0.25f else 0.9f
        demand += (wantedLoad - demand) * (1f - exp(-seconds / time))
        secondsInGear += seconds

        if (!isShifting) chooseGear(speed, abs(motion.lateralAcceleration), state, settings)

        val target = coupledRpm(speed, wantedLoad, launching)
        if (isShifting) {
            val share = (seconds / shiftRemaining).coerceAtMost(1f)
            rpm += (target - rpm) * share
            shiftRemaining = (shiftRemaining - seconds).coerceAtLeast(0f)
        } else {
            rpm += (target - rpm) * (1f - exp(-seconds / (0.05f * settings.smoothingFactor)))
        }
        rpm = rpm.coerceIn(profile.idleRpm, profile.redlineRpm)
        val strength = settings.shiftStrength
        load = when {
            isShifting && shiftedUp -> wantedLoad * remainingPull(strength)
            isShifting -> maxOf(wantedLoad, 1.1f * strength).coerceAtMost(1f) // Zwischengas
            limiterCutsFuel(seconds, target, settings.manualShift) -> 0f
            // Am Begrenzer beschleunigt das Auto nicht mehr, der Motor steht aber unter Gas.
            limiterSeconds > 0f && settings.manualShift && wantedLoad > 0f -> maxOf(wantedLoad, 0.8f)
            else -> wantedLoad
        }
    }

    private fun updateEngineBraking(seconds: Float, motion: MotionEstimator) {
        // Nur im Gefälle; auf ebener Strecke rollt das Auto im hohen Gang aus.
        val downhill = motion.slope < -0.4f && motion.speed > 20f / 3.6f
        val push = if (downhill) -(motion.acceleration + motion.slope + VirtualCar.roadLoad(motion.speed)) else 0f
        descent += (push.coerceIn(0f, 2f) - descent) * (1f - exp(-seconds / 3f))
        engineBraking = descent > (if (engineBraking) 0.12f else 0.35f)
    }

    /** Wer von Hand nicht hochschaltet, hört den Drehzahlbegrenzer stottern. */
    private fun limiterCutsFuel(seconds: Float, wantedRpm: Float, manual: Boolean): Boolean {
        // Von Hand mit etwas Spielraum, weil das geschätzte Tempo um den Grenzwert schwankt
        if (wantedRpm < profile.redlineRpm * (if (manual) 0.98f else 1f)) {
            limiterSeconds = 0f
            return false
        }
        limiterSeconds = (limiterSeconds + seconds) % 0.12f
        return limiterSeconds < 0.06f
    }

    /** @param acceleration samt Hangabtrieb: Bergauf braucht gleiches Tempo mehr Leistung. */
    private fun roadLoad(speed: Float, acceleration: Float, state: DriveState, powerPs: Float?): Float {
        if (state == DriveState.IDLE) return IDLE_LOAD
        if (state == DriveState.COASTING || state == DriveState.BRAKING) return 0f
        val needed = acceleration + VirtualCar.roadLoad(speed)
        val share = needed / profile.vehicle.availableAcceleration(speed, powerPs)
        return (0.15f + 0.85f * share).coerceIn(0f, 1f)
    }

    private fun chooseGear(speed: Float, lateral: Float, state: DriveState, settings: DriveSettings) {
        if (state == DriveState.IDLE) {
            gear = 1
            return
        }
        val idle = profile.idleRpm
        val range = profile.redlineRpm - idle
        val current = coupledSpeedRpm(speed, gear)
        val shiftSeconds = automaticShiftSeconds(gearing, settings.shiftStrength)
        if (settings.manualShift) {
            // Nur vor dem Abwürgen greift die Automatik ein.
            if (gear > 1 && secondsInGear > 0.4f && current < idle * 1.1f) shift(gear - 1, shiftSeconds)
            return
        }

        // Vor der Höchstdrehzahl wird immer geschaltet, sonst nur in ruhigen Momenten.
        val mustShift = current > profile.redlineRpm * 0.97f
        val calm = state != DriveState.BRAKING && state != DriveState.COASTING && lateral < 2f
        val style = settings.style.shiftFactor
        // Je steiler, desto höher dreht der bremsende Motor.
        val brakingRpm = idle + range * ((0.16f + 0.13f * descent) * style).coerceAtMost(0.6f)
        val normalUpshift = idle + range * ((0.21f + 0.70f * demand) * style).coerceAtMost(0.93f)
        val upshiftRpm = if (engineBraking) maxOf(normalUpshift, brakingRpm * 1.45f) else normalUpshift
        if (gear < gearing.ratios.size && (mustShift || calm && secondsInGear > 0.8f && current > upshiftRpm)) {
            shift(gear + 1, shiftSeconds)
            return
        }

        if (engineBraking && gear > 1 && secondsInGear > 1.2f && current < brakingRpm &&
            coupledSpeedRpm(speed, gear - 1) < brakingRpm * 1.25f
        ) {
            shift(gear - 1, shiftSeconds)
            return
        }

        // Viel Last hebt die Schwelle an: Kickdown, notfalls über mehrere Gänge.
        val brakingExtra = if (state == DriveState.BRAKING) 0.08f else 0f
        val downshiftRpm = idle + range * (0.055f + 0.42f * demand + brakingExtra) * style
        // Nie so weit herunter, dass sofort wieder hochgeschaltet würde
        val highest = minOf(profile.redlineRpm * 0.85f, upshiftRpm * 0.95f)
        if (secondsInGear < 0.4f) return
        var lower = gear
        while (lower > 1 && coupledSpeedRpm(speed, lower) < downshiftRpm &&
            coupledSpeedRpm(speed, lower - 1) < highest
        ) lower--
        if (lower < gear) shift(lower, shiftSeconds)
    }

    private fun shift(next: Int, seconds: Float) {
        shiftedUp = next > gear
        gear = next
        secondsInGear = 0f
        shiftSeconds = seconds * workshop.shiftDuration
        shiftRemaining = shiftSeconds
        shiftPower = demand
        shiftCount++
    }

    /** Bei niedriger Drehzahl lässt der Wandler den Motor unter Last höher drehen als das Getriebe. */
    private fun coupledRpm(speed: Float, load: Float, launching: Boolean = false): Float {
        val coupled = coupledSpeedRpm(speed, gear)
        val slip = gearing.slipRpm * load * (1f - coupled / gearing.lockRpm).coerceAtLeast(0f)
        return maxOf(coupled + slip * 0.4f, profile.idleRpm + (if (launching || speed > 0.1f) slip else 0f))
    }

    internal companion object {
        private const val IDLE_LOAD = 0.12f

        /** Von Hand schaltet niemand so schnell wie eine Doppelkupplung. */
        fun manualShiftSeconds(gearing: Gearing) = 0.25f * gearing.shiftTime.coerceAtLeast(1f)

        fun automaticShiftSeconds(gearing: Gearing, strength: Float) =
            (0.35f - 0.2f * strength) * gearing.shiftTime

        /** Restliche Zugkraft beim Hochschalten: sanft 80 %, normal 15 %, hart 0 %. */
        fun remainingPull(strength: Float) =
            if (strength < 0.5f) 0.8f - 1.3f * strength else 0.3f * (1f - strength)
    }
}
