package info.meuse24.fakemotor

import androidx.compose.foundation.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.motionEventSpy
import androidx.compose.ui.platform.LocalView
import android.view.MotionEvent
import info.meuse24.fakemotor.core.DriveMode

/** Während einer fertigen Fahrt zeigen die Pedale nur an, was der virtuelle Fahrer tut. */
@Composable
internal fun Pedals(model: EngineViewModel, modifier: Modifier, showShift: Boolean = false) {
    val controls = model.controls
    val driving = controls.mode == DriveMode.DRIVE
    val automatic = driving && controls.scenario != null
    val drive = if (automatic) model.status.drive else null
    BoxWithConstraints(modifier) {
        val width = (maxWidth * .28f).coerceIn(48.dp, 104.dp)
        val gap = if (maxWidth < 300.dp) 6.dp else 12.dp
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            if (driving && showShift && !automatic) {
                GearSelector(model, Modifier.width(width).fillMaxHeight())
            }
            if (driving) {
                Pedal(
                    stringResource(R.string.pedal_brake), gas = false, if (automatic) drive?.brake ?: 0f else controls.brake, !automatic,
                    Modifier.weight(1f).fillMaxHeight(),
                ) { v -> model.change { if (it.brake == v) it else it.copy(brake = v) } }
            }
            // Ohne laufenden Motor bleibt das Gaspedal wirkungslos.
            val on = controls.ignitionOn
            Pedal(
                stringResource(R.string.pedal_gas), gas = true, if (automatic) drive?.pedal ?: 0f else controls.pedal, on && !automatic,
                Modifier.weight(1f).fillMaxHeight(), dimmed = !on,
            ) { v -> model.change { if (it.pedal == v) it else it.copy(pedal = v) } }
        }
    }
}

@Composable
internal fun GearSelector(model: EngineViewModel, modifier: Modifier) {
    val controls = model.controls
    if (controls.driveSettings.manualShift) {
        val gear by remember(model) { derivedStateOf { model.status.drive?.gear ?: model.controls.startingGear } }
        ShiftPaddles(gear, model::shift, modifier)
    } else {
        Column(modifier.shiftHousing()) {
            for (neutral in listOf(true, false)) {
                val selected = controls.settings.autoNeutral == neutral
                val label = stringResource(if (neutral) R.string.gear_neutral else R.string.gear_drive)
                Box(
                    Modifier.weight(1f)
                        .selectable(selected, role = Role.RadioButton) {
                            model.changeSettings { it.copy(autoNeutral = neutral) }
                        }.semantics { contentDescription = label }.shiftKey(neutral, if (selected) 1f else 0f),
                    contentAlignment = Alignment.Center,
                ) { FitText(if (neutral) "N" else "D", 24, color = if (selected) Lime else Mist) }
            }
        }
    }
}

internal fun gearLabel(gear: Int) = if (gear == 0) "N" else gear.toString()

/** Links schalten, rechts Gas geben. */
@Composable
private fun ShiftPaddles(gear: Int, onShift: (Int) -> Unit, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val showGear = maxHeight >= 122.dp
        Column(Modifier.fillMaxSize().shiftHousing(), horizontalAlignment = Alignment.CenterHorizontally) {
            ShiftPaddle("+", stringResource(R.string.shift_up), Modifier.weight(1f), upper = true) { onShift(1) }
            if (showGear) {
                FitText(gearLabel(gear), 18, Modifier.heightIn(max = 26.dp).gearDisplay().padding(horizontal = 6.dp), Lime, glow = true)
            }
            ShiftPaddle(if (gear == 1) "− N" else "−", stringResource(R.string.shift_down), Modifier.weight(1f), upper = false) {
                onShift(-1)
            }
        }
    }
}

/** Schaltet beim Berühren statt erst beim Loslassen. */
@Composable
private fun ShiftPaddle(symbol: String, description: String, modifier: Modifier, upper: Boolean, onShift: () -> Unit) {
    val currentOnShift by rememberUpdatedState(onShift)
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
                onClick { currentOnShift(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    currentOnShift()
                    pressed = true
                    try {
                        while (awaitPointerEvent().changes.any { it.id == down.id && it.pressed }) { /* Finger gehalten */ }
                    } finally {
                        pressed = false
                    }
                }
            }.shiftKey(upper, if (pressed) 1f else 0f),
        contentAlignment = Alignment.Center,
    ) { FitText(symbol, 28, color = if (pressed) Lime else Color.White) }
}

private val pedalLabelHeight = 30.dp

/** Zeichnung und Eingabe verwenden dieselben Kanten unterhalb der Beschriftung. */
private class PlateRange(areaHeight: Float, gas: Boolean) {
    val bottom = areaHeight * .92f
    val height = areaHeight * if (gas) .84f else .62f
    val top = bottom - height

    // Das obere Zehntel bleibt bei 100 %, damit der Daumen auf der Platte bleiben kann.
    private val travel = height * .9f
    fun pressure(y: Float) = if (travel > 0f) ((bottom - y) / travel).coerceIn(0f, 1f) else 0f
}

/** Je weiter oben der Finger liegt, desto stärker. Beim Loslassen geht das Pedal auf null. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun Pedal(
    label: String,
    gas: Boolean,
    pedal: Float,
    enabled: Boolean,
    modifier: Modifier,
    dimmed: Boolean = false,
    onPedal: (Float) -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val tapLabel = stringResource(R.string.pedal_tap)
    val accent = if (gas) Lime else Coral
    val view = LocalView.current
    val current by rememberUpdatedState(onPedal)
    var pulse by remember { mutableIntStateOf(0) }
    LaunchedEffect(pulse, enabled) {
        if (pulse == 0 || !enabled) return@LaunchedEffect
        try {
            current(.55f)
            kotlinx.coroutines.delay(350)
        } finally {
            current(0f)
            pulse = 0
        }
    }
    Box(
        modifier.clip(shape)
            .cockpitFrame(shape, if (pedal > 0) accent else Steel)
            .alpha(if (dimmed) .45f else 1f)
            .semantics {
                contentDescription = label
                stateDescription = percent(pedal)
                if (enabled) {
                    role = Role.Button
                    onClick(tapLabel) { pulse++; true }
                } else disabled()
            }
            .motionEventSpy { event ->
                // Direkte Koordinaten statt einer bis zum nächsten Bild extrapolierten Pedalposition.
                if (enabled && event.actionMasked == MotionEvent.ACTION_DOWN) {
                    view.requestUnbufferedDispatch(event)
                }
            }
            .pointerInput(enabled, gas) {
                if (!enabled) return@pointerInput
                val labelPx = pedalLabelHeight.roundToPx()
                awaitEachGesture {
                    try {
                        val down = awaitFirstDown()
                        val range = PlateRange((size.height - labelPx).toFloat(), gas)
                        down.consume()
                        current(range.pressure(down.position.y - labelPx))
                        while (true) {
                            val change = awaitPointerEvent().changes
                                .firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            current(range.pressure(change.position.y - labelPx))
                        }
                    } finally {
                        current(0f)
                    }
                }
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        MetalPlate(gas, pedal, accent)
        Row(Modifier.fillMaxWidth().height(pedalLabelHeight).padding(horizontal = 4.dp), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically) {
            FitText(label, 14, Modifier.weight(1.6f, false).clearAndSetSemantics {
                contentDescription = if (pedal > 0f || !enabled) "$label\n${percent(pedal)}" else "$label\n▲"
            })
            FitText(if (pedal > 0f || !enabled) percent(pedal) else "▲", 13,
                Modifier.padding(start = 2.dp).weight(1f, false), accent)
        }
    }
}

@Composable
private fun MetalPlate(gas: Boolean, pedal: Float, accent: Color) {
    val pressure by rememberUpdatedState(pedal)
    Spacer(Modifier.fillMaxSize().padding(top = pedalLabelHeight).drawWithCache {
        val range = PlateRange(size.height, gas)
        val w = size.width
        val height = range.height
        val width = minOf(w * .65f, height * if (gas) .42f else 1.12f)
        val top = range.top
        val left = (w - width) / 2
        val origin = Offset(left, top)
        val plate = Size(width, height)
        val radius = CornerRadius(minOf(height, width) * .17f)
        val metal = Brush.linearGradient(
            listOf(Color(0xFF89929B), Color(0xFFE2E6E9), Color(0xFF929BA5), Color(0xFF606973), Color(0xFFB7BFC6)),
            origin, Offset(left + width * .65f, top + height),
        )
        val rows = if (gas) 6 else 4
        val slot = Size(width * .68f, height * .48f / rows)
        val round = CornerRadius(slot.height / 2)
        val step = height / 15
        val bar = Size(minOf(5.dp.toPx(), w * .045f), step * .62f)
        val barX = if (gas) w * .11f - bar.width else w * .89f
        val edge = minOf(1.dp.toPx(), slot.height * .18f)
        val rubber = Brush.verticalGradient(listOf(Color.Black, Steel, Panel, Ink),
            startY = 0f, endY = slot.height.coerceAtLeast(1f))
        val bevel = Brush.linearGradient(listOf(Color.White.copy(.85f), Color.White.copy(.18f),
            Ink.copy(.72f)), origin, origin + Offset(width, height))
        onDrawBehind {
            val value = pressure
            for (i in 0 until 15) {
                val y = range.bottom - (i + .5f) * step - bar.height / 2
                drawRect(if (i < value * 15) accent else Steel, Offset(barX, y), bar)
            }
            // Beim Drücken bleiben die beiden Endpunkte des Regelwegs sichtbar.
            scale(1f - .09f * value, 1f) {
                val depth = edge * (1f - value)
                drawRoundRect(Ink, origin + Offset(0f, depth * 5), plate, radius)
                drawRoundRect(Steel, origin + Offset(0f, depth * 3), plate, radius)
                drawRoundRect(metal, origin, plate, radius)
                drawRoundRect(bevel, origin, plate, radius, style = Stroke(edge * 2))
                if (width > 24 * edge && edge > 0f) {
                    for (i in 1..16) {
                        val x = left + width * i / 17
                        drawLine(Color.White.copy(.13f), Offset(x, top + radius.y),
                            Offset(x, top + height - radius.y), edge * .45f)
                    }
                }
                for (i in 0 until rows) {
                    val pos = origin + Offset(width * .16f, height * (.08f + (i + .5f) * .84f / rows) - slot.height / 2)
                    drawRoundRect(Color.White.copy(.5f), pos + Offset(0f, edge), slot, round)
                    translate(pos.x, pos.y) {
                        drawRoundRect(rubber, Offset.Zero, slot, round)
                        drawRoundRect(Ink, Offset.Zero, slot, round, style = Stroke(edge))
                    }
                }
            }
        }
    })
}
