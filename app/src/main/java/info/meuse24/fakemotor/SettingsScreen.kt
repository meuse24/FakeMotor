package info.meuse24.fakemotor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.DriveStyle
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.SensorErrors
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(model: EngineViewModel, modifier: Modifier = Modifier) {
    val settings = model.controls.settings
    val errors = settings.sensorErrors
    fun changeErrors(transform: (SensorErrors) -> SensorErrors) =
        model.changeSettings { it.copy(sensorErrors = transform(it.sensorErrors)) }
    ScreenColumn(modifier) {
        Title(stringResource(R.string.screen_settings))
        Section(stringResource(R.string.section_engine))
        // In einer Zeile wären die Namen auf schmalen Handys kaum lesbar.
        EngineProfile.all.chunked(3).forEach { row ->
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                row.forEachIndexed { index, profile ->
                    SegmentedButton(
                        selected = model.controls.profile === profile,
                        onClick = { model.selectProfile(profile) },
                        shape = SegmentedButtonDefaults.itemShape(index, row.size),
                        icon = {},
                    ) { FitText(stringResource(profile.label), 14, color = LocalContentColor.current) }
                }
            }
        }
        PowerSlider(model, Modifier.fillMaxWidth())
        VolumeSlider(model)
        SwitchRow(stringResource(R.string.theme_song), model.themeSong, model::changeThemeSong)

        Section(stringResource(R.string.section_units))
        UnitRow(SpeedUnit.entries, model.speedUnit, { it.symbol }, model::changeSpeedUnit)
        UnitRow(TemperatureUnit.entries, model.temperatureUnit, { it.symbol }, model::changeTemperatureUnit)

        Section(stringResource(R.string.section_gearbox))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            DriveStyle.entries.forEachIndexed { index, style ->
                SegmentedButton(
                    selected = settings.style == style,
                    onClick = { model.changeSettings { it.copy(style = style) } },
                    shape = SegmentedButtonDefaults.itemShape(index, DriveStyle.entries.size),
                ) { Text(stringResource(style.label), maxLines = 1) }
            }
        }
        SwitchRow(stringResource(R.string.manual_shift), settings.manualShift) { on ->
            model.changeSettings { it.copy(manualShift = on) }
        }
        LabeledSlider(stringResource(R.string.shift_strength), percent(settings.shiftStrength), settings.shiftStrength, onFinished = model::previewShift) { v ->
            model.changeSettings { it.copy(shiftStrength = v) }
        }
        LabeledSlider(
            stringResource(R.string.shift_sound), percent(settings.shiftSound), settings.shiftSound, 0f..2f,
            onFinished = model::previewShift,
        ) { v ->
            model.changeSettings { it.copy(shiftSound = v) }
        }

        Section(stringResource(R.string.section_reaction))
        LabeledSlider(stringResource(R.string.response), percent(settings.response), settings.response) { v ->
            model.changeSettings { it.copy(response = v) }
        }
        LabeledSlider(
            stringResource(R.string.brake_threshold), "%.1f m/s²".format(settings.brakeThreshold),
            settings.brakeThreshold, -3f..-0.8f,
        ) { v -> model.changeSettings { it.copy(brakeThreshold = v) } }

        Section(stringResource(R.string.section_output))
        OutputChoice.entries.forEach { choice ->
            Row(
                Modifier.fillMaxWidth().height(48.dp)
                    .selectable(model.output == choice, role = Role.RadioButton) {
                        model.selectOutput(choice)
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = model.output == choice, onClick = null)
                Text(stringResource(choice.label), Modifier.padding(start = 12.dp))
            }
        }
        if (model.status.playing && !model.status.isRoutedTo(model.output)) {
            Text(
                stringResource(R.string.output_actual, model.status.routedLabel()),
                color = MaterialTheme.colorScheme.error,
            )
        }

        Section(stringResource(R.string.section_simulation))
        SwitchRow(stringResource(R.string.sim_gps), errors.gpsEnabled) { on -> changeErrors { it.copy(gpsEnabled = on) } }
        LabeledSlider(
            stringResource(R.string.sim_gps_delay), millis(errors.gpsDelaySeconds), errors.gpsDelaySeconds, 0f..2f,
        ) { v -> changeErrors { it.copy(gpsDelaySeconds = v) } }
        LabeledSlider(
            stringResource(R.string.sim_gps_noise), "%.1f m/s".format(errors.gpsNoiseMps), errors.gpsNoiseMps, 0f..2f,
        ) { v -> changeErrors { it.copy(gpsNoiseMps = v) } }
        LabeledSlider(
            stringResource(R.string.sim_acceleration_noise), "%.2f m/s²".format(errors.accelerationNoise),
            errors.accelerationNoise,
        ) { v -> changeErrors { it.copy(accelerationNoise = v) } }
        LabeledSlider(
            stringResource(R.string.sim_sound_delay), millis(model.controls.soundDelaySeconds),
            model.controls.soundDelaySeconds, 0f..0.5f,
        ) { v -> model.change { it.copy(soundDelaySeconds = v) } }

        ResetButton(model)
    }
}

@Composable
private fun <T> UnitRow(units: List<T>, selected: T, symbol: (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        units.forEachIndexed { index, unit ->
            SegmentedButton(
                selected = selected == unit,
                onClick = { onSelect(unit) },
                shape = SegmentedButtonDefaults.itemShape(index, units.size),
            ) { Text(symbol(unit), maxLines = 1) }
        }
    }
}

@Composable
private fun ResetButton(model: EngineViewModel) {
    var asking by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { asking = true }) { Text(stringResource(R.string.reset)) }
    if (!asking) return
    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(R.string.reset_title)) },
        text = { Text(stringResource(R.string.reset_text)) },
        confirmButton = {
            TextButton(onClick = { model.resetSettings(); asking = false }) { Text(stringResource(R.string.reset_confirm)) }
        },
        dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label)
        Switch(checked = checked, onCheckedChange = null)
    }
}

private fun millis(seconds: Float) = "${(seconds * 1000).roundToInt()} ms"
