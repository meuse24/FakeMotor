package info.meuse24.fakemotor

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import info.meuse24.fakemotor.core.DriveMode
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.Scenario

@Composable
fun DriveScreen(model: EngineViewModel, modifier: Modifier = Modifier) {
    val controls = model.controls
    KeepScreenOn(controls.ignitionOn)
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val wide = maxWidth > maxHeight && maxWidth >= 500.dp
        val roomy = maxHeight >= 665.dp
        val gap = when {
            roomy -> 10.dp
            maxHeight < 390.dp -> 0.dp
            else -> 4.dp
        }
        val driving = controls.mode == DriveMode.DRIVE
        val real = controls.mode == DriveMode.REAL
        val pedals = @Composable { area: Modifier ->
            if (controls.mode == DriveMode.MANUAL) {
                Column(area, verticalArrangement = Arrangement.Center) {
                    LabeledSlider(
                        stringResource(R.string.rpm), rpmText(controls.manualRpm), controls.manualRpm,
                        controls.profile.idleRpm..controls.profile.redlineRpm,
                    ) { v -> model.change { it.copy(manualRpm = v) } }
                    LabeledSlider(stringResource(R.string.load), percent(controls.manualLoad), controls.manualLoad) { v ->
                        model.change { it.copy(manualLoad = v) }
                    }
                }
            } else if (real) RealDrivePanel(model, area)
            else Pedals(model, area, showShift = true)
        }
        if (wide) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Header(model)
                    Dashboard(model, Modifier.weight(1f))
                    Crossfade(controls.sprintActive, animationSpec = tween(200)) { sprint ->
                        if (sprint) SprintClock(model) else Modes(model)
                    }
                }
                Column(Modifier.weight(1f).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
                    if (driving) Crossfade(controls.sprintActive, animationSpec = tween(200)) { sprint ->
                        if (sprint) SprintActions(model) else TripRow(model)
                    }
                    pedals(Modifier.weight(1f).fillMaxWidth())
                    IgnitionButton(model, Modifier.fillMaxWidth().height(48.dp))
                }
            }
        } else {
            Column(
                Modifier.widthIn(max = 510.dp).fillMaxSize().padding(horizontal = 16.dp, vertical = gap),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                Header(model)
                Dashboard(model, Modifier.weight(1.35f))
                if (driving) {
                    Crossfade(controls.sprintActive, animationSpec = tween(200)) { sprint ->
                        if (sprint) {
                            Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(10.dp))) {
                                SprintClock(model)
                                Spacer(Modifier.height(gap))
                                SprintActions(model)
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                                Modes(model)
                                TripRow(model)
                            }
                        }
                    }
                } else Modes(model)
                val available = this@BoxWithConstraints.maxHeight - 48.dp * (if (driving) 4 else 3) - gap * 7
                val minArea = if (controls.mode == DriveMode.MANUAL || real) 160.dp else 128.dp
                val area = if (available < minArea * 2.35f) {
                    Modifier.height(minOf(minArea, (available - 30.dp).coerceAtLeast(96.dp)))
                } else Modifier.weight(1f)
                pedals(area.fillMaxWidth())
                IgnitionButton(model, Modifier.fillMaxWidth().height(if (roomy) 58.dp else 48.dp))
                if (roomy) Row(verticalAlignment = Alignment.CenterVertically) {
                    val volumeLabel = stringResource(R.string.volume)
                    FitText(volumeLabel, 13, Modifier.weight(.32f), Mist)
                    RacingSlider(controls.volume, { v -> model.change { it.copy(volume = v) } },
                        Modifier.weight(.55f).semantics { contentDescription = volumeLabel })
                    FitText(percent(controls.volume), 13, Modifier.weight(.17f).padding(start = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun Header(model: EngineViewModel) {
    var open by remember { mutableStateOf(false) }
    BoxWithConstraints {
        // Wenig Platz oder große Schrift: Der Motorname geht vor.
        val roomy = maxWidth / LocalDensity.current.fontScale >= 330.dp
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            M24Logo(Modifier.height(if (roomy) 28.dp else 18.dp))
            Box(Modifier.weight(1f).padding(start = 10.dp)) {
                Row(Modifier.fillMaxHeight().clickable(enabled = !model.sprintLocked) { open = true }, verticalAlignment = Alignment.CenterVertically) {
                    FitText(stringResource(model.controls.profile.label), 18, Modifier.weight(1f, false))
                    FitText(ps(model.controls.powerPs), 12, Modifier.padding(start = 7.dp).widthIn(max = 58.dp), Lime)
                    Icon(Icons.Default.ArrowDropDown, null)
                }
                DropdownMenu(open, onDismissRequest = { open = false }) {
                    EngineProfile.all.forEach { profile ->
                        val degrees = model.temperatureOf(profile)
                        val state = profile.thermal.state(degrees)
                        val description = stringResource(state.label)
                        DropdownMenuItem(text = { Text(stringResource(profile.label)) }, trailingIcon = {
                            FitText(model.temperatureUnit.text(degrees), 14,
                                Modifier.semantics { stateDescription = description }, state.tint)
                        }, onClick = {
                            open = false
                            model.selectProfile(profile)
                        })
                    }
                    PowerSlider(model, Modifier.width(280.dp).padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
            FitText(stringResource(if (model.controls.mode == DriveMode.REAL) R.string.badge_gps else R.string.badge_simulation), 11, Modifier.widthIn(max = 91.dp).border(1.dp, Steel, RoundedCornerShape(5.dp)).padding(6.dp, 4.dp), Mist)
        }
    }
}

@Composable
private fun Modes(model: EngineViewModel) {
    Row(Modifier.fillMaxWidth().height(48.dp).background(Panel, RoundedCornerShape(10.dp))) {
        DriveMode.entries.forEach { mode ->
            ChoiceTab(stringResource(mode.label), 14, model.controls.mode == mode, Role.Tab) {
                model.change { it.copy(mode = mode, pedal = 0f, brake = 0f) }
            }
            if (mode == DriveMode.DRIVE) {
                ChoiceTab(stringResource(R.string.sprint_tab), 14, false, Role.Tab) { model.selectSprint(true) }
            }
        }
    }
}

/** Eine von mehreren Tasten nebeneinander; die gewählte ist hinterlegt und unterstrichen. */
@Composable
private fun RowScope.ChoiceTab(
    text: String, fontSize: Int, active: Boolean, role: Role, inset: Dp = 0.dp, onClick: () -> Unit,
) {
    Box(
        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(9.dp))
            .selectable(active, role = role, onClick = onClick)
            .padding(3.dp).background(if (active) Steel else Color.Transparent, RoundedCornerShape(7.dp))
            .padding(horizontal = inset),
        contentAlignment = Alignment.Center,
    ) {
        FitText(text, fontSize, color = if (active) Lime else Mist)
        if (active) Box(Modifier.align(Alignment.BottomCenter).size(28.dp, 2.dp).background(Lime))
    }
}

/** Fertige Fahrten schalten immer automatisch, deshalb gibt es die Schaltwahl nur beim Selbstfahren. */
@Composable
private fun TripRow(model: EngineViewModel) {
    val self = model.controls.scenario == null
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ScenarioPicker(model, Modifier.weight(1f), showTitle = !self)
        if (self) ShiftMode(model, Modifier.weight(1f))
    }
}

@Composable
private fun ShiftMode(model: EngineViewModel, modifier: Modifier) {
    Row(modifier.height(48.dp).background(Panel, RoundedCornerShape(9.dp)).selectableGroup()) {
        for (manual in listOf(false, true)) {
            ChoiceTab(
                stringResource(if (manual) R.string.shift_manual else R.string.shift_automatic), 13,
                model.controls.settings.manualShift == manual, Role.RadioButton, inset = 4.dp,
            ) { model.changeSettings { it.copy(manualShift = manual) } }
        }
    }
}

/** @param showTitle bei wenig Breite entfällt das Wort „Fahrt“ */
@Composable
private fun ScenarioPicker(model: EngineViewModel, modifier: Modifier, showTitle: Boolean) {
    var open by remember { mutableStateOf(false) }
    val title = stringResource(R.string.trip)
    Box(modifier) {
        Row(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(9.dp))
            .border(1.dp, Steel, RoundedCornerShape(9.dp)).clickable { open = true }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showTitle) FitText(title, 12, Modifier.weight(1f), Mist)
            FitText(stringResource(model.controls.scenario?.label ?: R.string.trip_self), 15, if (showTitle) Modifier else Modifier.weight(1f))
            Icon(Icons.Default.ArrowDropDown, if (showTitle) null else title, tint = Lime)
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            (listOf(null) + Scenario.entries).forEach { scenario ->
                DropdownMenuItem(text = { Text(stringResource(scenario?.label ?: R.string.trip_self)) }, onClick = {
                    open = false
                    model.change { it.copy(scenario = scenario, pedal = 0f, brake = 0f) }
                })
            }
        }
    }
}
