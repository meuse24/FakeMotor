package info.meuse24.fakemotor.core

/** ReadDataByIdentifier only. Candidate labels from OBDb ID.4, Tiguan and spot2000 MEB.
 * A matching reply confirms the DID, not its meaning or scaling on this vehicle.
 */
enum class MebSignal(val bus: ObdBus, val command: String, private val bytes: Int = 2) {
    TORQUE(ObdBus.DRIVE, "22033B"),
    RPM(ObdBus.DRIVE, "223DF8"),
    STEERING(ObdBus.DRIVE, "220346"),
    VOLTAGE(ObdBus.MEB, "221E3B"),
    CURRENT(ObdBus.MEB, "221E3D", 4);

    fun raw(reply: String): Long? {
        val prefix = "62" + command.drop(2)
        val lines = reply.lineSequence().map { it.replace(" ", "").uppercase() }.toList()
        return (lines + listOfNotNull(lines.isoPayload())).firstOrNull {
            // The Elroq announces 008 for 1E3D, i.e. 5 payload bytes instead of 4.
            // Keep the entire field as raw data, without interpreting the extra byte.
            it.startsWith(prefix) && it.isHex() &&
                (it.length == prefix.length + bytes * 2 || (this == CURRENT && it.length == 16))
        }?.drop(prefix.length)?.toLong(16)
    }

    fun matches(reply: String) = raw(reply) != null
}

internal fun String.isHex() = length % 2 == 0 && all { it in '0'..'9' || it in 'A'..'F' }

// ELM ISO-TP: total byte count, then numbered rows of 6, 7, ... bytes.
internal fun List<String>.isoPayload(): String? {
    val start = indexOfFirst { it.startsWith("0:") }
    if (start < 1) return null
    val size = this[start - 1].takeIf { it.length == 3 }?.toIntOrNull(16) ?: return null
    if (size !in 8..512) return null
    val payload = StringBuilder()
    for ((i, row) in drop(start).withIndex()) {
        val index = (i % 16).toString(16).uppercase() + ":"
        if (!row.startsWith(index)) return null
        val data = row.drop(2)
        val capacity = if (i == 0) 12 else 14
        if (data.length !in minOf(size * 2 - payload.length, capacity)..capacity || !data.isHex()) return null
        payload.append(data)
        if (payload.length >= size * 2) return payload.substring(0, size * 2)
    }
    return null
}
