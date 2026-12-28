package info.meuse24.fakemotor.core

/** Motor im Leerlauf ohne eingelegten Gang: Das Gaspedal ändert nur Drehzahl und Last. */
class FreeRevEngine(private var profile: EngineProfile) {
    enum class Phase { OFF, CRANKING, RUNNING }

    var phase = Phase.OFF
        private set
    var rpm = 0f
        private set
    var load = 0f
        private set

    private var phaseSeconds = 0f
    private var fuelCut = false

    /** Wechselt den Motor im Lauf; er dreht danach anteilig gleich hoch. */
    fun changeProfile(next: EngineProfile) {
        if (phase == Phase.RUNNING) {
            val revs = (rpm - profile.idleRpm) / (profile.redlineRpm - profile.idleRpm)
            rpm = next.idleRpm + revs * (next.redlineRpm - next.idleRpm)
        }
        profile = next
    }

    fun update(seconds: Float, ignitionOn: Boolean, pedal: Float) {
        phaseSeconds += seconds
        if (!ignitionOn) {
            if (phase != Phase.OFF) enter(Phase.OFF)
            load = 0f
            rpm = (rpm - SPIN_DOWN * seconds).coerceAtLeast(0f)
            return
        }
        when (phase) {
            Phase.OFF -> enter(Phase.CRANKING)
            Phase.CRANKING -> {
                rpm = approach(rpm, CRANK_RPM, 2500f * seconds)
                load = 0.1f
                if (phaseSeconds >= CRANK_SECONDS) enter(Phase.RUNNING)
            }
            Phase.RUNNING -> run(seconds, pedal.coerceIn(0f, 1f))
        }
    }

    private fun run(seconds: Float, pedal: Float) {
        // Kurzes Hochdrehen direkt nach dem Anspringen.
        val throttle = if (phaseSeconds < FLARE_SECONDS) maxOf(pedal, 0.4f) else pedal
        rev(seconds, throttle)
    }

    /** Bereits laufender Motor, ohne erneuten Startstoß beim Auskuppeln. */
    internal fun rev(seconds: Float, throttle: Float) {
        val range = profile.redlineRpm - profile.idleRpm
        val revs = (rpm - profile.idleRpm) / range

        if (rpm >= profile.redlineRpm) fuelCut = true
        if (rpm < profile.redlineRpm - LIMITER_DROP) fuelCut = false

        // Vollgas strebt knapp über die Höchstdrehzahl, damit der Begrenzer eingreift.
        val excess = if (fuelCut) -0.6f else throttle * 1.1f - revs
        val rate = range / (if (excess > 0f) 0.35f else 0.7f) / profile.inertia
        rpm = (rpm + excess * rate * seconds).coerceIn(CRANK_RPM, profile.redlineRpm)
        load = when {
            fuelCut -> 0f
            throttle < 0.02f && revs > 0.03f -> 0f
            else -> (0.12f + 0.2f * throttle + 1.6f * excess.coerceAtLeast(0f)).coerceAtMost(1f)
        }
    }

    internal fun disengage(currentRpm: Float) {
        rpm = currentRpm
        fuelCut = false
    }

    private fun enter(next: Phase) {
        phase = next
        phaseSeconds = 0f
        fuelCut = false
    }

    private companion object {
        const val CRANK_RPM = 220f
        const val CRANK_SECONDS = 0.6f
        const val FLARE_SECONDS = 0.3f
        const val SPIN_DOWN = 1600f
        const val LIMITER_DROP = 180f
    }
}

internal fun approach(current: Float, target: Float, maxStep: Float): Float =
    current + (target - current).coerceIn(-maxStep, maxStep)
