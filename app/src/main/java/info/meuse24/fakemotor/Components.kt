package info.meuse24.fakemotor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.EngineControls
import info.meuse24.fakemotor.core.Vehicle
import kotlin.math.roundToInt

@Composable
internal fun ScreenColumn(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
    }
}

@Composable
internal fun Title(text: String) =
    Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall)

@Composable
internal fun Section(text: String) =
    Text(text, Modifier.fillMaxWidth().padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)

@Composable
internal fun Value(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value)
    }
}

@Composable
internal fun IgnitionButton(model: EngineViewModel, modifier: Modifier) {
    val running = model.controls.ignitionOn
    Button(
        onClick = { model.change { it.copy(ignitionOn = !it.ignitionOn, pedal = 0f, brake = 0f) } },
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (running) Coral else Lime, contentColor = Ink),
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        Canvas(Modifier.size(21.dp)) {
            drawArc(Ink, -54f, 288f, false, style = Stroke(2.4.dp.toPx()))
            drawLine(Ink, Offset(center.x, 0f), center, 2.4.dp.toPx())
        }
        FitText(stringResource(if (running) R.string.engine_stop else R.string.engine_start), 18, Modifier.padding(start = 10.dp), Ink)
    }
}

@Composable
internal fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
internal fun PowerSlider(model: EngineViewModel, modifier: Modifier = Modifier) {
    if (model.sprintLocked) {
        Text(stringResource(R.string.sprint_locked), modifier)
        return
    }
    val vehicle = model.controls.profile.vehicle
    val power = model.controls.powerPs
    val mph = model.speedUnit == SpeedUnit.MPH
    val seconds = remember(vehicle, power, mph) {
        if (mph) vehicle.secondsTo100(power, 60f / SpeedUnit.MPH.perMps) else vehicle.secondsTo100(power)
    }
    val target = if (mph) "60 mph" else "100 km/h"
    Column(modifier) {
        LabeledSlider(stringResource(R.string.power), ps(power), power, Vehicle.MIN_PS..Vehicle.MAX_PS) { v ->
            model.changeSettings { it.copy(powerPs = (v / 10).roundToInt() * 10f) }
        }
        Text(
            seconds?.let { stringResource(R.string.time_to_100, target, it) } ?: stringResource(R.string.time_to_100_never, target),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal val EngineControls.powerPs: Float get() = settings.powerPs ?: profile.vehicle.powerPs

@Composable
internal fun VolumeSlider(model: EngineViewModel) {
    val volume = model.controls.volume
    LabeledSlider(stringResource(R.string.volume), percent(volume), volume) { v ->
        model.change { it.copy(volume = v) }
    }
}

@Composable
internal fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    onFinished: (() -> Unit)? = null,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Value(label, valueText)
        RacingSlider(
            value, onChange, valueRange = range, onValueChangeFinished = onFinished,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

@Composable
internal fun ps(power: Float) = stringResource(R.string.value_power, power.roundToInt())

@Composable
internal fun rpmText(rpm: Float) = stringResource(R.string.value_rpm, rpm.roundToInt())

internal fun percent(value: Float) = "${(value * 100).roundToInt()} %"

internal val Lime = Color(0xFFC1FA42)
internal val Coral = Color(0xFFFF6064)
internal val Ink = Color(0xFF090C10)
internal val Panel = Color(0xFF171D24)
internal val Steel = Color(0xFF333E4A)
internal val Mist = Color(0xFFB5C1CF)

@Composable
internal fun FitText(
    text: String, size: Int, modifier: Modifier = Modifier, color: Color = Color.White, italic: Boolean = false,
) {
    BasicText(
        text, modifier, maxLines = 1,
        style = androidx.compose.ui.text.TextStyle(
            color = color, fontWeight = if (italic) FontWeight.Black else FontWeight.Bold,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        ),
        autoSize = TextAutoSize.StepBased(minFontSize = 5.sp, maxFontSize = size.sp),
    )
}

/** Die Material-Gesten und Tastatursteuerung bleiben am Slider. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RacingSlider(
    value: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val tint = if (enabled) Lime else Mist
    Slider(
        value, onChange, modifier, enabled = enabled, valueRange = valueRange,
        onValueChangeFinished = onValueChangeFinished,
        thumb = { Box(Modifier.size(9.dp, 24.dp).background(tint, RoundedCornerShape(3.dp))) },
        track = {
            Canvas(Modifier.fillMaxWidth().height(9.dp)) {
                val count = (size.width / 5.dp.toPx()).toInt().coerceAtLeast(1)
                val step = size.width / count
                val fill = (value - valueRange.start) / (valueRange.endInclusive - valueRange.start)
                for (i in 0 until count) {
                    drawRect(if (enabled && i < count * fill) tint else Steel,
                        Offset(i * step, 0f), Size(step * .72f, size.height))
                }
            }
        },
    )
}
