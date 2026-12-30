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
import info.meuse24.fakemotor.core.DriveSimulation
import info.meuse24.fakemotor.core.Vehicle
import info.meuse24.fakemotor.core.Workshop
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal fun WorkshopScreen(model: EngineViewModel) {
    val controls = model.controls
    val profile = controls.profile
    val setup = controls.settings.workshop
    val power = controls.powerPs
    val custom = controls.settings.powerPs != null
    val stock = setup == Workshop.Stock && !custom
    var lastStage by rememberSaveable(profile.id) { mutableStateOf<Workshop?>(null) }
    var lastPower by rememberSaveable(profile.id) { mutableStateOf<Float?>(null) }

    fun select(stage: Workshop, ps: Float? = null) {
        if (!stock && stage == Workshop.Stock && ps == null) {
            lastStage = setup
            lastPower = controls.settings.powerPs
        }
        model.changeSettings { it.copy(workshop = stage, powerPs = ps) }
    }

    ScreenColumn(Modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(profile.icon), null, Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f)) {
                FitText(stringResource(profile.label), 19)
                FitText(ps(power), 17, color = Lime)
            }
        }
        if (model.sprintLocked) {
            Text(stringResource(R.string.sprint_locked))
            return@ScreenColumn
        }
        ChoiceRow(Workshop.entries, setup.takeUnless { custom }, { select(it) }, showCheck = false) { stage ->
            FitText(if (stage == Workshop.Stock) stringResource(R.string.sprint_stock) else "Stage ${stage.level}",
                14, color = LocalContentColor.current)
        }
        FilterChip(
            selected = custom,
            onClick = { select(Workshop.Stock, model.customPower()) },
            label = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.work_custom))
                    Text(ps(model.customPower()))
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (custom) {
            LabeledSlider(stringResource(R.string.power), ps(power), power, Vehicle.MIN_PS..Vehicle.MAX_PS) { v ->
                select(Workshop.Stock, (v / 10).roundToInt() * 10f)
            }
        }
        PowerCurve(setup, profile.vehicle.powerPs, power, profile.redlineRpm)
        val unit = model.speedUnit
        val target = if (unit == SpeedUnit.MPH) 60 else 100
        val speed = unit.metersPerSecond(target)
        val series = remember(profile, unit) {
            DriveSimulation.accelerationTime(profile, Workshop.Stock, profile.vehicle.powerPs, speed)
        }
        val tuned = if (stock) series else remember(profile, setup, power, unit) {
            DriveSimulation.accelerationTime(profile, setup, power, speed)
        }
        fun time(seconds: Float?) = seconds?.let { "%.2f s".format(it) } ?: "—"
        Value("0–$target ${unit.symbol} · Auto", "${time(series)} → ${time(tuned)}")
        val hint = when {
            custom -> R.string.work_custom_hint
            stock -> R.string.work_stock_hint
            setup == Workshop.Stage1 -> R.string.work_stage1
            setup == Workshop.Stage2 -> R.string.work_stage2
            else -> R.string.work_stage3
        }
        Text(stringResource(hint), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = Mist)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = {
                if (stock) lastStage?.let { select(it, lastPower) } else select(Workshop.Stock)
            }, enabled = !stock || lastStage != null, modifier = Modifier.weight(1f)) {
                FitText(stringResource(if (stock) R.string.work_restore else R.string.work_compare),
                    14, color = LocalContentColor.current)
            }
            Button(onClick = model::previewShift, modifier = Modifier.weight(1f)) {
                FitText(stringResource(R.string.work_listen), 14, color = LocalContentColor.current)
            }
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
        Canvas(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(88.dp)) {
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
