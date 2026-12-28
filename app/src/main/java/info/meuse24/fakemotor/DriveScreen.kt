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
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import info.meuse24.fakemotor.core.DriveMode
import info.meuse24.fakemotor.core.EngineProfile
import info.meuse24.fakemotor.core.ThermalState
import info.meuse24.fakemotor.core.Scenario
import kotlin.math.*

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

@Composable
private fun Dashboard(model: EngineViewModel, modifier: Modifier) {
    val controls = model.controls
    val status = if (controls.sprintActive) model.status else model.calmStatus
    val drive = status.drive
    val driving = controls.mode.hasDrive
    val limit = controls.profile.redlineRpm
    val rpm = ((status.rpm / 10).roundToInt() * 10).toString()
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val radius = minOf(maxWidth * .49f, (maxHeight - 33.dp) / 1.34f)
        val footer = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(30.dp)
            .background(Panel, RoundedCornerShape(6.dp)).padding(horizontal = 9.dp)
        if (radius >= 85.dp) {
            Box(Modifier.align(Alignment.TopCenter).size(radius * 2, radius * 1.34f)) {
                RevScale(model, limit)
                Column(Modifier.align(Alignment.BottomCenter).width(radius).height(radius * .72f),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    FitText(if (driving) model.speedUnit.number(drive?.speed ?: 0f) else rpm,
                        (radius.value * if (driving) .44f else .32f).toInt(), Modifier.weight(1f, false), italic = true)
                    FitText(if (driving) model.speedUnit.symbol.uppercase() else stringResource(R.string.unit_rpm), 12, Modifier.heightIn(max = radius * .16f), Mist)
                }
            }
        }
        // Die Ecken neben dem runden Instrument sind frei, außer bei wenig Platz.
        if (radius >= 85.dp && cornerIsFree(maxWidth / 2, radius)) {
            OutsideTemperatureView(model, Modifier.align(Alignment.TopStart))
            val state = controls.profile.thermal.state(model.engineCelsius)
            val description = stringResource(state.label)
            val label = if (controls.profile.starship) R.string.temperature_reactor else R.string.temperature_engine
            val warning = if (state == ThermalState.OVERHEATED) "! " else ""
            Temperature(
                stringResource(label), warning + model.temperatureUnit.text(model.engineCelsius),
                state.tint, Modifier.align(Alignment.TopEnd).semantics { stateDescription = description },
            )
        }
        if (radius < 85.dp && maxHeight >= 54.dp) {
            Spacer(Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(.32f).drawBehind {
                val level = (model.status.rpm / limit).coerceIn(0f, 1f)
                val step = size.width / 32
                for (i in 0 until 32) {
                    val tint = if (i >= 29) Coral else Lime
                    drawRect(if (i < level * 32) tint else Steel, Offset(i * step, 0f), Size(step * .83f, size.height))
                }
            })
        }
        if (controls.sprintActive) {
            val result = model.sprintReading?.result
            SprintFireworks(result?.takeIf { it.last() < (model.sprintBest?.last() ?: Int.MAX_VALUE) }, model::celebrate)
        }
        Row(footer, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            val cell = Modifier.weight(1f, false)
            if (driving) {
                val gear by remember(model) { derivedStateOf { model.status.drive?.gear ?: model.controls.startingGear } }
                FitText(stringResource(R.string.value_gear, gearLabel(gear)), 15, cell, Lime)
                if (radius < 85.dp) FitText(model.speedUnit.text(drive?.speed ?: 0f), 16, cell)
                else FitText(stringResource(drive?.state?.label ?: R.string.engine_off), 13, cell, Mist)
            } else FitText(stringResource(R.string.value_load, percent(status.load)), 15, cell, Lime)
            FitText(stringResource(R.string.value_rpm, rpm), 14, cell)
        }
        val error by remember(model) { derivedStateOf { model.status.error } }
        error?.let { Text(it, Modifier.background(Panel), color = MaterialTheme.colorScheme.error) }
    }
}

private val ThermalState.tint: Color
    get() = when (this) {
        ThermalState.COLD -> Color(0xFF67BEFF)
        ThermalState.WARMING -> Color.White
        ThermalState.NORMAL -> Lime
        ThermalState.HOT -> Color(0xFFFFAB46)
        ThermalState.OVERHEATED -> Coral
    }

private val TemperatureSize = DpSize(48.dp, 32.dp)

/** Ob die innere Ecke des Feldes außerhalb des Kreises liegt; [halfWidth] zählt ab dessen Mitte. */
private fun cornerIsFree(halfWidth: Dp, radius: Dp): Boolean =
    hypot((halfWidth - TemperatureSize.width).value, (radius - TemperatureSize.height).value) > radius.value

/** Ohne Wert ein Strich; Antippen fragt nach dem ungefähren Standort oder versucht es noch einmal. */
@Composable
private fun OutsideTemperatureView(model: EngineViewModel, modifier: Modifier) {
    val label = stringResource(R.string.temperature_outside)
    val celsius = model.outsideCelsius
    if (celsius != null) {
        Temperature(label, model.temperatureUnit.text(celsius), Mist, modifier)
        return
    }
    val location = rememberLocationRequest(model, precise = false)
    // Größer als die Schrift, damit sich die Stelle gut treffen lässt
    Box(modifier.size(TemperatureSize.width, 48.dp).clickable(
        onClickLabel = stringResource(R.string.fetch_outside), role = Role.Button,
    ) { if (model.mayLocate()) model.refreshOutside() else location.ask() }) {
        Temperature(label, "–", Lime, Modifier)
    }
}

@Composable
private fun Temperature(label: String, value: String, color: Color, modifier: Modifier) {
    Column(
        modifier.size(TemperatureSize).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FitText(label, 9, Modifier.height(13.dp), Mist)
        FitText(value, 13, Modifier.height(19.dp), color)
    }
}

@Composable
private fun RevScale(model: EngineViewModel, limit: Float) {
    val thousands = ceil(limit / 1000f).toInt()
    val max = thousands * 1000f
    Spacer(Modifier.fillMaxSize().drawWithCache {
        val r = size.width / 2
        val hub = Offset(r, r)
        val start = 164f
        val sweep = 212f
        val red = sweep * limit / max
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        fun point(angle: Float, distance: Float): Offset {
            val a = Math.toRadians(angle.toDouble())
            return hub + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * distance)
        }
        val glow = Brush.radialGradient(listOf(Panel, Color.Transparent), hub, r)
        val ticks = thousands * 10
        val ends = List(ticks + 1) { point(start + sweep * it / ticks, .86f) }
        val starts = List(ticks + 1) {
            point(start + sweep * it / ticks, if (it % 10 == 0) .77f else if (it % 5 == 0) .80f else .83f)
        }
        val labels = List(thousands + 1) { point(start + sweep * it / thousands, .66f) }
        val numbers = labels.indices.map { it.toString() }
        val ring = Stroke(r * .067f)
        val rim = Stroke(r * .009f)
        val bounds = Size(r * 1.84f, r * 1.84f)
        val origin = Offset(r * .08f, r * .08f)
        val needle = Path().apply {
            moveTo(r * 1.995f, r)
            lineTo(r * 1.72f, r - r * .025f)
            lineTo(r * 1.72f, r + r * .025f)
            close()
        }
        // Das Zifferblatt nur bei Größen- oder Profilwechsel neu aufzeichnen.
        val dial = obtainGraphicsLayer()
        dial.record {
            drawRect(glow)
            drawArc(Steel, start, sweep, false, origin, bounds, style = ring)
            drawArc(Coral, start + red, sweep - red, false, origin, bounds, style = ring)
            drawArc(Mist, start, sweep, false, Offset(r * .018f, r * .018f), Size(1.964f * r, 1.964f * r), style = rim)
            for (i in ends.indices) {
                val major = i % 10 == 0
                val color = if (i * 100 >= limit) Coral else if (major) Color.White else Mist
                drawLine(color, starts[i], ends[i], if (major) .017f * r else .006f * r)
            }
            // Auch Android spielt diese Aufzeichnung erneut ab, daher die Größe jedes Mal setzen.
            paint.textSize = r * .103f
            for (i in labels.indices) {
                paint.color = (if (i * 1000 >= limit) Coral else Color.White).toArgb()
                drawContext.canvas.nativeCanvas.drawText(numbers[i], labels[i].x, labels[i].y + r * .035f, paint)
            }
            paint.color = Mist.toArgb()
            paint.textSize = r * .067f
            drawContext.canvas.nativeCanvas.drawText("× 1000", r, r * .44f, paint)
        }
        onDrawBehind {
            drawLayer(dial)
            val rpm = model.status.rpm.coerceIn(0f, max)
            val angle = sweep * rpm / max
            drawArc(if (rpm >= limit * .94f) Coral else Lime, start, angle, false, origin, bounds, style = ring)
            for (i in 0..8) {
                val lit = rpm >= limit * (.6f + i * .045f)
                val color = when { !lit -> Steel; i >= 7 -> Coral; i >= 5 -> Color(0xFFFFB23C); else -> Lime }
                drawCircle(color, r * .022f, Offset(r * (.68f + i * .08f), r * .53f))
            }
            rotate(start + angle, hub) { drawPath(needle, Color.White) }
        }
    })
}
