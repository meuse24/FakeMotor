package info.meuse24.fakemotor.core

import org.junit.Assert.*
import org.junit.Test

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

    @Test fun elroqProbesAndKeepsOnlyWorkingSensors() {
        val commands = mutableListOf<String>()
        val session = ObdSession(true)
        repeat(2) {
            val reading = session.poll({ 100L }) { command ->
                commands.add(command)
                if (command == "22F40D") "62F40D48" else "NO DATA"
            }
            assertEquals(20f, reading.speed!!, 0.001f)
            assertFalse(reading.hasLoad(100L))
        }
        assertEquals(listOf("22F40D", "22F45A", "22F4CD", "22F40D"), commands)
    }

    @Test fun motorAUsesSupportFlagAndSignedValues() {
        assertEquals(-100, ObdSensor.TORQUE.decode("013\r0:41CD01FF9C00\r1:00000000000000", false))
        assertEquals(400, ObdSensor.TORQUE.decode("62 F4 CD 01 01 90", true))
        assertEquals(3000, ObdSensor.RPM.decode("41CC010BB8", false))
        assertNull(ObdSensor.TORQUE.decode("41CD020190", false))
        assertNull(ObdSensor.TORQUE.decode("41CD01FF", false))
        assertNull(ObdSensor.TORQUE.decode("7F0112", false))
    }

    @Test fun standardSessionRecoversAfterTemporaryMiss() {
        val session = ObdSession(false)
        val replies = mutableMapOf("010D" to "410D48", "015A" to "415AFF", "01CD" to "41CD0100C8")
        fun poll(t: Long) = session.poll({ t }) { replies.getValue(it) }
        assertEquals(200, poll(0).torqueNm)
        replies["01CD"] = "NO DATA"
        val stale = poll(1_000_000_000L)
        assertFalse(stale.hasTorque(1_000_000_000L))
        assertTrue(stale.hasPedal(1_000_000_000L))
        replies["01CD"] = "41CD01FF9C"
        assertEquals(-100, poll(2_000_000_000L).torqueNm)
    }

    @Test fun separateTimeoutsAndDelayedGps() {
        val inbox = SensorInbox()
        val motion = MotionEstimator()
        val t = 2_000_000_000L
        inbox.obd = ObdReading(20f, t, 0.6f, loadTime = t - 800_000_000)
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

    @Test fun freshTorqueTakesPriorityAndExpiresIndependently() {
        val motion = MotionEstimator()
        val reading = ObdReading(pedal = 1f, loadTime = 500_000_000, torqueNm = 200, torqueTime = 0)
        motion.onVehicleLoad(reading, 500_000_000)
        assertEquals(0.5f, motion.loadHint, 0f)
        motion.onVehicleLoad(reading.copy(torqueNm = -40), 500_000_000)
        assertEquals(0f, motion.loadHint, 0f)
        motion.onVehicleLoad(reading, 1_000_000_000)
        assertEquals(1f, motion.loadHint, 0f)
    }

    @Test fun pedalRaisesLoadAndFadesOnDisconnect() {
        val inbox = SensorInbox()
        val chain = DriveChain(EngineProfile.all.first(), inbox)
        val settings = DriveSettings()
        val start = 1_000_000_000L
        inbox.onGps(start, 15f)
        inbox.obd = ObdReading(pedal = 1f, loadTime = start)
        repeat(70) { chain.step(0.01f, start + it * 10_000_000L, settings) }
        assertTrue(chain.drivetrain.load > 0.55f)
        inbox.obd = ObdReading()
        repeat(150) { chain.step(0.01f, start + (70 + it) * 10_000_000L, settings) }
        assertTrue(chain.drivetrain.load < 0.4f)
    }
}
