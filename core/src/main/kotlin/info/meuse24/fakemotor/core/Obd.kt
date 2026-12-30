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

    fun decode(reply: String, elroq: Boolean): Int? =
        ObdRequest(this, if (elroq) ObdBus.MEB else ObdBus.AUTO).decode(reply)?.toInt()
}

/** Ausschließlich feste Leseabfragen. AUTO ist für das generische Profil reserviert. */
enum class ObdBus(val header: String, val response: String) {
    AUTO("AUTO", ""), CAN("7DF", ""), MEB("17FC007B", "17FE007B"),
    REAR("17FC0076", "17FE0076"), ABSOLUTE("746", "7B0"), FUNCTIONAL("18DB33F1", "18DAF105")
}

data class ObdRequest(val sensor: ObdSensor, val bus: ObdBus) {
    val command = when (bus) {
        ObdBus.AUTO, ObdBus.CAN -> "01" + sensor.pid
        ObdBus.REAR -> if (sensor == ObdSensor.TORQUE) "22033B" else "223DF8"
        ObdBus.ABSOLUTE -> "22F449"
        else -> "22F4" + sensor.pid
    }

    fun decode(reply: String): Float? {
        val prefix = (if (command.startsWith("01")) "41" else "62") + command.drop(2)
        for (line in reply.lineSequence()) {
            // Der ELM327 nummeriert mehrzeilige Antworten. Motor A steht komplett in Zeile 0.
            val data = line.replace(" ", "").uppercase().removePrefix("0:")
            if (!data.startsWith(prefix)) continue
            val hex = data.substring(prefix.length)
            if (hex.length % 2 != 0 || hex.any { it !in '0'..'9' && it !in 'A'..'F' }) continue
            if (sensor == ObdSensor.SPEED || sensor == ObdSensor.PEDAL) {
                if (hex.length == 2) return hex.toInt(16).takeUnless { sensor == ObdSensor.SPEED && it == 255 }?.toFloat()
            } else if (bus == ObdBus.REAR) {
                if (hex.length == 4) return hex.toInt(16).toShort() / (if (sensor == ObdSensor.RPM) 2f else 1f)
            } else if (hex.length >= 6 && hex.substring(0, 2).toInt(16) and 1 != 0) {
                return hex.substring(2, 6).toInt(16).toShort().toFloat()
            }
        }
        return null
    }
}

object Obd {
    fun candidates(elroq: Boolean): List<ObdRequest> {
        if (!elroq) return ObdSensor.entries.map { ObdRequest(it, ObdBus.AUTO) }
        return buildList {
            add(ObdRequest(ObdSensor.TORQUE, ObdBus.REAR))
            add(ObdRequest(ObdSensor.RPM, ObdBus.REAR))
            for (bus in listOf(ObdBus.MEB, ObdBus.FUNCTIONAL, ObdBus.CAN)) {
                ObdSensor.entries.forEach { add(ObdRequest(it, bus)) }
            }
            add(ObdRequest(ObdSensor.PEDAL, ObdBus.ABSOLUTE))
        }
    }

    fun select(elroq: Boolean, working: Collection<ObdRequest>): List<ObdRequest> =
        candidates(elroq).filter { it in working }.distinctBy { it.sensor }

    fun speed(reply: String, elroq: Boolean) = ObdSensor.SPEED.decode(reply, elroq)?.div(3.6f)
    fun pedal(reply: String) = ObdSensor.PEDAL.decode(reply, false)?.div(255f)
}

class ObdAdapter(private val send: (String) -> String) {
    private var current: ObdBus? = null

    private fun configure(command: String) {
        check(send(command).lineSequence().any { it.trim() == "OK" }) { command }
    }

    fun initialize() {
        send("ATZ")
        current = null
        listOf("ATE0", "ATL0", "ATH0", "ATS0").forEach(::configure)
    }

    fun read(request: ObdRequest): String {
        val bus = request.bus
        if (current != bus) {
            val previous = current
            current = null
            if (bus == ObdBus.AUTO) configure("ATSP0") else {
                val extended = bus.header.length == 8
                if (previous == null || previous.header.length != bus.header.length) {
                    configure(if (extended) "ATSP7" else "ATSP6")
                }
                if (extended) configure("ATCP" + bus.header.take(2))
                configure("ATSH" + bus.header.takeLast(6))
                configure("ATCRA" + bus.response)
            }
            current = bus
        }
        return send(request.command)
    }
}

class ObdSession(elroq: Boolean, selected: List<ObdRequest> = emptyList(), private val pedalZero: Float = 0f) {
    private class Channel(val request: ObdRequest, var failures: Int = 0, var retryAt: Long = 0)
    private val channels = Obd.select(elroq, selected.ifEmpty { Obd.candidates(elroq) })
        .filter { it.sensor != ObdSensor.RPM }.sortedBy { it.bus }.map { Channel(it) }
    private var reading = ObdReading()

    fun poll(now: () -> Long, query: (ObdRequest) -> String): ObdReading {
        for (channel in channels) {
            if (now() < channel.retryAt) continue
            val request = channel.request
            val value = request.decode(query(request))
            val time = now()
            if (value == null) {
                if (++channel.failures >= 3) channel.retryAt = time + 30_000_000_000L
                continue
            }
            channel.failures = 0
            reading = when (request.sensor) {
                ObdSensor.SPEED -> reading.copy(speed = value / 3.6f, speedTime = time)
                ObdSensor.PEDAL -> {
                    val zero = if (request.bus == ObdBus.ABSOLUTE) pedalZero.coerceIn(0f, 254f) else 0f
                    reading.copy(pedal = ((value - zero) / (255f - zero)).coerceIn(0f, 1f), loadTime = time)
                }
                ObdSensor.TORQUE -> reading.copy(torqueNm = value.toInt(), torqueTime = time)
                ObdSensor.RPM -> error("Diagnostics only")
            }
        }
        return reading
    }
}
