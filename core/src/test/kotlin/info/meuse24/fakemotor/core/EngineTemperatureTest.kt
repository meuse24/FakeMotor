package info.meuse24.fakemotor.core

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTemperatureTest {
    private val v8 = EngineProfile.ClassicV8

    private fun EngineTemperature.idle(seconds: Int, profile: EngineProfile = v8) = repeat(seconds) {
        run(1f, profile.idleRpm, 0.12f, 0f, profile.vehicle.powerPs)
    }

    /** Fährt [scenario] und liefert die Temperatur am Ende jeder Minute. */
    private fun drive(profile: EngineProfile, scenario: Scenario, minutes: Int, outside: Float): List<Float> {
        val temperature = EngineTemperature(outside, profile)
        val simulation = DriveSimulation(profile, scenario)
        return List(minutes) {
            repeat(6000) {
                simulation.step(0f, 0f)
                val drivetrain = simulation.drivetrain
                temperature.run(
                    0.01f, drivetrain.rpm, drivetrain.load, simulation.motion.speed, profile.vehicle.powerPs,
                )
            }
            temperature.celsius
        }
    }

    @Test
    fun everyEngineWarmsUpWhileDrivingAndStaysThere() {
        for (profile in EngineProfile.all) for (outside in listOf(-10f, 20f, 35f)) for (scenario in Scenario.entries) {
            val minutes = drive(profile, scenario, 40, outside)
            val target = profile.thermal.nominal
            val warm = minutes.indexOfFirst { it >= target - 10f } + 1
            println("${profile.id} $scenario $outside °C: $target °C Betriebsbereich nach $warm min, Höchstwert ${minutes.max()}, Ende ${minutes.last()}")
            assertTrue("${profile.id} $scenario $outside: nach 1 min ${minutes[0]}", minutes[0] < target + 10f && minutes[0] > outside)
            assertTrue("${profile.id} $scenario $outside: warm nach $warm min", warm in 1..30)
            assertTrue("${profile.id} $scenario $outside: Ende ${minutes.last()}", minutes.last() in (target - 10f)..(target + 10f))
        }
    }

    @Test
    fun onlyActiveEngineWarmsAndPowerChangeKeepsHeat() {
        val motors = EngineTemperatures(10f)
        val diesel = EngineProfile.DieselPickup
        motors.advance(300f, v8, 3200f, .8f, 20f, 320f)
        val warm = motors[v8].celsius
        assertTrue(warm > 80f)
        assertEquals(10f, motors[diesel].celsius, 0f)
        motors.advance(30f, diesel, 2000f, .6f, 10f, 400f)
        assertTrue(motors[v8].celsius < warm && motors[v8].celsius > 80f)
        assertTrue(motors[diesel].celsius > 10f)
        motors.advance(1f, v8, 1500f, .2f, 5f, 500f)
        assertEquals(warm, motors[v8].celsius, 2f)
        motors.updateOutside(-3f)
        assertEquals(-3f, motors[EngineProfile.Starship].celsius, .01f)
        assertTrue(motors[v8].celsius > 80f)
    }

    @Test
    fun coolingAndColorsFollowEachProfile() {
        val motors = EngineTemperatures(10f)
        for (profile in EngineProfile.all) {
            val thermal = profile.thermal
            assertEquals(ThermalState.COLD, thermal.state(20f))
            assertEquals(ThermalState.WARMING, thermal.state(50f))
            assertEquals(ThermalState.NORMAL, thermal.state(thermal.nominal))
            assertEquals(ThermalState.HOT, thermal.state(thermal.nominal + 10f))
            assertEquals(ThermalState.OVERHEATED, thermal.state(thermal.nominal + 20f))
            motors[profile].restore(90f, 10f)
        }
        motors.advance(60 * 32f, null, 0f, 0f, 0f, 0f)
        assertEquals(50f, motors[EngineProfile.VTwin].celsius, .01f)
        assertEquals(30f, motors[EngineProfile.Starship].celsius, .01f)
        assertTrue(motors[EngineProfile.DieselPickup].celsius > motors[v8].celsius)
    }

    @Test
    fun idleWarmsSlowly() {
        val temperature = EngineTemperature(20f)
        temperature.idle(5 * 60)
        assertTrue("nach 5 min ${temperature.celsius}", temperature.celsius in 28f..45f)
        temperature.idle(55 * 60)
        assertTrue("nach 60 min ${temperature.celsius}", temperature.celsius in 80f..100f)
    }

    @Test
    fun fanHoldsFullLoadAtStandstill() {
        for (profile in EngineProfile.all) for (ps in listOf(Vehicle.MIN_PS, profile.vehicle.powerPs, Vehicle.MAX_PS)) {
            val temperature = EngineTemperature(20f, profile)
            repeat(30 * 60) { temperature.run(1f, profile.redlineRpm, 1f, 0f, ps) }
            assertTrue("${profile.id} $ps PS: ${temperature.celsius}", temperature.celsius in profile.thermal.opensAt..minOf(124f, profile.thermal.nominal + 30f))
        }
    }

    /** Drehzahlen und Klang ab Sekunde 3 im Leerlauf. */
    private fun idleSound(profile: EngineProfile, coldness: Float): Pair<Float, FloatArray> {
        val runner = EngineRunner(48_000)
        runner.controls = EngineControls(profile, ignitionOn = true, volume = 1f, coldness = coldness)
        val block = FloatArray(480)
        repeat(300) { runner.render(block, 480) }
        val sound = FloatArray(480 * 500)
        repeat(500) { runner.render(block, 480); block.copyInto(sound, it * 480) }
        return runner.rpm to sound
    }

    @Test
    fun coldEngineIdlesFasterAndLessEvenly() {
        /** Streuung der Lautstärke von Umdrehung zu Umdrehung, bezogen auf ihren Mittelwert. */
        fun unevenness(rpm: Float, sound: FloatArray): Double {
            val length = (48_000 * 120 / rpm).toInt()
            val levels = sound.toList().chunked(length).dropLast(1).map { part -> sqrt(part.sumOf { (it * it).toDouble() } / part.size) }
            val mean = levels.average()
            return sqrt(levels.sumOf { (it - mean) * (it - mean) } / levels.size) / mean
        }
        for (profile in EngineProfile.all) {
            val (warmRpm, warm) = idleSound(profile, 0f)
            val (coldRpm, cold) = idleSound(profile, 1f)
            println("${profile.id}: warm $warmRpm U/min ${unevenness(warmRpm, warm)}, kalt $coldRpm U/min ${unevenness(coldRpm, cold)}")
            assertEquals(profile.id, profile.idleRpm, warmRpm, 5f)
            assertEquals(profile.id, profile.idleRpm * 1.4f, coldRpm, 5f)
            // V8 Grollen schwankt schon warm; gemessen wird, was durch die Kälte dazukommt.
            val added = unevenness(coldRpm, cold).pow(2) - unevenness(warmRpm, warm).pow(2)
            assertTrue("${profile.id} $added", added > 0.03 * 0.03)
            assertTrue(profile.id, cold.all { it.isFinite() && abs(it) <= 1f })
        }
    }

    @Test
    fun coldnessFadesWhileWarmingUp() {
        fun coldnessAt(celsius: Float) = EngineTemperature().apply { restore(celsius, celsius) }.coldness
        assertEquals(1f, coldnessAt(-20f), 0f)
        assertTrue(coldnessAt(20f) in 0.4f..0.7f)
        assertEquals(0f, coldnessAt(90f), 0f)
    }

    @Test
    fun coolsDownOverHours() {
        val temperature = EngineTemperature().apply { restore(90f, 10f) }
        temperature.rest(30 * 60f)
        assertTrue("nach 30 min ${temperature.celsius}", temperature.celsius in 65f..80f)
        temperature.rest(24 * 3600f)
        assertEquals(10f, temperature.celsius, 0.1f)
    }

    @Test
    fun restartContinuesFromCooledTemperature() {
        fun afterPause(hours: Float) = EngineTemperature().apply { restore(90f, 10f); rest(hours * 3600) }
        val short = afterPause(0.25f)
        assertEquals("kurzer Halt: noch ruhig", 0f, short.coldness, 0f)
        val long = afterPause(3f)
        assertTrue("nach 3 h ${long.celsius}", long.celsius in 20f..35f && long.coldness > 0.3f)
        // Der Neustart mit neuer Außentemperatur wärmt von dort weiter auf.
        val before = long.celsius
        long.updateOutside(9f)
        assertEquals(before, long.celsius, 1f)
        long.idle(120)
        assertTrue(long.celsius > before + 3f)
    }

    @Test
    fun outsideTemperatureMovesOnlyColdEngine() {
        val cold = EngineTemperature().apply { updateOutside(-5f) }
        assertEquals(-5f, cold.celsius, 0.01f)
        val warm = EngineTemperature().apply { restore(90f, 20f); updateOutside(-5f) }
        assertEquals(90f, warm.celsius, 0.01f)
        assertEquals(-5f, warm.outside, 0f)
    }

    @Test
    fun resultDoesNotDependOnStepSize() {
        fun after(step: Float) = EngineTemperature(20f).apply {
            repeat((600 / step).toInt()) { run(step, 2500f, 0.4f, 25f, 320f) }
        }.celsius
        assertEquals(after(0.25f), after(10f), 0.2f)
    }
}
