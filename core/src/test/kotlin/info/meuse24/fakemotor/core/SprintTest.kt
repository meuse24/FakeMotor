package info.meuse24.fakemotor.core

import org.junit.Assert.*
import org.junit.Test

class SprintTest {
    private val v8 = EngineProfile.ClassicV8
    private val setup = DriveSettings(manualShift = true, sprintEnabled = true, sprintLights = false)

    @Test fun newSprintUsesLightsByDefault() {
        val settings = DriveSettings(manualShift = true, sprintEnabled = true)
        assertTrue(EngineControls(settings = settings).sprintKey!!.lights)
    }

    @Test fun fireworksFollowBurstsAndStopAfterOneRecord() {
        val rate = 48000
        val fx = FireworkSound(rate)
        val record = intArrayOf(0, 100)
        val samples = FloatArray(rate * 4)
        fx.mix(samples, 0, samples.size, null, 1f)
        assertTrue(samples.all { it == 0f })
        var offset = 0
        while (offset < samples.size) {
            val count = minOf(64, samples.size - offset)
            fx.mix(samples, offset, count, record, 1f)
            offset += count
        }
        assertTrue(samples.all { it in -1f..1f })
        assertTrue((0 until rate * RecordFireworks.bursts.first() / 1000).all { samples[it] == 0f })
        for (ms in RecordFireworks.bursts) {
            val start = ms * rate / 1000
            assertTrue((start until start + 1200).any { kotlin.math.abs(samples[it]) > .3f })
        }
        assertTrue((rate * RecordFireworks.DURATION / 1000 until samples.size).all { samples[it] == 0f })
        samples.fill(0f)
        fx.mix(samples, 0, samples.size, record, 1f)
        assertTrue(samples.all { it == 0f })
        fx.mix(samples, 0, rate, record.copyOf(), 0f)
        fx.mix(samples, rate, rate, null, 1f)
        assertTrue(samples.all { it == 0f })
    }

    @Test fun startSignalsFollowLampsAndStopOnFalseStart() {
        val audio = StartSignal(48000)
        val race = SprintChallenge(EngineControls(settings = setup.copy(sprintLights = true)).sprintKey!!, 1)
        fun crossings(gain: Float = 1f): Int {
            val samples = FloatArray(24000)
            audio.mix(samples, 0, samples.size, race, gain)
            assertTrue(samples.all { it in -1f..1f })
            return (1 until samples.size).count { samples[it - 1] <= 0 && samples[it] > 0 }
        }
        assertEquals(0, crossings())
        race.arm(60)
        repeat(5) {
            assertTrue(crossings() in 122..125)
            assertEquals(0, crossings())
            repeat(60) { race.step(0f) }
        }
        assertTrue(crossings() in 566..569)
        assertEquals(0, crossings())
        val aborted = SprintChallenge(race.key, 2)
        aborted.arm(100)
        val block = FloatArray(1024)
        audio.mix(block, 0, block.size, aborted, 0f)
        assertTrue(block.all { it == 0f })
        aborted.start(1000f)
        audio.mix(block, 0, block.size, aborted, 1f)
        assertTrue(block.all { it == 0f })
    }

    @Test fun countdownAndReaction() {
        val settings = setup.copy(sprintLights = true, sprintTarget = 20)
        val sim = DriveSimulation(v8, settings = settings)
        val race = sim.sprint!!
        sim.requestShift(1)
        assertTrue(sim.drivetrain.neutral)
        race.arm(100)
        for (lamps in 1..5) {
            assertEquals(lamps, race.reading().lamps)
            repeat(60) { sim.step(1f, 0f) }
        }
        repeat(40) { sim.step(1f, 0f) }
        assertEquals(StartPhase.GO, race.reading().phase)
        assertEquals(0, race.reading().ticks)
        repeat(23) { sim.step(1f, 0f) }
        sim.requestShift(1)
        assertEquals(23, race.reading().reaction)
        var steps = 0
        while (!race.finished && steps < 1000) {
            sim.step(1f, 0f)
            steps++
        }
        assertEquals(steps + 23, race.reading().result!!.last())
        assertNotEquals(race.key.storageKey, race.key.copy(lights = false).storageKey)
    }

    @Test fun falseStartCannotScore() {
        val sim = DriveSimulation(v8, settings = setup.copy(sprintLights = true))
        val race = sim.sprint!!
        race.arm(100)
        repeat(339) { sim.step(1f, 0f) }
        sim.requestShift(1)
        race.arm(100)
        repeat(500) { sim.step(1f, 0f) }
        sim.requestShift(1)
        assertTrue(sim.drivetrain.neutral)
        assertEquals(StartPhase.FALSE_START, race.reading().phase)
        assertEquals(0, race.reading().ticks)
        assertNull(race.reading().result)
    }

    @Test fun ghostAndShiftLog() {
        val reference = intArrayOf(0, 25, 30, 30, 42)
        assertEquals(0, ghostSpeed(reference, 24))
        assertEquals(3, ghostSpeed(reference, 30))
        assertEquals(4, ghostSpeed(reference, 100))
        val sim = DriveSimulation(v8, settings = setup.copy(sprintTarget = 70))
        sim.requestShift(1)
        repeat(500) { sim.step(1f, 0f) }
        sim.requestShift(1)
        repeat(500) { sim.step(1f, 0f) }
        val reading = sim.sprint!!.reading()
        assertTrue(reading.result != null)
        assertEquals(1, reading.shifts.single().from)
        assertEquals(2, reading.shifts.single().to)
        assertTrue(reading.shifts.single().limited)
    }

    @Test fun timingFromFirstGearThroughFinish() {
        val sim = DriveSimulation(v8, settings = setup)
        val race = sim.sprint!!
        repeat(300) { sim.step(1f, 0f) }
        assertEquals(0, race.reading().ticks)
        sim.requestShift(1)
        repeat(10) { sim.step(1f, 0f) }
        assertEquals(10, race.reading().ticks)
        assertEquals(0f, sim.car.speed, 0f)
        sim.settings = setup.copy(powerPs = 900f)
        var ticks = 10
        while (!race.finished && ticks < 6000) {
            assertTrue(sim.car.speed < 150f / 3.6f)
            if (v8.gearing.rpm(sim.car.speed, sim.drivetrain.gear) > .94f * v8.redlineRpm) sim.requestShift(1)
            sim.step(1f, 0f)
            ticks++
        }
        assertEquals(v8.vehicle.powerPs, sim.car.powerPs)
        assertTrue(sim.car.speed >= 150f / 3.6f)
        repeat(300) { sim.step(0f, 1f) }
        val result = race.reading().result!!
        assertEquals(ticks, result[150])
        assertTrue(result[50] in 1 until result[100] && result[100] < ticks)
    }

    @Test fun separateCategoriesAndLimits() {
        val c = EngineControls(settings = setup)
        val stock = c.sprintKey!!
        assertTrue(stock.stock)
        assertEquals(stock, c.copy(settings = setup.copy(powerPs = stock.ps)).sprintKey)
        assertNotEquals(stock.storageKey, stock.copy(ps = 500f).storageKey)
        assertNotEquals(stock.storageKey, stock.copy(target = 100).storageKey)
        assertNotEquals(stock.storageKey, stock.copy(profile = EngineProfile.SportV8).storageKey)
        assertFalse(c.copy(mode = DriveMode.REAL).sprintActive)
        assertNull(DriveSimulation(v8, settings = setup.copy(manualShift = false)).sprint)
        for (unit in SpeedUnit.entries) for (profile in EngineProfile.all) for (ps in listOf(50f, profile.vehicle.powerPs, 1000f)) {
            val limit = profile.sprintLimit(ps, unit)
            assertTrue(limit in 10 until profile.vehicle.topSpeedKmh.toInt() && limit % 5 == 0)
            val sim = DriveSimulation(profile, settings = setup.copy(powerPs = ps, speedUnit = unit, sprintTarget = limit))
            sim.requestShift(1)
            for (step in 1..30000) {
                if (profile.gearing.rpm(sim.car.speed, sim.drivetrain.gear) >= .98f * profile.redlineRpm)
                    sim.requestShift(1)
                sim.step(1f, 0f)
                if (sim.sprint!!.finished) break
            }
            assertTrue("${profile.id} $ps PS $limit $unit actual ${sim.car.speed * unit.perMps} gear ${sim.drivetrain.gear} shifts ${sim.drivetrain.shiftCount}", sim.sprint!!.finished)
        }
    }

    @Test fun sprintOverridesOnlyTheEffectiveGearbox() {
        for (manual in listOf(false, true)) {
            val controls = EngineControls(settings = setup.copy(manualShift = manual))
            assertTrue(controls.sprintActive)
            assertTrue(controls.driveSettings.manualShift)
            assertEquals(0, controls.startingGear)
            val exit = controls.copy(settings = controls.settings.copy(sprintEnabled = false))
            assertFalse(exit.sprintActive)
            assertEquals(manual, exit.driveSettings.manualShift)
        }
    }

    @Test fun mphTimingAndStorageAreIndependent() {
        val metric = EngineControls(settings = setup.copy(sprintTarget = 60)).sprintKey!!
        val mph = metric.copy(unit = SpeedUnit.MPH)
        assertEquals("v1-${metric.profile.id}-${metric.ps}-60", metric.storageKey)
        assertNotEquals(metric.storageKey, mph.storageKey)
        val race = SprintChallenge(mph, 0)
        race.start(0f)
        race.step(13.4112f)
        assertEquals(30, race.reading().reached)
        race.step(26.8223f)
        assertFalse(race.finished)
        race.step(26.8224f)
        val result = race.reading().result!!
        assertEquals(30, ghostSpeed(result, 1))
        assertEquals(59, ghostSpeed(result, 2))
        assertEquals(3, result[60])
    }

    @Test fun restartRequiresNewShift() {
        val runner = EngineRunner(48000)
        runner.controls = EngineControls(ignitionOn = true, settings = setup)
        val buffer = FloatArray(96000)
        runner.render(buffer, buffer.size)
        runner.controls = runner.controls.copy(shiftRequests = 1, pedal = 1f)
        runner.render(buffer, buffer.size)
        assertTrue(runner.drive!!.sprint!!.ticks > 0)
        runner.controls = runner.controls.copy(sprintRestart = 1)
        runner.render(buffer, 4800)
        assertEquals(0, runner.drive!!.gear)
        assertEquals(0, runner.drive!!.sprint!!.ticks)
        assertEquals(0f, runner.drive!!.speed, 0f)
    }
}
