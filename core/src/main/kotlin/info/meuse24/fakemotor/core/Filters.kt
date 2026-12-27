package info.meuse24.fakemotor.core

import kotlin.math.PI
import kotlin.math.tan

/** Zustandsvariablenfilter (TPT); bleibt auch bei laufend veränderter Frequenz stabil. */
internal class StateVariableFilter(private val sampleRate: Int) {
    private var ic1 = 0f
    private var ic2 = 0f
    private var a1 = 0f
    private var a2 = 0f
    private var a3 = 0f
    private var k = 1f

    var low = 0f
        private set
    var band = 0f
        private set
    var high = 0f
        private set

    fun set(frequencyHz: Float, q: Float) {
        val g = tan(PI.toFloat() * frequencyHz.coerceIn(10f, sampleRate * 0.45f) / sampleRate)
        k = 1f / q
        a1 = 1f / (1f + g * (g + k))
        a2 = g * a1
        a3 = g * a2
    }

    fun process(x: Float) {
        val v3 = x - ic2
        val v1 = a1 * ic1 + a2 * v3
        val v2 = ic2 + a2 * ic1 + a3 * v3
        ic1 = 2f * v1 - ic1
        ic2 = 2f * v2 - ic2
        low = v2
        band = v1 * k // Spitzenverstärkung 1
        high = x - k * v1 - v2
    }
}
