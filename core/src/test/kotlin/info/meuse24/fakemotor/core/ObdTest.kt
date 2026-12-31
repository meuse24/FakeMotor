package info.meuse24.fakemotor.core

import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CancellationException

class ObdTest {
    @Test fun vehicleIdentificationReadsFramesWithoutLoggingIdentifiers() {
        val log = ObdLog { 0L }
        val vin = "TMBNH9NY0VA123456"
        val hex = vin.map { it.code.toString(16) }.joinToString("")
        fun frame(prefix: String): String {
            val data = prefix + hex
            return "014\r0:${data.take(12)}\r1:${data.substring(12, 26)}\r2:${data.drop(26)}\r"
        }
        val adapter = ObdAdapter { command ->
            log.trace(command) {
                when (command) {
                    "0902" -> frame("490201")
                    "22F802" -> "7F2231"
                    "22F190" -> frame("62F190")
                    "22F197" -> "62F197" + hex
                    "22F187" -> "62F187314142"
                    "22F189" -> "62F18930313233"
                    else -> "OK"
                }
            }
        }
        val car = adapter.identify(true)
        assertEquals(VehicleType("TMB", "NY", 2027, true), car.type)
        assertEquals("1AB", car.part)
        assertEquals("0123", car.software)
        assertNull(car.system)
        assertEquals(car.type, adapter.identify(false).type)
        assertTrue(log.lines().none { "544D42" in it || "123456" in it || "30313233" in it })
        assertNull(Identification.VIN.decode(frame("62F190").substringBefore("2:")))
        assertEquals(vin, Identification.MEB.decode("62F80201" + hex))
        assertFalse(vehicleType("TMBGE7NY0SA123456")!!.likelyElroq)
        assertNull(vehicleType("TMBNH9NY"))
        assertNull(ObdAdapter { "NO DATA" }.identify(true).type)
    }

    @Test fun focusedChecksAndPhysicalFlowControl() {
        assertEquals(listOf("22F40D", "22F449"), Obd.testRequests(true).map { it.command })
        assertEquals(Obd.candidates(false), Obd.testRequests(false))
        val sent = mutableListOf<String>()
        val adapter = ObdAdapter { sent.add(it); "OK" }
        MebSignal.entries.forEach { adapter.probe(it) }
        assertEquals(listOf("22033B1", "223DF81", "2203461", "221E3B1", "221E3D"), sent.filter { it.startsWith("22") })
        assertEquals(listOf("ATFCSH17FC007B", "ATFCSD300000", "ATFCSM1", "221E3D", "ATFCSM0"), sent.takeLast(5))
        assertTrue(MebSignal.TORQUE.matches("7F2278\r62 03 3b 00 00\r"))
        for (invalid in listOf("7F2231", "NO DATA", "6215D10000", "62033B00", "62033B-100")) {
            assertFalse(MebSignal.TORQUE.matches(invalid))
        }
        val truncated = "008\r0:621E3D000247\r"
        assertFalse(MebSignal.CURRENT.matches(truncated))
        assertFalse(MebSignal.CURRENT.matches(truncated + "2:1234"))
        assertFalse(MebSignal.CURRENT.matches(truncated + "1:12"))
        assertEquals(0x0002471234L, MebSignal.CURRENT.raw(truncated + "1:1234"))
        assertTrue(MebSignal.CURRENT.matches("621E3D000249F0"))
    }

    @Test fun captureKeepsRawValuesAndProtectsPrimaryQueries() {
        var time = 1L
        val rows = mutableListOf<ObdSample>()
        val capture = ObdCapture({ time }, rows::add)
        val session = ObdSession(true, Obd.testRequests(true), pedalZero = 37f, pedalFull = 201f)
        val reading = session.poll({ time }) { request ->
            capture.primary(request, 37f, 201f) {
                time += 100_000_000L
                if (request.sensor == ObdSensor.SPEED) "62F40D32" else "62F44977"
            }
        }
        assertEquals(listOf(50f, 50f), rows.map { it.value })
        assertEquals(0.5f, reading.pedal!!, 0f)
        capture.extra(1, reading) { "62033BFFF6" }
        assertEquals(-10f, rows.last().value!!, 0f)
        capture.extra(1, reading) { throw AssertionError("extra too soon") }
        time += 1_000_000_000L
        capture.extra(time, reading) { throw AssertionError("stale primary") }
        capture.extra(time, reading.copy(speedTime = time, pedalTime = time)) { "623DF8FFFE" }
        assertNull(rows.last().value)
        // An old RPM reply must never be treated as a valid torque sample.
        assertEquals("22033B", rows.last().command)
        assertNull(rows.last().raw)
        assertEquals(65534L, MebSignal.RPM.raw("623DF8FFFE"))
    }

    @Test fun recordingOnlyAddsTorqueAndSameAddressPedalWithIndependentBackoff() {
        var time = 0L
        val rows = mutableListOf<ObdSample>()
        val capture = ObdCapture({ time }, rows::add)
        var pedals = 0
        fun tick(ms: Long, cost: Long = 30, reply: String = "62033BFFFA") {
            time = ms * 1_000_000L
            capture.extra(time, ObdReading(1f, time, 0f, time), { pedals++ }) {
                assertEquals(MebSignal.TORQUE, it)
                time += cost * 1_000_000L
                reply
            }
        }
        tick(0)
        tick(250)
        assertEquals(1, pedals)
        tick(500, 302)
        tick(5700)
        assertEquals(2, rows.size)
        tick(5900)
        tick(6500, reply = "NO DATA")
        tick(21000)
        assertEquals(4, rows.size)
        tick(22000)
        assertEquals(5, rows.size)
        assertEquals(-6f, rows.last().value!!, 0f)
        assertTrue(rows.all { it.command == "22033B" })
    }

    @Test fun repeatedPedalLeavesSpeedAgeAndCalibrationIntact() {
        val session = ObdSession(true, Obd.testRequests(true), 37f, 201f)
        session.poll({ 1L }) { if (it.sensor == ObdSensor.SPEED) "62F40D32" else "62F44925" }
        val updates = mutableListOf<ObdReading>()
        session.refreshPedal({ 50_000_001L }, updates::add) {
            assertEquals("22F449", it.command)
            "62F44977"
        }
        assertEquals(1L, updates.single().speedTime)
        assertEquals(50_000_001L, updates.single().pedalTime)
        assertEquals(0.5f, updates.single().pedal!!, 0f)
        session.refreshPedal({ 60_000_001L }, updates::add) { "NO DATA" }
        assertEquals(1, updates.size)
    }

    @Test fun phoneRemainsAvailableAcrossTunnelDropoutAndReconnection() {
        val inbox = SensorInbox()
        val motion = MotionEstimator()
        val t = 10_000_000_000L
        inbox.onGps(t, 12f)
        inbox.poll(t, motion)
        assertEquals(12f, motion.gpsSpeed, 0f)
        assertTrue(motion.loadHint.isNaN())
        // One minute without GPS but with fresh vehicle speed and pedal.
        for (i in 1..150) {
            val now = t + i * 400_000_000L
            inbox.obd = ObdReading(18f, now, 0.4f, now)
            inbox.poll(now, motion)
            motion.advance(now)
            assertEquals(18f, motion.gpsSpeed, 0f)
            assertEquals(0.4f, motion.loadHint, 0f)
        }
        val exit = t + 60_000_000_000L
        inbox.onGps(exit + 100_000_000L, 17f)
        inbox.poll(exit + 200_000_000L, motion)
        assertEquals(18f, motion.gpsSpeed, 0f)
        inbox.obd = ObdReading()
        inbox.poll(exit + 300_000_000L, motion)
        assertEquals(17f, motion.gpsSpeed, 0f)
        assertTrue(motion.loadHint.isNaN())
        inbox.obd = ObdReading(16f, exit + 400_000_000L, 0.2f, exit + 400_000_000L)
        inbox.poll(exit + 400_000_000L, motion)
        assertEquals(16f, motion.gpsSpeed, 0f)
        assertEquals(0.2f, motion.loadHint, 0f)
        inbox.onGps(exit + 600_000_000L, 15f)
        inbox.poll(exit + 700_000_000L, motion)
        inbox.obd = inbox.obd.copy(pedalTime = exit + 1_400_000_000L)
        inbox.poll(exit + 1_400_000_000L, motion)
        assertEquals(15f, motion.gpsSpeed, 0f)
        assertEquals(0.2f, motion.loadHint, 0f)
    }

    @Test fun speedIsPublishedBeforePedalQuery() {
        val session = ObdSession(true, Obd.testRequests(true))
        val updates = mutableListOf<ObdReading>()
        session.poll({ 1L }, updates::add) {
            if (it.sensor == ObdSensor.SPEED) "62F40D48" else {
                assertEquals(20f, updates.single().speed!!, 0.001f)
                assertNull(updates.single().pedal)
                "62F44925"
            }
        }
        assertNotNull(updates.last().pedal)
        assertEquals(2, updates.size)
    }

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
            assertEquals(code + "1", sent.last())
            assertEquals(expected, request.decode(raw)!!, 0.001f)
        }
        checkQuery("22F40D", "62F40D48", 72f, "ATCRA17FE007B")
        checkQuery("22F45A", "62F45A80", 128f, "ATCRA17FE007B")
        checkQuery("22F449", "62F44933", 51f, "ATCRA7B0")
        adapter.read(requests.first { it.bus == ObdBus.FUNCTIONAL })
        assertEquals(listOf("ATTP7", "ATCP18", "ATSHDB33F1", "ATCRA18DAF105", "22F40D1"), sent.takeLast(5))
        adapter.read(requests.first { it.bus == ObdBus.CAN })
        assertEquals(listOf("ATTP6", "ATSH7DF", "ATCRA", "010D"), sent.takeLast(4))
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

    @Test fun fallsBackWhenAdapterRejectsNewerCommands() {
        val sent = mutableListOf<String>()
        val adapter = ObdAdapter {
            sent.add(it)
            if (it.startsWith("ATTP") || it.startsWith("ATST") || it == "ATCRA") "?" else "OK"
        }
        adapter.initialize()
        sent.clear()
        val all = Obd.candidates(true)
        adapter.read(all.first { it.bus == ObdBus.CAN })
        assertEquals(listOf("ATTP6", "ATSP6", "ATSH7DF", "ATCRA", "ATAR", "010D"), sent)
        sent.clear()
        adapter.read(all.first { it.bus == ObdBus.MEB })
        assertEquals("ATSP7", sent.first())
    }

    @Test fun fallsBackWhenAdapterRejectsReplyCount() {
        val sent = mutableListOf<String>()
        val adapter = ObdAdapter {
            sent.add(it)
            when (it) { "22F40D1" -> "?\r"; "22F40D" -> "62F40D00\r"; else -> "OK" }
        }
        val request = Obd.candidates(true).first()
        assertEquals(0f, request.decode(adapter.read(request))!!, 0f)
        adapter.read(request)
        assertEquals(listOf("22F40D1", "22F40D", "22F40D"), sent.takeLast(3))
    }

    @Test fun calibratedPedalReachesFullThrottle() {
        val pedal = Obd.candidates(true).filter { it.bus == ObdBus.ABSOLUTE }
        fun share(raw: String, full: Float) = ObdSession(true, pedal, 37f, full).poll({ 0L }) { "62F449$raw" }.pedal!!
        assertEquals(0.839f, share("DC", 255f), 0.001f)
        assertEquals(1f, share("DC", 220f), 0f)
        assertEquals(1f, share("FF", 220f), 0f)
        assertEquals(0f, share("25", 220f), 0f)
        assertEquals(0.5f, Obd.pedalShare(128.5f, 37f, 220f), 0.001f)
        // Ein unbrauchbarer Abgleich gilt als nicht vorhanden.
        assertEquals(0.839f, share("DC", 40f), 0.001f)
        assertEquals(220f, Obd.pedalFull(listOf(37f, 220f, 254f, 220f, 90f), 37f)!!, 0f)
        assertNull(Obd.pedalFull(listOf(37f, 60f, 60f), 37f))
        assertNull(Obd.pedalFull(emptyList(), 37f))
    }

    private fun result(request: ObdRequest, raw: String) = ObdResult(request, request.decode(raw), 10, raw)

    @Test fun findingsNameTheFailedStep() {
        fun at(stage: ObdStage) = ObdLog { 0 }.also { it.stage = stage }.findings(emptyList(), null)
        assertEquals(listOf(ObdFinding.NO_PERMISSION), at(ObdStage.PERMISSION))
        assertEquals(listOf(ObdFinding.CONNECT_FAILED), at(ObdStage.CONNECT))
        assertEquals(listOf(ObdFinding.ADAPTER_SILENT), at(ObdStage.INIT))
        assertEquals(listOf(ObdFinding.CONNECTION_LOST), at(ObdStage.QUERIES))
        val cancelled = ObdLog { 0 }.also { it.stage = ObdStage.CONNECT; it.cancelled = true }
        assertEquals(listOf(ObdFinding.CANCELLED), cancelled.findings(emptyList(), null))
    }

    @Test fun findingsJudgeReplies() {
        val log = ObdLog { 0 }.also { it.stage = ObdStage.DONE }
        val all = Obd.candidates(true)
        assertEquals(listOf(ObdFinding.NO_VEHICLE), log.findings(all.map { result(it, "NO DATA") }, null))
        assertEquals(listOf(ObdFinding.REFUSED), log.findings(all.map { result(it, "7F2231") }, null))
        val mixed = all.map {
            result(it, when {
                it.bus == ObdBus.MEB && it.sensor == ObdSensor.SPEED -> "62F40D00"
                it.bus == ObdBus.ABSOLUTE -> "62F44926"
                else -> "NO DATA"
            })
        }
        log.note("ATRV", "11.2V")
        assertEquals(
            listOf(ObdFinding.SPEED_OK, ObdFinding.PEDAL_OK, ObdFinding.MIXED_BUS, ObdFinding.LOW_VOLTAGE),
            log.findings(mixed, null),
        )
        val moving = listOf(result(all.first(), "62F40D05"))
        assertTrue(ObdFinding.SPEED_NOT_ZERO in log.findings(moving, null))
        assertTrue(ObdFinding.PEDAL_MISSING in log.findings(moving, null))
        assertEquals("7F2231 (requestOutOfRange)", Obd.explain("7F2231"))
    }

    @Test fun logKeepsRepliesAndErrors() {
        var t = 0L
        val log = ObdLog { t }
        assertEquals("a\rb", log.trace("ATI") { t += 5; "a\rb" })
        assertThrows(IOException::class.java) { log.trace("010D") { throw IOException("closed") } }
        log.muted = true
        log.trace("010D") { "410D00" }
        assertEquals(2, log.lines().size)
        assertTrue(log.lines()[0].contains("a | b"))
        assertTrue(log.lines()[1].contains("closed"))
    }

    @Test fun benchmarkCollectsSpreadAndErrorReplies() {
        var t = 0L
        var calls = 0
        val request = Obd.candidates(false).take(1)
        val timing = ObdBenchmark.run(request, 100_000_000L, { t }) {
            t += 10_000_000L
            if (++calls % 2 == 0) "NO DATA\r" else "410D05"
        }.timings.single()
        assertEquals(10f, timing.medianMillis, 0.001f)
        assertEquals(mapOf("NO DATA" to 5), timing.errors)
        assertEquals(5f, timing.highest!!, 0f)
    }
}
