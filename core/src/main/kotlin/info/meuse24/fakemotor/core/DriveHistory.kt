package info.meuse24.fakemotor.core

/** @param seconds Zeit seit Beginn der Aufzeichnung */
data class DriveSample(val seconds: Float, val drive: DriveReadout, val rpm: Float, val load: Float)

/** Merkt sich die letzten [WINDOW_SECONDS] einer Fahrt für die Anzeige. Nicht im Audio-Thread verwenden. */
class DriveHistory {
    /** Unveränderlich, älteste Werte zuerst. Bleibt nach dem Ende der Fahrt stehen. */
    var samples: List<DriveSample> = emptyList()
        private set

    private var recording = false
    private var startNanos = 0L

    /** Darf beliebig oft aufgerufen werden; [drive] ist null, wenn gerade keine Fahrt läuft. */
    fun add(nowNanos: Long, drive: DriveReadout?, rpm: Float, load: Float) {
        if (drive == null) {
            recording = false
            return
        }
        // Simulierte und echte Fahrt nicht im selben Diagramm mischen
        if (!recording || samples.lastOrNull()?.drive?.real != drive.real) {
            recording = true
            startNanos = nowNanos
            samples = emptyList()
        }
        val now = (nowNanos - startNanos) / 1e9f
        val last = samples.lastOrNull()
        if (last != null && now - last.seconds < INTERVAL_SECONDS) return
        samples = samples.dropWhile { it.seconds < now - WINDOW_SECONDS } + DriveSample(now, drive, rpm, load)
    }

    companion object {
        const val WINDOW_SECONDS = 30f
        private const val INTERVAL_SECONDS = 0.095f // rund 10-mal pro Sekunde, passend zum Bildtakt
    }
}
