package info.meuse24.fakemotor.core

/** Kurze Hörprobe: unter Last hochdrehen, einmal hochschalten, weiterziehen, ausblenden. */
internal class ShiftPreview(private val profile: EngineProfile, private val settings: DriveSettings) {
    val shiftSeconds = with(profile.gearing) {
        if (settings.manualShift) Drivetrain.manualShiftSeconds(this)
        else Drivetrain.automaticShiftSeconds(this, settings.shiftStrength)
    } * settings.workshop.shiftDuration
    var rpm = profile.redlineRpm * START
        private set
    var load = LOAD
        private set
    val isEnding: Boolean get() = time > SHIFT_AT + shiftSeconds + 0.45f
    val isOver: Boolean get() = time > SHIFT_AT + shiftSeconds + 0.6f

    private var time = 0f
    private var shifted = false

    /** Wahr in dem Schritt, in dem der Gangwechsel beginnt. */
    fun advance(seconds: Float): Boolean {
        time += seconds
        val before = profile.redlineRpm * (START + 0.12f * (time / SHIFT_AT).coerceAtMost(1f))
        val progress = ((time - SHIFT_AT) / shiftSeconds).coerceIn(0f, 1f)
        val step = profile.gearing.ratios[2] / profile.gearing.ratios[1]
        val climb = 1f + 0.12f * (time - SHIFT_AT - shiftSeconds).coerceAtLeast(0f)
        rpm = before * (1f + (step - 1f) * progress) * climb
        load = if (progress > 0f && progress < 1f) LOAD * Drivetrain.remainingPull(settings.shiftStrength) else LOAD
        if (shifted || time < SHIFT_AT) return false
        shifted = true
        return true
    }

    companion object {
        const val LOAD = 0.9f
        private const val START = 0.6f
        private const val SHIFT_AT = 0.5f
    }
}
