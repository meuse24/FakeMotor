package info.meuse24.fakemotor.core

/** Klangeigenschaften zum Experimentieren, in der Reihenfolge der Anzeige. */
enum class SoundParameter {
    /** Tonhöhe der Auspuffresonanzen: 0 = eine Oktave tiefer, 2 = eine Oktave höher. */
    EXHAUST_PITCH,
    /** Unterschiede zwischen Bänken und Zylindern: 0 = völlig gleichmäßig. */
    BURBLE,
    /** Nachzündungen im Auspuff, wenn der Motor ohne Last dreht: 0 = aus. */
    OVERRUN,
    ROUGHNESS,
    HARDNESS,
    BRIGHTNESS,
    BASS,
    RESONANCE,
    DISTORTION,
    AIR_NOISE,
}

/** Unveränderliche Abstimmung. Jeder Wert reicht von 0 bis 2, 1 entspricht dem Motorprofil. */
class SoundTuning private constructor(private val values: FloatArray) {
    constructor() : this(FloatArray(SoundParameter.entries.size) { NEUTRAL })

    operator fun get(parameter: SoundParameter): Float = values[parameter.ordinal]

    fun with(parameter: SoundParameter, value: Float) = SoundTuning(
        values.copyOf().also { it[parameter.ordinal] = value.coerceIn(0f, MAX) },
    )

    internal fun valueAt(index: Int) = values[index]

    companion object {
        const val NEUTRAL = 1f
        const val MAX = 2f
    }
}
