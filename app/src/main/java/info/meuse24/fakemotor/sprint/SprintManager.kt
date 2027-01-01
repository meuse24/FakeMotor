package info.meuse24.fakemotor.sprint

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import info.meuse24.fakemotor.core.DriveMode
import info.meuse24.fakemotor.core.EngineControls
import info.meuse24.fakemotor.core.SoundTuning
import info.meuse24.fakemotor.core.SprintKey
import info.meuse24.fakemotor.core.SprintReading

/** Main-thread state for one engine session. Keep the ghost fixed until the next run. */
internal class SprintManager(private val store: SprintStore, initial: EngineControls) {
    var best by mutableStateOf(initial.sprintKey?.let(store::best))
        private set
    private var savedResult: IntArray? = null

    fun reading(controls: EngineControls, current: SprintReading?) = current?.takeIf {
        controls.ignitionOn && controls.sprintActive && it.key == controls.sprintKey && it.restart == controls.sprintRestart
    }

    fun blocksChange(before: EngineControls, after: EngineControls) =
        after.sprintActive && after.ignitionOn &&
            (before.sprintKey != after.sprintKey || before.settings.sprintTarget != after.settings.sprintTarget)

    fun onControlsChanged(before: EngineControls, after: EngineControls) {
        if (before.sprintKey != after.sprintKey || before.sprintActive != after.sprintActive ||
            before.ignitionOn != after.ignitionOn || before.sprintRestart != after.sprintRestart
        ) best = after.sprintKey?.let(store::best)
    }

    fun observe(sprint: SprintReading?) {
        val result = sprint?.result ?: return
        // The simulation publishes the same array on subsequent frames, including after stopping.
        if (result === savedResult) return
        store.save(sprint.key, result, sprint.reaction)
        savedResult = result
    }

    fun configuredBest(controls: EngineControls) =
        if (controls.sprintActive) best else store.best(controls.configuredSprint())

    fun rankings() = store.rankings()
    fun archived() = store.archived()
    fun history(key: SprintKey) = store.history(key)

    fun raceAgainst(controls: EngineControls, key: SprintKey, tuning: SoundTuning) =
        controls.copy(
            profile = key.profile, tuning = tuning,
            manualRpm = controls.manualRpm.coerceIn(key.profile.idleRpm, key.profile.redlineRpm),
            pedal = 0f, brake = 0f, sprintRestart = controls.sprintRestart + 1,
            settings = controls.settings.copy(
                powerPs = key.ps.takeIf { ps -> ps != key.workshop.power(key.profile) },
                workshop = key.workshop, sprintTarget = key.target, sprintLights = key.lights,
            ),
        )

    // Only the simulation forces manual shifting. Preserve the user's gearbox preference.
    fun select(controls: EngineControls, enabled: Boolean) =
        controls.copy(
            mode = DriveMode.DRIVE, scenario = null, pedal = 0f, brake = 0f,
            ignitionOn = controls.ignitionOn && !enabled,
            settings = controls.settings.copy(sprintEnabled = enabled),
            sprintRestart = controls.sprintRestart + 1,
        )
}
