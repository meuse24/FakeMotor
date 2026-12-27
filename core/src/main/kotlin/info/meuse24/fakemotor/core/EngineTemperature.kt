package info.meuse24.fakemotor.core

import kotlin.math.exp

/**
 * Kühlwassertemperatur als eine Wärmemenge: Reibung und Verbrennung heizen, der Thermostat öffnet
 * den Weg zum Kühler, Fahrtwind und Lüfter führen dort Wärme ab. Nicht threadsicher.
 */
class EngineTemperature(outside: Float = ASSUMED_OUTSIDE) {
    /** Außentemperatur in °C, ohne Messwert eine Annahme. */
    var outside = outside
        private set
    private var temperature = outside.toDouble()

    /** Motortemperatur in °C. */
    val celsius: Float get() = temperature.toFloat()

    /** 0 ab [SMOOTH_FROM], 1 bei strengem Frost; bestimmt, wie unruhig der Motor läuft. */
    val coldness: Float get() = ((SMOOTH_FROM - celsius) / (SMOOTH_FROM - COLDEST)).coerceIn(0f, 1f)

    fun restore(celsius: Float, outside: Float) {
        temperature = celsius.toDouble()
        this.outside = outside
    }

    /** Ein kalter Motor war so kalt wie seine Umgebung und rückt mit; ein warmer behält seine Temperatur. */
    fun updateOutside(celsius: Float) {
        val warmth = ((temperature - outside) / (THERMOSTAT_OPENS - outside)).coerceIn(0.0, 1.0)
        temperature += (celsius - outside) * (1 - warmth)
        outside = celsius
    }

    /**
     * Motor läuft.
     *
     * @param speed Fahrtwind in m/s
     * @param powerPs größte Leistung; ein stärkerer Motor hat auch den größeren Kühler
     */
    fun run(seconds: Float, rpm: Float, load: Float, speed: Float, profile: EngineProfile, powerPs: Float) {
        val power = powerPs * WATTS_PER_PS * load * rpm / profile.redlineRpm
        val heat = rpm * FRICTION_WATTS_PER_RPM + power * COOLANT_SHARE
        val radiatorSize = (powerPs / RADIATOR_PS).coerceAtLeast(1f)
        var left = seconds.coerceIn(0f, MAX_SECONDS)
        while (left > 0f) {
            val step = minOf(left, 1f)
            left -= step
            val opening = ((temperature - THERMOSTAT_OPENS) / THERMOSTAT_RANGE).coerceIn(0.0, 1.0)
            val fan = ((temperature - FAN_STARTS) / FAN_RANGE).coerceIn(0.0, 1.0)
            val radiator = opening * radiatorSize * (RADIATOR_STILL + RADIATOR_WIND * speed + fan * RADIATOR_FAN)
            val loss = (SURFACE_LOSS + SURFACE_WIND * speed + radiator) * (temperature - outside)
            temperature = (temperature + (heat - loss) * step / HEAT_CAPACITY).coerceAtMost(MAX_CELSIUS)
        }
    }

    /** Motor steht und kühlt aus, auch über Stunden in einem Schritt. */
    fun rest(seconds: Float) {
        val remaining = exp(-seconds.coerceAtLeast(0f) * SURFACE_LOSS / HEAT_CAPACITY)
        temperature = outside + (temperature - outside) * remaining
    }

    companion object {
        const val ASSUMED_OUTSIDE = 20f

        /** Ab hier gilt der Motor als zu heiß. */
        const val HOT = 110f

        private const val SMOOTH_FROM = 60f
        private const val COLDEST = -10f
        private const val WATTS_PER_PS = 735.5f
        private const val HEAT_CAPACITY = 100_000.0 // J/K: Kühlwasser und die Teile, die sofort mitwarm werden
        private const val FRICTION_WATTS_PER_RPM = 6f
        private const val COOLANT_SHARE = 0.5f // je Watt an der Kurbelwelle
        private const val THERMOSTAT_OPENS = 85.0
        private const val THERMOSTAT_RANGE = 10.0
        private const val FAN_STARTS = 97.0
        private const val FAN_RANGE = 5.0
        private const val RADIATOR_PS = 320f

        // Wärmeabgabe in W/K
        private const val SURFACE_LOSS = 15.0
        private const val SURFACE_WIND = 1.0
        private const val RADIATOR_STILL = 300.0
        private const val RADIATOR_WIND = 40.0
        private const val RADIATOR_FAN = 1500.0

        private const val MAX_CELSIUS = 125.0

        /** Mehr am Stück wäre keine Fahrt, sondern eine angehaltene App. */
        private const val MAX_SECONDS = 600f
    }
}
