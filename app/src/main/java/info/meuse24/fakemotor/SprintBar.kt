package info.meuse24.fakemotor

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.CircleShape
import info.meuse24.fakemotor.core.*

internal fun sprintTime(ticks: Int) = "%.2f s".format(ticks / 100.0)

@Composable
internal fun sprintClass(key: SprintKey) = when {
    key.stock -> stringResource(R.string.sprint_stock)
    key.workshop != Workshop.Stock -> "Stage ${key.workshop.level}"
    else -> stringResource(R.string.work_custom)
}

@Composable
internal fun SprintClock(model: EngineViewModel) {
    val key = model.controls.sprintKey ?: return
    val race = model.sprintReading
    val result = race?.result
    val haptic = LocalHapticFeedback.current
    var lastResult by remember { mutableStateOf(result) }
    LaunchedEffect(result) {
        if (result != null && lastResult !== result) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        lastResult = result
    }
    var edit by remember { mutableStateOf(false) }
    var board by remember { mutableStateOf(false) }
    val ready = race == null || race.phase == StartPhase.READY
    val counting = race?.phase == StartPhase.COUNTDOWN
    Box(Modifier.fillMaxWidth().height(48.dp).background(Panel, RoundedCornerShape(10.dp))) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).fillMaxHeight().clickable(enabled = ready,
                onClickLabel = stringResource(R.string.sprint_target)) { edit = true }.padding(start = 10.dp),
                verticalArrangement = Arrangement.Center) {
                FitText("0–${key.target} ${key.unit.symbol}" + if (ready) " ▾" else "", 15)
                FitText(sprintClass(key), 11, color = if (key.stock) Lime else Coral)
            }
            if (counting) {
                Row(Modifier.weight(1.25f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(5) { index ->
                        Box(Modifier.weight(1f).aspectRatio(1f)
                            .background(if (index < race.lamps) Coral else Steel, CircleShape))
                    }
                }
            } else {
                Box(Modifier.weight(1.12f).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                    FitText(sprintTime(race?.ticks ?: 0), 28, color = Lime, italic = true)
                }
            }
            if (!model.sprintLocked) {
                val title = stringResource(R.string.board)
                IconButton(onClick = { board = true }, modifier = Modifier.semantics { contentDescription = title }) {
                    FitText("🏆", 21)
                }
            }
            IconButton(onClick = { model.selectSprint(false) }) {
                Icon(Icons.Default.Close, stringResource(R.string.sprint_exit), tint = Mist)
            }
        }
        if (race != null && race.ticks > 0) {
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
                Box(Modifier.fillMaxWidth(race.reached.toFloat() / key.target).height(3.dp).background(Lime))
                model.sprintBest?.let { times ->
                    Box(Modifier.fillMaxWidth(ghostSpeed(times, race.ticks).toFloat() / key.target)
                        .height(3.dp).background(Gold))
                }
            }
        }
    }
    if (board && !model.sprintLocked) SprintBoard(model, key) { board = false }
    if (edit && ready) AlertDialog(
        onDismissRequest = { edit = false },
        title = { Text(stringResource(R.string.sprint_on)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SprintSettings(model)
            }
        },
        confirmButton = { TextButton(onClick = { edit = false }) { Text(stringResource(android.R.string.ok)) } },
    )
}

@Composable
internal fun SprintActions(model: EngineViewModel) {
    val key = model.controls.sprintKey ?: return
    val race = model.sprintReading
    val result = race?.result
    val best = model.sprintBest?.last()
    val record = result != null && (best == null || result.last() < best)
    val delta = if (race != null && race.reached > 0) model.sprintBest?.let { race.split - it[race.reached] } else null
    val difference = delta?.let { "%+.2f s".format(it / 100.0) }
    val label = stringResource(when {
        race == null -> R.string.sprint_wait
        record -> R.string.sprint_record
        result != null -> R.string.sprint_done
        race.phase == StartPhase.FALSE_START -> R.string.false_start
        race.phase == StartPhase.COUNTDOWN -> R.string.arm_wait
        race.phase == StartPhase.GO -> R.string.go_now
        race.phase == StartPhase.READY -> R.string.sprint_ready
        else -> R.string.sprint_go
    })
    var details by remember(result) { mutableStateOf(false) }
    val panel by animateColorAsState(if (record) Lime.copy(alpha = .14f) else Panel)
    val bestText = "${stringResource(R.string.sprint_best)} ${best?.let(::sprintTime) ?: "—"}"
    Row(Modifier.fillMaxWidth().height(48.dp).background(panel, RoundedCornerShape(10.dp))
        .padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(Modifier.weight(1f)) {
            FitText(label, 15, color = when {
                race?.phase == StartPhase.FALSE_START -> Coral
                record || race?.phase == StartPhase.GO -> Lime
                else -> Mist
            })
            if (difference == null) race?.reaction?.let {
                FitText(stringResource(R.string.reaction) + " " + sprintTime(it), 12, color = Gold)
            }
            if (difference != null) FitText(difference, 14, color = if (delta > 0) Coral else Lime)
        }
        if (result != null) {
            TextButton(onClick = { details = true }, modifier = Modifier.weight(1.15f), contentPadding = PaddingValues(2.dp)) {
                FitText(stringResource(R.string.sprint_analysis), 14)
            }
            Button(onClick = model::restartSprint, modifier = Modifier.weight(.9f), contentPadding = PaddingValues(3.dp)) {
                FitText(stringResource(R.string.sprint_again), 14, color = LocalContentColor.current)
            }
        } else if (key.lights && race?.phase == StartPhase.READY) {
            Button(onClick = model::armSprint, modifier = Modifier.weight(1.25f), contentPadding = PaddingValues(4.dp)) {
                FitText(stringResource(R.string.lights_start), 14, color = LocalContentColor.current)
            }
        } else {
            if (race?.phase != StartPhase.FALSE_START) Column(Modifier.weight(1f)) {
                FitText(bestText, 14, color = if (best != null) Gold else Mist)
                if (best != null && race != null && race.ticks > 0) {
                    FitText("${race.reached} / ${ghostSpeed(model.sprintBest!!, race.ticks)} ${key.unit.symbol}", 11, color = Mist)
                }
            }
            if (model.sprintLocked) {
                IconButton(onClick = model::restartSprint) {
                    Icon(Icons.Default.Refresh, stringResource(R.string.sprint_retry), tint = Lime)
                }
            }
        }
    }
    if (details && result != null) SprintAnalysis(race, model.sprintBest) { details = false }
}
