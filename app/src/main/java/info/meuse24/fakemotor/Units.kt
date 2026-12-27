package info.meuse24.fakemotor

import kotlin.math.roundToInt

// Gerechnet wird überall in m/s und °C, umgerechnet erst bei der Anzeige.

enum class SpeedUnit(val symbol: String, val perMps: Float) {
    KMH("km/h", 3.6f),
    MPH("mph", 2.236936f),
    ;

    fun number(metersPerSecond: Float) = "${(metersPerSecond * perMps).roundToInt()}"
    fun text(metersPerSecond: Float) = "${number(metersPerSecond)} $symbol"

    /** Mit einer Nachkommastelle. */
    fun precise(metersPerSecond: Float) = "%.1f %s".format(metersPerSecond * perMps, symbol)
}

enum class TemperatureUnit(val symbol: String) {
    CELSIUS("°C"),
    FAHRENHEIT("°F"),
    ;

    /** Mit echtem Minuszeichen. */
    fun text(celsius: Float): String {
        val value = if (this == CELSIUS) celsius else celsius * 1.8f + 32f
        return "${value.roundToInt()} $symbol".replace('-', '−')
    }
}
