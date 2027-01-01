package info.meuse24.fakemotor

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import info.meuse24.fakemotor.core.*
import java.text.DateFormat
import java.util.Date

internal val Gold = Color(0xFFFFCF64)

@Composable
internal fun StartChoice(lights: Boolean, change: (Boolean) -> Unit) {
    ChoiceRow(listOf(false, true), lights, change, showCheck = false) {
        FitText(stringResource(if (it) R.string.lights else R.string.free_start), 14, color = LocalContentColor.current)
    }
}

@Composable
internal fun SprintSheet(title: String, close: () -> Unit, footer: (@Composable ColumnScope.() -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.padding(10.dp).widthIn(max = 520.dp).fillMaxWidth().fillMaxHeight(.95f),
            shape = RoundedCornerShape(20.dp), color = Color(0xFF0D1116)) {
            Column(Modifier.padding(horizontal = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FitText(title, 21, Modifier.weight(1f), Gold, italic = true)
                    IconButton(onClick = close) {
                        Icon(Icons.Default.Close, stringResource(android.R.string.cancel), tint = Mist)
                    }
                }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp), content = body)
                footer?.invoke(this)
            }
        }
    }
}

@Composable
internal fun SprintBoard(model: EngineViewModel, initial: SprintKey, close: () -> Unit) {
    val unit = initial.unit
    val records = remember(unit) { model.rankings().filterKeys { it.unit == unit } }
    val archive = remember(unit) { model.archivedSprints().filter { it.key.unit == unit } }
    var target by remember { mutableIntStateOf(initial.target) }
    var stock by remember { mutableStateOf(initial.stock) }
    var lights by remember { mutableStateOf(initial.lights) }
    var expanded by remember(target, stock, lights) { mutableStateOf<SprintKey?>(null) }
    val targets = remember(unit) { (unit.sprintPresets.drop(1) + initial.target + records.keys.map { it.target } + archive.map { it.key.target }).distinct().sorted() }
    val keys = remember(target, stock, lights) {
        val options = if (stock) EngineProfile.all.map { SprintKey(it, it.vehicle.powerPs, target, lights, unit) }
        else (records.keys + initial).filter { !it.stock && it.target == target && it.lights == lights }
        options.filter { it.target <= it.profile.sprintLimit(it.ps, unit, it.workshop) }.sortedBy { records[it] ?: Int.MAX_VALUE }
    }
    SprintSheet("🏆  " + stringResource(R.string.board), close) {
        if (targets.size <= 4) {
            ChoiceRow(targets, target, { target = it }, showCheck = false) {
                FitText("0–$it ${unit.symbol}", 13, color = LocalContentColor.current)
            }
        } else {
            var menu by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(
                    onClick = { menu = true }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Panel),
                ) { Text("0–$target ${unit.symbol}  ▾") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Panel) {
                    targets.forEach { speed ->
                        DropdownMenuItem(text = { Text("0–$speed ${unit.symbol}") }, onClick = { target = speed; menu = false })
                    }
                }
            }
        }
        StartChoice(lights) { lights = it }
        ChoiceRow(listOf(true, false), stock, { stock = it }, showCheck = false) {
            FitText(stringResource(if (it) R.string.sprint_stock else R.string.sprint_tuning).uppercase(),
                13, color = LocalContentColor.current)
        }
        if (keys.isEmpty()) Text(stringResource(if (stock) R.string.no_runs else R.string.no_tuning), color = Mist)
        val leader = keys.firstOrNull()?.let(records::get)
        keys.forEachIndexed { index, key ->
            val time = records[key]
            val color = when {
                time == null -> Mist
                index == 0 -> Gold
                index == 1 -> Color(0xFFDCE4EF)
                index == 2 -> Color(0xFFE99B6B)
                else -> Mist
            }
            val open = expanded == key
            Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(12.dp))) {
                Row(Modifier.fillMaxWidth().clickable { expanded = if (open) null else key }
                    .padding(8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FitText(if (time != null) "${index + 1}" else "–", 19, Modifier.width(22.dp), color, true)
                    Image(painterResource(key.profile.icon), null, Modifier.size(42.dp))
                    Column(Modifier.weight(1f)) {
                        FitText(stringResource(key.profile.label), 15)
                        FitText(ps(key.ps) + (if (stock) "" else " · " + sprintClass(key)) + if (open) " ▴" else " ▾", 12, color = Mist)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        FitText(time?.let(::sprintTime) ?: "—", 17, color = color, italic = true)
                        if (time != null && leader != null && index > 0) FitText("+" + sprintTime(time - leader), 11, color = Mist)
                    }
                }
                if (open) Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val history = remember(key) { model.history(key) }
                    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
                    FitText(stringResource(if (history.isEmpty()) R.string.no_runs else R.string.history_title), 13, color = Gold)
                    history.forEachIndexed { rank, entry ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FitText("${rank + 1}.", 13, Modifier.width(24.dp), Mist)
                            Column(Modifier.weight(1f)) {
                                FitText(if (entry.date == 0L) stringResource(R.string.legacy) else dateFormat.format(Date(entry.date)), 13)
                                entry.reaction?.let { FitText(stringResource(R.string.reaction) + " " + sprintTime(it), 11, color = Mist) }
                            }
                            FitText(sprintTime(entry.ticks), 15, color = if (rank == 0) Gold else Color.White)
                        }
                    }
                    Button(onClick = { close(); model.raceAgainst(key) }, modifier = Modifier.fillMaxWidth()) {
                        FitText(stringResource(R.string.race_this), 14, color = LocalContentColor.current)
                    }
                }
            }
        }
        if (!stock) {
            val old = archive.filter { it.key.target == target && it.key.lights == lights }
            if (old.isNotEmpty()) {
                HorizontalDivider()
                Text(stringResource(R.string.work_archive), color = Mist)
                old.forEach { record ->
                    Value(stringResource(record.key.profile.label) + " · " + ps(record.key.ps), sprintTime(record.ticks))
                }
            }
        }
    }
}
