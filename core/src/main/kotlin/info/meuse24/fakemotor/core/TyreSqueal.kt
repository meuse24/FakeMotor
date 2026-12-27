package info.meuse24.fakemotor.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Quietschen der Reifen an der Haftgrenze: Das Gummi haftet und rutscht im schnellen Wechsel. Zwei
 * Reifen klingen leicht verstimmt und schwanken unabhängig, dazu kommt Reibgeräusch.
 *
 * Nur im Audio-Thread verwenden, legt keine Objekte an.
 */
internal class TyreSqueal(private val sampleRate: Int) {
    private class Tyre(val detune: Float) {
        var phase = 0f
        var wobble = 0f // langsame Schwankung der Tonhöhe
        var flutter = 0f // schnelle Schwankung der Lautstärke
        var smoothFlutter = 0f
        var step = 0f
    }

    private val tyres = arrayOf(Tyre(1f), Tyre(1.13f))
    private val scrub = StateVariableFilter(sampleRate)
    private var level = 0f
    private var pitch = LOW_HZ
    private var random = 11
    private val attack = smoothing(0.07f)
    private val release = smoothing(0.05f)
    private val flutterSmoothing = smoothing(0.004f)

    /**
     * Mischt das Quietschen zu [out]. Ohne Schlupf bleibt [out] unverändert.
     *
     * @param slip 0 bis 1, siehe [VirtualCar.tyreSlip]
     * @param speed Tempo in m/s; schneller klingt höher
     */
    fun mix(out: FloatArray, offset: Int, frames: Int, slip: Float, speed: Float, gain: Float) {
        if (slip <= 0f && level < 0.0005f) {
            level = 0f
            return
        }
        // Zum Stillstand hin sackt der Ton hörbar ab.
        val wantedPitch = LOW_HZ + (HIGH_HZ - LOW_HZ) * (speed / 30f).coerceIn(0f, 1f)
        for (n in 0 until frames) {
            if (n and 31 == 0) update(wantedPitch)
            level += (slip - level) * if (slip > level) attack else release
            var tone = 0f
            for (tyre in tyres) {
                tyre.phase += tyre.step
                if (tyre.phase > TURN) tyre.phase -= TURN
                tyre.smoothFlutter += (tyre.flutter - tyre.smoothFlutter) * flutterSmoothing
                val wave = sin(tyre.phase) + 0.45f * sin(2f * tyre.phase) + 0.25f * sin(3f * tyre.phase)
                tone += wave * (1f + 0.35f * tyre.smoothFlutter).coerceAtLeast(0f)
            }
            scrub.process(noise())
            val squeal = (tone * 0.11f + scrub.band * 0.22f) * level * gain
            val engine = out[offset + n]
            // Lässt dem Motor Platz und übersteuert nie.
            out[offset + n] = engine + squeal.coerceIn(-1f, 1f) * (1f - abs(engine))
        }
    }

    private fun update(wantedPitch: Float) {
        val seconds = 32f / sampleRate
        pitch += (wantedPitch - pitch) * (1f - exp(-seconds / 0.08f))
        for (tyre in tyres) {
            tyre.wobble += -tyre.wobble * seconds / 0.09f + gauss() * sqrt(2f * seconds / 0.09f)
            tyre.flutter += -tyre.flutter * seconds / 0.02f + gauss() * sqrt(2f * seconds / 0.02f)
            tyre.step = TURN * pitch * tyre.detune * (1f + 0.025f * tyre.wobble.coerceIn(-3f, 3f)) / sampleRate
        }
        scrub.set(pitch * 1.9f, 1.2f)
    }

    /** Annähernd normalverteilt mit Streuung 1. */
    private fun gauss() = noise() + noise() + noise()

    private fun noise(): Float {
        random = random xor (random shl 13)
        random = random xor (random ushr 17)
        random = random xor (random shl 5)
        return random / 2147483648f
    }

    private fun smoothing(seconds: Float) = 1f - exp(-1f / (seconds * sampleRate))

    private companion object {
        const val TURN = 2f * PI.toFloat()
        const val LOW_HZ = 720f
        const val HIGH_HZ = 1150f
    }
}
