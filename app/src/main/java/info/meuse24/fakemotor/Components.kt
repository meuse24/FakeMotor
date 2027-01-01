package info.meuse24.fakemotor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.EngineControls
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
    val accent = if (running) Coral else Lime
    val interactions = remember { MutableInteractionSource() }
    val pressed = interactions.collectIsPressedAsState()
    Button(
        interactionSource = interactions,
        onClick = { model.change { it.copy(ignitionOn = !it.ignitionOn, pedal = 0f, brake = 0f) } },
        modifier = modifier.tourTarget(TourStep.START).heightIn(min = 48.dp).shiftHousing().ignitionFace(accent, pressed.value),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = accent),
        contentPadding = PaddingValues(horizontal = 44.dp),
    ) {
        Canvas(Modifier.size(30.dp)) {
            val r = size.minDimension / 2
            drawCircle(Ink, r)
            drawCircle(accent, r * .89f)
            drawArc(Ink, -52f, 284f, false, Offset(r * .52f, r * .55f), Size(r * .96f, r * .96f),
                style = Stroke(r * .15f, cap = StrokeCap.Round))
            drawLine(Ink, Offset(center.x, r * .4f), center, r * .15f, StrokeCap.Round)
        }
        FitText(stringResource(if (running) R.string.engine_stop else R.string.engine_start), 18,
            Modifier.padding(start = 10.dp), accent)
    }
}

private fun Modifier.ignitionFace(accent: Color, pressed: Boolean) = drawWithCache {
    val unit = minOf(1.dp.toPx(), size.minDimension / 36f, size.width / 150f)
    val inset = 5 * unit
    val origin = Offset(inset, inset)
    val face = Size(size.width - 2 * inset, size.height - 2 * inset)
    val radius = CornerRadius(9 * unit)
    val metal = Brush.verticalGradient(
        0f to Color(0xFF586572), .18f to Steel, .72f to Panel, 1f to Color(0xFF29323C),
        startY = inset, endY = size.height - inset,
    )
    val light = Brush.horizontalGradient(
        0f to accent.copy(.22f), .22f to Color.Transparent, .78f to Color.Transparent, 1f to accent.copy(.22f),
    )
    val travel = if (pressed) 1.5f * unit else 0f
    onDrawWithContent {
        translate(0f, travel) {
            drawRoundRect(metal, origin, face, radius)
            drawRoundRect(accent.copy(if (pressed) .32f else .15f), origin, face, radius, style = Stroke(4 * unit))
            drawRoundRect(light, origin, face, radius)
            drawRoundRect(accent, origin, face, radius, style = Stroke(unit))
            // Die schrägen Balken greifen das M24-Logo auf.
            for (i in 0..2) {
                val x = (16 + 8 * i) * unit
                val tint = accent.copy(1f - .32f * i)
                for (start in listOf(x, size.width - x)) {
                    drawLine(tint, Offset(start - 3 * unit, center.y + 9 * unit),
                        Offset(start + 3 * unit, center.y - 9 * unit), 4 * unit)
                }
            }
            this@onDrawWithContent.drawContent()
        }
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

internal val EngineControls.powerPs: Float get() = settings.power(profile)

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
    glow: Boolean = false,
) {
    BasicText(
        text, modifier, maxLines = 1,
        style = androidx.compose.ui.text.TextStyle(
            shadow = if (glow) androidx.compose.ui.graphics.Shadow(
                  color.copy(.82f), blurRadius = with(androidx.compose.ui.platform.LocalDensity.current) { 3.dp.toPx() }
              ) else null,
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
    val state = remember(valueRange) { SliderState(value, trackRange = valueRange) }
    state.value = value
    Slider(
        state, onChange, modifier, enabled = enabled,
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
