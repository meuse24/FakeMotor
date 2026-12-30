package info.meuse24.fakemotor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.Workshop
import info.meuse24.fakemotor.core.DriveSimulation
import kotlin.math.max

@Composable
internal fun Workshop.badge(): String {
    val index = Workshop.stages.indexOf(this)
    return when (index) {
        0 -> ""
        -1 -> " · ${stringResource(R.string.work_custom)} $code"
        else -> " · Stage $index"
    }
}

@Composable
internal fun WorkshopScreen(model: EngineViewModel) {
    val controls = model.controls
    val profile = controls.profile
    val setup = controls.settings.workshop
    val power = controls.powerPs
    val stock = setup == Workshop.Stock && power == profile.vehicle.powerPs
    var lastCode by rememberSaveable(profile.id) { mutableStateOf<String?>(null) }
    var lastPower by rememberSaveable(profile.id) { mutableStateOf<Float?>(null) }

    fun apply(next: Workshop, overridePs: Float? = null) {
        if (!stock) {
            lastCode = setup.code
            lastPower = controls.settings.powerPs
        }
        model.changeSettings { it.copy(workshop = next, powerPs = overridePs) }
    }

    ScreenColumn(Modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(profile.icon), null, Modifier.size(66.dp).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f)) {
                FitText(stringResource(profile.label), 19)
                FitText(ps(power) + setup.badge(), 17, color = Lime)
            }
        }
        if (model.sprintLocked) {
            Text(stringResource(R.string.sprint_locked))
            return@ScreenColumn
        }
        ChoiceRow(Workshop.stages.indices.toList(), if (power == setup.power(profile)) Workshop.stages.indexOf(setup) else -1,
            { apply(Workshop.stages[it]) }, showCheck = false) { index ->
            FitText(if (index == 0) stringResource(R.string.sprint_stock) else "Stage $index",
                14, color = LocalContentColor.current)
        }
        PowerCurve(setup, profile.vehicle.powerPs, power, profile.redlineRpm)
        val unit = model.speedUnit
        val target = if (unit == SpeedUnit.MPH) 60 else 100
        val speed = unit.metersPerSecond(target)
        val series = remember(profile, unit) {
            DriveSimulation.accelerationTime(profile, Workshop.Stock, profile.vehicle.powerPs, speed)
        }
        val tuned = remember(profile, setup, power, unit) {
            DriveSimulation.accelerationTime(profile, setup, power, speed)
        }
        fun time(seconds: Float?) = seconds?.let { "%.2f s".format(it) } ?: "—"
        Value("0–$target ${unit.symbol} · Auto", "${time(series)} → ${time(tuned)}")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = {
                if (stock) apply(Workshop.decode(lastCode), lastPower) else apply(Workshop.Stock)
            }, enabled = !stock || lastCode != null, modifier = Modifier.weight(1f)) {
                FitText(stringResource(if (stock) R.string.work_restore else R.string.work_compare),
                    14, color = LocalContentColor.current)
            }
            Button(onClick = model::previewShift, modifier = Modifier.weight(1f)) {
                FitText(stringResource(R.string.work_listen), 14, color = LocalContentColor.current)
            }
        }
        Text(stringResource(R.string.work_hint), style = MaterialTheme.typography.bodySmall, color = Mist)
        HorizontalDivider()
        Part(when {
            profile.starship -> R.string.work_reactor
            profile.turbo > 0f -> R.string.work_boost
            else -> R.string.work_map
        }, R.string.work_map_hint, setup.mapping) { apply(setup.copy(mapping = it)) }
        Part(if (profile.starship) R.string.work_field else R.string.work_intake,
            R.string.work_intake_hint, setup.intake) { apply(setup.copy(intake = it)) }
        Part(if (profile.starship) R.string.work_nozzle else R.string.work_exhaust,
            R.string.work_exhaust_hint, setup.exhaust) { apply(setup.copy(exhaust = it)) }
        Part(if (profile.starship) R.string.work_response else R.string.work_flywheel,
            R.string.work_flywheel_hint, setup.flywheel) { apply(setup.copy(flywheel = it), controls.settings.powerPs) }
        Part(R.string.work_gear, R.string.work_gear_hint, setup.gearing) {
            apply(setup.copy(gearing = it), controls.settings.powerPs)
        }
    }
}

@Composable
private fun Part(title: Int, hint: Int, level: Int, change: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(hint), style = MaterialTheme.typography.bodySmall, color = Mist)
        ChoiceRow(listOf(0, 1, 2, 3), level, change, showCheck = false) {
            FitText(if (it == 0) stringResource(R.string.sprint_stock) else "$it", 14, color = LocalContentColor.current)
        }
    }
}

/** Gleiche Leistungskurve wie im Sprint, vor Traktionsgrenze und Fahrwiderstand. */
@Composable
private fun PowerCurve(setup: Workshop, stockPs: Float, power: Float, limit: Float) {
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            FitText(stringResource(R.string.sprint_stock) + " · " + ps(stockPs), 14, color = Mist)
            FitText(stringResource(R.string.work_active) + " · " + ps(power), 14, color = Lime)
        }
        Canvas(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(110.dp)) {
            for (i in 0..4) {
                val y = size.height * i / 4
                drawLine(Steel, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            fun curve(tune: Workshop, peak: Float): Path = Path().apply {
                for (i in 0..100) {
                    val x = i / 100f
                    val y = size.height * (1f - tune.outputAt(x) * peak / max(stockPs, power))
                    if (i == 0) moveTo(0f, y) else lineTo(size.width * x, y)
                }
            }
            drawPath(curve(Workshop.Stock, stockPs), Mist, style = Stroke(2.dp.toPx()))
            drawPath(curve(setup, power), Lime, style = Stroke(2.5.dp.toPx()))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            FitText(stringResource(R.string.work_curve), 12, color = Mist)
            FitText(rpmText(limit), 12, color = Mist)
        }
    }
}
