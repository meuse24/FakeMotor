package info.meuse24.fakemotor.core

enum class DriveState {
    IDLE,
    ACCELERATING,
    CRUISING,
    COASTING,
    BRAKING,
}

/**
 * Erkennt den Fahrzustand. Die Schwellen zum Verlassen liegen näher an null als die zum Eintreten,
 * und jeder Zustand hält eine Mindestdauer, damit Sensorrauschen ihn nicht flattern lässt.
 */
class DriveStateMachine {
    var state = DriveState.IDLE
        private set
    private var secondsInState = 0f

    fun update(seconds: Float, speed: Float, acceleration: Float, brakeThreshold: Float) {
        secondsInState += seconds
        val next = classify(speed, acceleration, brakeThreshold)
        // Anfahren und Anhalten gelten sofort.
        val immediate = next == DriveState.IDLE || state == DriveState.IDLE
        if (next != state && (immediate || secondsInState >= 0.3f)) {
            state = next
            secondsInState = 0f
        }
    }

    private fun classify(speed: Float, a: Float, brakeThreshold: Float): DriveState {
        val idleLimit = if (state == DriveState.IDLE) 2f / 3.6f else 1f / 3.6f
        return when {
            speed < idleLimit -> DriveState.IDLE
            a > (if (state == DriveState.ACCELERATING) 0.3f else 0.5f) -> DriveState.ACCELERATING
            a < brakeThreshold + (if (state == DriveState.BRAKING) 0.3f else 0f) -> DriveState.BRAKING
            state == DriveState.BRAKING && a < 0f -> DriveState.COASTING
            a < (if (state == DriveState.COASTING) -0.15f else -0.3f) -> DriveState.COASTING
            else -> DriveState.CRUISING
        }
    }
}
