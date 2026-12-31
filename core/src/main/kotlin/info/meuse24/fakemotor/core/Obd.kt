package info.meuse24.fakemotor.core

import java.io.IOException
import java.util.concurrent.CancellationException
import kotlin.math.roundToInt

/** Unabhängige Zeitstempel: Ein intakter Kanal darf den anderen nicht frisch halten. */
data class ObdReading(
    val speed: Float? = null,
    val speedTime: Long = 0,
    val pedal: Float? = null,
    val pedalTime: Long = 0,
) {
    fun hasSpeed(now: Long) = speed != null && now - speedTime in 0L..900_000_000L
    fun hasPedal(now: Long) = pedal != null && now - pedalTime in 0L..900_000_000L
}

enum class ObdSensor(val pid: String) {
    SPEED("0D"), PEDAL("5A");

    fun decode(reply: String, elroq: Boolean): Int? =
        ObdRequest(this, if (elroq) ObdBus.MEB else ObdBus.AUTO).decode(reply)?.toInt()
}

/** Ausschließlich feste Leseabfragen. AUTO ist für das generische Profil reserviert. */
enum class ObdBus(val header: String, val response: String) {
    AUTO("AUTO", ""), CAN("7DF", ""), MEB("17FC007B", "17FE007B"),
    ABSOLUTE("746", "7B0"), FUNCTIONAL("18DB33F1", "18DAF105"),
    DRIVE("17FC0076", "17FE0076")
}

data class ObdRequest(
    val sensor: ObdSensor,
    val bus: ObdBus,
    val absolutePedal: Boolean = bus == ObdBus.ABSOLUTE,
) {
    private val pid = if (absolutePedal) "49" else sensor.pid
    val command = if (bus == ObdBus.AUTO || bus == ObdBus.CAN) "01$pid" else "22F4$pid"
    // Bisherige Schlüssel beibehalten, nur die neue 0149-Abfrage separat speichern.
    val storageKey = "$bus.$sensor" + if (command == "0149") ".49" else ""

    fun decode(reply: String): Float? {
        val prefix = (if (command.startsWith("01")) "41" else "62") + command.drop(2)
        for (line in reply.lineSequence()) {
            val data = line.replace(" ", "").uppercase()
            if (!data.startsWith(prefix) || data.length != prefix.length + 2) continue
            val hex = data.takeLast(2)
            if (hex.any { it !in '0'..'9' && it !in 'A'..'F' }) continue
            val value = hex.toInt(16)
            if (sensor == ObdSensor.SPEED && value == 255) continue
            return value.toFloat()
        }
        return null
    }
}

object Obd {
    /** Pause nach jeder Abfragerunde in Live. */
    const val LIVE_PAUSE_MILLIS = 75L

    /** Fahrpedal von 0 bis 1 zwischen losgelassen und Vollgas. Ein unbrauchbar kleiner Pedalweg zählt nicht als Abgleich. */
    fun pedalShare(value: Float, zero: Float, full: Float): Float {
        val from = zero.coerceIn(0f, 254f)
        val to = if (full - from >= MIN_PEDAL_TRAVEL) full else 255f
        return ((value - from) / (to - from)).coerceIn(0f, 1f)
    }

    /** Rohwert bei Vollgas. Der zweithöchste Wert, damit ein einzelner Ausreißer nicht zählt; null bei zu wenig Weg. */
    fun pedalFull(values: List<Float>, zero: Float): Float? =
        values.sortedDescending().getOrNull(1)?.takeIf { it - zero >= MIN_PEDAL_TRAVEL }

    private const val MIN_PEDAL_TRAVEL = 60f

    // Retain legacy routes for saved configurations, but test only confirmed Elroq requests.
    fun testRequests(elroq: Boolean) = if (elroq) listOf(
        ObdRequest(ObdSensor.SPEED, ObdBus.MEB), ObdRequest(ObdSensor.PEDAL, ObdBus.ABSOLUTE),
    ) else candidates(false)

    fun candidates(elroq: Boolean): List<ObdRequest> = buildList {
        val standard = if (elroq) ObdBus.CAN else ObdBus.AUTO
        if (elroq) {
            for (bus in listOf(ObdBus.MEB, ObdBus.FUNCTIONAL)) {
                ObdSensor.entries.forEach { add(ObdRequest(it, bus)) }
            }
        }
        ObdSensor.entries.forEach { add(ObdRequest(it, standard)) }
        if (elroq) add(ObdRequest(ObdSensor.PEDAL, ObdBus.ABSOLUTE))
        add(ObdRequest(ObdSensor.PEDAL, standard, absolutePedal = true))
    }

    fun select(elroq: Boolean, working: Collection<ObdRequest>): List<ObdRequest> =
        candidates(elroq).filter { it in working }.distinctBy { it.sensor }

    fun speed(reply: String, elroq: Boolean) = ObdSensor.SPEED.decode(reply, elroq)?.div(3.6f)
    fun pedal(reply: String) = ObdSensor.PEDAL.decode(reply, false)?.div(255f)
}

/** Antwortzeiten einer Abfrage im Messlauf, einschließlich nötiger Adresswechsel. */
data class ObdTiming(
    val request: ObdRequest, val count: Int, val valid: Int, val meanMillis: Float, val maxMillis: Float,
    val minMillis: Float = 0f, val medianMillis: Float = 0f, val p95Millis: Float = 0f,
    val lowest: Float? = null, val highest: Float? = null,
    /** Ungültige Antworten und ihre Häufigkeit. */
    val errors: Map<String, Int> = emptyMap(),
)

data class ObdBenchmark(val timings: List<ObdTiming>, val seconds: Float, val lost: Boolean) {
    fun rate(timing: ObdTiming) = if (seconds > 0f) timing.valid / seconds else 0f

    /** Geschätzte Dauer einer Runde in Live, einschließlich der Pause. */
    val livePeriodMillis get() = timings.sumOf { it.meanMillis.toDouble() }.toFloat() + Obd.LIVE_PAUSE_MILLIS

    companion object {
        /** Fragt reihum ohne Pause ab. Bricht die Verbindung ab, bleiben die bisherigen Messwerte erhalten. */
        fun run(
            requests: List<ObdRequest>,
            durationNanos: Long,
            now: () -> Long,
            query: (ObdRequest) -> String,
        ): ObdBenchmark {
            class Tally(val request: ObdRequest) {
                val times = mutableListOf<Long>()
                val values = mutableListOf<Float>()
                val errors = linkedMapOf<String, Int>()
            }
            // Reihenfolge wie in ObdSession, damit gleich viele Adresswechsel anfallen.
            val tallies = requests.sortedBy { it.bus }.map { Tally(it) }
            fun ask(request: ObdRequest): String = try {
                query(request)
            } catch (e: IllegalStateException) {
                if (e is CancellationException) throw e
                "ELM: ${e.message}" // Adapter lehnt einen Einstellbefehl ab
            }
            var start = now()
            var end = start
            var lost = false
            try {
                // Eine ungezählte Runde: Sie enthält den einmaligen Wechsel vom Sensortest.
                tallies.forEach { ask(it.request) }
                start = now()
                end = start
                while (tallies.isNotEmpty() && end - start < durationNanos) {
                    for (tally in tallies) {
                        val before = now()
                        val reply = ask(tally.request)
                        end = now()
                        tally.times.add(end - before)
                        val value = tally.request.decode(reply)
                        if (value != null) tally.values.add(value)
                        else tally.errors.merge(reply.oneLine().take(64), 1, Int::plus)
                    }
                }
            } catch (_: IOException) {
                lost = true
                end = now()
            }
            return ObdBenchmark(tallies.map {
                val sorted = it.times.sorted()
                fun at(share: Float) = if (sorted.isEmpty()) 0f else sorted[((sorted.size - 1) * share).roundToInt()] / 1e6f
                ObdTiming(
                    it.request, sorted.size, it.values.size, if (sorted.isEmpty()) 0f else sorted.sum() / 1e6f / sorted.size,
                    at(1f), at(0f), at(0.5f), at(0.95f), it.values.minOrNull(), it.values.maxOrNull(), it.errors,
                )
            }, (end - start) / 1e9f, lost)
        }
    }
}

class ObdAdapter(private val send: (String) -> String) {
    private var current: ObdBus? = null

    private var tryProtocol = true
    private var countReplies = true

    private fun accepts(command: String) = send(command).lineSequence().any { it.trim() == "OK" }

    private fun configure(command: String) = check(accepts(command)) { command }

    /** ATTP speichert das Protokoll im Gegensatz zu ATSP nicht dauerhaft. Live wechselt es womöglich in jeder Runde. */
    private fun protocol(number: Int) {
        if (tryProtocol && accepts("ATTP$number")) return
        configure("ATSP$number")
        tryProtocol = false
    }

    fun initialize() {
        send("ATZ")
        current = null
        listOf("ATE0", "ATL0", "ATH0", "ATS0").forEach(::configure)
        // Bis zu 600 ms auf langsame Steuergeräte warten. Ältere Nachbauten dürfen das ablehnen.
        accepts("ATAT1")
        accepts("ATST96")
    }

    /** Auskunft des Adapters, etwa Version oder Bordspannung. */
    fun info(command: String): String = send(command).oneLine()

    fun read(request: ObdRequest) = query(request.bus, request.command, single = true)

    internal fun identificationReply(id: Identification) =
        query(if (id == Identification.STANDARD) ObdBus.AUTO else ObdBus.DRIVE, id.command, single = false)

    fun probe(signal: MebSignal) = query(signal.bus, signal.command, single = signal != MebSignal.CURRENT)

    private fun query(bus: ObdBus, command: String, single: Boolean): String {
        if (current != bus) {
            val previous = current
            current = null
            if (bus == ObdBus.AUTO) configure("ATSP0") else {
                val extended = bus.header.length == 8
                if (previous == null || previous.header.length != bus.header.length) {
                    protocol(if (extended) 7 else 6)
                }
                if (extended) configure("ATCP" + bus.header.take(2))
                configure("ATSH" + bus.header.takeLast(6))
                // ATCRA ohne Adresse hebt den Filter auf, kennt aber nicht jeder Nachbau.
                if (!accepts("ATCRA" + bus.response)) configure(if (bus.response.isEmpty()) "ATAR" else "ATCRA" + bus.response)
            }
            current = bus
        }
        // Multi-frame MEB replies need a flow-control frame on the physical request ID.
        if (!single && (bus == ObdBus.DRIVE || bus == ObdBus.MEB) &&
            accepts("ATFCSH" + bus.header) && accepts("ATFCSD300000") && accepts("ATFCSM1")) {
            val reply = send(command)
            configure("ATFCSM0")
            return reply
        }
        // Mit Empfangsfilter antwortet nur ein Steuergerät. Die angehängte 1 nennt die Zahl der Antworten,
        // sonst wartet der Adapter danach noch die volle Wartezeit ab (am Elroq rund 640 ms).
        if (single && countReplies && bus.response.isNotEmpty()) {
            val reply = send(command + "1")
            if (reply.trim() != "?") return reply
            countReplies = false
        }
        return send(command)
    }
}

class ObdSession(
    elroq: Boolean, selected: List<ObdRequest> = emptyList(),
    private val pedalZero: Float = 0f, private val pedalFull: Float = 255f,
) {
    private class Channel(val request: ObdRequest, var failures: Int = 0, var retryAt: Long = 0)
    private val channels = Obd.select(elroq, selected.ifEmpty {
        // Absolute pedal needs a measured rest position before it can drive sound.
        Obd.testRequests(elroq).filterNot { it.absolutePedal }
    })
        .sortedBy { it.bus }.map { Channel(it) }
    private var reading = ObdReading()

    /** Optional second read without changing addresses. Never refresh the speed timestamp. */
    fun refreshPedal(now: () -> Long, publish: (ObdReading) -> Unit, query: (ObdRequest) -> String) {
        val pedal = channels.lastOrNull() ?: return
        if (pedal.request.bus != ObdBus.ABSOLUTE || pedal.failures != 0 || !reading.hasPedal(now())) return
        val raw = pedal.request.decode(query(pedal.request)) ?: return
        reading = reading.copy(pedal = Obd.pedalShare(raw, pedalZero, pedalFull), pedalTime = now())
        publish(reading)
    }

    fun poll(
        now: () -> Long,
        publish: (ObdReading) -> Unit = {},
        query: (ObdRequest) -> String,
    ): ObdReading {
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
                    val zero = if (request.absolutePedal) pedalZero else 0f
                    reading.copy(pedal = Obd.pedalShare(value, zero, pedalFull), pedalTime = time)
                }
            }
            publish(reading)
        }
        return reading
    }
}
