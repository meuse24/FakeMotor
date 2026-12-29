package info.meuse24.fakemotor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
internal fun DynoControls(model: EngineViewModel, modifier: Modifier) {
    val controls = model.controls
    val profile = controls.profile
    val idle = profile.idleRpm
    val span = profile.redlineRpm - idle
    var sweep by remember(profile, controls.ignitionOn) { mutableStateOf(false) }
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(sweep, profile, controls.ignitionOn, focused) {
        if (!sweep || !focused) return@LaunchedEffect
        val initial = model.controls.manualRpm
        try {
            for (step in 0..160) {
                if (!sweep || !model.controls.ignitionOn || model.controls.profile !== profile) break
                model.change { it.copy(manualRpm = idle + span * step / 160f) }
                delay(50)
            }
        } finally {
            if (sweep && model.controls.profile === profile) model.change { it.copy(manualRpm = initial) }
            sweep = false
        }
    }
    BoxWithConstraints(modifier) {
        val showPresets = maxHeight >= 156.dp + 48.dp * LocalDensity.current.fontScale
        val spacing = if (showPresets) Arrangement.SpaceEvenly else Arrangement.Center
        val scroll = if (showPresets) Modifier else Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
        Column(Modifier.fillMaxSize().then(scroll), verticalArrangement = spacing) {
            LabeledSlider(stringResource(R.string.rpm), rpmText(controls.manualRpm), controls.manualRpm,
                idle..profile.redlineRpm) { value ->
                sweep = false
                model.change { it.copy(manualRpm = value) }
            }
            LabeledSlider(stringResource(R.string.load), percent(controls.manualLoad), controls.manualLoad) { value ->
                sweep = false
                model.change { it.copy(manualLoad = value) }
            }
            if (showPresets) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val presets = listOf(R.string.state_idle, R.string.dyno_half, R.string.dyno_full)
                    presets.forEachIndexed { index, label ->
                        OutlinedButton(
                            onClick = {
                                sweep = false
                                val fraction = index / 2f
                                model.change { it.copy(manualRpm = idle + span * fraction, manualLoad = fraction) }
                            },
                            modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp),
                        ) { FitText(stringResource(label), 13, color = Lime) }
                    }
                    OutlinedButton(
                        enabled = controls.ignitionOn,
                        onClick = {
                            if (sweep) model.change { it.copy(manualRpm = idle) }
                            sweep = !sweep
                        },
                        modifier = Modifier.weight(1.2f), contentPadding = PaddingValues(horizontal = 4.dp),
                    ) {
                        FitText(stringResource(if (sweep) R.string.dyno_stop else R.string.dyno_run), 13,
                            color = if (sweep) Coral else if (controls.ignitionOn) Lime else Mist)
                    }
                }
            }
        }
    }
}
