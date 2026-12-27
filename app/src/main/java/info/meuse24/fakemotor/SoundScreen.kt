package info.meuse24.fakemotor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.DriveMode
import info.meuse24.fakemotor.core.SoundParameter
import info.meuse24.fakemotor.core.SoundTuning
import kotlin.math.roundToInt

private val MIN_ROW = 48.dp

/** Motor und Gaspedal bleiben oben stehen, damit jede Änderung sofort zu hören ist. */
@Composable
fun SoundScreen(model: EngineViewModel, modifier: Modifier = Modifier) {
    val controls = model.controls
    KeepScreenOn(controls.ignitionOn)
    // Bei großer Schrift wächst der Kopf mit, sonst verschwindet „Alles auf 100 %“.
    val headerHeight = 100.dp + 48.dp * LocalDensity.current.fontScale
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().height(headerHeight)
                .padding(start = 20.dp, end = 20.dp, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
                IgnitionButton(model, Modifier.fillMaxWidth())
                FitText(stringResource(controls.profile.label), 12)
                FitText(rpmText(model.status.rpm), 12, color = Mist)
                model.status.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = model::resetTuning) { FitText(stringResource(R.string.sound_reset), 14, color = Lime) }
            }
            if (controls.mode == DriveMode.MANUAL) {
                Text(stringResource(R.string.sound_manual), Modifier.weight(1f))
            } else if (controls.mode == DriveMode.REAL) {
                Text(stringResource(R.string.sound_real), Modifier.weight(1f))
            } else {
                Pedals(model, Modifier.weight(1f).fillMaxHeight())
            }
        }
        BoxWithConstraints(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().weight(1f).padding(horizontal = 20.dp),
        ) {
            // Alle Regler teilen sich die Höhe; reicht sie nicht für alle, wird gescrollt.
            val available = maxHeight / SoundParameter.entries.size
            val rowHeight = available.coerceIn(MIN_ROW, 76.dp)
            val showHints = rowHeight >= 58.dp * LocalDensity.current.fontScale
            Column(if (available < MIN_ROW) Modifier.verticalScroll(rememberScrollState()) else Modifier) {
                SoundParameter.entries.forEach { parameter ->
                    // Ein Diesel zündet im Schub nicht nach.
                    val enabled = parameter != SoundParameter.OVERRUN || controls.profile.afterfire > 0f
                    TuningRow(parameter, controls.tuning[parameter], rowHeight, showHints, enabled) {
                        model.tune(parameter, it)
                    }
                }
            }
        }
    }
}

@Composable
private fun TuningRow(
    parameter: SoundParameter,
    value: Float,
    height: Dp,
    showHint: Boolean,
    enabled: Boolean,
    onChange: (Float) -> Unit,
) {
    val label = stringResource(parameter.label)
    Column(Modifier.fillMaxWidth().height(height), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label, Modifier.weight(0.36f), maxLines = 1,
                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
            )
            RacingSlider(
                value, onChange, valueRange = 0f..SoundTuning.MAX, enabled = enabled,
                modifier = Modifier.weight(0.5f).height(48.dp)
                    .semantics { contentDescription = label },
            )
            Text(
                if (enabled) percent(value) else "–", Modifier.weight(0.16f), maxLines = 1, textAlign = TextAlign.End,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (showHint) {
            Text(
                stringResource(if (enabled) parameter.hint else R.string.sound_no_effect), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val SoundParameter.label: Int
    get() = when (this) {
        SoundParameter.EXHAUST_PITCH -> R.string.sound_exhaust_pitch
        SoundParameter.BURBLE -> R.string.sound_burble
        SoundParameter.OVERRUN -> R.string.sound_overrun
        SoundParameter.ROUGHNESS -> R.string.sound_roughness
        SoundParameter.HARDNESS -> R.string.sound_hardness
        SoundParameter.BRIGHTNESS -> R.string.sound_brightness
        SoundParameter.BASS -> R.string.sound_bass
        SoundParameter.RESONANCE -> R.string.sound_resonance
        SoundParameter.DISTORTION -> R.string.sound_distortion
        SoundParameter.AIR_NOISE -> R.string.sound_air_noise
    }

private val SoundParameter.hint: Int
    get() = when (this) {
        SoundParameter.EXHAUST_PITCH -> R.string.sound_exhaust_pitch_hint
        SoundParameter.BURBLE -> R.string.sound_burble_hint
        SoundParameter.OVERRUN -> R.string.sound_overrun_hint
        SoundParameter.ROUGHNESS -> R.string.sound_roughness_hint
        SoundParameter.HARDNESS -> R.string.sound_hardness_hint
        SoundParameter.BRIGHTNESS -> R.string.sound_brightness_hint
        SoundParameter.BASS -> R.string.sound_bass_hint
        SoundParameter.RESONANCE -> R.string.sound_resonance_hint
        SoundParameter.DISTORTION -> R.string.sound_distortion_hint
        SoundParameter.AIR_NOISE -> R.string.sound_air_noise_hint
    }
