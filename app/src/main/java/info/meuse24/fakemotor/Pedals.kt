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
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (driving) {
            Pedal(
                stringResource(R.string.pedal_brake), gas = false, if (automatic) drive?.brake ?: 0f else controls.brake, !automatic,
                Modifier.weight(1f).fillMaxHeight(),
            ) { v -> model.change { if (it.brake == v) it else it.copy(brake = v) } }
        }
        if (driving && showShift && controls.driveSettings.manualShift) {
            val gear by remember(model) { derivedStateOf { model.status.drive?.gear ?: model.controls.startingGear } }
            ShiftPaddles(gear, model::shift, Modifier.width(72.dp).fillMaxHeight())
        }
        if (driving && showShift && !automatic && !controls.driveSettings.manualShift) {
            Column(Modifier.width(64.dp).fillMaxHeight().shiftHousing()) {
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
        // Ohne laufenden Motor bleibt das Gaspedal wirkungslos.
        val on = controls.ignitionOn
        Pedal(
            stringResource(R.string.pedal_gas), gas = true, if (automatic) drive?.pedal ?: 0f else controls.pedal, on && !automatic,
            Modifier.weight(1f).fillMaxHeight().alpha(if (on) 1f else .45f),
        ) { v -> model.change { if (it.pedal == v) it else it.copy(pedal = v) } }
    }
}

internal fun gearLabel(gear: Int) = if (gear == 0) "N" else gear.toString()

/** Liegt zwischen Bremse und Gas: Ein Daumen hält das Gas, der andere schaltet. */
@Composable
private fun ShiftPaddles(gear: Int, onShift: (Int) -> Unit, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val showGear = maxHeight >= 122.dp
        Column(Modifier.fillMaxSize().shiftHousing(), horizontalAlignment = Alignment.CenterHorizontally) {
            ShiftPaddle("+", stringResource(R.string.shift_up), Modifier.weight(1f), upper = true) { onShift(1) }
            if (showGear) {
                FitText(gearLabel(gear), 18, Modifier.heightIn(max = 26.dp), Lime)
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

    fun pressure(y: Float) = if (height > 0f) ((bottom - y) / height).coerceIn(0f, 1f) else 0f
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
            .background(Panel).border(1.dp, if (pedal > 0) accent else Steel, shape)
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
        val edge = 1.dp.toPx()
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
                drawRoundRect(Color.White.copy(.55f), origin, plate, radius, style = Stroke(edge))
                for (i in 0 until rows) {
                    val pos = origin + Offset(width * .16f, height * (.08f + (i + .5f) * .84f / rows) - slot.height / 2)
                    drawRoundRect(Color.White.copy(.5f), pos + Offset(0f, edge), slot, round)
                    drawRoundRect(Ink, pos, slot, round)
                    drawRoundRect(Panel, pos + Offset(0f, edge), slot.copy(height = slot.height * .6f), round)
                }
            }
        }
    })
}
