package info.meuse24.fakemotor.core

/** Bei Änderungen der Sprintphysik die Version erhöhen. Alte Zeiten bleiben gespeichert. */
data class SprintKey(
    val profile: EngineProfile,
    val ps: Float,
    val target: Int,
    val lights: Boolean = false,
    val unit: SpeedUnit = SpeedUnit.KMH,
    val workshop: Workshop = Workshop.Stock,
) {
    val stock get() = ps == profile.vehicle.powerPs && workshop == Workshop.Stock
    // Serie und eigene PS fahren mit derselben Physik wie bisher. Die neuen Stufen haben eigene Ghosts.
    val storageKey get() = (if (workshop == Workshop.Stock) "v1" else "v2") +
        "-${profile.id}-$ps-$target" + (if (unit == SpeedUnit.MPH) "-mph" else "") +
        (if (workshop == Workshop.Stock) "" else "-stage${workshop.level}") + (if (lights) "-lights" else "")
}

data class SprintShift(val from: Int, val to: Int, val rpm: Int, val limited: Boolean)

enum class StartPhase { READY, COUNTDOWN, GO, FALSE_START, DRIVING }

data class SprintReading(
    val key: SprintKey,
    val ticks: Int,
    val reached: Int,
    val split: Int,
    val result: IntArray?,
    val restart: Int,
    val phase: StartPhase,
    val lamps: Int,
    val reaction: Int?,
    val shifts: List<SprintShift>,
) {
    val locked get() = phase != StartPhase.READY && result == null
}

/** Höchste bis zu diesem Zeitpunkt erreichte Geschwindigkeit der Referenzfahrt. */
fun ghostSpeed(times: IntArray, ticks: Int): Int {
    var low = 0
    var high = times.size
    while (low + 1 < high) {
        val mid = (low + high) / 2
        if (times[mid] <= ticks) low = mid else high = mid
    }
    return low
}

// Nur Ziele mit Zugkraftreserve anbieten, auch bei stark reduzierter Leistung.
fun EngineProfile.sprintLimit(ps: Float, unit: SpeedUnit = SpeedUnit.KMH, workshop: Workshop = Workshop.Stock): Int {
    val maxKmh = vehicle.topSpeedKmh.toInt() - 5
    val maximum = if (unit == SpeedUnit.KMH) maxKmh else (maxKmh / 1.609344).toInt()
    for (target in maximum / 5 * 5 downTo 10 step 5) {
        val speed = unit.metersPerSecond(target)
        val gear = (1..gearing.ratios.size).firstOrNull { gearing.rpm(speed, it) * workshop.finalDriveFactor < redlineRpm * .98f } ?: continue
        val output = workshop.outputAt(gearing.rpm(speed, gear) * workshop.finalDriveFactor / redlineRpm)
        if (vehicle.availableAcceleration(speed, ps) * output * vehicle.topSpeedFactor(speed) > VirtualCar.roadLoad(speed) + .05f) return target
    }
    return 5
}

/** Ein Versuch. 1 Tick = 1 Simulationsschritt = 10 ms. Zeiten pro ganzem km/h bzw. mph. */
class SprintChallenge(val key: SprintKey, val restart: Int) {
    private val splits = IntArray(key.target + 1)
    private var ticks = 0
    private var reached = 0
    private var launch = 0f
    var phase = StartPhase.READY
        private set
    val lamps get() = if (phase == StartPhase.COUNTDOWN) minOf(5, 1 + elapsed / LAMP_INTERVAL) else 0
    private var elapsed = 0
    private var greenAt = 0
    private var reaction: Int? = null
    private val shifts = mutableListOf<SprintShift>()
    private var limited = false
    val started get() = phase == StartPhase.DRIVING

    fun arm(holdTicks: Int = kotlin.random.Random.nextInt(70, 251)) {
        if (!key.lights || phase != StartPhase.READY) return
        phase = StartPhase.COUNTDOWN
        greenAt = 4 * LAMP_INTERVAL + holdTicks
    }

    fun allowLaunch(): Boolean {
        if (!key.lights) return true
        if (phase == StartPhase.COUNTDOWN) phase = StartPhase.FALSE_START
        return phase == StartPhase.GO
    }

    fun observeGear(from: Int, to: Int, rpm: Float, cut: Boolean) {
        if (!started || finished) return
        limited = limited || cut
        if (from != to) {
            if (from > 0 && to > 0 && shifts.size < 100) {
                shifts.add(SprintShift(from, to, rpm.toInt(), limited))
            }
            limited = false
        }
    }
    val finished get() = reached == key.target

    fun start(rpm: Float) {
        if (started || !allowLaunch()) return
        if (key.lights) reaction = ticks
        phase = StartPhase.DRIVING
        launch = (rpm / key.profile.redlineRpm).coerceAtMost(.85f)
    }

    fun output(speed: Float, gearbox: Drivetrain): Float {
        if (gearbox.neutral || gearbox.isShifting) return 0f
        val profile = key.profile
        val ratio = profile.gearing.rpm(speed, gearbox.gear) * key.workshop.finalDriveFactor / profile.redlineRpm
        val slip = if (gearbox.gear == 1) launch * (1f - (ticks - (reaction ?: 0)) / 150f).coerceAtLeast(0f) else 0f
        return key.workshop.outputAt(maxOf(ratio, slip))
    }

    fun step(speed: Float) {
        if (phase == StartPhase.COUNTDOWN) {
            if (++elapsed >= greenAt) phase = StartPhase.GO
            return
        }
        if (phase == StartPhase.GO) ticks++
        if (!started || finished) return
        ticks++
        while (reached < key.target && speed >= key.unit.metersPerSecond(reached + 1)) splits[++reached] = ticks
    }

    // Erst am Ziel veröffentlichen, danach wird das Array nie mehr verändert.
    fun reading() = SprintReading(
        key, ticks, reached, splits[reached], if (finished) splits else null, restart, phase,
        lamps, reaction, if (finished) shifts else emptyList(),
    )

    private companion object { const val LAMP_INTERVAL = 60 }
}
