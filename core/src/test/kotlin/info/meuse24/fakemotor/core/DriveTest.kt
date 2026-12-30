package info.meuse24.fakemotor.core

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveTest {
    private val v8 = EngineProfile.ClassicV8

    /** Fährt [scenario] einmal durch und ruft [each] nach jedem Schritt mit der Zeit auf. */
    private fun run(
        scenario: Scenario,
        seed: Long = 1,
        settings: DriveSettings = DriveSettings(),
        profile: EngineProfile = v8,
        each: DriveSimulation.(Float) -> Unit,
    ) {
        val simulation = DriveSimulation(profile, scenario, seed, settings)
        repeat((scenario.seconds / DriveSimulation.STEP_SECONDS).toInt()) {
            simulation.step(0f, 0f)
            simulation.each(it * DriveSimulation.STEP_SECONDS)
        }
    }

    @Test
    fun rpmMatchesPlanExample() {
        assertEquals(1760f, v8.gearing.rpm(50f / 3.6f, 5), 10f)
    }

    @Test
    fun sameSeedGivesSameDrive() {
        fun trace(seed: Long) = buildList {
            run(Scenario.CITY, seed) { add(motion.speed); add(drivetrain.rpm) }
        }
        assertEquals(trace(7), trace(7))
        assertNotEquals(trace(7), trace(8))
    }

    @Test
    fun estimateStaysCloseToTrueSpeed() {
        val delays = listOf(0f, 0.5f, 2f)
        for (scenario in Scenario.entries) for (delay in delays) for (seed in 1L..5L) {
            var sum = 0.0
            var worst = 0f
            var count = 0
            run(scenario, seed, DriveSettings(sensorErrors = SensorErrors(gpsDelaySeconds = delay))) {
                val error = abs(motion.speed - car.speed) * 3.6f
                sum += error
                worst = maxOf(worst, error)
                count++
            }
            val mean = sum / count
            if (seed == 1L) println("$scenario Verzögerung $delay s: Fehler Ø %.2f, max. %.1f km/h".format(mean, worst))
            assertTrue("$scenario $delay/$seed: Ø $mean km/h", mean < 3.0)
            assertTrue("$scenario $delay/$seed: max. $worst km/h", worst < 12f)
        }
    }

    @Test
    fun rpmStaysWithinLimitsAndShiftsArePlausible() {
        for (profile in EngineProfile.all) for (scenario in Scenario.entries) for (style in DriveStyle.entries) for (seed in 1L..5L) {
            var gear = 1
            val shifts = mutableListOf<String>()
            var lastShift = -10f
            var quickReversals = 0
            var lastDirection = 0
            run(scenario, seed, DriveSettings(style = style), profile) { t ->
                assertTrue("rpm ${drivetrain.rpm}", drivetrain.rpm in profile.idleRpm..profile.redlineRpm)
                assertTrue("Last ${drivetrain.load}", drivetrain.load in 0f..1f)
                if (drivetrain.gear != gear) {
                    val direction = if (drivetrain.gear > gear) 1 else -1
                    if (direction == -lastDirection && t - lastShift < 1f) quickReversals++
                    lastDirection = direction
                    lastShift = t
                    gear = drivetrain.gear
                    shifts += "%.1fs→%d".format(t, gear)
                }
            }
            if (seed == 1L) println("${profile.name} $scenario $style: $shifts")
            assertTrue("${profile.name}/$scenario/$style/$seed Pendelschalten: $shifts", quickReversals <= 1)
        }
    }

    @Test
    fun constantSpeedIsCalm() {
        for (profile in EngineProfile.all) for (seed in 1L..10L) {
            val gears = mutableSetOf<Int>()
            val states = mutableSetOf<DriveState>()
            run(Scenario.HIGHWAY, seed, profile = profile) { t ->
                if (t in 25f..69f) {
                    gears += drivetrain.gear
                    states += state
                }
            }
            assertEquals("${profile.name}, Startwert $seed: Gänge $gears", 1, gears.size)
            assertEquals(setOf(DriveState.CRUISING), states)
        }
    }

    @Test
    fun curvesDoNotCountAsAcceleration() {
        for (seed in 1L..10L) {
            var sideways = 0f
            run(Scenario.COUNTRY, seed) { t ->
                if (t in 18f..39f) {
                    sideways = maxOf(sideways, abs(motion.lateralAcceleration))
                    assertNotEquals("Sekunde $t", DriveState.ACCELERATING, state)
                }
            }
            assertTrue("Kurve zu schwach: $sideways", sideways > 3f)
        }
    }

    @Test
    fun hardAccelerationUsesHighRpmAndGentleDrivingDoesNot() {
        for (profile in EngineProfile.all) hardAndGentle(profile)
    }

    private fun hardAndGentle(profile: EngineProfile) {
        var hard = 0f
        var hardLoad = 0f
        run(Scenario.FULL_THROTTLE, profile = profile) { t ->
            if (t < 12f) hard = maxOf(hard, drivetrain.rpm)
            if (t in 4f..5f) hardLoad = maxOf(hardLoad, drivetrain.load)
        }
        var gentle = 0f
        run(Scenario.CITY, profile = profile) { gentle = maxOf(gentle, drivetrain.rpm) }
        println("${profile.name}, höchste Drehzahl: Vollgas $hard, Stadt $gentle")
        assertTrue(hard > 0.8f * profile.redlineRpm && hardLoad > 0.9f)
        assertTrue(gentle < 0.65f * profile.redlineRpm)
    }

    @Test
    fun overtakingTriggersKickdown() {
        for (profile in EngineProfile.all) for (seed in 1L..5L) {
            var before = 0
            var lowest = 9
            run(Scenario.COUNTRY, seed, profile = profile) { t ->
                if (t < 40f) before = drivetrain.gear
                if (t in 40f..43f) lowest = minOf(lowest, drivetrain.gear)
            }
            assertTrue("${profile.name}: Gang $before → $lowest", lowest < before)
        }
    }

    @Test
    fun pedalMovesCarAndBrakeStopsIt() {
        val simulation = DriveSimulation(v8)
        fun drive(seconds: Int, pedal: Float, brake: Float) =
            repeat(seconds * 100) { simulation.step(pedal, brake) }
        drive(5, 0f, 0f)
        assertEquals("steht ohne Gas", 0f, simulation.motion.speed, 0f)
        assertEquals(v8.idleRpm, simulation.drivetrain.rpm, 1f)
        drive(6, 0.6f, 0f)
        assertTrue(simulation.motion.speed > 10f && simulation.drivetrain.gear > 1)
        drive(1, 0f, 0.6f)
        assertEquals(DriveState.BRAKING, simulation.state)
        assertEquals("Bremsen ohne Last", 0f, simulation.motion.acceleration.coerceAtLeast(0f), 0f)
        drive(8, 0f, 0.6f)
        assertEquals(DriveState.IDLE, simulation.state)
        assertEquals(1, simulation.drivetrain.gear)
        assertEquals(v8.idleRpm, simulation.drivetrain.rpm, 5f)
    }

    @Test
    fun sportyStyleRevsHigherThanComfort() {
        fun averageRpm(style: DriveStyle): Double {
            var sum = 0.0
            var count = 0
            run(Scenario.CITY, settings = DriveSettings(style = style)) { sum += drivetrain.rpm; count++ }
            return sum / count
        }
        val average = DriveStyle.entries.map(::averageRpm)
        println("Mittlere Drehzahl Stadt: $average")
        assertTrue(average[0] < average[1] * 0.95 && average[1] < average[2] * 0.95)
    }

    @Test
    fun neutralRevsWithoutMovingAndReturnsToIdle() {
        for (profile in EngineProfile.all) {
            val sim = DriveSimulation(profile, settings = DriveSettings(manualShift = true))
            assertTrue(sim.drivetrain.neutral)
            sim.requestShift(-1)
            repeat(300) { sim.step(1f, 0f) }
            assertEquals(0, sim.drivetrain.gear)
            assertEquals(0f, sim.car.speed, 0f)
            assertTrue(sim.drivetrain.rpm in profile.redlineRpm * 0.8f..profile.redlineRpm)
            repeat(1200) { sim.step(0f, 0f) }
            assertEquals(profile.idleRpm, sim.drivetrain.rpm, 2f)
            sim.requestShift(1)
            repeat(100) { sim.step(0.7f, 0f) }
            assertEquals(1, sim.drivetrain.gear)
            assertTrue(sim.car.speed > 0f)
        }
    }

    @Test
    fun neutralCoastsAndBrakesAndAutomaticReengages() {
        val sim = DriveSimulation(v8, settings = DriveSettings(manualShift = true))
        sim.requestShift(1)
        repeat(150) { sim.step(0.7f, 0f) }
        val speed = sim.car.speed
        sim.requestShift(-1)
        repeat(100) { sim.step(1f, 0f) }
        assertTrue(sim.car.speed in (speed - 0.3f)..speed && sim.car.speed < speed)
        assertFalse(sim.drivetrain.engineBraking)
        sim.changeProfile(EngineProfile.all.first { it != v8 })
        repeat(400) { sim.step(1f, 1f) }
        assertTrue(sim.drivetrain.neutral)
        assertEquals(0f, sim.car.speed, 0f)
        sim.settings = sim.settings.copy(manualShift = false)
        repeat(100) { sim.step(0.5f, 0f) }
        assertTrue(sim.drivetrain.gear > 0 && sim.car.speed > 0f)
    }

    @Test
    fun selectingManualOnlyDisengagesAtRest() {
        val sim = DriveSimulation(v8)
        assertEquals(1, sim.drivetrain.gear)
        sim.settings = DriveSettings(manualShift = true)
        assertTrue(sim.drivetrain.neutral)
        sim.settings = DriveSettings()
        repeat(100) { sim.step(0.5f, 0f) }
        assertTrue(sim.car.speed > 0f)
        val gear = sim.drivetrain.gear
        sim.settings = DriveSettings(manualShift = true)
        assertEquals(gear, sim.drivetrain.gear)
    }

    @Test
    fun manualShiftingOnlyFollowsDriver() {
        val simulation = DriveSimulation(v8, settings = DriveSettings(manualShift = true))
        simulation.requestShift(1)
        val loads = mutableSetOf<Boolean>()
        repeat(800) {
            simulation.step(1f, 0f)
            assertEquals(1, simulation.drivetrain.gear)
            if (it > 700) loads += simulation.drivetrain.load > 0f
        }
        assertEquals(v8.redlineRpm, simulation.drivetrain.rpm, v8.redlineRpm * 0.04f)
        val limit = v8.redlineRpm / v8.gearing.rpm(1f, 1)
        assertEquals("im 1. Gang nicht schneller", limit, simulation.car.speed, 0.5f)
        assertEquals("Begrenzer stottert", setOf(true, false), loads)
        simulation.requestShift(3)
        repeat(50) { simulation.step(1f, 0f) }
        assertEquals(4, simulation.drivetrain.gear)
        assertTrue(simulation.drivetrain.rpm < v8.redlineRpm)
        simulation.requestShift(-3)
        assertTrue("überdreht nicht", v8.gearing.rpm(simulation.motion.speed, simulation.drivetrain.gear) < v8.redlineRpm)
        repeat(1500) { simulation.step(0f, 0.6f) }
        assertEquals("schaltet beim Anhalten zurück", 1, simulation.drivetrain.gear)
    }

    @Test
    fun shiftStrengthChangesPullDuringUpshift() {
        fun lowestLoad(strength: Float): Float {
            var lowest = 1f
            run(Scenario.FULL_THROTTLE, settings = DriveSettings(shiftStrength = strength)) { t ->
                if (t in 5f..8f) lowest = minOf(lowest, drivetrain.load)
            }
            return lowest
        }
        val (soft, normal, hard) = listOf(0f, 0.5f, 1f).map(::lowestLoad)
        assertTrue("$soft $normal $hard", soft > normal && normal > hard)
    }

    @Test
    fun powerDecidesAcceleration() {
        val times = EngineProfile.all.associateWith { it.vehicle.secondsTo100(null)!! }
        println("0–100 km/h: " + times.map { (p, s) -> "${p.name} %.1f s".format(s) })
        assertTrue("Sport", times.getValue(EngineProfile.SportV8) < 3.5f)
        assertTrue(times.getValue(EngineProfile.SportV8) < times.getValue(v8))
        assertTrue(times.getValue(v8) < times.getValue(EngineProfile.DieselPickup))
        for (profile in EngineProfile.all) {
            fun time(ps: Float) = profile.vehicle.secondsTo100(ps) ?: 60f
            println("${profile.name}: 100 PS ${time(100f)} s, 300 PS ${time(300f)} s, 1000 PS ${time(1000f)} s")
            assertTrue(time(100f) > 1.5f * time(300f) && time(300f) > 1.5f * time(1000f))
            // Auch durch die ganze Kette bleibt die Drehzahl im Rahmen und Vollgas ist volle Last.
            for (ps in listOf(Vehicle.MIN_PS, Vehicle.MAX_PS)) {
                val simulation = DriveSimulation(profile, settings = DriveSettings(powerPs = ps))
                var load = 0f
                repeat(1500) {
                    simulation.step(1f, 0f)
                    assertTrue(simulation.drivetrain.rpm in profile.idleRpm..profile.redlineRpm)
                    load = maxOf(load, simulation.drivetrain.load)
                }
                assertTrue("${profile.name} $ps PS: Last $load", load > 0.9f)
            }
        }
    }

    @Test
    fun responseChangesReactionTime() {
        fun secondsUntilLoad(response: Float): Float {
            val simulation = DriveSimulation(v8, settings = DriveSettings(response = response))
            var steps = 0
            while (simulation.motion.acceleration < 3f && steps < 1000) { simulation.step(1f, 0f); steps++ }
            return steps * DriveSimulation.STEP_SECONDS
        }
        val (slow, normal, fast) = listOf(0f, 0.6f, 1f).map(::secondsUntilLoad)
        println("Reaktion: träge $slow s, normal $normal s, direkt $fast s")
        assertTrue(slow > normal && normal > fast)
    }

    @Test
    fun missingGpsAndWorstSensorsStayBounded() {
        val worst = SensorErrors(gpsDelaySeconds = 2f, gpsNoiseMps = 2f, accelerationNoise = 1f)
        for (errors in listOf(worst, worst.copy(gpsEnabled = false), SensorErrors(gpsEnabled = false))) {
            run(Scenario.CITY, settings = DriveSettings(sensorErrors = errors)) {
                assertTrue("${motion.speed}", motion.speed in 0f..40f)
                assertTrue(drivetrain.rpm in v8.idleRpm..v8.redlineRpm)
            }
        }
    }

    /** Auch eine fremde Quelle mit eigener Uhr, wie später das Handy, treibt die Kette an. */
    @Test
    fun chainRunsWithForeignSensorSource() {
        val start = 5_000_000_000_000L // Systemuhr beginnt nicht bei 0
        val source = object : SensorSource {
            private var polls = 0
            override fun poll(nowNanos: Long, listener: SensorListener) {
                val seconds = (nowNanos - start) / 1e9f
                if (polls % 2 == 0) listener.onAcceleration(nowNanos, 0f, 2f, 0f)
                if (polls % 100 == 0) listener.onGps(nowNanos, 2f * seconds)
                polls++
            }
        }
        val chain = DriveChain(v8, source)
        repeat(1000) { chain.step(0.01f, start + it * 10_000_000L, DriveSettings()) }
        assertEquals(20f, chain.motion.speed, 0.5f)
        assertEquals(DriveState.ACCELERATING, chain.state)
        assertTrue(chain.drivetrain.gear > 1)
        assertTrue(chain.drivetrain.rpm in v8.idleRpm + 1f..v8.redlineRpm)
    }

    /** Fährt [scenario] und reicht nur das GPS weiter. */
    private fun runGpsOnly(scenario: Scenario, seed: Long, each: (VirtualCar, DriveChain, Float) -> Unit) {
        val simulation = DriveSimulation(v8, scenario, seed)
        val sensors = SimulatedSensors(simulation.car, seed, SensorErrors(gpsDelaySeconds = 0.3f, gpsNoiseMps = 0.15f))
        val chain = DriveChain(v8, object : SensorSource {
            override fun poll(nowNanos: Long, listener: SensorListener) =
                sensors.poll(nowNanos, object : SensorListener {
                    override fun onGps(timestampNanos: Long, speedMps: Float) = listener.onGps(timestampNanos, speedMps)
                    override fun onAcceleration(timestampNanos: Long, x: Float, y: Float, z: Float) = Unit
                })
        })
        for (i in 1..(scenario.seconds * 100).toInt()) {
            val time = i * 0.01f
            simulation.step(0f, 0f)
            sensors.gpsAvailable = scenario.gpsAvailable(time)
            chain.step(0.01f, i * 10_000_000L, DriveSettings())
            each(simulation.car, chain, time)
        }
    }

    @Test
    fun gpsAloneIsEnoughToFollowSpeed() {
        for (scenario in listOf(Scenario.CITY, Scenario.COUNTRY, Scenario.HIGHWAY, Scenario.TUNNEL)) for (seed in 1L..5L) {
            var sum = 0.0
            var worst = 0f
            var count = 0
            var shifts = 0
            runGpsOnly(scenario, seed) { car, chain, _ ->
                val error = abs(chain.motion.speed - car.speed) * 3.6f
                sum += error
                worst = maxOf(worst, error)
                count++
                shifts = chain.drivetrain.shiftCount
                assertTrue(chain.drivetrain.rpm in v8.idleRpm..v8.redlineRpm)
            }
            val mean = sum / count
            if (seed == 1L) println("$scenario nur GPS: Fehler Ø %.2f, max. %.1f km/h, $shifts Gangwechsel".format(mean, worst))
            assertTrue("$scenario $seed: Ø $mean km/h", mean < 3.0)
            // Ein Wert pro Sekunde, 0,3 s alt: Beim Ausscheren mit Vollgas ist mehr nicht möglich.
            assertTrue("$scenario $seed: max. $worst km/h", worst < 25f)
        }
    }

    @Test
    fun gpsAloneIsCalmAtConstantSpeed() {
        for (seed in 1L..5L) {
            val shifts = mutableSetOf<Int>()
            runGpsOnly(Scenario.HIGHWAY, seed) { _, chain, t -> if (t in 30f..68f) shifts += chain.drivetrain.shiftCount }
            assertEquals("Gangwechsel bei 130 km/h", 1, shifts.size)
        }
    }

    @Test
    fun withoutAnyGpsAccelerationIsNotTrustedForever() {
        val motion = MotionEstimator()
        // Zehn Minuten schiefe Messung, etwa in einer Tiefgarage
        for (i in 0 until 30_000) motion.onAcceleration(i * 20_000_000L, 0f, 0.5f, 0f)
        assertTrue("${motion.speed}", motion.speed < 8f)
    }

    @Test
    fun lostGpsKeepsTunnelSpeedButStopsInGarage() {
        fun speedAfterLoss(speed: Float): Float {
            val motion = MotionEstimator()
            for (i in 0..12_000) {
                if (i % 100 == 0 && i <= 2000) motion.onGps(i * 10_000_000L, speed)
                motion.advance(i * 10_000_000L)
            }
            return motion.speed
        }
        assertEquals(30f, speedAfterLoss(30f), 0.5f)
        assertEquals(0f, speedAfterLoss(3f), 0f)
    }

    @Test
    fun inboxSkipsStaleValues() {
        val inbox = SensorInbox()
        val received = mutableListOf<Float>()
        val listener = object : SensorListener {
            override fun onGps(timestampNanos: Long, speedMps: Float) { received += speedMps }
            override fun onAcceleration(timestampNanos: Long, x: Float, y: Float, z: Float) = Unit
        }
        for (i in 1..100) inbox.onGps(i * 1_000_000_000L, i.toFloat())
        inbox.poll(100_000_000_000L, listener)
        assertEquals(listOf(96f, 97f, 98f, 99f, 100f), received)
        inbox.poll(100_000_000_000L, listener)
        assertEquals(5, received.size)
    }

    /** Die Sensoruhr beginnt nicht bei null; der Wechsel der Betriebsart beginnt wieder im Stand. */
    @Test
    fun runnerFollowsPhoneSensors() {
        val inbox = SensorInbox()
        var now = 7_000_000_000_000L
        val runner = EngineRunner(48_000, inbox, { now })
        val block = FloatArray(480)
        fun drive(seconds: Int, mode: DriveMode, speed: (Float) -> Float) = repeat(seconds * 100) {
            if (it % 100 == 0) inbox.onGps(now, speed(it / 100f))
            runner.controls = EngineControls(ignitionOn = true, mode = mode, settings = DriveSettings(manualShift = true))
            runner.render(block, block.size)
            now += 10_000_000L
        }
        drive(12, DriveMode.REAL) { 2f * it }
        val drive = runner.drive!!
        assertTrue(drive.real && drive.gpsAvailable)
        assertEquals(24f, drive.speed, 1.5f)
        assertTrue("schaltet trotz Handschaltung selbst", drive.gear > 1)
        assertTrue(runner.rpm > v8.idleRpm + 200f)
        drive(1, DriveMode.MANUAL) { 20f }
        assertEquals(null, runner.drive)
        drive(1, DriveMode.DRIVE) { 20f }
        assertEquals(0f, runner.drive!!.speed, 0f)
        assertEquals(0, runner.drive!!.gear)
    }

    /**
     * Fährt mit einem schief eingebauten Handy; [turn] dreht es ab diesem Zeitpunkt in der Halterung.
     * Rauschen und GPS-Verzögerung entsprechen der Messfahrt.
     */
    private fun runWithPhone(
        scenario: Scenario, seed: Long, rounds: Int = 1, turn: Float = Float.MAX_VALUE,
        hasGps: (VirtualCar, Float) -> Boolean = { _, _ -> true },
        each: (VirtualCar, DriveChain, PhoneMount, Float) -> Unit,
    ) {
        val inbox = SensorInbox()
        val mount = PhoneMount(inbox)
        val chain = DriveChain(v8, inbox)
        val random = java.util.Random(seed)
        fun noise(size: Float) = random.nextGaussian().toFloat() * size
        val car = DriveSimulation(v8, scenario, seed)
        val speeds = ArrayDeque<Float>()
        // Zeilen: rechts, vorn, oben des Autos in Handyachsen
        var axes = rotation(seed * 1.3f, 0.9f, seed * 0.7f)
        for (i in 1..(scenario.seconds * rounds * 100).toInt()) {
            val time = i * 0.01f
            val now = i * 10_000_000L
            if (abs(time - turn) < 0.005f) axes = rotation(seed * 1.3f + 1.5f, 0.9f, seed * 0.7f)
            car.step(0f, 0f)
            speeds.addLast(car.car.speed)
            if (speeds.size > 51) speeds.removeFirst()
            fun phone(x: Float, y: Float, z: Float) = FloatArray(3) { axes[0][it] * x + axes[1][it] * y + axes[2][it] * z }
            if (i % 2 == 0) {
                val speed = car.car.speed
                val shake = if (speed > 0.5f) 0.3f else 0.03f
                val turning = if (speed > 1f) -car.car.lateralAcceleration / speed else 0f
                val w = phone(noise(0.01f), noise(0.01f), turning + noise(0.01f))
                mount.onGyroscope(now, w[0] + 0.01f, w[1], w[2] - 0.01f)
                val a = phone(
                    car.car.lateralAcceleration + noise(shake), car.car.acceleration + noise(shake), 9.9f + noise(shake * 2),
                )
                mount.onAcceleration(now, a[0], a[1], a[2])
            }
            if (i % 100 == 0 && hasGps(car.car, time)) {
                val measured = abs(speeds.first() + noise(0.15f))
                mount.onGps(now - 500_000_000L, measured)
                inbox.onGps(now - 500_000_000L, measured)
            }
            chain.step(0.01f, now, DriveSettings())
            each(car.car, chain, mount, time)
        }
    }

    private fun rotation(yaw: Float, pitch: Float, roll: Float): Array<FloatArray> {
        fun turn(v: FloatArray, a: Int, b: Int, angle: Float) {
            val x = v[a] * kotlin.math.cos(angle) - v[b] * kotlin.math.sin(angle)
            v[b] = v[a] * kotlin.math.sin(angle) + v[b] * kotlin.math.cos(angle)
            v[a] = x
        }
        return Array(3) { i ->
            FloatArray(3) { if (it == i) 1f else 0f }.also { turn(it, 0, 1, yaw); turn(it, 1, 2, pitch); turn(it, 0, 2, roll) }
        }
    }

    @Test
    fun phoneLearnsItsPositionInTheCar() {
        for (scenario in listOf(Scenario.CITY, Scenario.COUNTRY)) for (seed in 1L..5L) {
            var alignedAt = Float.MAX_VALUE
            var sumSpeed = 0f
            var sumForward = 0f
            var count = 0
            runWithPhone(scenario, seed, rounds = 4) { car, chain, mount, t ->
                if (mount.isAligned && alignedAt > t) alignedAt = t
                if (t > 150f) {
                    sumSpeed += abs(chain.motion.speed - car.speed) * 3.6f
                    sumForward += abs(chain.motion.acceleration - car.acceleration)
                    count++
                }
            }
            println("$scenario $seed: Lage erkannt nach %.0f s, Tempofehler Ø %.2f km/h, Beschleunigung Ø %.2f m/s²".format(alignedAt, sumSpeed / count, sumForward / count))
            assertTrue("erkannt nach $alignedAt s", alignedAt < 120f)
            assertTrue("$scenario $seed: Tempo ${sumSpeed / count}", sumSpeed / count < 1.5f)
            assertTrue("$scenario $seed: Beschleunigung ${sumForward / count}", sumForward / count < 0.35f)
        }
    }

    /** Reißt das GPS beim Beschleunigen ab, darf die ebene Straße danach nicht als Gefälle gelten. */
    @Test
    fun tunnelEntryWhileAcceleratingKeepsSlope() {
        for (seed in 1L..3L) {
            var lostAt = Float.MAX_VALUE
            var sum = 0f
            var count = 0
            runWithPhone(
                Scenario.CITY, seed, rounds = 4,
                hasGps = { car, t ->
                    if (t > 200f && lostAt > t && car.acceleration > 1.5f && car.speed > 5f) lostAt = t + 1.5f
                    t < lostAt
                },
            ) { _, chain, _, t ->
                if (t > lostAt + 15f && t < lostAt + 60f) { sum += chain.motion.slope; count++ }
            }
            println("Tunnel $seed: GPS weg ab $lostAt s, danach Hangabtrieb Ø %.2f m/s²".format(sum / count))
            assertTrue("$seed: ${sum / count}", count > 1000 && abs(sum / count) < 0.35f)
        }
    }

    @Test
    fun turnedPhoneIsNoticed() {
        for (seed in 1L..3L) {
            val end = Scenario.CITY.seconds * 6
            var sum = 0f
            var count = 0
            var lost = false
            runWithPhone(Scenario.CITY, seed, rounds = 6, turn = 200f) { car, chain, mount, t ->
                if (t > 200f && !mount.isAligned) lost = true
                assertTrue(chain.motion.speed in 0f..40f)
                if (t > end - 100f) { sum += abs(chain.motion.speed - car.speed) * 3.6f; count++ }
            }
            println("Handy verdreht $seed: neu gelernt $lost, danach Ø %.2f km/h".format(sum / count))
            assertTrue("$seed: ${sum / count} km/h", sum / count < 3f)
        }
    }

    @Test
    fun uncertainGpsSpeedCountsAsStanding() {
        assertEquals("im Haus: 7,8 ± 7,8 km/h", 0f, SpeedFilter().check(0L, 2.2f, 2.2f))
        assertEquals("in der Stadt", 8f, SpeedFilter().check(0L, 8f, 0.4f))
        assertEquals("ohne Angabe", 2.2f, SpeedFilter().check(0L, 2.2f, null))
    }

    /** Schickt je Sekunde ein Paar aus Tempo und Unsicherheit in km/h durch den Filter. */
    private fun filtered(vararg values: Pair<Float, Float>): List<Float?> {
        val filter = SpeedFilter()
        return values.mapIndexed { i, (speed, accuracy) ->
            filter.check(i * 1_000_000_000L, speed / 3.6f, accuracy / 3.6f)?.let { it * 3.6f }
        }
    }

    @Test
    fun singleBadGpsValueIsNoStop() {
        // Zwei Stellen aus den Messfahrten vom 27.12.2026: A53 in der Stadt, S10e nach einem Tunnel
        val city = filtered(26.2f to 2f, 21.2f to 2f, 21.5f to 19.2f, 23.1f to 2f)
        assertEquals(null, city[2])
        assertEquals(23.1f, city[3]!!, 0.1f)
        assertEquals(null, filtered(48.1f to 5f, 0f to 72f, 57.4f to 5f)[1])
    }

    @Test
    fun realStopAndGarageStillCount() {
        assertEquals("anhalten", 0f, filtered(12f to 1f, 2.4f to 3f)[1])
        assertEquals("genaue Null", 0f, filtered(30f to 1f, 0f to 0.7f)[1])
        val garage = filtered(20f to 2f, 5f to 20f, 5f to 20f, 5f to 20f, 5f to 20f, 5f to 20f)
        assertEquals("kurz ausgelassen, dann Stillstand", listOf(null, null, null, 0f, 0f), garage.drop(1))
    }

    /** Ein einzelner unbrauchbarer Wert darf weder Tempo noch Gang verändern. */
    @Test
    fun badGpsValueCausesNoShift() {
        val inbox = SensorInbox()
        val filter = SpeedFilter()
        val chain = DriveChain(v8, inbox)
        var before = 0
        for (i in 1..4000) {
            val now = i * 10_000_000L
            if (i % 100 == 0) {
                val bad = i == 3000
                filter.check(now, 6f, if (bad) 5.3f else 0.4f)?.let { inbox.onGps(now, it) }
            }
            if (i % 2 == 0) inbox.onAcceleration(now, 0f, 0f, 0f)
            chain.step(0.01f, now, DriveSettings())
            if (i == 2999) before = chain.drivetrain.shiftCount
            if (i >= 3000) assertEquals(6f, chain.motion.speed, 0.3f)
        }
        assertEquals(before, chain.drivetrain.shiftCount)
    }

    @Test
    fun climbingNeedsMoreLoad() {
        fun load(slope: Float): Float {
            val chain = DriveChain(v8, object : SensorSource {
                override fun poll(nowNanos: Long, listener: SensorListener) {
                    listener.onSlope(slope)
                    if (nowNanos % 20_000_000L == 0L) listener.onAcceleration(nowNanos, 0f, 0f, 0f)
                    if (nowNanos % 1_000_000_000L == 0L) listener.onGps(nowNanos, 15f)
                }
            })
            for (i in 1..2000) chain.step(0.01f, i * 10_000_000L, DriveSettings())
            return chain.drivetrain.load
        }
        val (down, flat, up) = listOf(-1f, 0f, 1f).map(::load)
        assertTrue("$down $flat $up", down < flat && up > flat + 0.05f)
    }

    @Test
    fun engineBrakesDownhill() {
        for (profile in EngineProfile.all) {
            var slope = 0f
            val chain = DriveChain(profile, object : SensorSource {
                override fun poll(nowNanos: Long, listener: SensorListener) {
                    listener.onSlope(slope)
                    if (nowNanos % 20_000_000L == 0L) listener.onAcceleration(nowNanos, 0f, 0f, 0f)
                    if (nowNanos % 1_000_000_000L == 0L) listener.onGps(nowNanos, 80f / 3.6f)
                }
            })
            var step = 0L
            fun drive(seconds: Int) = repeat(seconds * 100) { chain.step(0.01f, ++step * 10_000_000L, DriveSettings()) }
            val d = chain.drivetrain
            drive(40)
            val flatGear = d.gear
            val flatRpm = d.rpm
            assertFalse(d.engineBraking)
            slope = -1.5f // rund 15 %
            drive(20)
            println("${profile.id}: eben G$flatGear $flatRpm, bergab G${d.gear} ${d.rpm}")
            assertTrue("${profile.id}: kleinerer Gang", d.gear < flatGear && d.rpm > flatRpm)
            // Im Schub ohne Schlupf ergibt sich die Drehzahl direkt aus Tempo und Übersetzung.
            assertEquals(profile.id, profile.gearing.rpm(80f / 3.6f, d.gear), d.rpm, 1f)
            assertTrue("${profile.id}: nicht überdreht", d.rpm < 0.7f * profile.redlineRpm)
            assertEquals("Schub", 0f, d.load, 0f)
            val shifts = d.shiftCount
            drive(60)
            assertEquals("${profile.id}: hält den Gang", shifts, d.shiftCount)
            slope = 0f
            drive(30)
            assertFalse(d.engineBraking)
            // In der Ebene passen bei gleichem Tempo auch zwei benachbarte Gänge.
            assertTrue("${profile.id}: danach wieder hoch", d.gear >= flatGear)
        }
    }

    @Test
    fun soundDelayShiftsSoundExactly() {
        fun sound(delay: Float) = renderScript(2f) { EngineControls(ignitionOn = true, soundDelaySeconds = delay) }
        val direct = sound(0f)
        val delayed = sound(0.1f)
        // Die Verzögerung gleitet anfangs auf 4800 Samples ein, danach muss sie exakt stimmen.
        for (i in 60_000 until 90_000) assertEquals(direct[i - 4800], delayed[i], 0f)
    }

    @Test
    fun drivingSoundHasNoClicks() {
        val x = renderScript(20f) {
            EngineControls(ignitionOn = true, scenario = Scenario.FULL_THROTTLE, volume = 1f)
        }
        val step = (1 until x.size).maxOf { abs(x[it] - x[it - 1]) }
        // Grenze: steilste Stelle des gleichmäßig laufenden Motors (0,51) plus Reserve
        assertTrue("Sprung $step", step < 0.58f && x.all { it.isFinite() })
    }
}
