package info.meuse24.fakemotor

import kotlin.math.roundToInt

typealias SpeedUnit = info.meuse24.fakemotor.core.SpeedUnit

internal val SpeedUnit.sprintPresets
    get() = if (this == SpeedUnit.MPH) listOf(50, 60, 100, 120) else listOf(80, 100, 150, 200)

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
