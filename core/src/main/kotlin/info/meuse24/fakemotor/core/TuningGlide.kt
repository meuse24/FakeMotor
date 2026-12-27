package info.meuse24.fakemotor.core

import kotlin.math.abs
import kotlin.math.pow

/** Gleitet zur gewünschten Abstimmung, damit Schieberegler nicht knacken. */
internal class TuningGlide {
    /** Darf aus einem anderen Thread gesetzt werden. */
    @Volatile var target = SoundTuning()
    private val values = FloatArray(SoundParameter.entries.size) { SoundTuning.NEUTRAL }

    /** Alle 32 Samples aufrufen. */
    fun update() {
        val target = target
        for (i in values.indices) {
            val difference = target.valueAt(i) - values[i]
            values[i] = if (abs(difference) < 0.001f) target.valueAt(i) else values[i] + difference * 0.03f
        }
    }

    operator fun get(parameter: SoundParameter) = values[parameter.ordinal]

    /** 1 bei neutraler Einstellung, sonst bis zu [octaves] Verdopplungen nach oben oder unten. */
    fun factor(parameter: SoundParameter, octaves: Float) = 2f.pow((this[parameter] - SoundTuning.NEUTRAL) * octaves)
}
