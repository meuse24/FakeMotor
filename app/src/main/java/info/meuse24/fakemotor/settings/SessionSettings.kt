package info.meuse24.fakemotor.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import info.meuse24.fakemotor.ObdConfig
import info.meuse24.fakemotor.OutputChoice
import info.meuse24.fakemotor.SettingsStore
import info.meuse24.fakemotor.TemperatureUnit
import info.meuse24.fakemotor.liveConfig
import info.meuse24.fakemotor.core.EngineControls
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.ObdTrial

/** Observable preferences for the process. Hardware updates remain with the engine session. */
internal class SessionSettings(private val store: SettingsStore) {
    var output by mutableStateOf(store.loadOutput())
        private set
    var themeSong by mutableStateOf(store.loadThemeSong())
        private set
    var recordDrives by mutableStateOf(store.loadRecordDrives())
        private set
    var temperatureUnit by mutableStateOf(store.loadTemperatureUnit())
        private set
    var obdConfig by mutableStateOf(store.loadObd())
        private set

    fun initialControls() = store.loadControls().let { saved ->
        saved.copy(settings = saved.settings.copy(autoNeutral = true))
    }

    /** Pedals, gear requests and other transient changes must never trigger preference writes. */
    fun persistChanges(before: EngineControls, after: EngineControls) {
        if (before.volume != after.volume || before.settings != after.settings ||
            before.soundDelaySeconds != after.soundDelaySeconds || before.profile !== after.profile
        ) store.save(after, output)
    }

    fun selectProfile(controls: EngineControls, profile: EngineProfile) = controls.copy(
        profile = profile,
        tuning = store.loadTuning(profile),
        settings = controls.settings.copy(powerPs = store.loadPower(profile), workshop = store.loadWorkshop(profile)),
        manualRpm = controls.manualRpm.coerceIn(profile.idleRpm, profile.redlineRpm),
    )

    fun selectOutput(choice: OutputChoice, controls: EngineControls) {
        output = choice
        store.save(controls, choice)
    }

    fun changeThemeSong(on: Boolean) {
        themeSong = on
        store.saveThemeSong(on)
    }

    fun changeRecordDrives(on: Boolean) {
        recordDrives = on
        store.saveRecordDrives(on)
    }

    fun changeTemperatureUnit(unit: TemperatureUnit) {
        temperatureUnit = unit
        store.saveTemperatureUnit(unit)
    }

    fun changeObd(config: ObdConfig) {
        saveObdConfig(if (config.address != obdConfig.address || config.ble != obdConfig.ble || config.elroq != obdConfig.elroq) {
            config.copy(selected = emptyList(), pedalZero = 0f, pedalFull = 255f)
        } else config)
    }

    /** Test results include a fresh calibration for the new profile and adapter. */
    fun applyObdTest(address: String, ble: Boolean, trial: ObdTrial): Boolean {
        val tested = trial.liveConfig(address, ble) ?: return false
        store.recordAdapter(tested, checkNotNull(trial.benchmark).livePeriodMillis.toInt())
        saveObdConfig(tested)
        return true
    }

    internal fun adapterHistory() = store.adapterHistory()

    private fun saveObdConfig(config: ObdConfig) {
        obdConfig = config
        store.saveObd(obdConfig)
    }
}
