package info.meuse24.fakemotor.core

import kotlin.math.sqrt

/**
 * Das zum Motor gedachte Auto.
 *
 * @param powerPs Leistung ab Werk
 * @param traction größte Beschleunigung ab Werk in m/s², bevor die Räder durchdrehen
 * @param braking Verzögerung einer Vollbremsung in m/s²
 */
class Vehicle(
    val powerPs: Float, val massKg: Float, val traction: Float, val topSpeedKmh: Float, val braking: Float,
) {
    internal fun topSpeedFactor(speed: Float) = ((topSpeedKmh / 3.6f - speed) / 3f).coerceIn(0f, 1f)

    /** Unterhalb von [LAUNCH_SPEED] begrenzt das Drehmoment, darüber die Leistung. */
    fun availableAcceleration(speed: Float, powerPs: Float?): Float {
        val power = powerPs ?: this.powerPs
        val watts = power * WATTS_PER_PS * EFFICIENCY
        // Mehr Leistung bekommt bessere Reifen, sonst wären zusätzliche PS beim Anfahren wirkungslos.
        val grip = traction * sqrt((power / this.powerPs).coerceAtLeast(1f))
        return minOf(grip, watts / massKg / speed.coerceAtLeast(LAUNCH_SPEED))
    }

    /** Zeit von 0 auf [speed] (ab Werk 100 km/h) bei Vollgas oder null, wenn das zu lange dauert. */
    fun secondsTo100(powerPs: Float?, speed: Float = 100f / 3.6f): Float? {
        val car = VirtualCar(this).apply { this.powerPs = powerPs }
        for (step in 1..6000) {
            car.step(0.01f, pedal = 1f, brake = 0f, curvature = 0f)
            if (car.speed >= speed) return step * 0.01f
        }
        return null
    }

    companion object {
        const val MIN_PS = 50f
        const val MAX_PS = 1000f
        private const val WATTS_PER_PS = 735.5f
        private const val EFFICIENCY = 0.85f
        private const val LAUNCH_SPEED = 12f
    }
}
