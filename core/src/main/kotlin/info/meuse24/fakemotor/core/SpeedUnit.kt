package info.meuse24.fakemotor.core

import kotlin.math.roundToInt

enum class SpeedUnit(val symbol: String, val perMps: Float) {
    KMH("km/h", 3.6f),
    MPH("mph", 2.2369363f),
    ;

    fun metersPerSecond(speed: Int) = when (this) {
        KMH -> speed / perMps
        MPH -> (speed * 0.44704).toFloat()
    }

    fun number(metersPerSecond: Float) = "${(metersPerSecond * perMps).roundToInt()}"
    fun text(metersPerSecond: Float) = "${number(metersPerSecond)} $symbol"

    /** Mit einer Nachkommastelle. */
    fun precise(metersPerSecond: Float) = "%.1f %s".format(metersPerSecond * perMps, symbol)
}
