package info.meuse24.fakemotor.core

/** Klangerzeugung eines Motors. Nur von einem Thread verwenden, [render] legt keine Objekte an. */
interface EngineVoice {
    fun setTargets(rpm: Float, load: Float, gain: Float)

    fun setTuning(tuning: SoundTuning)

    /** 0 warm bis 1 sehr kalt. */
    fun setColdness(coldness: Float)

    /** @param power Last vor dem Gangwechsel */
    fun startShift(up: Boolean, power: Float, seconds: Float, settings: DriveSettings)

    /** Der erste Gang wird im Stand eingelegt; nur manche Motoren lassen das hören. */
    fun engageFirstGear(settings: DriveSettings) = Unit

    fun render(out: FloatArray, offset: Int, frames: Int)

    companion object {
        fun of(profile: EngineProfile, sampleRate: Int): EngineVoice =
            if (profile.starship) StarshipSynth(profile, sampleRate) else EngineSynth(profile, sampleRate)
    }
}
