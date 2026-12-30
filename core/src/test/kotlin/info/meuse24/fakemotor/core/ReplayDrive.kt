package info.meuse24.fakemotor.core

import java.io.File

/**
 * Spielt eine aufgezeichnete echte Fahrt durch [PhoneMount] und [DriveChain], so wie die App es
 * bei der Fahrt tut, und schreibt je 0,1 s eine Zeile: Sekunde, GPS-Tempo, geschätztes Tempo (m/s),
 * Beschleunigung, Gang, Drehzahl, Last, Fahrzustand, Zahl der Gangwechsel, Fahrtrichtung bekannt,
 * Hangabtrieb, Querbeschleunigung.
 */
fun main(args: Array<String>) = replayDrive(args)

internal fun replayDrive(args: Array<String>) {
    val gpsOnly = args.getOrNull(2) == "true"
    val profile = EngineProfile.all.first { it.id == args.getOrElse(3) { EngineProfile.ClassicV8.id } }
    val inbox = SensorInbox()
    val mount = PhoneMount(inbox)
    val filter = SpeedFilter()
    val chain = DriveChain(profile, inbox)
    var now = 0L
    var start = 0L
    var step = 0
    File(args[1]).printWriter().use { out ->
        fun runUntil(time: Long) {
            while (now + 10_000_000L <= time) {
                now += 10_000_000L
                chain.step(0.01f, now, DriveSettings())
                if (step++ % 10 != 0) continue
                val m = chain.motion
                val d = chain.drivetrain
                out.println(
                    "${(now - start) / 1e9},${m.gpsSpeed},${m.speed},${m.acceleration},${d.gear},${d.rpm},${d.load}," +
                        "${chain.state},${d.shiftCount},${if (mount.isAligned) 1 else 0},${m.slope},${m.lateralAcceleration}",
                )
            }
        }
        File(args[0]).forEachLine { line ->
            // Mit Semikolon getrennte Exporte haben Dezimalkommas, Aufzeichnungen immer Dezimalpunkte.
            val cells = if (';' in line) line.replace(',', '.').split(';') else line.split(',')
            when (cells[0]) {
                "start" -> {
                    start = cells[1].toLong()
                    now = start
                }
                "gps" -> {
                    runUntil(cells[2].toLong())
                    val measured = PhoneMount.measuredAt(cells[1].toLong(), cells[2].toLong())
                    val speed = filter.check(
                        measured, cells[3].toFloatOrNull() ?: return@forEachLine, cells[4].toFloatOrNull(),
                    ) ?: return@forEachLine
                    mount.onGps(measured, speed)
                    inbox.onGps(measured, speed)
                }
                "beschleunigung", "gyroskop" -> if (!gpsOnly) {
                    runUntil(cells[1].toLong())
                    val (x, y, z) = cells.drop(2).map { it.toFloat() }
                    if (cells[0] == "gyroskop") mount.onGyroscope(cells[1].toLong(), x, y, z)
                    else mount.onAcceleration(cells[1].toLong(), x, y, z)
                }
            }
        }
    }
}
