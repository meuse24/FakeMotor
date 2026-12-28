package info.meuse24.fakemotor.core

/** Bei Änderungen der Sprintphysik die Version erhöhen. Alte Zeiten bleiben gespeichert. */
data class SprintKey(val profile: EngineProfile, val ps: Float, val target: Int) {
    val stock get() = ps == profile.vehicle.powerPs
    val storageKey get() = "v1-${profile.id}-$ps-$target"
}

data class SprintReading(
    val key: SprintKey,
    val ticks: Int,
    val reached: Int,
    val split: Int,
    val result: IntArray?,
    val restart: Int,
)

/** Anteil der verfügbaren Leistung über das nutzbare Drehzahlband. */
private fun outputAt(ratio: Float) = (0.32f + 0.8f * ratio).coerceAtMost(1f)

// Nur Ziele mit Zugkraftreserve anbieten, auch bei stark reduzierter Leistung.
fun EngineProfile.sprintLimit(ps: Float): Int {
    for (kmh in vehicle.topSpeedKmh.toInt() - 5 downTo 10 step 5) {
        val speed = kmh / 3.6f
        val gear = (1..gearing.ratios.size).firstOrNull { gearing.rpm(speed, it) < redlineRpm * .98f } ?: continue
        val output = outputAt(gearing.rpm(speed, gear) / redlineRpm)
        if (vehicle.availableAcceleration(speed, ps) * output * vehicle.topSpeedFactor(speed) > VirtualCar.roadLoad(speed) + .05f) return kmh
    }
    return 5
}

/** Ein Versuch. 1 Tick = 1 Simulationsschritt = 10 ms. Zeiten je vollem km/h. */
class SprintChallenge(val key: SprintKey, val restart: Int) {
    private val splits = IntArray(key.target + 1)
    private var ticks = 0
    private var reached = 0
    private var launch = 0f
    var started = false
        private set
    val finished get() = reached == key.target

    fun start(rpm: Float) {
        if (started) return
        started = true
        launch = (rpm / key.profile.redlineRpm).coerceAtMost(.85f)
    }

    fun output(speed: Float, gearbox: Drivetrain): Float {
        if (gearbox.neutral || gearbox.isShifting) return 0f
        val profile = key.profile
        val ratio = profile.gearing.rpm(speed, gearbox.gear) / profile.redlineRpm
        val slip = if (gearbox.gear == 1) launch * (1f - ticks / 150f).coerceAtLeast(0f) else 0f
        return outputAt(maxOf(ratio, slip))
    }

    fun step(speed: Float) {
        if (!started || finished) return
        ticks++
        while (reached < key.target && speed >= (reached + 1) / 3.6f) splits[++reached] = ticks
    }

    // Erst am Ziel veröffentlichen, danach wird das Array nie mehr verändert.
    fun reading() = SprintReading(key, ticks, reached, splits[reached], if (finished) splits else null, restart)
}
