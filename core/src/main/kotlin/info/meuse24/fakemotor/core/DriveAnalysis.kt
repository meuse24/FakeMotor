package info.meuse24.fakemotor.core

import java.io.File
import kotlin.math.roundToLong

enum class DriveSignal(val primary: Boolean = false) {
    SPEED(true), PEDAL(true), TORQUE, RPM, STEERING, VOLTAGE;

    companion object {
        private val commands = buildMap {
            for (request in Obd.candidates(true) + Obd.candidates(false)) {
                put(request.command, if (request.sensor == ObdSensor.SPEED) SPEED else PEDAL)
            }
            put(MebSignal.TORQUE.command, TORQUE)
            put(MebSignal.RPM.command, RPM)
            put(MebSignal.STEERING.command, STEERING)
            put(MebSignal.VOLTAGE.command, VOLTAGE)
        }

        fun from(command: String) = commands[command]
    }
}

data class SignalQuality(
    val signal: DriveSignal,
    val attempts: Int,
    val valid: Int,
    val rate: Double,
    val medianMs: Long?,
    val maxMs: Long?,
    val gaps: Int,
    val firstSeconds: Double?,
    val lastSeconds: Double?,
    val minimum: Double?,
    val maximum: Double?,
)

data class DriveAnalysis(val seconds: Double, val signals: List<SignalQuality>) {
    val primary = signals.filter { it.signal.primary }
    val gaps = primary.sumOf { it.gaps }
    val missing = primary.sumOf { it.attempts - it.valid }

    fun silentSeconds(row: SignalQuality): Double? =
        row.lastSeconds?.let { seconds - it }?.takeIf { it >= 30.0 }

    companion object {
        /** Stream the CSV. No GPS coordinates, device identifiers or wall clock times are retained. */
        fun read(file: File, checkCancelled: () -> Unit = {}): DriveAnalysis {
            var origin: Long? = null
            var end = 0L
            val channels = mutableMapOf<DriveSignal, Channel>()
            var rows = 0
            file.forEachLine { line ->
                if (++rows % 512 == 0) checkCancelled()
                if (line.isBlank() || line[0] == '#') return@forEachLine
                val sep = line.indexOfAny(charArrayOf(',', ';'))
                if (sep < 1) return@forEachLine
                val delimiter = line[sep]
                val next = line.indexOf(delimiter, sep + 1)
                val timestamp = line.substring(sep + 1, if (next < 0) line.length else next).toLongOrNull()
                    ?: return@forEachLine
                if (line.startsWith("start") && origin == null) origin = timestamp
                val time = timestamp - (origin ?: return@forEachLine)
                if (time < 0) return@forEachLine
                end = maxOf(end, time)
                if (!line.startsWith("obd") || sep != 3) return@forEachLine
                val cells = line.split(delimiter)
                if (cells.size != 7) return@forEachLine
                val signal = DriveSignal.from(cells[2]) ?: return@forEachLine
                val value = cells[4].replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
                channels.getOrPut(signal) { Channel() }.add(time, value)
            }
            return DriveAnalysis(end / 1e9, DriveSignal.entries.mapNotNull { channels[it]?.summary(it, end) })
        }
    }

    private class Channel {
        var attempts = 0
        var valid = 0
        var first: Long? = null
        var last: Long? = null
        var min: Double? = null
        var max: Double? = null
        var gaps = 0
        val intervals = sortedMapOf<Long, Int>()

        fun add(time: Long, value: Double?) {
            attempts++
            if (value == null || time < (last ?: 0L)) return
            last?.let {
                val delta = time - it
                if (delta > 900_000_000L) gaps++
                intervals.merge((delta / 1e6).roundToLong(), 1, Int::plus)
            }
            if (first == null) first = time
            last = time
            valid++
            min = minOf(min ?: value, value)
            max = maxOf(max ?: value, value)
        }

        fun summary(signal: DriveSignal, end: Long): SignalQuality {
            fun at(index: Int): Long {
                var remaining = index
                return intervals.entries.first { remaining -= it.value; remaining < 0 }.key
            }
            val median = if (valid < 2) null else (at((valid - 2) / 2) + at((valid - 1) / 2) + 1) / 2
            return SignalQuality(signal, attempts, valid, if (end > 0) valid * 1e9 / end else 0.0,
                median, intervals.keys.lastOrNull(), if (signal.primary) gaps else 0,
                first?.div(1e9), last?.div(1e9), min, max)
        }
    }
}
