package info.meuse24.fakemotor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.SprintReading

@Composable
internal fun SprintAnalysis(race: SprintReading, best: IntArray?, close: () -> Unit) {
    val result = race.result ?: return
    val key = race.key
    val duration = maxOf(result.last(), best?.last() ?: 0)
    SprintSheet(stringResource(R.string.sprint_analysis) + "   " + sprintTime(result.last()), close, footer = {
        HorizontalDivider(color = Mist.copy(alpha = .2f))
        TextButton(onClick = close, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(android.R.string.ok))
        }
    }) {
        FitText("${stringResource(key.profile.label)}   ·   ${ps(key.ps)}   ·   ${sprintClass(key)}", 16)
        race.reaction?.let { FitText(stringResource(R.string.reaction) + "   " + sprintTime(it), 15, color = Gold) }
        Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(12.dp)).padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                FitText("${key.target} ${key.unit.symbol}", 12, color = Mist)
                FitText("━ " + stringResource(R.string.this_run), 12, color = Lime)
                if (best != null) FitText("━ " + stringResource(R.string.ghost), 12, color = Gold)
            }
            Canvas(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(125.dp)) {
                for (i in 0..4) {
                    val y = size.height * i / 4
                    drawLine(Steel, Offset(0f, y), Offset(size.width, y))
                }
                fun curve(times: IntArray, color: Color, width: Float) {
                    val path = Path()
                    path.moveTo(0f, size.height)
                    for (speed in 1..key.target) {
                        path.lineTo(size.width * times[speed] / duration, size.height * (1f - speed.toFloat() / key.target))
                    }
                    drawPath(path, color, style = Stroke(width))
                }
                if (best != null) curve(best, Gold, 4.dp.toPx())
                curve(result, Lime, 2.dp.toPx())
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                FitText("0", 11, color = Mist)
                FitText(sprintTime(duration), 11, color = Mist)
            }
        }
        FitText(stringResource(R.string.sprint_splits), 17, color = Gold)
        val interval = if (key.unit == SpeedUnit.MPH) 20 else 50
        for (speed in (interval until key.target step interval).toList() + key.target) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FitText("0–$speed ${key.unit.symbol}", 14, Modifier.weight(1.2f))
                FitText(sprintTime(result[speed]), 15, Modifier.weight(1f))
                if (best != null) {
                    val delta = result[speed] - best[speed]
                    FitText("%+.2f s".format(delta / 100.0), 14, color = if (delta > 0) Coral else Lime)
                }
            }
        }
        FitText(stringResource(R.string.shift_report), 17, color = Gold)
        if (race.shifts.isEmpty()) FitText(stringResource(R.string.no_shift), 14, color = Mist)
        for (shift in race.shifts) {
            val (label, color) = when {
                shift.from > shift.to -> R.string.downshift to Mist
                shift.limited -> R.string.limiter to Coral
                shift.rpm < .85f * key.profile.redlineRpm -> R.string.early to Gold
                else -> R.string.optimal to Lime
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FitText("${shift.from} → ${shift.to}", 15, Modifier.weight(.6f))
                FitText(stringResource(R.string.value_rpm, shift.rpm.toString()), 14, Modifier.weight(1.2f))
                FitText(stringResource(label), 14, color = color)
            }
        }
        if (race.shifts.isNotEmpty()) Text(stringResource(R.string.shift_note), color = Mist, style = MaterialTheme.typography.bodySmall)
    }
}
