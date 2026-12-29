package info.meuse24.fakemotor

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import info.meuse24.fakemotor.core.DriveMode
import kotlin.math.roundToInt

@Composable
fun DiagnosticsScreen(model: EngineViewModel, modifier: Modifier = Modifier) {
    KeepScreenOn(model.controls.ignitionOn)
    Recordings(model, modifier) { link -> DiagnosticsContent(model, modifier, link) }
}

@Composable
private fun DiagnosticsContent(model: EngineViewModel, modifier: Modifier, recordings: @Composable () -> Unit) {
    val status = model.calmStatus
    ScreenColumn(modifier) {
        Title(stringResource(R.string.screen_diagnostics))
        recordings()
        DriveCharts(model.history, model.controls.profile.redlineRpm, model.speedUnit)
        if (model.controls.mode == DriveMode.REAL) {
            val phone = model.phoneStatus
            Section(stringResource(R.string.phone_sensors))
            Value("GPS", phone.label())
            Value(stringResource(R.string.mount), stringResource(if (phone.aligned) R.string.mount_known else R.string.mount_learning))
            phone.fix?.let { fix ->
                Value(stringResource(R.string.gps_speed), model.speedUnit.precise(fix.speed))
                fix.speedAccuracy?.let { Value(stringResource(R.string.speed_accuracy), "±${model.speedUnit.precise(it)}") }
                Value(stringResource(R.string.sim_gps_delay), "${fix.delayMillis} ms")
            }
            Value(stringResource(R.string.recording), phone.recording?.let { stringResource(R.string.recording_value, phone.recordedKilobytes) } ?: stringResource(R.string.off))
        }
        Section(stringResource(R.string.section_audio_engine))
        Value("Audio", stringResource(if (status.playing) R.string.on_running else R.string.off))
        Value(stringResource(R.string.audio_output), status.routedLabel())
        Value(stringResource(R.string.audio_buffer), "${status.bufferMillis} ms")
        Value(stringResource(R.string.underruns), "${status.underruns}")
        Value(stringResource(R.string.rpm), rpmText(status.rpm))
        Value(stringResource(R.string.load), percent(status.load))
        val profile = model.controls.profile
        val temperature = if (profile.starship) R.string.reactor_temperature else R.string.engine_temperature
        Value(stringResource(temperature), model.temperatureUnit.text(model.engineCelsius))
        Value(stringResource(R.string.thermal_state), stringResource(profile.thermal.state(model.engineCelsius).label))
        Value(stringResource(R.string.outside_temperature), model.outsideCelsius?.let(model.temperatureUnit::text) ?: "–")
        Value(stringResource(R.string.firing_frequency), "${model.controls.profile.firingHz(status.rpm).roundToInt()} Hz")
        status.drive?.let { drive ->
            Value("GPS", stringResource(if (drive.gpsAvailable) R.string.available else R.string.no_reception))
        }
        Value(stringResource(R.string.sample_rate), "${status.sampleRate} Hz")
    }
}
