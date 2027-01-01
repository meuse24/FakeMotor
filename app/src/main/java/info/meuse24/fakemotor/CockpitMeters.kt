package info.meuse24.fakemotor

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.DriveMode
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private val Sky = Color(0xFF63CAFF)
private val Amber = Color(0xFFFFAB46)
private const val WindowSeconds = 15f

@Composable
internal fun CockpitMeters(model: EngineViewModel, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val mode = model.controls.mode
        if (mode == DriveMode.MANUAL) {
            if (maxHeight >= 54.dp) DynoPlot(model, Modifier.height(minOf(maxHeight - 8.dp, 136.dp)))
            return@BoxWithConstraints
        }
        val showAcceleration = mode == DriveMode.REAL && maxHeight >= 54.dp
        val status = model.calmStatus
        val acceleration = status.drive?.takeIf { it.real }?.acceleration
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (showAcceleration) {
                val value = acceleration?.let { stringResource(R.string.signed_acceleration, it) } ?: "—"
                Meter(stringResource(R.string.field_acceleration), value, true) {
                    (model.status.drive?.takeIf { it.real }?.acceleration ?: 0f) / 8f
                }
            }
            Meter(stringResource(R.string.load), percent(status.load), false) { model.status.load }
        }
    }
}

@Composable
private fun Meter(label: String, value: String, signed: Boolean, read: () -> Float) {
    Row(Modifier.fillMaxWidth().height(23.dp).background(Panel, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FitText(label, 12, Modifier.widthIn(max = 96.dp), Mist)
        val count = if (signed) 24 else 32
        val start = if (signed) count / 2 else 0
        // Nur neu zeichnen, wenn ein weiteres Segment aufleuchtet oder erlischt.
        val end by remember(signed, read) {
            derivedStateOf(structuralEqualityPolicy()) {
                start + (read().coerceIn(-1f, 1f) * (count - start)).roundToInt()
            }
        }
        val lens = remember { segmentLens() }
        Canvas(Modifier.weight(1f).height(11.dp)) {
            val step = size.width / count
            val last = end
            for (i in 0 until count) {
                val tint = when {
                    i !in minOf(start, last) until maxOf(start, last) -> Steel
                    signed && i < start -> Coral
                    !signed && i >= 26 -> Amber
                    else -> Lime
                }
                drawSegment(step * i, step, tint, lens)
            }
            if (signed) drawLine(Color.White, Offset(center.x, 0f), Offset(center.x, size.height), 1.dp.toPx())
        }
        Box(Modifier.width(if (signed) 72.dp else 40.dp), contentAlignment = Alignment.CenterEnd) {
            FitText(value, 13)
        }
    }
}

private data class Point(val time: Float, val first: Float, val second: Float = 0f)

@Composable
internal fun AccelerationPlot(model: EngineViewModel, modifier: Modifier) {
    val history = model.history
    val points = remember(history) {
        val end = history.lastOrNull()?.seconds ?: 0f
        history.filter { it.drive.real && end - it.seconds <= WindowSeconds }
            .map { Point(it.seconds, it.drive.acceleration) }
    }
    Plot(points, true, modifier)
}

@Composable
private fun DynoPlot(model: EngineViewModel, modifier: Modifier) {
    val profile = model.controls.profile
    val running = model.controls.ignitionOn
    var points by remember(profile) { mutableStateOf(emptyList<Point>()) }
    // Der Prüfstand hat keine Fahrtdaten. Nur während der Anzeige Motordaten abtasten.
    LaunchedEffect(profile, running) {
        if (!running) return@LaunchedEffect
        val start = SystemClock.elapsedRealtime()
        points = emptyList()
        while (true) {
            val now = (SystemClock.elapsedRealtime() - start) / 1000f
            val status = model.status
            points = points.dropWhile { now - it.time > WindowSeconds } +
                Point(now, status.rpm / profile.redlineRpm, status.load)
            delay(100)
        }
    }
    Plot(points, false, modifier)
}

@Composable
private fun Plot(points: List<Point>, signed: Boolean, modifier: Modifier) {
    val scale = if (signed) maxOf(2f, points.maxOfOrNull { abs(it.first) } ?: 0f) else 1f
    Column(modifier.fillMaxWidth().background(Panel, RoundedCornerShape(8.dp)).padding(8.dp, 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FitText(stringResource(if (signed) R.string.field_acceleration else R.string.rpm), 12,
                Modifier.widthIn(max = 126.dp), Lime)
            if (!signed) FitText(stringResource(R.string.load), 12, color = Sky)
            Spacer(Modifier.weight(1f))
            FitText(if (signed) stringResource(R.string.acceleration_scale, scale) else "15 s", 11, color = Mist)
        }
        Canvas(Modifier.fillMaxWidth().weight(1f).padding(vertical = 3.dp)) {
            for (i in 0..5) {
                val x = size.width * i / 5
                drawLine(Steel, Offset(x, 0f), Offset(x, size.height))
            }
            for (i in 0..4) {
                val y = size.height * i / 4
                drawLine(if (signed && i == 2) Mist else Steel, Offset(0f, y), Offset(size.width, y))
            }
            val end = points.lastOrNull()?.time ?: return@Canvas
            fun trace(color: Color, read: (Point) -> Float) {
                val path = Path()
                points.forEachIndexed { index, point ->
                    val x = size.width * (1f - (end - point.time) / WindowSeconds)
                    val value = if (signed) .5f + read(point) / (2 * scale) else read(point)
                    val y = size.height * (1f - value.coerceIn(0f, 1f))
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color, style = Stroke(1.7.dp.toPx()))
            }
            if (!signed) trace(Sky) { it.second }
            trace(Lime) { it.first }
        }
    }
}
