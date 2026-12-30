package info.meuse24.fakemotor.core

import kotlin.math.roundToInt

/** Virtuelle Umbauten, je 0 (Serie) bis 3. Die Kennlinien sind Modellwerte. */
data class Workshop(
    val mapping: Int = 0,
    val intake: Int = 0,
    val exhaust: Int = 0,
    val flywheel: Int = 0,
    val gearing: Int = 0,
) {
    init {
        require(mapping in 0..3 && intake in 0..3 && exhaust in 0..3 && flywheel in 0..3 && gearing in 0..3)
    }

    val code = "$mapping$intake$exhaust$flywheel$gearing"
    val finalDriveFactor = 1f + .04f * gearing
    val revResponse = 1f + .18f * flywheel
    val shiftDuration = 1f - .09f * gearing

    fun power(profile: EngineProfile): Float {
        val gain = when {
            profile.starship -> .055f
            profile.turbo > 0f -> .065f
            else -> .035f
        }
        val factor = 1f + gain * mapping + .009f * intake + .012f * exhaust
        return (profile.vehicle.powerPs * factor).roundToInt().toFloat().coerceAtMost(Vehicle.MAX_PS)
    }

    // Stufe 1 betont die Mitte, Stufe 3 opfert dort Zugkraft für höhere Spitzenleistung.
    fun outputAt(ratio: Float): Float {
        val stock = (.32f + .8f * ratio).coerceAtMost(1f)
        val middle = (1f - kotlin.math.abs(ratio - .45f) / .4f).coerceAtLeast(0f)
        val bias = when (mapping) {
            1 -> .07f
            2 -> .025f
            3 -> -.10f
            else -> 0f
        }
        return (stock + middle * bias).coerceAtMost(1f)
    }

    fun sound(base: SoundTuning): SoundTuning {
        if (this == Stock) return base
        var result = base
        fun adjust(parameter: SoundParameter, delta: Float) {
            if (delta != 0f) result = result.with(parameter, base[parameter] * (1f + delta))
        }
        adjust(SoundParameter.AIR_NOISE, .17f * intake)
        adjust(SoundParameter.BRIGHTNESS, .07f * intake)
        adjust(SoundParameter.RESONANCE, .13f * exhaust)
        adjust(SoundParameter.OVERRUN, .22f * exhaust)
        adjust(SoundParameter.BASS, .08f * exhaust)
        adjust(SoundParameter.DISTORTION, .08f * mapping)
        adjust(SoundParameter.HARDNESS, .06f * mapping)
        return result
    }

    companion object {
        val Stock = Workshop()
        val stages = listOf(Stock, Workshop(1, 1, 1), Workshop(2, 2, 2, 1, 1), Workshop(3, 3, 3, 3, 3))

        fun decode(code: String?): Workshop {
            if (code == null || code.length != 5 || code.any { it !in '0'..'3' }) return Stock
            return Workshop(code[0] - '0', code[1] - '0', code[2] - '0', code[3] - '0', code[4] - '0')
        }
    }
}
