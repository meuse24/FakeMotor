package info.meuse24.fakemotor.core

import kotlin.math.abs
import kotlin.math.roundToInt

/** Eigene PS nutzen die Serienabstimmung. Die Stufen bündeln Klang, Antrieb und Schaltzeiten. */
enum class Workshop(val level: Int, val finalDriveFactor: Float) {
    Stock(0, 1f),
    Stage1(1, 1f),
    Stage2(2, 1.04f),
    Stage3(3, 1.12f);

    val revResponse = 1f + .18f * level
    val shiftDuration = 1f - .09f * level

    fun power(profile: EngineProfile): Float = outputPower(profile, level, level, level)

    // Alle Stufen behalten den Durchzug von Stage 1. Die höhere Spitzenleistung wirkt so auch in der Mitte.
    fun outputAt(ratio: Float): Float {
        val stock = (.32f + .8f * ratio).coerceAtMost(1f)
        if (this == Stock) return stock
        val middle = (1f - abs(ratio - .45f) / .4f).coerceAtLeast(0f)
        return (stock + middle * .07f).coerceAtMost(1f)
    }

    fun sound(base: SoundTuning): SoundTuning {
        if (this == Stock) return base
        var result = base
        fun adjust(parameter: SoundParameter, gain: Float) {
            result = result.with(parameter, base[parameter] * (1f + gain * level))
        }
        adjust(SoundParameter.AIR_NOISE, .17f)
        adjust(SoundParameter.BRIGHTNESS, .07f)
        adjust(SoundParameter.RESONANCE, .13f)
        adjust(SoundParameter.OVERRUN, .22f)
        adjust(SoundParameter.BASS, .08f)
        adjust(SoundParameter.DISTORTION, .08f)
        adjust(SoundParameter.HARDNESS, .06f)
        return result
    }

    companion object {
        private fun outputPower(profile: EngineProfile, mapping: Int, intake: Int, exhaust: Int): Float {
            val gain = when {
                profile.starship -> .055f
                profile.turbo > 0f -> .065f
                else -> .035f
            }
            val factor = 1f + gain * mapping + .009f * intake + .012f * exhaust
            return (profile.vehicle.powerPs * factor).roundToInt().toFloat().coerceAtMost(Vehicle.MAX_PS)
        }

        /** Frühere Einzelumbauten behalten ihre Leistung und werden als eigene PS weitergeführt. */
        fun legacyPower(profile: EngineProfile, code: String): Float? {
            if (code.length != 5 || code.any { it !in '0'..'3' }) return null
            return outputPower(profile, code[0] - '0', code[1] - '0', code[2] - '0')
        }
    }
}
