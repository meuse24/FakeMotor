package info.meuse24.fakemotor.core

import kotlin.math.exp

/** Schneller Zufall (Xorshift) mit festem Startwert, damit gleiche Eingaben gleich klingen. */
internal class Noise(seed: Int) {
    private var state = if (seed == 0) 1 else seed

    /** Gleichverteilt von -1 bis 1. */
    fun next(): Float {
        state = state xor (state shl 13)
        state = state xor (state ushr 17)
        state = state xor (state shl 5)
        return state / 2147483648f
    }

    /** Annähernd normalverteilt mit Streuung 1, höchstens ±3. */
    fun gauss() = next() + next() + next()
}

/** Anteil je Sample, mit dem ein Wert seinem Ziel in der Zeitkonstante [seconds] folgt. */
internal fun smoothing(seconds: Float, sampleRate: Int) = 1f - exp(-1f / (seconds * sampleRate))
