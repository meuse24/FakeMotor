package info.meuse24.fakemotor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
fun SettingsScreen(model: EngineViewModel, openSound: () -> Unit, openTour: () -> Unit) {
    val settings = model.controls.settings
    val errors = settings.sensorErrors
    fun changeErrors(transform: (SensorErrors) -> SensorErrors) =
        model.changeSettings { it.copy(sensorErrors = transform(it.sensorErrors)) }
    val controls = model.controls
    val sprint = controls.configuredSprint()
    val shiftMode = if (controls.sprintActive || settings.manualShift) R.string.shift_manual else R.string.shift_automatic
    val actualOutput = model.status.playing && !model.status.isRoutedTo(model.output)
    ScreenColumn(Modifier) {
        SettingsGroup(R.string.setup_engine_audio) {
            Setting(SettingIcon.ENGINE, stringResource(R.string.section_engine),
                "${stringResource(controls.profile.label)} · ${ps(settings.power(controls.profile))}") {
                if (model.sprintLocked) Text(stringResource(R.string.sprint_locked))
                else EngineProfile.all.chunked(3).forEach { row ->
                    ChoiceRow(row, controls.profile, model::selectProfile, showCheck = false) {
                        FitText(stringResource(it.label), 14, color = LocalContentColor.current)
                    }
                }
            }
            HorizontalDivider(Modifier.padding(start = 50.dp), color = Steel)
            Setting(SettingIcon.SOUND, stringResource(R.string.screen_sound),
                stringResource(R.string.setup_sound_hint), navigate = openSound)
            HorizontalDivider(Modifier.padding(start = 50.dp), color = Steel)
            Setting(SettingIcon.AUDIO, stringResource(R.string.setup_audio),
                if (actualOutput) stringResource(R.string.output_actual, model.status.routedLabel())
                else "${stringResource(model.output.label)} · ${percent(controls.volume)}", warning = actualOutput) {
                VolumeSlider(model)
                SwitchRow(stringResource(R.string.theme_song), model.themeSong, model::changeThemeSong)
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
                LabeledSlider(
                    stringResource(R.string.sim_sound_delay), millis(model.controls.soundDelaySeconds),
                    model.controls.soundDelaySeconds, 0f..0.5f,
                ) { v -> model.change { it.copy(soundDelaySeconds = v) } }
            }
        }
        SettingsGroup(R.string.setup_drive) {
            Setting(SettingIcon.GEARS, stringResource(R.string.setup_gears),
                "${stringResource(shiftMode)} · ${stringResource(settings.style.label)}") {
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
                Section(stringResource(R.string.section_reaction))
                LabeledSlider(stringResource(R.string.response), percent(settings.response), settings.response) { v ->
                    model.changeSettings { it.copy(response = v) }
                }
                LabeledSlider(
                    stringResource(R.string.brake_threshold), "%.1f m/s²".format(settings.brakeThreshold),
                    settings.brakeThreshold, -3f..-0.8f,
                ) { v -> model.changeSettings { it.copy(brakeThreshold = v) } }
            }
            HorizontalDivider(Modifier.padding(start = 50.dp), color = Steel)
            Setting(SettingIcon.SPRINT, stringResource(R.string.sprint_on),
                "0–${sprint.target} ${sprint.unit.symbol} · ${stringResource(if (sprint.lights) R.string.lights else R.string.setup_no_lights)}") {
                Text(stringResource(R.string.sprint_hint), style = MaterialTheme.typography.bodySmall)
                SprintSettings(model)
            }
            HorizontalDivider(Modifier.padding(start = 50.dp), color = Steel)
            Setting(SettingIcon.OBD, stringResource(R.string.obd_section), when {
                !model.obdConfig.enabled -> stringResource(R.string.setup_obd_off)
                model.obd.status != R.string.obd_idle -> obdLabel(model)
                model.obdConfig.elroq -> stringResource(R.string.obd_meb)
                else -> stringResource(R.string.setup_obd_standard)
            }) { ObdSettings(model) }
        }
        SettingsGroup(R.string.setup_general) {
            Setting(SettingIcon.UNITS, stringResource(R.string.section_units),
                "${model.speedUnit.symbol} · ${model.temperatureUnit.symbol}") {
                ChoiceRow(SpeedUnit.entries, model.speedUnit, model::changeSpeedUnit, enabled = !model.sprintLocked) { Text(it.symbol, maxLines = 1) }
                ChoiceRow(TemperatureUnit.entries, model.temperatureUnit, model::changeTemperatureUnit) {
                    Text(it.symbol, maxLines = 1)
                }
            }
            HorizontalDivider(Modifier.padding(start = 50.dp), color = Steel)
            Setting(SettingIcon.SIM, stringResource(R.string.section_simulation),
                stringResource(R.string.setup_sim_hint)) {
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
            }
        }
        val canLearn = !model.controls.ignitionOn && !model.belongsToCar
        OutlinedButton(onClick = openTour, enabled = canLearn, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.tour_restart))
        }
        if (!canLearn) Text(stringResource(R.string.tour_stop), style = MaterialTheme.typography.bodySmall)
        ResetButton(model)
    }
}

@Composable
private fun SettingsGroup(title: Int, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(title).uppercase(), Modifier.semantics { heading() }.padding(start = 4.dp),
            color = Mist, style = MaterialTheme.typography.labelMedium, letterSpacing = 1.3.sp)
        Surface(shape = RoundedCornerShape(16.dp), color = Panel) {
            Column { content() }
        }
    }
}

@Composable
private fun Setting(
    icon: SettingIcon, title: String, summary: String, warning: Boolean = false,
    navigate: (() -> Unit)? = null, content: @Composable () -> Unit = {},
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val state = stringResource(if (expanded) R.string.setup_expanded else R.string.setup_collapsed)
    val requester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    Column(Modifier.fillMaxWidth().bringIntoViewRequester(requester)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp)
                .semantics { if (navigate == null) stateDescription = state }
                .clickable(role = Role.Button) { if (navigate != null) navigate() else expanded = !expanded }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon == SettingIcon.SOUND) ScreenIcon(Screen.SOUND) else SettingGlyph(icon)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    color = if (expanded) Lime else MaterialTheme.colorScheme.onSurface)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = if (warning) Coral else Mist)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                Modifier.size(22.dp).rotate(if (navigate != null) 0f else if (expanded) -90f else 90f),
                tint = if (expanded || navigate != null) Lime else Mist)
        }
        if (expanded) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
            LaunchedEffect(Unit) {
                // In kurzen Fenstern die Überschrift und den Anfang der Optionen zusammen zeigen.
                requester.bringIntoView(Rect(0f, 0f, 1f, with(density) { 210.dp.toPx() }))
            }
        }
    }
}

private enum class SettingIcon(val path: String) {
    ENGINE("M2 9V17 M2 13H5 M5 8H8L10 6H14L16 8H19V12L22 10V19L19 17V19H10L7 16H5Z M9 3H15 M12 3V6"),
    SOUND(""),
    AUDIO("M3 9H7L12 5V19L7 15H3Z M16 9Q19 12 16 15 M19 6Q25 12 19 18"),
    GEARS("M5 5V19 M12 5V19 M19 5V12H5 M3 5H7 M10 5H14 M17 5H21 M3 19H7 M10 19H14"),
    SPRINT("M5 21V4C10 0 15 8 21 4V14C15 18 10 10 5 14 M5 9C10 5 15 13 21 9 M10 3V13 M16 5V15"),
    OBD("M3 6H21L19 16H5Z M8 10H8.2 M12 10H12.2 M16 10H16.2 M12 16V21"),
    UNITS("M2 6H22V18H2Z M6 6V12 M10 6V10 M14 6V12 M18 6V10"),
    SIM("M2 13H6L10 4L15 20L18 13H22"),
}

@Composable
private fun SettingGlyph(icon: SettingIcon) {
    val path = remember(icon) { PathParser().parsePathString(icon.path).toPath() }
    Canvas(Modifier.size(22.dp)) {
        scale(size.width / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(path, Lime, style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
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
