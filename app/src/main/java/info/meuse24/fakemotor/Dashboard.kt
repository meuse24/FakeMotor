package info.meuse24.fakemotor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import info.meuse24.fakemotor.core.ThermalState
import kotlin.math.*

/** Drehzahlmesser mit Temperaturen und Fußzeile; bei wenig Platz nur ein Balken. */
@Composable
fun Dashboard(model: EngineViewModel, modifier: Modifier) {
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
            val dialHeight = radius * 1.34f
            val free = maxHeight - dialHeight - 30.dp
            if (!controls.sprintActive && free >= 30.dp) {
                CockpitMeters(model, Modifier.align(Alignment.TopCenter).padding(top = dialHeight)
                    .fillMaxWidth().height(free))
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

val ThermalState.tint: Color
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
    Spacer(Modifier.fillMaxSize().graphicsLayer().drawWithCache {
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
