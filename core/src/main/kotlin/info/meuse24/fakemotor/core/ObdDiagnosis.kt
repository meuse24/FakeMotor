package info.meuse24.fakemotor.core

/** Schritte des Sensortests. Bei einem Fehler zeigt der letzte, woran es lag. */
enum class ObdStage { PERMISSION, BLUETOOTH, PAIRING, CONNECT, INIT, IDENTIFY, QUERIES, BENCHMARK, EXTRA, DONE }

enum class ObdFinding {
    CANCELLED, NO_PERMISSION, BLUETOOTH_OFF, NOT_PAIRED, CONNECT_FAILED, ADAPTER_SILENT, CONNECTION_LOST,
    NO_VEHICLE, REFUSED, SPEED_OK, SPEED_MISSING, PEDAL_OK, PEDAL_MISSING, SPEED_NOT_ZERO, PEDAL_NOT_ZERO,
    MIXED_BUS, SLOW, REPLY_ERRORS, LOW_VOLTAGE,
}

data class ObdResult(val request: ObdRequest, val value: Float?, val millis: Long, val raw: String)

internal fun String.oneLine() = lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" | ")

/** Bezeichnungen nach ISO 14229. */
private val refusals = mapOf(
    "10" to "generalReject", "11" to "serviceNotSupported", "12" to "subFunctionNotSupported",
    "13" to "incorrectMessageLengthOrInvalidFormat", "14" to "responseTooLong", "21" to "busyRepeatRequest",
    "22" to "conditionsNotCorrect", "31" to "requestOutOfRange", "33" to "securityAccessDenied",
    "34" to "authenticationRequired", "78" to "responsePending", "7E" to "subFunctionNotSupportedInActiveSession",
    "7F" to "serviceNotSupportedInActiveSession",
)

private fun refusal(line: String): String? =
    line.replace(" ", "").uppercase().takeIf { it.length == 6 && it.startsWith("7F") }?.takeLast(2)

/** Einzeilige Antwort, Ablehnungen des Steuergeräts mit Bezeichnung. */
fun Obd.explain(raw: String): String = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }
    .joinToString(" | ") { line -> refusal(line)?.let { "$line (${refusals[it] ?: "NRC $it"})" } ?: line }

/** Mitschrift eines Sensortests. Der Test schreibt, die Oberfläche liest. */
class ObdLog(private val millis: () -> Long) {
    private val start = millis()
    private val signals = linkedMapOf<MebSignal, Boolean>()
    fun probes() = synchronized(this) { signals.toMap() }
    fun probe(signal: MebSignal, found: Boolean) = synchronized(this) { signals[signal] = found }

    private val lines = mutableListOf<String>()
    private val notes = linkedMapOf<String, String>()
    @Volatile var testingMeb = false
    @Volatile var trials: List<ObdTrial> = emptyList()
    @Volatile var vehicle: ObdVehicle? = null
    @Volatile var stage = ObdStage.PERMISSION
    @Volatile var error: String? = null
    @Volatile var cancelled = false

    /** Im Messlauf fielen Hunderte gleicher Zeilen an. */
    @Volatile var muted = false

    fun lines(): List<String> = synchronized(this) { lines.toList() }
    fun notes(): Map<String, String> = synchronized(this) { notes.toMap() }
    fun note(key: String, value: String) = synchronized(this) { notes[key] = value }

    fun add(text: String) = synchronized(this) {
        if (lines.size < 1000) lines.add("%8.3f  %s".format(java.util.Locale.ROOT, (millis() - start) / 1000f, text))
    }

    /** Schreibt Befehl, Dauer und Antwort mit. Fehler immer, auch im Messlauf. */
    fun trace(command: String, send: () -> String): String {
        if (Identification.entries.any { it.command == command }) return send()
        val before = millis()
        try {
            val reply = send()
            if (!muted) add("$command  [${millis() - before} ms]  ${Obd.explain(reply).take(256)}")
            return reply
        } catch (e: Exception) {
            add("$command  [${millis() - before} ms]  !! ${e.javaClass.simpleName}: ${e.message}")
            throw e
        }
    }

    fun findings(results: List<ObdResult>, benchmark: ObdBenchmark?): List<ObdFinding> = buildList {
        if (cancelled) add(ObdFinding.CANCELLED)
        else when (stage) {
            ObdStage.PERMISSION -> add(ObdFinding.NO_PERMISSION)
            ObdStage.BLUETOOTH -> add(ObdFinding.BLUETOOTH_OFF)
            ObdStage.PAIRING -> add(ObdFinding.NOT_PAIRED)
            ObdStage.CONNECT -> add(ObdFinding.CONNECT_FAILED)
            ObdStage.INIT -> add(ObdFinding.ADAPTER_SILENT)
            ObdStage.IDENTIFY, ObdStage.QUERIES, ObdStage.BENCHMARK, ObdStage.EXTRA -> add(ObdFinding.CONNECTION_LOST)
            ObdStage.DONE -> if (benchmark?.lost == true) add(ObdFinding.CONNECTION_LOST)
        }
        val valid = results.filter { it.value != null }
        val refused = results.any { r -> r.value == null && r.raw.lineSequence().any { refusal(it) != null } }
        if (valid.isEmpty()) {
            if (refused) add(ObdFinding.REFUSED)
            else if (results.isNotEmpty()) add(ObdFinding.NO_VEHICLE)
        } else {
            // candidates() ordnet nach Vorrang, die erste gültige Antwort je Sensor gewinnt.
            val speed = valid.firstOrNull { it.request.sensor == ObdSensor.SPEED }
            val pedal = valid.firstOrNull { it.request.sensor == ObdSensor.PEDAL }
            add(if (speed != null) ObdFinding.SPEED_OK else ObdFinding.SPEED_MISSING)
            add(if (pedal != null) ObdFinding.PEDAL_OK else ObdFinding.PEDAL_MISSING)
            if (speed != null && speed.value!! > 0f) add(ObdFinding.SPEED_NOT_ZERO)
            if (pedal != null && !pedal.request.absolutePedal && pedal.value!! > 0.05f * 255) add(ObdFinding.PEDAL_NOT_ZERO)
            if (speed != null && pedal != null && speed.request.bus != pedal.request.bus) add(ObdFinding.MIXED_BUS)
        }
        if (benchmark != null && benchmark.timings.any { it.count > 0 }) {
            // Werte gelten 0,9 s. Ab der halben Zeit genügt eine verlorene Antwort für einen Aussetzer.
            if (benchmark.livePeriodMillis > 450f) add(ObdFinding.SLOW)
            if (benchmark.timings.any { it.valid < it.count }) add(ObdFinding.REPLY_ERRORS)
        }
        val volts = notes()["ATRV"]?.let { Regex("""\d+(\.\d+)?""").find(it)?.value?.toFloatOrNull() }
        if (volts != null && volts < 11.8f) add(ObdFinding.LOW_VOLTAGE)
    }
}
