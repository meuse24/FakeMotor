package info.meuse24.fakemotor.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Fünf kurze Signale und ein höheres Startsignal, direkt im Audio-Thread. */
internal class StartSignal(private val sampleRate: Int) {
    private var lastRace: SprintChallenge? = null
    private var lastLamp = 0
    private var position = 0
    private var length = 0
    private var step = 0.0

    fun mix(out: FloatArray, offset: Int, frames: Int, race: SprintChallenge?, gain: Float) {
        if (race !== lastRace) {
            lastRace = race
            lastLamp = 0
            length = 0
        }
        if (race == null || !race.key.lights) return
        if (race.phase == StartPhase.FALSE_START) {
            length = 0
            return
        }
        val cue = when (race.phase) {
            StartPhase.COUNTDOWN -> race.lamps
            StartPhase.GO -> 6
            else -> 0
        }
        if (cue > lastLamp) {
            lastLamp = cue
            position = 0
            length = sampleRate * (if (cue == 6) 430 else 140) / 1000
            step = 2 * PI * (if (cue == 6) 1320 else 880) / sampleRate
        }
        if (position >= length) return
        for (i in offset until offset + minOf(frames, length - position)) {
            val phase = position * step
            val envelope = minOf(1f, position * 200f / sampleRate, (length - position) * 40f / sampleRate)
            val tone = (sin(phase) + .18 * sin(phase * 2)).toFloat() * .36f * envelope * gain
            out[i] += tone * (1f - abs(out[i]))
            position++
        }
    }
}
