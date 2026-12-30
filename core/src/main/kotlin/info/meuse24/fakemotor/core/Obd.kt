package info.meuse24.fakemotor.core

/** Unabhängige Zeitstempel: Ein intakter Kanal darf den anderen nicht frisch halten. */
data class ObdReading(
    val speed: Float? = null,
    val speedTime: Long = 0,
    val pedal: Float? = null,
    val loadTime: Long = 0,
    val torqueNm: Int? = null,
    val torqueTime: Long = 0,
) {
    fun hasSpeed(now: Long) = speed != null && now - speedTime in 0L..900_000_000L
    fun hasLoad(now: Long) = hasTorque(now) || hasPedal(now)
    fun hasTorque(now: Long) = torqueNm != null && now - torqueTime in 0L..900_000_000L
    fun hasPedal(now: Long) = pedal != null && now - loadTime in 0L..900_000_000L
}

enum class ObdSensor(val pid: String) {
    SPEED("0D"), PEDAL("5A"), TORQUE("CD"), RPM("CC");

    fun command(elroq: Boolean) = (if (elroq) "22F4" else "01") + pid

    fun decode(reply: String, elroq: Boolean): Int? {
        val prefix = (if (elroq) "62F4" else "41") + pid
        for (line in reply.lineSequence()) {
            // Der ELM327 nummeriert mehrzeilige Antworten. Motor A steht komplett in Zeile 0.
            val data = line.replace(" ", "").uppercase().removePrefix("0:")
            if (!data.startsWith(prefix)) continue
            val hex = data.substring(prefix.length)
            if (hex.length % 2 != 0 || hex.any { it !in '0'..'9' && it !in 'A'..'F' }) continue
            if (this == SPEED || this == PEDAL) {
                if (hex.length == 2) return hex.toInt(16).takeUnless { this == SPEED && it == 255 }
            } else if (hex.length >= 6 && hex.substring(0, 2).toInt(16) and 1 != 0) {
                return hex.substring(2, 6).toInt(16).toShort().toInt()
            }
        }
        return null
    }
}

/** Pro Verbindung nur gültig beantwortete Abfragen wiederholen. Drehzahl dient nur der Diagnose. */
class ObdSession(private val elroq: Boolean) {
    private val active = mutableSetOf(ObdSensor.SPEED, ObdSensor.PEDAL, ObdSensor.TORQUE)
    private var reading = ObdReading()

    fun poll(now: () -> Long, query: (String) -> String): ObdReading {
        val iterator = active.iterator()
        while (iterator.hasNext()) {
            val sensor = iterator.next()
            val value = sensor.decode(query(sensor.command(elroq)), elroq)
            if (value == null) {
                if (sensor !in confirmed) iterator.remove()
                continue
            }
            confirmed.add(sensor)
            reading = when (sensor) {
                ObdSensor.SPEED -> reading.copy(speed = value / 3.6f, speedTime = now())
                ObdSensor.PEDAL -> reading.copy(pedal = value / 255f, loadTime = now())
                ObdSensor.TORQUE -> reading.copy(torqueNm = value, torqueTime = now())
                ObdSensor.RPM -> error("Diagnostics only")
            }
        }
        return reading
    }

    private val confirmed = mutableSetOf<ObdSensor>()
}

object Obd {
    fun initialize(elroq: Boolean, send: (String) -> String) {
        send("ATZ")
        val protocol = if (elroq) listOf("ATSP7", "ATCP17", "ATSHFC007B", "ATCRA17FE007B")
            else listOf("ATSP0")
        for (command in listOf("ATE0", "ATL0", "ATH0", "ATS0") + protocol) {
            check(send(command).lineSequence().any { it.trim() == "OK" })
        }
    }

    fun speed(reply: String, elroq: Boolean) = ObdSensor.SPEED.decode(reply, elroq)?.div(3.6f)
    fun pedal(reply: String) = ObdSensor.PEDAL.decode(reply, false)?.div(255f)
}
