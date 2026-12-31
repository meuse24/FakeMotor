package info.meuse24.fakemotor.core

import org.junit.Assert.assertEquals
import org.junit.Test

class BrakeResponseTest {
    @Test fun moderateDecelerationStaysInCoasting() {
        val state = DriveStateMachine()
        repeat(100) { state.update(0.01f, 15f, -1.3f, DriveSettings().brakeThreshold) }
        assertEquals(DriveState.COASTING, state.state)
    }

    @Test fun brakingRespectsOriginalHoldTime() {
        val state = DriveStateMachine()
        state.update(0.01f, 15f, -0.5f, -1.5f)
        repeat(25) { state.update(0.01f, 15f, -2f, -1.5f) }
        assertEquals(DriveState.COASTING, state.state)
        repeat(6) { state.update(0.01f, 15f, -2f, -1.5f) }
        assertEquals(DriveState.BRAKING, state.state)
    }
}
