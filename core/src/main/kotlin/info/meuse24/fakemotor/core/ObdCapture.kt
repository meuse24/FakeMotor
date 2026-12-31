package info.meuse24.fakemotor.core

import java.util.concurrent.CancellationException

/** One row per actual request, including missing replies. Never record arbitrary adapter text. */
data class ObdSample(
    val time: Long, val command: String, val raw: Long?, val value: Float?, val unit: String, val millis: Long,
) {
    companion object {
        const val HEADER = "# obd,ns,command,raw_unsigned,estimate,unit,elapsed_ms"
    }

    fun row() = "obd,$time,$command,${raw ?: ""},${value ?: ""},$unit,$millis"
}

/** Lives only for one recording on one connection. Experimental signals never enter the sound engine. */
class ObdCapture(private val now: () -> Long, private val emit: (ObdSample) -> Unit) {
    private var nextTorque = 0L
    private var strikes = 0
    private var nextPedal = 0L

    fun primary(request: ObdRequest, zero: Float, full: Float, read: () -> String): String {
        val start = now()
        val reply = read()
        val end = now()
        val raw = request.decode(reply)
        val speed = request.sensor == ObdSensor.SPEED
        val value = if (speed) raw else raw?.let { 100f * Obd.pedalShare(it, if (request.absolutePedal) zero else 0f, full) }
        emit(ObdSample(end, request.command, raw?.toLong(), value, if (speed) "km/h" else "pct", (end - start) / 1_000_000))
        return reply
    }

    // One spare slot per healthy recording cycle. A pedal repeat stays on the same ECU.
    fun extra(
        cycleStart: Long,
        reading: ObdReading,
        repeatPedal: () -> Unit = {},
        query: (MebSignal) -> String,
    ) {
        val start = now()
        if (start - cycleStart > 400_000_000L || reading.speedTime < cycleStart || reading.pedalTime < cycleStart ||
            !reading.hasSpeed(start) || !reading.hasPedal(start)) return
        if (start < nextTorque) {
            if (start >= nextPedal && start - cycleStart <= 300_000_000L) {
                repeatPedal()
                val end = now()
                if (end - start > 150_000_000L) nextPedal = end + 5_000_000_000L
            }
            return
        }
        val signal = MebSignal.TORQUE
        val raw = try {
            signal.raw(query(signal))
        } catch (e: IllegalStateException) {
            if (e is CancellationException) throw e
            null
        }
        val end = now()
        val millis = (end - start) / 1_000_000
        if (raw == null || millis >= 300) {
            val seconds = if (raw == null) 15L else 5L
            nextTorque = end + (seconds shl strikes).coerceAtMost(60L) * 1_000_000_000L
            strikes = (strikes + 1).coerceAtMost(4)
        } else {
            strikes = 0
            nextTorque = start + 500_000_000L
        }
        emit(ObdSample(end, signal.command, raw, raw?.toShort()?.toFloat(), "Nm", millis))
    }
}
