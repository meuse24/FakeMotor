package info.meuse24.fakemotor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import info.meuse24.fakemotor.core.DriveHistory
import info.meuse24.fakemotor.core.DriveSample
import info.meuse24.fakemotor.core.DriveState
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

// Auf dem dunklen Hintergrund auch bei Farbfehlsichtigkeit gut zu unterscheiden
private val FirstColor = Color(0xFF3987E5)
private val SecondColor = Color(0xFF199E70)

private class Series(val name: String, val color: Color, val value: (DriveSample) -> Float)

/** Alle Diagramme teilen Zeitachse und Markierung. Antippen oder waagrechtes Ziehen hält sie an. */
@Composable
internal fun DriveCharts(live: List<DriveSample>, redlineRpm: Float, speedUnit: SpeedUnit) {
    var frozen by remember { mutableStateOf<List<DriveSample>?>(null) }
    var cursorSeconds by remember { mutableStateOf<Float?>(null) }
    val samples = frozen ?: live
    if (samples.isEmpty()) {
        Text(
            stringResource(R.string.chart_empty),
            Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val end = samples.last().seconds
    val shown = cursorSeconds?.let { at -> samples.minBy { abs(it.seconds - at) } } ?: samples.last()
    val currentLive by rememberUpdatedState(live)
    val onTouch = { share: Float ->
        val held = frozen ?: currentLive.also { frozen = it }
        held.lastOrNull()?.let {
            cursorSeconds = it.seconds - (1f - share) * DriveHistory.WINDOW_SECONDS
        }
        Unit
    }

    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (cursorSeconds == null) stringResource(R.string.chart_window) else stringResource(R.string.chart_ago, end - shown.seconds),
            Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
        )
        TextButton(
            onClick = {
                frozen = if (frozen == null) live else null
                cursorSeconds = null
            },
        ) { Text(stringResource(if (frozen == null) R.string.chart_hold else R.string.chart_resume)) }
    }

    val cursor = shown.seconds.takeIf { cursorSeconds != null }
    @Composable
    fun lines(
        title: String, series: List<Series>, format: String, min: Float, max: Float,
        note: String = "", stepped: Boolean = false, shadeGpsLoss: Boolean = false,
    ) {
        ChartHeader(title + note, series, shown, format)
        TimePlot(samples, cursor, 84.dp, onTouch) { plot ->
            if (shadeGpsLoss) plot.spans(this, { !it.drive.gpsAvailable }) { left, right ->
                drawRect(plot.ink.copy(alpha = 0.12f), Offset(left, 0f), Size(right - left, size.height))
            }
            plot.lineChart(this, series, min, max, stepped)
        }
    }

    val speeds = listOf(
        Series(if (samples.last().drive.real) "GPS" else stringResource(R.string.chart_true), SecondColor) { it.drive.trueSpeed * speedUnit.perMps },
        Series(stringResource(R.string.chart_estimated), FirstColor) { it.drive.speed * speedUnit.perMps },
    )
    val gpsLost = samples.any { !it.drive.gpsAvailable }
    lines(
        stringResource(R.string.chart_speed, speedUnit.symbol), speeds, "%.1f", 0f, niceMax(samples, speeds, 50f),
        note = if (gpsLost) stringResource(R.string.chart_gps_lost) else "", shadeGpsLoss = true,
    )
    val accelerations = listOf(
        Series(stringResource(R.string.chart_lateral), SecondColor) { it.drive.lateralAcceleration },
        Series(stringResource(R.string.chart_longitudinal), FirstColor) { it.drive.acceleration },
    )
    val strongest = niceMax(samples, accelerations, 2f)
    lines(stringResource(R.string.chart_acceleration), accelerations, "%.1f", -strongest, strongest)
    val rpm = listOf(Series("", FirstColor) { it.rpm })
    lines(stringResource(R.string.chart_rpm), rpm, "%.0f", 0f, maxOf(redlineRpm, samples.maxOf { it.rpm }))
    lines(stringResource(R.string.chart_load), listOf(Series("", FirstColor) { it.load * 100f }), "%.0f", 0f, 100f)
    val gear = listOf(Series("", FirstColor) { it.drive.gear.toFloat() })
    lines(stringResource(R.string.chart_gear), gear, "%.0f", 0f, 8f, stepped = true)

    ChartHeader(stringResource(R.string.chart_state, stringResource(shown.drive.state.label)), emptyList(), shown, "")
    val stateLabels = DriveState.entries.map { stringResource(it.shortLabel) }
    TimePlot(samples, cursor, 90.dp, onTouch) { plot ->
        val lane = size.height / DriveState.entries.size
        DriveState.entries.forEachIndexed { i, state ->
            val center = lane * (i + 0.5f)
            plot.axisLabel(this, stateLabels[i], center)
            drawLine(plot.grid, Offset(plot.left, center), Offset(size.width, center))
            val thickness = lane * 0.55f
            plot.spans(this, { it.drive.state == state }) { from, to ->
                drawRect(FirstColor, Offset(from, center - thickness / 2), Size(to - from, thickness))
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val style = MaterialTheme.typography.bodySmall
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Text(stringResource(R.string.chart_start), style = style, color = color)
        Text(stringResource(if (frozen == null) R.string.chart_now else R.string.chart_held), style = style, color = color)
    }
}

/** Titel, Legende und Werte zugleich: ein Farbstrich je Reihe, dazu der Wert an der Markierung. */
@Composable
private fun ChartHeader(title: String, series: List<Series>, sample: DriveSample, format: String) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.bodyMedium
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = style)
            if (series.size == 1) Text(format.format(series[0].value(sample)), style = style)
        }
        if (series.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                series.reversed().forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Canvas(Modifier.width(14.dp).height(2.dp)) { drawRect(s.color) }
                        Text(s.name, style = style, color = muted)
                        Text(format.format(s.value(sample)), style = style)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimePlot(
    samples: List<DriveSample>,
    cursorSeconds: Float?,
    height: Dp,
    onTouch: (Float) -> Unit,
    content: DrawScope.(Plot) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val ink = MaterialTheme.colorScheme.onSurface
    val label = MaterialTheme.typography.labelSmall.copy(
        color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 0.sp,
    )
    val currentOnTouch by rememberUpdatedState(onTouch)
    fun Density.share(x: Float, width: Int) = ((x - gutter()) / (width - gutter())).coerceIn(0f, 1f)
    Canvas(
        // Eigene Ebene: Scrollen und Änderungen daneben zeichnen das Diagramm nicht neu.
        Modifier.fillMaxWidth().height(height).graphicsLayer()
            .pointerInput(Unit) { detectTapGestures { currentOnTouch(share(it.x, size.width)) } }
            .pointerInput(Unit) {
                // Nur waagrecht, damit sich die Seite weiter senkrecht verschieben lässt
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    currentOnTouch(share(change.position.x, size.width))
                }
            },
    ) {
        val plot = Plot(samples, gutter(), size.width, measurer, label, ink)
        content(plot)
        if (cursorSeconds != null) {
            val x = plot.x(cursorSeconds)
            drawLine(ink, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
        }
    }
}

/** Platz für die Beschriftung links, in allen Diagrammen gleich breit. */
private fun Density.gutter() = 50.sp.toPx()

private class Plot(
    val samples: List<DriveSample>,
    val left: Float,
    val right: Float,
    private val measurer: TextMeasurer,
    private val label: TextStyle,
    val ink: Color,
) {
    val grid = ink.copy(alpha = 0.15f)
    private val end = samples.last().seconds

    fun x(seconds: Float) =
        (right - (end - seconds) / DriveHistory.WINDOW_SECONDS * (right - left)).coerceIn(left, right)

    fun axisLabel(scope: DrawScope, text: String, centerY: Float) = with(scope) {
        val layout = measurer.measure(text, label, maxLines = 1)
        val y = (centerY - layout.size.height / 2f).coerceIn(0f, maxOf(0f, size.height - layout.size.height))
        drawText(layout, topLeft = Offset(0f, y))
    }

    fun lineChart(scope: DrawScope, series: List<Series>, min: Float, max: Float, stepped: Boolean) = with(scope) {
        val inset = 2.dp.toPx() // sonst wäre die Linie am Rand halb abgeschnitten
        fun y(value: Float) = size.height - inset - (value - min) / (max - min) * (size.height - 2 * inset)
        for (tick in listOf(min, (min + max) / 2, max)) {
            drawLine(grid, Offset(left, y(tick)), Offset(right, y(tick)))
            axisLabel(this, if (tick % 1f == 0f) "${tick.roundToInt()}" else "%.1f".format(tick), y(tick))
        }
        for (s in series) {
            val points = ArrayList<Offset>(samples.size * 2)
            samples.forEachIndexed { i, sample ->
                val px = x(sample.seconds)
                if (stepped && i > 0) points += Offset(px, y(s.value(samples[i - 1])))
                points += Offset(px, y(s.value(sample)))
            }
            // Einzelne Strecken zeichnet die Grafikeinheit viel schneller als einen langen Pfad.
            drawPoints(points, PointMode.Polygon, s.color, 2.dp.toPx(), StrokeCap.Round)
        }
    }

    /** Ruft [draw] für jeden zusammenhängenden Zeitraum auf, in dem [matches] gilt. */
    fun spans(scope: DrawScope, matches: (DriveSample) -> Boolean, draw: DrawScope.(Float, Float) -> Unit) {
        var start: Float? = null
        for (sample in samples) {
            if (matches(sample)) {
                if (start == null) start = x(sample.seconds)
            } else if (start != null) {
                scope.draw(start, x(sample.seconds))
                start = null
            }
        }
        if (start != null) scope.draw(start, right)
    }
}

/** Runde Obergrenze der Achse, damit sie nicht bei jedem Wert springt. */
private fun niceMax(samples: List<DriveSample>, series: List<Series>, step: Float): Float {
    val largest = samples.maxOf { sample -> series.maxOf { abs(it.value(sample)) } }
    return maxOf(1f, ceil(largest / step)) * step
}

private val DriveState.shortLabel: Int
    get() = if (this == DriveState.ACCELERATING) R.string.state_accelerating_short else label
