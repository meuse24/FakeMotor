package info.meuse24.fakemotor.core

import kotlin.math.exp
import kotlin.math.sqrt

/** Vereinfachtes Auto mit Antrieb, Fahrwiderstand und Rekuperation wie bei einem Elektroauto. */
class VirtualCar(var vehicle: Vehicle) {
    /** Eingestellte Leistung; null bedeutet Leistung ab Werk. */
    var powerPs: Float? = null

    var driveFactor = 1f
    /** Der Drehzahlbegrenzer nimmt dem Antrieb die Kraft. */
    var driveCut = false
    var neutral = false

    var speed = 0f // m/s
        private set
    var acceleration = 0f // m/s², vorwärts positiv
        private set
    var lateralAcceleration = 0f // m/s², nach rechts positiv
        private set

    /** 0 bis 1: wie stark die Reifen beim Bremsen an der Haftgrenze rutschen. */
    var tyreSlip = 0f
        private set

    fun step(seconds: Float, pedal: Float, brake: Float, curvature: Float) {
        val wanted = accelerationFor(pedal.coerceIn(0f, 1f), brake.coerceIn(0f, 1f))
        // Antrieb und Bremsen bauen sich nicht schlagartig auf.
        val previous = if (neutral) acceleration.coerceAtMost(0f) else acceleration
        val built = previous + (wanted - previous) * (1f - exp(-seconds / 0.1f))
        val next = (speed + built * seconds).coerceAtLeast(0f)
        acceleration = if (next == 0f && speed == 0f) 0f else built
        speed = next
        lateralAcceleration = speed * speed * curvature
        val overLimit = ((brakeForce(brake.coerceIn(0f, 1f)) - 0.8f) / 0.2f).coerceIn(0f, 1f)
        tyreSlip = overLimit * ((speed - 0.5f) / 3f).coerceIn(0f, 1f)
    }

    /** Beschleunigung, auf die das Auto bei dieser Pedalstellung zustrebt. */
    fun accelerationFor(pedal: Float, brake: Float): Float {
        val resistance = roadLoad(speed)
        if (neutral) return -resistance - brakeForce(brake) * vehicle.braking
        val top = vehicle.topSpeedFactor(speed)
        val drive = if (driveCut) 0f else vehicle.availableAcceleration(speed, powerPs) * pedal * top * driveFactor
        val regeneration = REGENERATION * (1f - pedal / 0.15f).coerceAtLeast(0f)
        return drive - regeneration - brakeForce(brake) * strongestBrake - resistance
    }

    /** Anteil der Bremse an [Vehicle.braking]; den Rest liefern Rekuperation und Fahrwiderstand. */
    private val strongestBrake get() = vehicle.braking - REGENERATION

    /** Pedalstellung, die zusätzlich zum Ausrollen mit [deceleration] in m/s² bremst. */
    fun brakeFor(deceleration: Float): Float {
        val force = (deceleration / strongestBrake).coerceIn(0f, 1f)
        return FULL_BRAKE * (sqrt(0.36f + 1.6f * force) - 0.6f) / 0.8f
    }

    companion object {
        const val REGENERATION = 1.1f

        /** Ab hier bremst das Pedal voll; der oberste Rand ist mit dem Finger kaum zu treffen. */
        private const val FULL_BRAKE = 0.9f

        /** Sanft im unteren Bereich, nach oben immer kräftiger; 0 bis 1. */
        private fun brakeForce(pedal: Float): Float {
            val x = (pedal / FULL_BRAKE).coerceAtMost(1f)
            return x * (0.6f + 0.4f * x)
        }

        /** Verzögerung durch Roll- und Luftwiderstand. */
        fun roadLoad(speed: Float) = 0.1f + 0.0002f * speed * speed
    }
}
