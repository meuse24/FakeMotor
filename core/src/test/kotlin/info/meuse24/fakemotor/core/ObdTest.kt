package info.meuse24.fakemotor.core

import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CancellationException

class ObdTest {
    @Test fun standardFrames() {
        assertEquals(20f, Obd.speed("010D\rSEARCHING...\r41 0D 48\r", false)!!, 0.001f)
        assertEquals(1f, Obd.pedal("415AFF")!!, 0f)
        assertNull(Obd.speed("410DFF", false))
        assertNull(Obd.speed("410D+1", false))
        assertNull(Obd.pedal("NO DATA"))
        assertNull(Obd.pedal("414980"))
    }

    @Test fun elroqSingleFrames() {
        assertEquals(25f, Obd.speed("62 F4 0D 5A", true)!!, 0.001f)
        assertNull(Obd.speed("410D5A", true))
        assertNull(Obd.speed("7F2231", true))
    }

    @Test fun retriesMissingSpeedThenRecoversWhilePedalWorks() {
        val session = ObdSession(false)
        var calls = 0
        fun poll(t: Long) = session.poll({ t }) {
            when (it.sensor) {
                ObdSensor.SPEED -> if (++calls <= 3) "NO DATA" else "410D48"
                ObdSensor.PEDAL -> "415A80"
            }
        }
        repeat(3) { poll(it.toLong()) }
        assertTrue(poll(29_000_000_000L).hasPedal(29_000_000_000L))
        assertEquals(3, calls)
        assertEquals(20f, poll(30_000_000_002L).speed!!, 0.001f)
        assertEquals(4, calls)
    }

    @Test fun elroqReadsOnlySpeedAndPedal() {
        val sent = mutableListOf<String>()
        val adapter = ObdAdapter { sent.add(it); "OK" }
        adapter.initialize()
        val requests = Obd.candidates(true)
        assertEquals(8, requests.size)
        fun checkQuery(code: String, raw: String, expected: Float, filter: String) {
            val request = requests.first { it.command == code }
            adapter.read(request)
            assertEquals(filter, sent.last { it.startsWith("ATCRA") })
            assertEquals(code, sent.last())
            assertEquals(expected, request.decode(raw)!!, 0.001f)
        }
        checkQuery("22F40D", "62F40D48", 72f, "ATCRA17FE007B")
        checkQuery("22F45A", "62F45A80", 128f, "ATCRA17FE007B")
        checkQuery("22F449", "62F44933", 51f, "ATCRA7B0")
        adapter.read(requests.first { it.bus == ObdBus.FUNCTIONAL })
        assertEquals(listOf("ATSP7", "ATCP18", "ATSHDB33F1", "ATCRA18DAF105", "22F40D"), sent.takeLast(5))
        adapter.read(requests.first { it.bus == ObdBus.CAN })
        assertEquals(listOf("ATSP6", "ATSH7DF", "ATCRA", "010D"), sent.takeLast(4))
    }

    @Test fun approvedRoutesExcludeUnselectedSensorsAndNormalizePedal() {
        val selected = Obd.select(true, Obd.candidates(true).filter {
            it.bus == ObdBus.ABSOLUTE
        })
        assertEquals(1, selected.size)
        val session = ObdSession(true, selected, 51f)
        val result = session.poll({ 100L }) {
            when (it.command) {
                "22F449" -> "62F44999"
                else -> error(it.command)
            }
        }
        assertNull(result.speed)
        assertEquals(0.5f, result.pedal!!, 0f)
    }

    @Test fun launchRequiresPedal() {
        fun rpm(pedal: Float?): Float {
            val inbox = SensorInbox()
            val chain = DriveChain(EngineProfile.all.first(), inbox)
            inbox.obd = ObdReading(pedal = pedal)
            repeat(50) { chain.step(0.01f, it * 10_000_000L, DriveSettings()) }
            return chain.drivetrain.rpm
        }
        assertEquals(rpm(null), rpm(0f), 0.001f)
        assertTrue(rpm(0.8f) > rpm(0f))
    }

    @Test fun standardPrefersRelativePedalAndCalibratesAbsoluteFallback() {
        val all = Obd.candidates(false)
        assertEquals(listOf("010D", "015A", "0149"), all.map { it.command })
        assertEquals(all.size, all.distinctBy { it.storageKey }.size)
        assertEquals(listOf("010D", "015A"), Obd.select(false, all).map { it.command })
        val session = ObdSession(false, all.filter { it.command != "015A" }, 51f)
        fun poll(t: Long, pedal: String) = session.poll({ t }) {
            when (it.command) {
                "010D" -> "410D48"
                "0149" -> pedal
                else -> error(it.command)
            }
        }
        assertEquals(0f, poll(0, "414933").pedal!!, 0f)
        val stale = poll(1_000_000_000L, "NO DATA")
        assertFalse(stale.hasPedal(1_000_000_000L))
        assertTrue(stale.hasSpeed(1_000_000_000L))
        assertEquals(0.5f, poll(2_000_000_000L, "414999").pedal!!, 0f)
    }

    @Test fun benchmarkMeasuresTimesRateAndErrors() {
        var t = 0L
        var calls = 0
        val result = ObdBenchmark.run(Obd.select(false, Obd.candidates(false)), 1_000_000_000L, { t }) {
            // Die erste Runde ist langsam und darf nicht zählen.
            t += if (calls++ < 2) 900_000_000L else if (it.sensor == ObdSensor.SPEED) 20_000_000L else 30_000_000L
            when {
                it.sensor == ObdSensor.PEDAL -> "415A80"
                calls % 4 == 3 -> "NO DATA"
                else -> "410D48"
            }
        }
        val (speed, pedal) = result.timings
        assertFalse(result.lost)
        assertEquals(1f, result.seconds, 0.001f)
        assertEquals(20, speed.count)
        assertEquals(10, speed.valid)
        assertEquals(20f, speed.meanMillis, 0.001f)
        assertEquals(30f, pedal.maxMillis, 0.001f)
        assertEquals(10f, result.rate(speed), 0.01f)
        assertEquals(20f, result.rate(pedal), 0.01f)
    }

    @Test fun benchmarkKeepsValuesOnDisconnectButPassesCancellation() {
        val requests = Obd.select(false, Obd.candidates(false))
        fun run(error: Exception): ObdBenchmark {
            var t = 0L
            var calls = 0
            return ObdBenchmark.run(requests, 1_000_000_000L, { t }) {
                t += 10_000_000L
                if (++calls == 6) throw error
                if (it.sensor == ObdSensor.SPEED) "410D48" else "415A80"
            }
        }
        val lost = run(IOException())
        assertTrue(lost.lost)
        assertEquals(listOf(2, 1), lost.timings.map { it.valid })
        val rejected = run(IllegalStateException())
        assertFalse(rejected.lost)
        assertEquals(1, rejected.timings[1].let { it.count - it.valid })
        assertThrows(CancellationException::class.java) { run(CancellationException()) }
    }

    @Test fun separateTimeoutsAndDelayedGps() {
        val inbox = SensorInbox()
        val motion = MotionEstimator()
        val t = 2_000_000_000L
        inbox.obd = ObdReading(20f, t, 0.6f, pedalTime = t - 800_000_000)
        inbox.onGps(t - 1, 15f)
        inbox.poll(t, motion)
        assertEquals(20f, motion.gpsSpeed, 0f)
        assertEquals(0.6f, motion.loadHint, 0f)
        inbox.poll(t + 300_000_000, motion)
        assertTrue(motion.loadHint.isNaN())
        inbox.onGps(t - 10, 12f)
        inbox.poll(t + 1_000_000_000, motion)
        assertEquals(20f, motion.gpsSpeed, 0f)
        inbox.onGps(t + 1_000_000_000, 16f)
        inbox.poll(t + 1_000_000_000, motion)
        assertEquals(16f, motion.gpsSpeed, 0f)
    }

    @Test fun pedalRaisesLoadAndFadesOnDisconnect() {
        val inbox = SensorInbox()
        val chain = DriveChain(EngineProfile.all.first(), inbox)
        val settings = DriveSettings()
        val start = 1_000_000_000L
        inbox.onGps(start, 15f)
        inbox.obd = ObdReading(pedal = 1f, pedalTime = start)
        repeat(70) { chain.step(0.01f, start + it * 10_000_000L, settings) }
        assertTrue(chain.drivetrain.load > 0.55f)
        inbox.obd = ObdReading()
        repeat(150) { chain.step(0.01f, start + (70 + it) * 10_000_000L, settings) }
        assertTrue(chain.drivetrain.load < 0.4f)
    }
}
