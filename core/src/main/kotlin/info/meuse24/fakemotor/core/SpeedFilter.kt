package info.meuse24.fakemotor.core

/**
 * Entscheidet für jeden GPS-Wert, welches Tempo gilt. Im Haus meldet GPS schon einmal 8 ± 8 km/h; ein
 * so unsicheres Tempo gilt als Stillstand. Aus der Fahrt heraus ist ein sehr ungenauer Wert dagegen kein
 * Halt: Er wird kurz ausgelassen, sonst schaltet der Motor grundlos herunter.
 */
class SpeedFilter {
    private var acceptedTime = -1L
    private var acceptedSpeed = 0f

    fun reset() {
        acceptedTime = -1L
        acceptedSpeed = 0f
    }

    /**
     * @param speed gemessenes Tempo in m/s
     * @param accuracy vom Handy angegebene Unsicherheit in m/s, falls bekannt
     * @return geltendes Tempo in m/s oder null, wenn der Wert ausgelassen werden soll
     */
    fun check(timestampNanos: Long, speed: Float, accuracy: Float?): Float? {
        val uncertain = accuracy != null && speed < 1.5f * accuracy
        val recentlyDriving = acceptedSpeed > DRIVING && timestampNanos - acceptedTime < MAX_SKIP_NANOS
        if (uncertain && accuracy > USELESS_ACCURACY && recentlyDriving) return null
        acceptedTime = timestampNanos
        acceptedSpeed = if (uncertain) 0f else speed
        return acceptedSpeed
    }

    private companion object {
        const val DRIVING = 3f // m/s
        const val USELESS_ACCURACY = 2f // m/s; beim echten Anhalten sind es auf den Messfahrten höchstens 0,8

        /** Bleibt GPS länger so schlecht, gilt wieder der Stillstand, etwa in der Garage. */
        const val MAX_SKIP_NANOS = 3_500_000_000L
    }
}
