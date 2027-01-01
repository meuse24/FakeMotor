package info.meuse24.fakemotor.core

import org.junit.Assert.*
import org.junit.Test

class WorkshopTest {
    private val profile = EngineProfile.Tracer9

    @Test
    fun automaticNeutralRevsCoastsAndReengagesAtSpeed() {
        val n = DriveSettings(autoNeutral = true)
        val d = n.copy(autoNeutral = false)
        val sim = DriveSimulation(profile, settings = n)
        repeat(150) { sim.step(.8f, 0f) }
        assertTrue(sim.drivetrain.neutral)
        assertEquals(0f, sim.car.speed, 0f)
        assertTrue(sim.drivetrain.rpm > 6000f)
        sim.settings = d
        repeat(900) { sim.step(1f, 0f) }
        val moving = sim.car.speed
        assertTrue(moving > 30f)
        sim.settings = n
        repeat(120) { sim.step(1f, 0f) }
        assertTrue(sim.drivetrain.neutral)
        assertTrue(sim.car.speed < moving)
        sim.settings = d
        sim.step(0f, 0f)
        assertTrue(sim.drivetrain.gear > 1)
        assertTrue(profile.gearing.rpm(sim.car.speed, sim.drivetrain.gear) < profile.redlineRpm)
    }

    @Test
    fun automaticSelectorOnlyAppliesWhenDrivingYourself() {
        val controls = EngineControls(settings = DriveSettings(autoNeutral = true))
        assertEquals(0, controls.startingGear)
        assertEquals(1, controls.copy(scenario = Scenario.CITY).startingGear)
        assertEquals(1, controls.copy(mode = DriveMode.REAL).startingGear)
        val sprint = controls.copy(settings = controls.settings.copy(sprintEnabled = true))
        assertTrue(sprint.driveSettings.manualShift)
        assertFalse(sprint.driveSettings.autoNeutral)
    }

    @Test
    fun eachStageImprovesBothWorkshopBenchmarksOnEveryEngine() {
        for (engine in EngineProfile.all) for (unit in SpeedUnit.entries) {
            val speed = unit.metersPerSecond(if (unit == SpeedUnit.MPH) 60 else 100)
            val times = Workshop.entries.map { stage ->
                DriveSimulation.accelerationTime(engine, stage, stage.power(engine), speed)!!
            }
            println("${engine.id} $unit $times")
            assertTrue("${engine.id} $unit $times", times.zipWithNext().all { (a, b) -> b < a })
            for ((a, b) in Workshop.entries.zipWithNext()) {
                assertTrue(b.power(engine) > a.power(engine))
                assertTrue(b.shiftDuration < a.shiftDuration)
                assertTrue(b.revResponse > a.revResponse)
                for (i in 0..100) assertTrue(b.outputAt(i / 100f) >= a.outputAt(i / 100f))
            }
        }
        assertEquals(139f, Workshop.Stage3.power(profile), 0f)
    }

    @Test
    fun manualSprintUsesStagePowerAndGearing() {
        for (engine in EngineProfile.all) {
            val times = Workshop.entries.map { stage ->
                val settings = DriveSettings(manualShift = true, sprintEnabled = true, sprintLights = false, sprintTarget = 100, workshop = stage)
                val sim = DriveSimulation(engine, settings = settings)
                val race = sim.sprint!!
                assertEquals(stage, race.key.workshop)
                assertEquals(stage.power(engine), race.key.ps, 0f)
                repeat(150) { sim.step(1f, 0f) }
                sim.requestShift(1)
                for (tick in 1..3000) {
                    val rpm = engine.gearing.rpm(sim.car.speed, sim.drivetrain.gear) * stage.finalDriveFactor
                    if (rpm >= engine.redlineRpm * .97f && !sim.drivetrain.isShifting) sim.requestShift(1)
                    sim.step(1f, 0f)
                    if (race.finished) break
                }
                assertTrue("${engine.id} $stage", race.finished)
                race.reading().ticks
            }
            assertTrue("${engine.id} $times", times.last() < times.first())
        }
    }

    @Test
    fun stagesChangeSoundWithoutOverwritingSliders() {
        val stock = EngineControls(profile, ignitionOn = true, mode = DriveMode.MANUAL, manualRpm = 5500f)
        val tuned = stock.copy(settings = DriveSettings(workshop = Workshop.Stage3))
        assertFalse(renderScript(2f) { stock }.contentEquals(renderScript(2f) { tuned }))
        assertEquals(1f, tuned.tuning[SoundParameter.RESONANCE], 0f)
        assertTrue(tuned.effectiveSound[SoundParameter.RESONANCE] > 1f)
        assertSame(stock.tuning, stock.effectiveSound)
    }

    @Test
    fun stockAndCustomKeepOldKeysAndStagesHaveTheirOwnPhysicsVersion() {
        val freeStart = DriveSettings(sprintLights = false)
        val factory = EngineControls(profile, settings = freeStart).configuredSprint()
        assertEquals("v1-tracer-9-gt-plus-119.0-150", factory.storageKey)
        val custom = EngineControls(profile, settings = freeStart.copy(powerPs = 139f)).configuredSprint()
        assertEquals("v1-tracer-9-gt-plus-139.0-150", custom.storageKey)
        val tuned = EngineControls(profile, settings = freeStart.copy(workshop = Workshop.Stage3)).configuredSprint()
        assertEquals(custom.ps, tuned.ps, 0f)
        assertEquals("v2-tracer-9-gt-plus-139.0-150-stage3", tuned.storageKey)
        assertFalse(tuned.stock)
        assertTrue(factory.stock)
    }
}
