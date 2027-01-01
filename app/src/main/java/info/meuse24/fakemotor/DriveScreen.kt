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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Check
import androidx.compose.animation.core.animateFloatAsState
import info.meuse24.fakemotor.core.DriveMode
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.Scenario

@Composable
internal fun DriveScreen(model: EngineViewModel, modifier: Modifier, navigate: (Screen) -> Unit) {
    val controls = model.controls
    KeepScreenOn(controls.ignitionOn)
    BoxWithConstraints(modifier.fillMaxSize().cockpitFinish(), contentAlignment = Alignment.Center) {
        val wide = maxWidth > maxHeight && maxWidth >= 440.dp
        val roomy = maxHeight >= 665.dp
        val gap = when {
            roomy -> 10.dp
            maxHeight < 390.dp -> 0.dp
            else -> 4.dp
        }
        val driving = controls.mode == DriveMode.DRIVE
        val real = controls.mode == DriveMode.REAL
        val pedals = @Composable { space: Modifier ->
            val area = space.tourTarget(TourStep.CONTROLS)
            if (controls.mode == DriveMode.MANUAL) {
                DynoControls(model, area)
            } else if (real) RealDrivePanel(model, area)
            else Pedals(model, area, showShift = !wide)
        }
        // Auch im geteilten Fenster Platz für beide Schalttasten und die Zündung lassen.
        val minPedals = if (driving) 96.dp else 160.dp
        val rows = if (controls.sprintActive) 4 else if (driving) 3 else 2
        val rightHeight = minPedals + 8.dp + (if (driving) 48.dp else 0.dp)
        val ignitionLeft = wide && maxHeight < rightHeight + 48.dp
        val minHeight = if (wide) {
            val leftHeight = 48.dp + 30.dp + (if (controls.sprintActive) 48.dp else 0.dp)
            maxOf(rightHeight, leftHeight + 48.dp)
        } else {
            minPedals + 30.dp + 48.dp * rows
        }
        val layout = if (maxHeight < minHeight) {
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).height(minHeight)
        } else Modifier.fillMaxSize()
        if (wide) {
            val selector = driving && controls.scenario == null
            val compact = selector && maxWidth < 620.dp
            val margin = if (compact) 6.dp else 12.dp
            val spacing = if (compact) 6.dp else 12.dp
            Row(layout.padding(horizontal = margin), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                if (selector) {
                    val width = (this@BoxWithConstraints.maxWidth * .135f).coerceIn(56.dp, 112.dp)
                    Column(Modifier.width(width).fillMaxHeight()) {
                        Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                            M24Logo(Modifier.widthIn(max = 86.dp).fillMaxWidth(.9f))
                        }
                        GearSelector(model, Modifier.weight(1f).fillMaxWidth().padding(bottom = 4.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Header(model, navigate, showLogo = !selector)
                    Dashboard(model, Modifier.weight(1f))
                    if (controls.sprintActive) SprintClock(model)
                    if (ignitionLeft) IgnitionButton(model, Modifier.fillMaxWidth().height(48.dp))
                }
                Column(Modifier.weight(1f).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
                    if (driving) Crossfade(controls.sprintActive, animationSpec = tween(200)) { sprint ->
                        if (sprint) SprintActions(model) else TripRow(model)
                    }
                    pedals(Modifier.weight(1f).fillMaxWidth())
                    if (!ignitionLeft) IgnitionButton(model, Modifier.fillMaxWidth().height(48.dp))
                }
            }
        } else {
            Column(
                Modifier.widthIn(max = 510.dp).then(layout).padding(horizontal = 16.dp, vertical = gap),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                Header(model, navigate)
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
                            TripRow(model)
                        }
                    }
                }
                val available = maxOf(this@BoxWithConstraints.maxHeight, minHeight) - 48.dp * rows - gap * (rows + 3)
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
        if (controls.sprintActive) {
            val result = model.sprintReading?.result
            SprintFireworks(result?.takeIf { it.last() < (model.sprintBest?.last() ?: Int.MAX_VALUE) }, model::celebrate)
        }
    }
}

@Composable
private fun Header(model: EngineViewModel, navigate: (Screen) -> Unit, showLogo: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    BoxWithConstraints {
        // Wenig Platz oder große Schrift: Der Motorname geht vor.
        val textWidth = maxWidth / LocalDensity.current.fontScale
        val roomy = textWidth >= 330.dp
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showLogo) M24Logo(Modifier.height(if (roomy) 28.dp else 18.dp))
            Box(Modifier.weight(1f).padding(start = if (showLogo) 6.dp else 0.dp, end = 4.dp)) {
                Row(
                    Modifier.fillMaxSize().tourTarget(TourStep.ENGINE).clip(RoundedCornerShape(9.dp))
                        .clickable(enabled = !model.sprintLocked) { open = true }
                        .padding(vertical = 6.dp).cockpitFrame().padding(start = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FitText(stringResource(model.controls.profile.label), 18, Modifier.weight(1f, false))
                    FitText(ps(model.controls.powerPs), 12, Modifier.padding(start = 7.dp).widthIn(max = 58.dp), Lime)
                    Icon(Icons.Default.ArrowDropDown, null)
                }
                DropdownMenu(open, onDismissRequest = { open = false }, containerColor = Panel) {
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
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.screen_workshop)) },
                        leadingIcon = { ScreenIcon(Screen.WORKSHOP) },
                        onClick = { open = false; navigate(Screen.WORKSHOP) },
                    )
                }
            }
            MainMenu(model, navigate, compact = textWidth < 280.dp)
        }
    }
}

@Composable
private fun MainMenu(model: EngineViewModel, navigate: (Screen) -> Unit, compact: Boolean) {
    var open by remember { mutableStateOf(false) }
    val controls = model.controls
    val current = if (controls.sprintActive) R.string.sprint_tab else controls.mode.label
    val label = stringResource(current)
    val title = stringResource(R.string.main_menu)
    Box {
        Row(
            Modifier.height(48.dp).widthIn(min = 48.dp, max = 112.dp).tourTarget(TourStep.MENU)
                .clip(RoundedCornerShape(9.dp))
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = title; stateDescription = label }
                .padding(vertical = 6.dp)
                .cockpitFrame().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            if (compact) {
                Icon(Icons.Default.Menu, null, tint = Lime)
            } else {
                FitText(label, 13, Modifier.weight(1f, false))
                Icon(Icons.Default.Menu, null, Modifier.padding(start = 4.dp).size(18.dp), tint = Lime)
            }
        }
        DropdownMenu(open, onDismissRequest = { open = false }, containerColor = Panel) {
            // Sprint ist eine Sonderform des Simulators.
            for (mode in listOf(DriveMode.DRIVE, null, DriveMode.REAL, DriveMode.MANUAL)) {
                val id = mode?.label ?: R.string.sprint_tab
                val selected = id == current
                DropdownMenuItem(
                    enabled = !model.sprintLocked,
                    text = { Text(stringResource(id), color = if (selected) Lime else LocalContentColor.current) },
                    modifier = Modifier.semantics { this.selected = selected },
                    trailingIcon = { if (selected) Icon(Icons.Default.Check, null, tint = Lime) },
                    onClick = {
                        open = false
                        if (!selected) {
                            if (mode == null) model.selectSprint(true)
                            else model.change {
                                it.copy(mode = mode, pedal = 0f, brake = 0f,
                                    settings = it.settings.copy(sprintEnabled = false))
                            }
                        }
                    },
                )
            }
            HorizontalDivider()
            for (page in listOf(Screen.WORKSHOP, Screen.SETTINGS, Screen.DIAGNOSTICS, Screen.INFO)) {
                DropdownMenuItem(
                    text = { Text(stringResource(page.label)) },
                    leadingIcon = { ScreenIcon(page) },
                    onClick = {
                        open = false
                        navigate(page)
                    },
                )
            }
        }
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
    val manual = model.controls.settings.manualShift
    val position by animateFloatAsState(if (manual) 1f else 0f, tween(160), label = "ShiftMode")
    Row(modifier.height(48.dp).shiftHousing().selectableGroup()) {
        for (hand in listOf(false, true)) {
            val highlight = if (hand) position else 1f - position
            val description = stringResource(if (hand) R.string.shift_manual else R.string.shift_automatic)
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .selectable(manual == hand, role = Role.RadioButton) {
                        model.changeSettings { it.copy(manualShift = hand) }
                    }.shiftKey(first = !hand, highlight = highlight, horizontal = true),
                contentAlignment = Alignment.Center,
            ) {
                FitText(if (hand) description else stringResource(R.string.shift_auto_short), 14,
                    Modifier.clearAndSetSemantics { contentDescription = description },
                    lerp(Mist, Lime, highlight))
            }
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
            .cockpitFrame().clickable { open = true }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showTitle) FitText(title, 12, Modifier.weight(1f), Mist)
            FitText(stringResource(model.controls.scenario?.label ?: R.string.trip_self), 15, if (showTitle) Modifier else Modifier.weight(1f))
            Icon(Icons.Default.ArrowDropDown, if (showTitle) null else title, tint = Lime)
        }
        DropdownMenu(open, onDismissRequest = { open = false }, containerColor = Panel) {
            (listOf(null) + Scenario.entries).forEach { scenario ->
                DropdownMenuItem(text = { Text(stringResource(scenario?.label ?: R.string.trip_self)) }, onClick = {
                    open = false
                    model.change { it.copy(scenario = scenario, pedal = 0f, brake = 0f) }
                })
            }
        }
    }
}
