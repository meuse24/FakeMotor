package info.meuse24.fakemotor.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Raumschiffantrieb ohne Zündungen, frei erfunden:
 * - Reaktor: drei leicht verstimmte Sägezähne und eine Quinte, geformt von wandernden Resonanzen
 * - Inverter: Ein Ton steigt mit der Drehzahl, ein zweiter fällt ihm entgegen
 * - Warpfeld: Die Lautstärke pulsiert, mit der Drehzahl schneller
 * - Plasma: Rauschen unter Last
 * - Rückspeisung: ohne Last ein schnelles Flirren
 *
 * Beim Schalten bricht die Energie ein, ein Ton stürzt ab (hoch) oder steigt (herunter), dann
 * rastet der Gang mit einem Schlag ein.
 */
internal class StarshipSynth(private val profile: EngineProfile, private val sampleRate: Int) : EngineVoice {
    private var targetRpm = 0f
    private var targetLoad = 0f
    private var targetGain = 0f
    private var rpm = 0f
    private var load = 0f
    private var gain = 0f
    private var coldness = 0f
    private var random = 3

    @Volatile private var targetTuning = SoundTuning()
    private val tuning = FloatArray(SoundParameter.entries.size) { SoundTuning.NEUTRAL }

    // Phasen von 0 bis 1
    private val sawPhase = FloatArray(4)
    private val sawStep = FloatArray(4)
    private val detune = floatArrayOf(1f, 1.0065f, 0.9942f, 1.5f)
    private var risingPhase = 0f
    private var risingStep = 0f
    private var fallingPhase = 0f
    private var fallingStep = 0f
    private var bendPhase = 0f
    private var bendStep = 0f
    private var pulsePhase = 0f
    private var pulseStep = 0f
    private var flutterPhase = 0f

    private val formants = Array(3) { StateVariableFilter(sampleRate) }
    private val plasma = StateVariableFilter(sampleRate)
    private val toneFilter = StateVariableFilter(sampleRate)
    private val bassFilter = StateVariableFilter(sampleRate).apply { set(200f, 0.707f) }
    private val speakerFilter = StateVariableFilter(sampleRate).apply { set(110f, 0.707f) }

    private var fifth = 0f
    private var bend = 0f
    private var whine = 0f
    private var pulseDepth = 0f
    private var plasmaGain = 0f
    private var flutter = 0f
    private var drive = 1f
    private var resonance = 1f
    private var bass = 0f
    private var drift = 0f // langsames Schwanken der Tonhöhe
    private var flicker = 0f // Aussetzer des kalten Reaktors
    private var smoothFlicker = 0f

    // Gangwechsel
    private var shiftClock = -1
    private var shiftSamples = 0
    private var engageAt = 0
    private var shiftUp = true
    private var shiftAmount = 0f
    private var cut = 0f
    private var energy = 1f
    private var sweepPhase = 0f
    private var sweepHz = 0f
    private var sweepLevel = 0f
    private var sweepAttack = 0f
    private var thumpPhase = 0f
    private var thumpHz = 0f
    private var thumpLevel = 0f
    private var thumpAttack = 0f
    private var surge = 0f

    private val rpmSmoothing = smoothing(0.012f)
    private val loadSmoothing = smoothing(0.04f)
    private val gainSmoothing = smoothing(0.02f)
    private val energySmoothing = smoothing(0.006f)
    private val attackSmoothing = smoothing(0.002f)
    private val flickerSmoothing = smoothing(0.01f)
    private val sweepDecay = exp(-1f / (0.075f * sampleRate))
    private val thumpDecay = exp(-1f / (0.055f * sampleRate))
    private val thumpDrop = exp(-1f / (0.045f * sampleRate))
    private val surgeDecay = exp(-1f / (0.16f * sampleRate))

    override fun setTargets(rpm: Float, load: Float, gain: Float) {
        targetRpm = rpm.coerceIn(0f, profile.redlineRpm * 1.05f)
        targetLoad = load.coerceIn(0f, 1f)
        targetGain = gain.coerceIn(0f, 1f)
    }

    override fun setTuning(tuning: SoundTuning) {
        targetTuning = tuning
    }

    override fun setColdness(coldness: Float) {
        this.coldness = coldness.coerceIn(0f, 1f)
    }

    override fun startShift(up: Boolean, power: Float, seconds: Float, settings: DriveSettings) {
        if (settings.shiftSound <= 0f) return
        shiftUp = up
        shiftClock = 0
        shiftSamples = (seconds * sampleRate).toInt()
        engageAt = (seconds * profile.shift.engageAt * sampleRate).toInt()
        val character = if (settings.manualShift) profile.shift.clack else profile.shift.automaticClunk
        shiftAmount = character * settings.shiftSound * (0.5f + settings.shiftStrength) * (0.6f + 0.4f * power)
        cut = (0.75f * settings.shiftSound * (0.6f + 0.8f * settings.shiftStrength)).coerceAtMost(0.95f)
        sweepHz = if (up) 3400f else 380f
        sweepLevel = 0.5f * shiftAmount
        sweepAttack = 0f
    }

    private fun tuned(parameter: SoundParameter) = tuning[parameter.ordinal]

    private fun factor(parameter: SoundParameter, octaves: Float) =
        2f.pow((tuned(parameter) - SoundTuning.NEUTRAL) * octaves)

    override fun render(out: FloatArray, offset: Int, frames: Int) {
        for (n in 0 until frames) {
            rpm += (targetRpm - rpm) * rpmSmoothing
            load += (targetLoad - load) * loadSmoothing
            gain += (targetGain - gain) * gainSmoothing
            if (n and 31 == 0) update()

            val shiftSound = shift()
            pulsePhase = turn(pulsePhase + pulseStep)
            val pulse = 1f - pulseDepth * (0.5f + 0.5f * wave(pulsePhase))
            smoothFlicker += (flicker - smoothFlicker) * flickerSmoothing
            val field = pulse * energy * (1f + smoothFlicker).coerceAtLeast(0.2f)

            val core = (saw(0) + 0.8f * saw(1) + 0.8f * saw(2) + fifth * saw(3)) * 0.3f
            var reactor = core * 0.35f
            for (i in formants.indices) {
                formants[i].process(core)
                reactor += formants[i].band * FORMANT_GAIN[i] * resonance
            }

            bendPhase = turn(bendPhase + bendStep)
            risingPhase = turn(risingPhase + risingStep)
            fallingPhase = turn(fallingPhase + fallingStep)
            val wobble = bend * wave(bendPhase)
            val inverter = whine * (wave(turn(risingPhase + wobble)) + 0.55f * wave(turn(fallingPhase - wobble)))

            plasma.process(noise())
            var sound = tanh((reactor * field + inverter * (0.6f + 0.4f * field)) * drive)
            sound += plasma.band * plasmaGain * field
            if (flutter > 0f) {
                flutterPhase = turn(flutterPhase + FLUTTER_HZ / sampleRate)
                sound *= 1f - flutter * (0.5f + 0.5f * wave(flutterPhase))
            }

            toneFilter.process(sound)
            bassFilter.process(toneFilter.low)
            speakerFilter.process(toneFilter.low + bassFilter.low * bass)
            val level = (0.58f + 0.32f * load) * (1f + surge)
            out[offset + n] = tanh(speakerFilter.high * level * profile.level + shiftSound) * gain
        }
    }

    private fun update() {
        val target = targetTuning
        for (i in tuning.indices) {
            val difference = target.valueAt(i) - tuning[i]
            tuning[i] = if (abs(difference) < 0.001f) target.valueAt(i) else tuning[i] + difference * 0.03f
        }
        val seconds = 32f / sampleRate
        val revs = rpm / profile.redlineRpm
        val unrest = tuned(SoundParameter.ROUGHNESS)
        drift += -drift * seconds / 0.4f + gauss() * sqrt(2f * seconds / 0.4f)
        val cold = coldness * (1f - load)
        flicker += -flicker * seconds / 0.12f + 0.16f * cold * gauss() * sqrt(2f * seconds / 0.12f)

        val pitch = factor(SoundParameter.EXHAUST_PITCH, 1f)
        val hz = rpm * HZ_PER_RPM * pitch * (1f + (0.0025f * unrest * unrest + 0.006f * cold) * drift)
        for (i in sawStep.indices) {
            val spread = if (i == 3) detune[i] else 1f + (detune[i] - 1f) * unrest
            sawStep[i] = hz * spread / sampleRate
        }
        fifth = 0.2f + 0.7f * load
        risingStep = hz * 7f / sampleRate
        fallingStep = (5200f * pitch - 9f * hz).coerceAtLeast(300f) / sampleRate
        bendStep = hz * 0.5f / sampleRate
        bend = (0.05f + 0.16f * load) * tuned(SoundParameter.HARDNESS)
        whine = (0.05f + 0.17f * load) * (0.35f + 0.65f * revs) * factor(SoundParameter.HARDNESS, 1f)

        pulseStep = (2.2f + 8f * revs) / sampleRate
        pulseDepth = ((0.22f + 0.2f * load) * tuned(SoundParameter.BURBLE)).coerceAtMost(0.9f)
        plasmaGain = (0.05f + 0.5f * load) * (0.3f + 0.7f * revs) * tuned(SoundParameter.AIR_NOISE).pow(1.5f)
        plasma.set((600f + 1500f * revs + 1800f * load) * pitch, 1.3f)
        val coasting = (1f - load / 0.06f).coerceIn(0f, 1f) *
            ((rpm - profile.idleRpm) / (0.5f * profile.idleRpm)).coerceIn(0f, 1f)
        flutter = (0.42f * coasting * tuned(SoundParameter.OVERRUN)).coerceAtMost(0.9f)

        resonance = tuned(SoundParameter.RESONANCE)
        bass = tuned(SoundParameter.BASS) - SoundTuning.NEUTRAL
        drive = (1.5f + 1.6f * load) * factor(SoundParameter.DISTORTION, 1.5f)
        // Die Resonanzen öffnen sich mit Last und Drehzahl wie ein Mund.
        val open = 0.45f * load + 0.55f * revs
        formants[0].set((420f + 420f * open) * pitch, 3f)
        formants[1].set((950f + 1250f * open) * pitch, 4f)
        formants[2].set((2300f + 1700f * open) * pitch, 4f)
        toneFilter.set((1900f + 5200f * load + 1800f * revs) * factor(SoundParameter.BRIGHTNESS, 1.5f), 0.707f)
    }

    /** Bewegt den Gangwechsel weiter und liefert die Töne, die nicht durch den Antrieb gehen. */
    private fun shift(): Float {
        if (shiftClock < 0) return 0f
        val engaged = shiftClock >= engageAt
        energy += ((if (engaged) 1f else 1f - cut) - energy) * energySmoothing
        if (shiftClock == engageAt) {
            thumpHz = 620f
            thumpLevel = 0.75f * shiftAmount
            thumpAttack = 0f
            thumpPhase = 0f
            surge = 0.35f * shiftAmount
        }
        // Hochschalten: Der Ton stürzt ab. Herunterschalten: Er steigt.
        sweepHz *= if (shiftUp) sweepFall else sweepRise
        sweepPhase = turn(sweepPhase + sweepHz.coerceIn(120f, 4000f) / sampleRate)
        sweepAttack += (1f - sweepAttack) * attackSmoothing
        sweepLevel *= sweepDecay
        var sound = sweepLevel * sweepAttack * (wave(sweepPhase) + 0.3f * wave(turn(2f * sweepPhase)))

        if (engaged) {
            thumpHz = 95f + (thumpHz - 95f) * thumpDrop
            thumpPhase = turn(thumpPhase + thumpHz / sampleRate)
            thumpAttack += (1f - thumpAttack) * attackSmoothing
            thumpLevel *= thumpDecay
            surge *= surgeDecay
            sound += thumpLevel * thumpAttack * (wave(thumpPhase) + 0.35f * noise())
        }
        if (++shiftClock > shiftSamples + sampleRate) {
            shiftClock = -1
            energy = 1f
            surge = 0f
        }
        return sound
    }

    private val sweepFall = exp(-1f / (0.07f * sampleRate))
    private val sweepRise = exp(1f / (0.08f * sampleRate))

    /** Sägezahn mit geglättetem Sprung (PolyBLEP), damit hohe Drehzahlen nicht kratzen. */
    private fun saw(index: Int): Float {
        val step = sawStep[index]
        val phase = turn(sawPhase[index] + step)
        sawPhase[index] = phase
        var y = 2f * phase - 1f
        if (step <= 0f) return y
        if (phase < step) {
            val t = phase / step
            y -= t + t - t * t - 1f
        } else if (phase > 1f - step) {
            val t = (phase - 1f) / step
            y -= t * t + t + t + 1f
        }
        return y
    }

    private fun turn(phase: Float) = if (phase >= 1f) phase - phase.toInt() else if (phase < 0f) phase + 1f else phase

    private fun wave(phase: Float) = sin(2f * PI.toFloat() * phase)

    /** Annähernd normalverteilt mit Streuung 1. */
    private fun gauss() = noise() + noise() + noise()

    private fun noise(): Float {
        random = random xor (random shl 13)
        random = random xor (random ushr 17)
        random = random xor (random shl 5)
        return random / 2147483648f
    }

    private fun smoothing(seconds: Float) = 1f - exp(-1f / (seconds * sampleRate))

    companion object {
        /** Grundton: 71 Hz im Leerlauf, 420 Hz bei Höchstdrehzahl. */
        const val HZ_PER_RPM = 0.042f
        private const val FLUTTER_HZ = 17f
        private val FORMANT_GAIN = floatArrayOf(1.5f, 1.2f, 0.8f)
    }
}
