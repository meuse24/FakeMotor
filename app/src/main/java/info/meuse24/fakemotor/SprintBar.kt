package info.meuse24.fakemotor

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.SprintKey

internal fun sprintTime(ticks: Int) = "%.2f s".format(ticks / 100.0)

@Composable
internal fun sprintClass(key: SprintKey) = if (key.stock) stringResource(R.string.sprint_stock) else "TUNING"

@Composable
internal fun SprintBar(model: EngineViewModel) {
    val key = model.controls.sprintKey ?: return
    val race = model.sprintReading
    val result = race?.result
    val best = model.sprintBest?.last()
    val record = result != null && (best == null || result.last() < best)
    val ticks = race?.ticks ?: 0
    val delta = if (race != null && race.reached > 0) model.sprintBest?.let { race.split - it[race.reached] } else null
    val difference = delta?.let { "%+.2f s".format(it / 100.0) }
    val label = stringResource(when {
        race == null -> R.string.sprint_wait
        record -> R.string.sprint_record
        result != null -> R.string.sprint_done
        ticks == 0 -> R.string.sprint_ready
        else -> R.string.sprint_go
    })
    val haptic = LocalHapticFeedback.current
    var lastResult by remember { mutableStateOf(result) }
    LaunchedEffect(result) {
        if (result != null && lastResult !== result) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        lastResult = result
    }
    var details by remember(key, model.controls.sprintRestart) { mutableStateOf(false) }
    val accent = if (record || key.stock) Lime else Coral
    val panel by animateColorAsState(if (record) Lime.copy(alpha = .18f) else Panel)
    val bestText = "${stringResource(R.string.sprint_best)} ${best?.let(::sprintTime) ?: "—"}"
    Box(Modifier.fillMaxWidth().height(48.dp).background(panel, RoundedCornerShape(8.dp))
        .clickable { details = true }) {
        Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                FitText("0–${key.target} km/h", 14)
                FitText(sprintClass(key), 11, color = accent)
            }
            Column(Modifier.weight(1.25f), horizontalAlignment = Alignment.CenterHorizontally) {
                FitText(sprintTime(ticks), 21, color = Lime, italic = true)
                FitText(label, 11, color = if (record) Lime else Mist)
            }
            Column(Modifier.weight(1.1f), horizontalAlignment = Alignment.End) {
                FitText(if (record) stringResource(R.string.sprint_again) + " ›" else bestText, 12, color = Mist)
                FitText(difference ?: if (result == null) "•••" else "✓", 14, color = if ((delta ?: 0) > 0) Coral else Lime)
            }
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth((race?.reached ?: 0).toFloat() / key.target)
            .height(3.dp).background(Lime))
    }
    if (!details) return
    AlertDialog(
        onDismissRequest = { details = false },
        title = { Text("$label · ${sprintTime(ticks)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${stringResource(key.profile.label)} · ${ps(key.ps)} · ${sprintClass(key)}")
                Text("0–${key.target} km/h · $bestText")
                if (difference != null) Text("Δ $difference")
                if (result != null) for (kmh in 50 until key.target step 50) {
                    Text("0–$kmh km/h     ${sprintTime(result[kmh])}")
                }
                if (ticks == 0) Text(stringResource(R.string.sprint_hint))
            }
        },
        confirmButton = {
            TextButton(onClick = { details = false; model.restartSprint() }) {
                Text(stringResource(if (result != null) R.string.sprint_again else R.string.sprint_retry))
            }
        },
        dismissButton = {
            TextButton(onClick = { model.changeSettings { it.copy(sprintEnabled = false) } }) {
                Text(stringResource(R.string.sprint_exit))
            }
        },
    )
}
