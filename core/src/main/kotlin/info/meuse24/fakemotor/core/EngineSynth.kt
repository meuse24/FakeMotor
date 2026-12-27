package info.meuse24.fakemotor.core

import kotlin.math.E
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Erzeugt Motorklang aus einzelnen Zündungen: Jede Zündung regt einen Druckimpuls an, der durch
 * die Resonanzen der jeweiligen Auspuffbank läuft.
 */
class EngineSynth(
    private val profile: EngineProfile,
    private val sampleRate: Int,
    seed: Int = 1,
) : EngineVoice {
    private var targetRpm = 0f
    private var targetLoad = 0f
    private var targetGain = 0f
    private var rpm = 0f
    private var load = 0f
    private var gain = 0f

    private var firingPhase = 0f
    private var cylinder = 0
    private var random = if (seed == 0) 1 else seed

    private val pending = FloatArray(2)
    private val pulse1 = FloatArray(2)
    private val pulse2 = FloatArray(2)
    private val resonators = Array(2) { bank ->
        Array(profile.resonancesHz.size) { i ->
            StateVariableFilter(sampleRate)
        }
    }
    private val bassFilter = StateVariableFilter(sampleRate).apply { set(200f, 0.707f) }
    private val toneFilter = StateVariableFilter(sampleRate)
    private val speakerFilter = StateVariableFilter(sampleRate).apply { set(profile.lowCutHz, 0.707f) }

    private val shift = ShiftSound(profile.shift, sampleRate)
    private val hasKnock = profile.knock > 0f || profile.valvetrain > 0f
    private val firingGaps = profile.firingGaps
    private var knockEnvelope = 0f
    private var knockGain = 0f
    private val knockDecay = exp(-1f / (0.0012f * sampleRate))
    private val knockFilters = Array(KNOCK_HZ.size) { i ->
        StateVariableFilter(sampleRate).apply { set(KNOCK_HZ[i], 4f) }
    }
    private val hasTurbo = profile.turbo > 0f
    private var spool = 0f // Drehzahl des Turboladers, 0 bis 1
    private var whistlePhase = 0f
    private var whistleStep = 0f
    private var whistleGain = 0f

    // Unregelmäßigkeiten; eigener Zufall, damit die Motoren ohne sie unverändert bleiben
    private val lively = profile.liveliness
    private var livelyRandom = 5
    private var firingThreshold = 1f
    private var lastShift = 0f
    private var wander = 0f
    private var wanderStage = 0f
    private var smoothWander = 0f
    private var idleWander = 0f
    private var idleWanderAmount = 0f
    private var coldness = 0f
    private var liveLevel = 0f
    private var liveLevelTarget = 0f
    private var intakeEnvelope = 0f
    private var intakeGain = 0f
    private val intakeLow = StateVariableFilter(sampleRate).apply { set(420f, 0.8f) }
    private val intakeHigh = StateVariableFilter(sampleRate).apply { set(1090f, 0.8f) }
    private val intakeTone = StateVariableFilter(sampleRate).apply { set(1100f, 0.7f) }
    private val intakeDecay = exp(-1f / (0.0025f * sampleRate))
    private val wanderSmoothing = smoothing(0.012f)
    private val levelSmoothing = smoothing(0.002f)
    private val loadCalm = lively?.loadCalm ?: 1f
    private var airNoise = 1f

    @Volatile private var targetTuning = SoundTuning()
    private val tuning = FloatArray(SoundParameter.entries.size) { SoundTuning.NEUTRAL }
    private var tunedPitch = Float.NaN
    private val averageBankGain = profile.bankGain.average().toFloat()

    private val rpmSmoothing = smoothing(0.004f)
    private val loadSmoothing = smoothing(0.025f)
    private val gainSmoothing = smoothing(0.02f)

    override fun setTargets(rpm: Float, load: Float, gain: Float) {
        targetRpm = rpm.coerceIn(0f, profile.redlineRpm * 1.05f)
        targetLoad = load.coerceIn(0f, 1f)
        targetGain = gain.coerceIn(0f, 1f)
    }

    override fun setTuning(tuning: SoundTuning) {
        targetTuning = tuning
    }

    /** 0 warm bis 1 sehr kalt: ungleichmäßige Verbrennung, vor allem ohne Last. */
    override fun setColdness(coldness: Float) {
        this.coldness = coldness.coerceIn(0f, 1f)
    }

    override fun startShift(up: Boolean, power: Float, seconds: Float, settings: DriveSettings) = shift.start(
        up = up,
        manual = settings.manualShift,
        power = power,
        seconds = seconds,
        strength = settings.shiftStrength,
        amount = settings.shiftSound,
    )

    override fun engageFirstGear(settings: DriveSettings) =
        shift.startFirstGear(settings.shiftStrength, settings.shiftSound)

    private fun tuned(parameter: SoundParameter) = tuning[parameter.ordinal]

    /** 1 bei neutraler Einstellung, sonst bis zu [octaves] Verdopplungen nach oben oder unten. */
    private fun factor(parameter: SoundParameter, octaves: Float) =
        2f.pow((tuned(parameter) - SoundTuning.NEUTRAL) * octaves)

    /** Gleitet zur gewünschten Abstimmung, damit Schieberegler nicht knacken. */
    private fun updateTuning() {
        val target = targetTuning
        for (i in tuning.indices) {
            val difference = target.valueAt(i) - tuning[i]
            tuning[i] = if (abs(difference) < 0.001f) target.valueAt(i) else tuning[i] + difference * 0.03f
        }
        val pitch = tuned(SoundParameter.EXHAUST_PITCH)
        if (pitch == tunedPitch) return
        tunedPitch = pitch
        val factor = factor(SoundParameter.EXHAUST_PITCH, 1f)
        for (bank in 0..1) {
            // Die Bänke sind leicht verstimmt, wie bei ungleich langen Rohren.
            val detune = if (bank == 0) 1f else 1.09f
            for (i in profile.resonancesHz.indices) {
                resonators[bank][i].set(profile.resonancesHz[i] * factor * detune, 2.2f)
            }
        }
    }

    override fun render(out: FloatArray, offset: Int, frames: Int) {
        var decay = 0f
        var pulseScale = 0f
        var driveFactor = 1f
        for (n in 0 until frames) {
            rpm += (targetRpm - rpm) * rpmSmoothing
            load += (targetLoad - load) * loadSmoothing
            gain += (targetGain - gain) * gainSmoothing

            if (n and 31 == 0) {
                updateTuning()
                driveFactor = factor(SoundParameter.DISTORTION, 1.5f)
                // Unter Last ist der Druckimpuls kürzer und damit obertonreicher.
                val pulseSamples = (0.00050f - 0.00028f * load) * profile.pulseLength * sampleRate /
                    factor(SoundParameter.HARDNESS, 1f)
                decay = exp(-1f / pulseSamples)
                pulseScale = E.toFloat() / pulseSamples
                val revs = rpm / profile.redlineRpm
                toneFilter.set(
                    (1500f + 4500f * load + 1500f * revs) * profile.brightness *
                        factor(SoundParameter.BRIGHTNESS, 1.5f),
                    0.707f,
                )
                knockGain = (profile.knock + profile.valvetrain) * (1f - 0.5f * load) * factor(SoundParameter.HARDNESS, 1f)
                if (hasTurbo) updateTurbo(revs)
                airNoise = tuned(SoundParameter.AIR_NOISE)
                knockGain *= 1f + COLD_KNOCK * coldness
                idleWanderAmount = (lively?.idleWander ?: 0f) + COLD_WANDER * coldness
                if (lively != null) {
                    updateLiveliness(lively)
                    driveFactor *= lively.drive
                }
                if (idleWanderAmount > 0f) updateIdleWander()
            }

            val input0 = pending[0]
            val input1 = pending[1]
            pending[0] = 0f
            pending[1] = 0f
            val mechanical = shift.next()
            val fired = advanceCrank()
            pending[0] += shift.pop
            pending[1] += shift.pop * 0.7f

            val bank0 = bank(0, input0 + fired * bankShare(0), decay, pulseScale)
            val bank1 = bank(1, input1 + fired * bankShare(1), decay, pulseScale)
            val drive = (1.6f + 1.6f * load) * driveFactor
            val saturated = tanh((bank0 + bank1) * drive)

            toneFilter.process(saturated * (1f + shift.boost))
            bassFilter.process(toneFilter.low)
            val bass = bassFilter.low * (tuned(SoundParameter.BASS) - SoundTuning.NEUTRAL)
            var sound = toneFilter.low + bass
            if (hasKnock) sound += knock()
            if (hasTurbo) sound += whistle()
            if (lively != null) sound += intake()
            speakerFilter.process(sound)
            val level = if (lively != null) liveLevel(lively) else 0.55f + 0.35f * load
            out[offset + n] = tanh(speakerFilter.high * level * 1.2f * profile.level + mechanical) * gain
        }
    }

    private var firedBank = 0

    private fun bankShare(bank: Int) = if (bank == firedBank) 1f else 0f

    /**
     * Dreht die Kurbelwelle um ein Sample weiter. Liegt eine Zündung zwischen zwei Samples, wird
     * sie anteilig verteilt, sonst klingen hohe Drehzahlen kratzig.
     */
    private fun advanceCrank(): Float {
        var step = profile.firingHz(rpm) / sampleRate
        if (idleWanderAmount > 0f) step *= 1f + idleWanderAmount * idleWander * (1f - load)
        val before = firingPhase
        firingPhase += step
        if (profile.valvetrain > 0f) {
            for (at in VALVE_CLOSES) if (before < at && firingPhase >= at) knockEnvelope += 1f + 0.4f * noise()
        }
        if (firingPhase < firingThreshold) return 0f
        firingPhase -= firingThreshold
        cylinder = (cylinder + 1) % profile.cylinders
        // Über 100 % nimmt das Blubbern doppelt so schnell zu.
        val burble = tuned(SoundParameter.BURBLE).let { if (it > 1f) 2f * it - 1f else it }
        val gap = if (firingGaps == null) 1f else 1f + (firingGaps[cylinder] - 1f) * burble
        if (lively != null) scatterNextFiring(lively, gap) else firingThreshold = gap

        firedBank = profile.cylinderBank[cylinder]
        // Im Leerlauf verbrennt der Motor ungleichmäßiger als unter Last.
        val variation = 1f + noise() * profile.roughness * (1.4f - load * loadCalm) *
            tuned(SoundParameter.ROUGHNESS).pow(2.5f)
        val cylinderGain = 1f + (profile.cylinderStrength[cylinder] - 1f) * burble
        val bankGain = averageBankGain + (profile.bankGain[firedBank] - averageBankGain) * burble
        val strength = cylinderGain * variation * coldCombustion() * (0.65f + 0.35f * load) * bankGain * shift.ignition + afterfire()
        if (profile.knock > 0f) knockEnvelope += 1f + 0.4f * noise()
        val late = (firingPhase / step).coerceIn(0f, 1f)
        pending[firedBank] += strength * (1f - late)
        return strength * late
    }

    /**
     * Dieselnageln: Die schlagartige Verbrennung lässt den Motorblock kurz klirren. Unter Last
     * steigt der Druck sanfter an, das Nageln tritt zurück.
     */
    private fun knock(): Float {
        knockEnvelope *= knockDecay
        val x = knockEnvelope * (0.5f + noise())
        var y = 0f
        for (filter in knockFilters) {
            filter.process(x)
            y += filter.band
        }
        return y * knockGain
    }

    /** Der Lader folgt der Last träge, daher pfeift er nach dem Gaswegnehmen noch kurz nach. */
    private fun updateTurbo(revs: Float) {
        val target = load * (0.25f + 0.75f * revs)
        spool += (target - spool) * (32f / sampleRate) / (if (target > spool) 0.45f else 0.7f)
        whistleStep = 2f * PI.toFloat() * (1800f + 4700f * spool) / sampleRate
        whistleGain = 0.09f * profile.turbo * spool.coerceAtLeast(0f).pow(1.5f) *
            tuned(SoundParameter.AIR_NOISE)
    }

    private fun whistle(): Float {
        whistlePhase += whistleStep
        if (whistlePhase > 2f * PI.toFloat()) whistlePhase -= 2f * PI.toFloat()
        return (sin(whistlePhase) + 0.5f * noise()) * whistleGain
    }

    /** Verschiebt die nächste Zündung gegenüber dem Takt, ohne ihn zu verstimmen. */
    private fun scatterNextFiring(lively: Liveliness, gap: Float) {
        val shift = livelyNoise() * lively.timing * (1.5f - load)
        firingThreshold = gap + shift - lastShift
        lastShift = shift
        intakeEnvelope += 0.8f
    }

    private fun updateIdleWander() {
        val seconds = 32f / sampleRate
        idleWander += -idleWander * seconds / 0.35f + livelyNoise() * sqrt(2f * seconds / 0.35f)
    }

    /** Kalter Kraftstoff verdampft schlecht: Die Zündungen schwanken, einzelne kommen nur schwach. */
    private fun coldCombustion(): Float {
        val amount = coldness * (1f - load)
        if (amount <= 0f) return 1f
        if (abs(livelyNoise()) > 3f - COLD_MISFIRE * amount) return 0.3f
        return (1f + COLD_ROUGHNESS * amount * livelyNoise()).coerceAtLeast(0.3f)
    }

    private fun updateLiveliness(lively: Liveliness) {
        val seconds = 32f / sampleRate
        wander += -wander * seconds / 0.12f + livelyNoise() * sqrt(2f * seconds / 0.12f)
        liveLevelTarget = 0.9f * 10f.pow(-(1f - load) * lively.rangeDb / 20f)
        // Ab Werk ist das Rauschen leise, deshalb muss der Regler stärker zugreifen.
        val amount = airNoise.pow(2.5f)
        airNoise = lively.air * amount
        intakeGain = lively.intake * load * load * amount
    }

    /** Die Schwankung ändert sich nur alle 32 Samples. Ungeglättet zischelt das. */
    private fun liveLevel(lively: Liveliness): Float {
        wanderStage += (wander - wanderStage) * wanderSmoothing
        smoothWander += (wanderStage - smoothWander) * wanderSmoothing
        liveLevel += (liveLevelTarget - liveLevel) * levelSmoothing
        return liveLevel * (1f + lively.wander * smoothWander)
    }

    private fun intake(): Float {
        intakeEnvelope *= intakeDecay
        val x = livelyNoise() * intakeEnvelope
        intakeLow.process(x)
        intakeHigh.process(x)
        intakeTone.process(intakeLow.band + 0.5f * intakeHigh.band)
        return intakeTone.low * intakeGain
    }

    /** Annähernd normalverteilt mit Streuung 1, höchstens ±3. */
    private fun livelyNoise(): Float {
        var sum = 0f
        repeat(3) {
            livelyRandom = livelyRandom xor (livelyRandom shl 13)
            livelyRandom = livelyRandom xor (livelyRandom ushr 17)
            livelyRandom = livelyRandom xor (livelyRandom shl 5)
            sum += livelyRandom / 2147483648f
        }
        return sum
    }

    private var popsLeft = 0

    /**
     * Unverbrannter Kraftstoff zündet im Schub im Auspuff. Die Schläge kommen in kurzen,
     * zufälligen Gruppen; das ergibt Gurgeln, einzelne kräftige Schläge klingen als Knallen.
     */
    private fun afterfire(): Float {
        val amount = tuned(SoundParameter.OVERRUN)
        val unloaded = (1f - load / 0.06f).coerceIn(0f, 1f)
        val revving = ((rpm - profile.idleRpm * 1.7f) / profile.idleRpm).coerceIn(0f, 1f)
        val intensity = amount * profile.afterfire * unloaded * revving
        if (intensity <= 0f) {
            popsLeft = 0
            return 0f
        }
        // Pro Sekunde etwa gleich viele Gruppen, unabhängig von der Drehzahl
        val groupChance = 5f * intensity / profile.firingHz(rpm)
        if (popsLeft == 0 && abs(noise()) < groupChance) popsLeft = 2 + (abs(noise()) * 7f).toInt()
        if (popsLeft == 0) return 0f
        popsLeft--
        val size = abs(noise())
        return (0.4f + 2.6f * size * size) * minOf(intensity, 1f + 0.5f * (intensity - 1f))
    }

    private fun bank(index: Int, impulse: Float, decay: Float, scale: Float): Float {
        pulse1[index] = pulse1[index] * decay + impulse * scale
        pulse2[index] = pulse2[index] * decay + pulse1[index]
        val pressure = pulse2[index]
        // Ausströmrauschen folgt dem Druck.
        val x = pressure * (1f + noise() * (0.25f + 0.35f * load) * airNoise)
        var y = x * 0.45f
        val filters = resonators[index]
        for (i in filters.indices) {
            filters[i].process(x)
            y += filters[i].band * profile.resonanceGains[i] * tuned(SoundParameter.RESONANCE)
        }
        return y
    }

    /** Gleichverteiltes Rauschen von -1 bis 1 (Xorshift). */
    private fun noise(): Float {
        random = random xor (random shl 13)
        random = random xor (random ushr 17)
        random = random xor (random shl 5)
        return random / 2147483648f
    }

    private fun smoothing(seconds: Float) = 1f - exp(-1f / (seconds * sampleRate))

    private companion object {
        const val COLD_KNOCK = 0.5f
        const val COLD_WANDER = 0.015f
        const val COLD_ROUGHNESS = 0.18f

        /** Etwa jede 25. Zündung bei strengem Frost ohne Last; Abstand zum Höchstwert von [livelyNoise]. */
        const val COLD_MISFIRE = 1.1f

        /** Zwischen zwei Zündungen setzen Ein- und Auslassventil auf, als Anteil des mittleren Zündabstands. */
        val VALVE_CLOSES = floatArrayOf(0.3f, 0.62f)
        val KNOCK_HZ = floatArrayOf(1500f, 2600f, 4100f)
    }
}
