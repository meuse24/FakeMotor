package info.meuse24.fakemotor.core

import kotlin.math.pow

/** @param shiftFactor verschiebt alle Schaltpunkte; größer bedeutet höhere Drehzahlen */
enum class DriveStyle(internal val shiftFactor: Float) {
    COMFORT(0.75f),
    NORMAL(1f),
    SPORT(1.35f),
}

/** Einstellungen, die das Verhalten beim Fahren bestimmen. Anteile reichen von 0 bis 1. */
data class DriveSettings(
    val style: DriveStyle = DriveStyle.NORMAL,
    val manualShift: Boolean = false,
    /** Manuelle Leistung in PS, sonst gilt die Werkstatt-Abstimmung. */
    val powerPs: Float? = null,
    val shiftStrength: Float = 0.5f,
    /** Klacken, Knall und Abblasen beim Gangwechsel, 0 bis 2. */
    val shiftSound: Float = 1f,
    val response: Float = 0.6f,
    /** Verzögerung in m/s², ab der es mehr als Rekuperation sein muss. */
    val brakeThreshold: Float = -1.5f,
    val sprintEnabled: Boolean = false,
    val sprintLights: Boolean = false,
    val speedUnit: SpeedUnit = SpeedUnit.KMH,
    val sprintTarget: Int = if (speedUnit == SpeedUnit.MPH) 100 else 150,
    val sensorErrors: SensorErrors = SensorErrors(),
    val autoNeutral: Boolean = false,
    val workshop: Workshop = Workshop.Stock,
) {
    fun power(profile: EngineProfile) = powerPs ?: workshop.power(profile)

    /** Streckt oder staucht alle Glättungszeiten; 1 beim Standardwert von [response]. */
    internal val smoothingFactor: Float = 2f.pow((0.6f - response) * 2.5f)
}
