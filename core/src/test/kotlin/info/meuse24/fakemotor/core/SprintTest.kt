package info.meuse24.fakemotor.core

import org.junit.Assert.*
import org.junit.Test

class SprintTest {
    private val v8 = EngineProfile.ClassicV8
    private val setup = DriveSettings(manualShift = true, sprintEnabled = true)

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
        for (profile in EngineProfile.all) for (ps in listOf(50f, profile.vehicle.powerPs, 1000f)) {
            val limit = profile.sprintLimit(ps)
            assertTrue(limit in 10 until profile.vehicle.topSpeedKmh.toInt() && limit % 5 == 0)
            val sim = DriveSimulation(profile, settings = setup.copy(powerPs = ps, sprintTarget = limit))
            sim.requestShift(1)
            for (step in 1..30000) {
                if (profile.gearing.rpm(sim.car.speed, sim.drivetrain.gear) >= .98f * profile.redlineRpm)
                    sim.requestShift(1)
                sim.step(1f, 0f)
                if (sim.sprint!!.finished) break
            }
            assertTrue("${profile.id} $ps PS $limit km/h actual ${sim.car.speed * 3.6f} gear ${sim.drivetrain.gear} shifts ${sim.drivetrain.shiftCount}", sim.sprint!!.finished)
        }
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
