package info.meuse24.fakemotor.core

import org.junit.Assert.*
import org.junit.Test

class ObdTrialTest {
    private val speed = Obd.testRequests(true).first()
    private val pedal = Obd.testRequests(true).last()
    private fun trial(raw: Float = 37f, top: Float = raw, time: Float = 80f, valid: Int = 10, lost: Boolean = false): ObdTrial {
        val results = listOf(ObdResult(speed, 0f, 0, ""), ObdResult(pedal, raw, 0, ""))
        val timings = listOf(
            ObdTiming(speed, 10, 10, time, time, lowest = 0f, highest = 0f),
            ObdTiming(pedal, 10, valid, time, time, lowest = raw, highest = top),
        )
        return ObdTrial(true, results, ObdBenchmark(timings, 10f, lost))
    }

    @Test fun acceptsStableOffsetsAndRejectsPressedOrMovingPedal() {
        assertEquals(listOf(speed, pedal), trial().accepted)
        assertEquals(37f, trial().zero)
        assertEquals(listOf(speed), trial(raw = 150f).accepted)
        assertEquals(listOf(speed), trial(top = 44f).accepted)
        assertEquals(listOf(speed), trial(valid = 8).accepted)
        assertEquals(0f, trial(valid = 8).zero)
        assertFalse(ObdResult(speed, 1f, 0, "").plausibleAtRest())
        assertFalse(ObdResult(Obd.testRequests(false)[1], 13f, 0, "").plausibleAtRest())
    }

    @Test fun rejectsLostSlowAndMissingMeasurements() {
        assertTrue(trial(lost = true).accepted.isEmpty())
        assertTrue(trial(time = 413f).accepted.isEmpty())
        assertTrue(trial().copy(benchmark = null).accepted.isEmpty())
        assertTrue(trial().betterThan(trial(time = 150f)))
        assertTrue(trial().betterThan(trial(time = 10f, valid = 1)))
    }

    @Test fun readsTypeAndYearWithoutRetainingSerialNumber() {
        assertEquals(VehicleType("WVW", "E1", 2024, false), vehicleType("WVWZZZE10RA123456"))
        assertEquals(VehicleType("VSS", "K1", 2023, false), vehicleType("VSSZZZK10PA123456"))
        assertFalse(vehicleType("WAUNH9NY0VA123456")!!.likelyElroq)
    }
}
