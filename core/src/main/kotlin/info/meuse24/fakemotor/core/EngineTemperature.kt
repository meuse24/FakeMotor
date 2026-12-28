package info.meuse24.fakemotor.core

import kotlin.math.exp

enum class ThermalState { COLD, WARMING, NORMAL, HOT, OVERHEATED }

/** Simulationswerte. Die Halbwertszeit gilt für die Differenz zur Umgebung im Stand. */
class ThermalProfile(val nominal: Float, val capacityKJ: Float, val halfLifeMinutes: Float) {
    val opensAt = nominal - 5f
    val fanStarts = nominal + 7f

    fun state(celsius: Float) = when {
        celsius < 40f -> ThermalState.COLD
        celsius < nominal - 10f -> ThermalState.WARMING
        celsius < nominal + 10f -> ThermalState.NORMAL
        celsius < nominal + 20f -> ThermalState.HOT
        else -> ThermalState.OVERHEATED
    }
}

/** Gemeinsame Umgebung, getrennte Wärmespeicher für alle Motoren. */
class EngineTemperatures(outside: Float = EngineTemperature.ASSUMED_OUTSIDE) {
    private val engines = EngineProfile.all.associateWith { EngineTemperature(outside, it) }

    operator fun get(profile: EngineProfile) = engines.getValue(profile)

    fun updateOutside(celsius: Float) {
        engines.values.forEach { it.updateOutside(celsius) }
    }

    fun advance(seconds: Float, active: EngineProfile?, rpm: Float, load: Float, speed: Float, powerPs: Float) {
        for ((profile, engine) in engines) {
            if (profile === active) engine.run(seconds, rpm, load, speed, powerPs)
            else engine.rest(seconds)
        }
    }
}

/**
 * Kühlwassertemperatur als eine Wärmemenge: Reibung und Verbrennung heizen, der Thermostat öffnet
 * den Weg zum Kühler, Fahrtwind und Lüfter führen dort Wärme ab. Nicht threadsicher.
 */
class EngineTemperature(outside: Float = ASSUMED_OUTSIDE, private val profile: EngineProfile = EngineProfile.ClassicV8) {
    private val thermal = profile.thermal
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
        val warmth = ((temperature - outside) / (thermal.opensAt - outside).coerceAtLeast(1f)).coerceIn(0.0, 1.0)
        temperature += (celsius - outside) * (1 - warmth)
        outside = celsius
    }

    /**
     * Motor läuft.
     *
     * @param speed Fahrtwind in m/s
     * @param powerPs größte Leistung; ein stärkerer Motor hat auch den größeren Kühler
     */
    fun run(seconds: Float, rpm: Float, load: Float, speed: Float, powerPs: Float) {
        val power = powerPs * WATTS_PER_PS * load * rpm / profile.redlineRpm
        val heat = rpm * FRICTION_WATTS_PER_RPM + power * COOLANT_SHARE
        val radiatorSize = (powerPs / RADIATOR_PS).coerceAtLeast(1f)
        var left = seconds.coerceIn(0f, MAX_SECONDS)
        while (left > 0f) {
            val step = minOf(left, 1f)
            left -= step
            val opening = ((temperature - thermal.opensAt) / THERMOSTAT_RANGE).coerceIn(0.0, 1.0)
            val fan = ((temperature - thermal.fanStarts) / FAN_RANGE).coerceIn(0.0, 1.0)
            val radiator = opening * radiatorSize * (RADIATOR_STILL + RADIATOR_WIND * speed + fan * RADIATOR_FAN)
            val loss = (SURFACE_LOSS + SURFACE_WIND * speed + radiator) * (temperature - outside)
            temperature = (temperature + (heat - loss) * step / (thermal.capacityKJ * 1000.0)).coerceAtMost(MAX_CELSIUS)
        }
    }

    /** Motor steht und kühlt aus, auch über Stunden in einem Schritt. */
    fun rest(seconds: Float) {
        val remaining = exp(-seconds.coerceAtLeast(0f) * kotlin.math.ln(2.0) / (thermal.halfLifeMinutes * 60))
        temperature = outside + (temperature - outside) * remaining
    }

    companion object {
        const val ASSUMED_OUTSIDE = 20f

        private const val SMOOTH_FROM = 60f
        private const val COLDEST = -10f
        private const val WATTS_PER_PS = 735.5f
        private const val FRICTION_WATTS_PER_RPM = 6f
        private const val COOLANT_SHARE = 0.5f // je Watt an der Kurbelwelle
        private const val THERMOSTAT_RANGE = 10.0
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
