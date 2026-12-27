package info.meuse24.fakemotor.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrakingTest {
    /** Bremsweg in m und Zeit in s aus 100 km/h. */
    private fun stop(profile: EngineProfile, brake: Float): Pair<Float, Float> {
        val car = VirtualCar(profile.vehicle)
        while (car.speed < 100f / 3.6f) car.step(0.01f, 1f, 0f, 0f)
        var distance = 0f
        var seconds = 0f
        while (car.speed > 0f) {
            car.step(0.01f, 0f, brake, 0f)
            distance += car.speed * 0.01f
            seconds += 0.01f
        }
        return distance to seconds
    }

    @Test
    fun fullBrakingStopsLikeRealCars() {
        for (profile in EngineProfile.all) {
            val (distance, seconds) = stop(profile, 1f)
            val (half, _) = stop(profile, 0.5f)
            println("${profile.id}: 100-0 in %.1f m, %.1f s; halbes Pedal %.1f m".format(distance, seconds, half))
            assertTrue("${profile.id}: $distance m", distance in 32f..52f)
            assertTrue("${profile.id}: halb $half m", half > 1.6f * distance)
            assertEquals("oberer Pedalrand", distance, stop(profile, 0.92f).first, 0.01f)
        }
    }

    @Test
    fun pedalForDecelerationIsExact() {
        val car = VirtualCar(EngineProfile.ClassicV8.vehicle)
        for (wanted in listOf(0.1f, 1f, 3f, 6f, 8.5f)) {
            val rolling = car.accelerationFor(0f, 0f)
            assertEquals(wanted, rolling - car.accelerationFor(0f, car.brakeFor(wanted)), 0.01f)
        }
    }

    @Test
    fun tyresOnlySlipNearTheLimit() {
        val car = VirtualCar(EngineProfile.ClassicV8.vehicle)
        repeat(500) { car.step(0.01f, 1f, 0f, 0f) }
        car.step(0.01f, 0f, 0.6f, 0f)
        assertEquals(0f, car.tyreSlip, 0f)
        car.step(0.01f, 0f, 1f, 0f)
        assertEquals(1f, car.tyreSlip, 0.001f)
        repeat(1000) { car.step(0.01f, 0f, 1f, 0f) }
        assertEquals("im Stand still", 0f, car.tyreSlip, 0f)
        for (scenario in Scenario.entries) {
            val simulation = DriveSimulation(EngineProfile.DieselPickup, scenario)
            repeat((scenario.seconds * 100).toInt()) {
                simulation.step(0f, 0f)
                assertEquals("$scenario", 0f, simulation.car.tyreSlip, 0f)
            }
        }
    }

    @Test
    fun squealIsAudibleCleanAndEnds() {
        val rate = 48_000
        val silence = FloatArray(rate)
        val tyres = TyreSqueal(rate)
        val engine = FloatArray(rate) { 0.9f * sin(2f * PI.toFloat() * 100f * it / rate) }
        val untouched = engine.copyOf()
        tyres.mix(engine, 0, rate, 0f, 20f, 1f)
        assertArrayEquals("ohne Schlupf unverändert", untouched, engine, 0f)

        for (start in 0 until rate step 64) tyres.mix(silence, start, minOf(64, rate - start), 1f, 25f, 1f)
        val rms = sqrt(silence.drop(rate / 4).map { it * it }.average())
        println("Quietschen: Effektivwert %.3f, Spitze %.3f".format(rms, silence.maxOf { abs(it) }))
        assertTrue("$rms", rms in 0.08..0.25)
        assertTrue(silence.all { it.isFinite() && abs(it) < 0.9f })
        assertTrue("kein Knacken am Anfang", (1 until 480).all { abs(silence[it] - silence[it - 1]) < 0.05f })

        for (start in 0 until rate step 64) tyres.mix(engine, start, minOf(64, rate - start), 1f, 25f, 1f)
        assertTrue(engine.all { abs(it) <= 1f })
        val after = FloatArray(rate)
        for (start in 0 until rate step 64) tyres.mix(after, start, minOf(64, rate - start), 0f, 0f, 1f)
        assertTrue("klingt aus", after.drop(rate / 2).all { it == 0f })
    }
}
