package info.meuse24.fakemotor.core

/** Fertige Fahrten. [points] enthält abwechselnd Sekunde und Zieltempo in km/h. */
enum class Scenario(
    private val points: FloatArray,
    private val curves: FloatArray = floatArrayOf(),
    private val tunnel: ClosedFloatingPointRange<Float>? = null,
) {
    CITY(
        floatArrayOf(
            0f, 0f, 3f, 0f, 11f, 50f, 24f, 50f, 31f, 0f, 36f, 0f, 41f, 30f, 47f, 30f, 51f, 8f,
            60f, 50f, 72f, 50f, 79f, 0f, 83f, 0f,
        ),
        curves = floatArrayOf(42f, 46f, 0.03f),
    ),
    FULL_THROTTLE(
        floatArrayOf(0f, 0f, 3f, 0f, 3.1f, 100f, 14f, 100f, 24f, 0f, 27f, 0f),
    ),
    COUNTRY(
        floatArrayOf(
            0f, 0f, 2f, 0f, 14f, 80f, 40f, 80f, 40.5f, 115f, 50f, 115f, 56f, 85f, 75f, 85f,
            87f, 0f, 90f, 0f,
        ),
        // Beginn, Ende, Krümmung (1/m)
        curves = floatArrayOf(20f, 25f, 0.007f, 28f, 33f, -0.008f, 62f, 68f, 0.006f),
    ),
    HIGHWAY(
        floatArrayOf(0f, 0f, 2f, 0f, 16f, 130f, 70f, 130f, 88f, 0f, 91f, 0f),
    ),
    TUNNEL(
        floatArrayOf(0f, 0f, 2f, 0f, 14f, 80f, 60f, 80f, 74f, 0f, 78f, 0f),
        tunnel = 22f..45f,
    ),
    ;

    val seconds: Float get() = points[points.size - 2]

    fun targetSpeed(time: Float): Float {
        var i = 0
        while (i + 3 < points.size && time >= points[i + 2]) i += 2
        if (i + 3 >= points.size) return points[points.size - 1] / 3.6f
        val share = (time - points[i]) / (points[i + 2] - points[i])
        return (points[i + 1] + (points[i + 3] - points[i + 1]) * share) / 3.6f
    }

    fun curvature(time: Float): Float {
        for (i in curves.indices step 3) {
            if (time < curves[i] || time > curves[i + 1]) continue
            // Weich ein- und auslenken
            val ramp = minOf(time - curves[i], curves[i + 1] - time).coerceIn(0f, 1f)
            return curves[i + 2] * ramp
        }
        return 0f
    }

    fun gpsAvailable(time: Float) = tunnel == null || time !in tunnel
}

/** Folgt dem Zieltempo eines Szenarios mit Gas und Bremse. */
internal class ScenarioDriver {
    var pedal = 0f
        private set
    var brake = 0f
        private set

    fun update(car: VirtualCar, scenario: Scenario, time: Float) {
        val target = scenario.targetSpeed(time)
        val slope = (scenario.targetSpeed(time + 0.1f) - target) / 0.1f
        val wanted = slope + (target - car.speed) * 0.8f
        val coasting = car.accelerationFor(0f, 0f)
        if (target <= 0f && car.speed < 0.3f) {
            pedal = 0f
            brake = 0.2f
        } else if (wanted < coasting) {
            pedal = 0f
            brake = car.brakeFor(coasting - wanted)
        } else {
            brake = 0f
            var low = 0f
            var high = 1f
            repeat(12) {
                val middle = (low + high) / 2
                if (car.accelerationFor(middle, 0f) < wanted) low = middle else high = middle
            }
            pedal = high
        }
    }
}
