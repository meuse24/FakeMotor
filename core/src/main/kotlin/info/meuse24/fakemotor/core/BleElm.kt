package info.meuse24.fakemotor.core

import java.io.IOException
import java.util.UUID

/** Only use known serial services. Never send ELM commands to arbitrary writable characteristics. */
data class BlePort(val service: UUID, val receive: UUID, val transmit: UUID)

private fun bluetoothId(id: String): UUID = UUID.fromString("0000$id-0000-1000-8000-00805f9b34fb")

private val serialPorts = buildList {
    for ((service, rx, tx) in listOf(
        Triple("fff0", "fff1", "fff2"), Triple("ffe0", "ffe1", "ffe2"),
        Triple("18f0", "2af0", "2af1"), Triple("ff00", "ff01", "ff02"),
    )) {
        val s = bluetoothId(service)
        val a = bluetoothId(rx)
        val b = bluetoothId(tx)
        add(BlePort(s, a, b))
        add(BlePort(s, b, a))
        add(BlePort(s, a, a))
    }
    fun uart(id: Int) = UUID.fromString("6e40000$id-b5a3-f393-e0a9-e50e24dcca9e")
    add(BlePort(uart(1), uart(3), uart(2)))
}

fun findBlePort(canReceive: (UUID, UUID) -> Boolean, canTransmit: (UUID, UUID) -> Boolean) =
    serialPorts.firstOrNull { canReceive(it.service, it.receive) && canTransmit(it.service, it.transmit) }

/** The prompt may precede the Android write callback. Wait for both before issuing another command. */
class BleReply {
    private val data = StringBuilder()
    private var prompt = false
    private var written = false

    fun written() { written = true }

    fun receive(bytes: ByteArray) {
        for (byte in bytes) {
            if (prompt) break
            if (byte.toInt() == 0) continue
            if (byte.toInt() == '>'.code) {
                prompt = true
                break
            }
            if (data.length >= 1024) throw IOException("BLE: no ELM prompt")
            data.append(byte.toInt().toChar())
        }
    }

    fun result(): String? = if (prompt && written) data.toString() else null
}
