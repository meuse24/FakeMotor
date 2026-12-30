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
    fun stagesChangePowerSoundAndAcceleration() {
        for (engine in EngineProfile.all) {
            var previous = 0f
            for (stage in Workshop.stages) {
                assertEquals(stage, Workshop.decode(stage.code))
                assertTrue(stage.power(engine) > previous)
                previous = stage.power(engine)
            }
        }
        fun time(setup: Workshop) = DriveSimulation.accelerationTime(profile, setup, setup.power(profile), 100f / 3.6f)!!
        val racing = Workshop.stages.last()
        assertTrue(time(racing) < time(Workshop.Stock))
        val stock = EngineControls(profile, ignitionOn = true, mode = DriveMode.MANUAL, manualRpm = 5500f)
        val tuned = stock.copy(settings = DriveSettings(workshop = racing))
        assertFalse(renderScript(2f) { stock }.contentEquals(renderScript(2f) { tuned }))
        assertEquals(1f, tuned.tuning[SoundParameter.RESONANCE], 0f)
        assertTrue(tuned.effectiveSound[SoundParameter.RESONANCE] > 1f)
    }

    @Test
    fun gearingAloneChangesRpmAndSeparatesRecordsAtEqualPower() {
        val stock = EngineControls(profile).configuredSprint()
        val tuned = EngineControls(profile, settings = DriveSettings(workshop = Workshop(gearing = 2))).configuredSprint()
        assertEquals(stock.ps, tuned.ps, 0f)
        assertFalse(tuned.stock)
        assertNotEquals(stock.storageKey, tuned.storageKey)
        assertEquals("v1-tracer-9-gt-plus-119.0-150", stock.storageKey)
        fun rpm(setup: Workshop): Float {
            val sim = DriveSimulation(profile, settings = DriveSettings(manualShift = true, workshop = setup))
            sim.requestShift(1)
            repeat(140) { sim.step(.8f, 0f) }
            return sim.drivetrain.rpm
        }
        assertTrue(rpm(tuned.workshop) > rpm(stock.workshop))
    }
}
