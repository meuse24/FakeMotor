package info.meuse24.fakemotor.core

import kotlin.math.abs
import kotlin.math.sin

/** Gemeinsame Zeitachse für Funken und Knall, in Millisekunden. */
object RecordFireworks {
    const val DURATION = 3600
    val bursts = listOf(70, 480, 930, 1510, 1740, 2150)
}

/** Kurzer Impuls, tiefer Nachhall und einzelne knisternde Funken. Ohne Allokationen beim Mischen. */
internal class FireworkSound(private val rate: Int) {
    private val noise = Noise(3721)
    private val events = RecordFireworks.bursts.map { it * rate / 1000 }.toIntArray()
    private val duration = RecordFireworks.DURATION * rate / 1000
    private val impactDecay = 1f - smoothing(.046f, rate)
    private val rumbleDecay = 1f - smoothing(.23f, rate)
    private val crackleDecay = 1f - smoothing(.44f, rate)
    private val popDecay = 1f - smoothing(.009f, rate)
    private val lowPass = smoothing(.00062f, rate)
    private var current: IntArray? = null
    private var frame = 0
    private var event = 0
    private var impact = 0f
    private var rumble = 0f
    private var crackle = 0f
    private var pop = 0f
    private var low = 0f
    private var phase = 0f

    fun mix(out: FloatArray, offset: Int, count: Int, record: IntArray?, gain: Float) {
        if (record !== current) {
            current = record
            frame = 0
            event = 0
            impact = 0f
            rumble = 0f
            crackle = 0f
            pop = 0f
            low = 0f
            phase = 0f
        }
        if (record == null || frame >= duration) return
        for (i in offset until offset + minOf(count, duration - frame)) {
            if (event < events.size && frame == events[event]) {
                event++
                impact = if (event == events.size) 1f else .78f
                rumble = impact
                crackle = impact
            }
            val n = noise.next()
            low += (n - low) * lowPass
            if (noise.next() > 1f - 76f / rate) pop = crackle
            phase += (6.283185f / rate) * (112f + 150f * impact + 12f * event)
            val boom = rumble * (low * 1.6f + .24f * sin(phase))
            val sound = boom + n * (impact * .52f + pop * .44f + crackle * .05f)
            val fade = ((duration - frame) * 10f / rate).coerceAtMost(1f)
            val effect = sound.coerceIn(-.9f, .9f) * gain * fade
            out[i] += effect * (1f - abs(out[i]))
            impact *= impactDecay
            rumble *= rumbleDecay
            crackle *= crackleDecay
            pop *= popDecay
            frame++
        }
    }
}
