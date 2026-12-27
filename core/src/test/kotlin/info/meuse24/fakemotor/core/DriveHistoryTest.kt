package info.meuse24.fakemotor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveHistoryTest {
    private val history = DriveHistory()

    /** Ruft wie die Oberfläche 60-mal pro Sekunde auf; das Tempo entspricht der Zeit. */
    private fun record(from: Float, to: Float) {
        for (frame in (from * 60).toInt() until (to * 60).toInt()) {
            val time = frame / 60f
            history.add((time * 1e9).toLong(), DriveReadout(speed = time), rpm = 1000f, load = 0.5f)
        }
    }

    @Test
    fun keepsLastThirtySecondsInOrder() {
        record(0f, 100f)
        val samples = history.samples
        assertTrue("${samples.size} Werte", samples.size in 280..320)
        assertEquals(30f, samples.last().seconds - samples.first().seconds, 0.2f)
        assertEquals(100f, samples.last().drive.speed, 0.2f)
        assertTrue(samples.zipWithNext().all { (a, b) -> b.seconds > a.seconds })
    }

    @Test
    fun staysAfterDriveAndStartsFreshWithNextOne() {
        record(0f, 5f)
        val finished = history.samples
        history.add(6_000_000_000, null, 0f, 0f)
        assertEquals(finished, history.samples)
        record(20f, 21f)
        assertEquals(0f, history.samples.first().seconds, 0f)
        assertEquals(20f, history.samples.first().drive.speed, 0.01f)
    }
}
