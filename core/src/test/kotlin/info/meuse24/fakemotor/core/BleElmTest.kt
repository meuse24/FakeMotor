package info.meuse24.fakemotor.core

import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class BleElmTest {
    @Test fun matchingUsesOneServiceAndChecksDirection() {
        for ((service, rx, tx) in listOf(
            Triple("fff0", "fff1", "fff2"), Triple("ffe0", "ffe1", "ffe1"),
            Triple("18f0", "2af0", "2af1"), Triple("fff0", "fff2", "fff1"),
        )) {
            val port = findBlePort(
                { s, c -> s.toString().startsWith("0000$service") && c.toString().startsWith("0000$rx") },
                { s, c -> s.toString().startsWith("0000$service") && c.toString().startsWith("0000$tx") },
            )
            assertNotNull(port)
        }
        assertNull(findBlePort({ s, _ -> s.toString().startsWith("0000fff0") },
            { s, _ -> s.toString().startsWith("0000ffe0") }))
        assertNull(findBlePort({ _, _ -> true }, { _, _ -> false }))
    }

    @Test fun fragmentedResponseBeforeWriteCallback() {
        val reply = BleReply()
        reply.receive("62F4".toByteArray())
        reply.receive(byteArrayOf(0))
        reply.receive("0D32\r>\r".toByteArray())
        assertNull(reply.result())
        reply.written()
        assertEquals("62F40D32\r", reply.result())
        assertEquals(50f, Obd.testRequests(true).first().decode(reply.result()!!))
    }

    @Test fun normalWriteThenMultipleFrames() {
        val reply = BleReply()
        reply.written()
        reply.receive("0:621E3D\r".toByteArray())
        assertNull(reply.result())
        reply.receive("1:1234\r>".toByteArray())
        assertEquals("0:621E3D\r1:1234\r", reply.result())
    }

    @Test(expected = IOException::class)
    fun missingPromptHasBoundedStorage() {
        BleReply().receive("A".repeat(1025).toByteArray())
    }
}
