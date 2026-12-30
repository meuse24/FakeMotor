package info.meuse24.fakemotor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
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
import info.meuse24.fakemotor.core.sprintLimit

@Composable
fun SettingsScreen(model: EngineViewModel, openSound: () -> Unit) {
    val settings = model.controls.settings
    val errors = settings.sensorErrors
    fun changeErrors(transform: (SensorErrors) -> SensorErrors) =
        model.changeSettings { it.copy(sensorErrors = transform(it.sensorErrors)) }
    ScreenColumn(Modifier) {
        Section(stringResource(R.string.section_engine))
        // In einer Zeile wären die Namen auf schmalen Handys kaum lesbar.
        if (!model.sprintLocked) EngineProfile.all.chunked(3).forEach { row ->
            ChoiceRow(row, model.controls.profile, model::selectProfile, showCheck = false) {
                FitText(stringResource(it.label), 14, color = LocalContentColor.current)
            }
        }
        OutlinedButton(onClick = openSound, modifier = Modifier.fillMaxWidth()) {
            ScreenIcon(Screen.SOUND)
            Text(stringResource(R.string.screen_sound), Modifier.weight(1f).padding(horizontal = 12.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        }
        VolumeSlider(model)
        SwitchRow(stringResource(R.string.theme_song), model.themeSong, model::changeThemeSong)

        ObdSettings(model)

        Section(stringResource(R.string.section_units))
        ChoiceRow(SpeedUnit.entries, model.speedUnit, model::changeSpeedUnit, enabled = !model.sprintLocked) { Text(it.symbol, maxLines = 1) }
        ChoiceRow(TemperatureUnit.entries, model.temperatureUnit, model::changeTemperatureUnit) {
            Text(it.symbol, maxLines = 1)
        }

        Section(stringResource(R.string.section_gearbox))
        ChoiceRow(DriveStyle.entries, settings.style, { style -> model.changeSettings { it.copy(style = style) } }) {
            Text(stringResource(it.label), maxLines = 1)
        }
        if (!model.controls.sprintActive) {
            SwitchRow(stringResource(R.string.manual_shift), settings.manualShift) { on ->
                model.changeSettings { it.copy(manualShift = on) }
            }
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

        Section(stringResource(R.string.sprint_on))
        Text(stringResource(R.string.sprint_hint), style = MaterialTheme.typography.bodySmall)
        SprintSettings(model)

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
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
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
internal fun <T> ChoiceRow(
    options: List<T>, selected: T?, onSelect: (T) -> Unit, showCheck: Boolean = true, enabled: Boolean = true,
    label: @Composable (T) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = selected == option,
                enabled = enabled,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                icon = { if (showCheck) SegmentedButtonDefaults.Icon(selected == option) },
            ) { label(option) }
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
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp, top = 4.dp, bottom = 4.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun SprintSettings(model: EngineViewModel) {
    val controls = model.controls
    val settings = controls.settings
    val key = controls.sprintKey ?: controls.configuredSprint()
    val stored = remember(key, controls.sprintActive, model.sprintBest) { model.configuredBest()?.last() }
    val limit = key.profile.sprintLimit(key.ps, key.unit, key.workshop)
    val best = model.sprintReading?.result?.last()?.let { minOf(it, stored ?: it) } ?: stored
    Text("${sprintClass(key)} · ${ps(key.ps)} · ${stringResource(R.string.sprint_best)} ${best?.let(::sprintTime) ?: "—"}")
    if (model.sprintLocked) {
        Text("0–${key.target} ${key.unit.symbol}")
        return
    }
    StartChoice(settings.sprintLights) { lights -> model.changeSettings { it.copy(sprintLights = lights) } }
    if (settings.sprintLights) Text(stringResource(R.string.lights_help), style = MaterialTheme.typography.bodySmall)
    fun target(speed: Int) = model.changeSettings { it.copy(sprintTarget = speed) }
    val presets = key.unit.sprintPresets.filter { it <= limit }
    if (presets.isNotEmpty()) ChoiceRow(presets, key.target, ::target, showCheck = false) { Text("$it") }
    LabeledSlider(
        stringResource(R.string.sprint_target), "0–${key.target} ${key.unit.symbol}",
        key.target.toFloat(), 10f..limit.toFloat(),
    ) { target((it / 5).roundToInt() * 5) }
    if (settings.sprintTarget > limit) Text(stringResource(R.string.sprint_limit, limit, settings.sprintTarget, key.unit.symbol))
}

private fun millis(seconds: Float) = "${(seconds * 1000).roundToInt()} ms"
