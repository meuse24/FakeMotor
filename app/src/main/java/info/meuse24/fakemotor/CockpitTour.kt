package info.meuse24.fakemotor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.DriveMode

internal enum class TourStep { ENGINE, START, CONTROLS, MENU }

private class Spotlight(val step: TourStep) {
    var bounds by mutableStateOf(Rect.Zero)
}

private val LocalSpotlight = compositionLocalOf<Spotlight?> { null }

@Composable
internal fun Modifier.tourTarget(step: TourStep): Modifier {
    val light = LocalSpotlight.current?.takeIf { it.step == step } ?: return this
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(light) { requester.bringIntoView() }
    return bringIntoViewRequester(requester).onGloballyPositioned { light.bounds = it.boundsInRoot() }
}

@Composable
internal fun CockpitTour(
    model: EngineViewModel, modifier: Modifier, active: Boolean, onClose: () -> Unit,
    cockpit: @Composable () -> Unit,
) {
    val visible = active && !model.controls.ignitionOn && !model.belongsToCar
    if (active && !visible) LaunchedEffect(Unit) { onClose() }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val light = remember(visible, index) { if (visible) Spotlight(TourStep.entries[index]) else null }
    Box(modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalSpotlight provides light) {
            val block = if (visible) Modifier.clearAndSetSemantics {}.focusProperties { canFocus = false } else Modifier
            Box(block) { cockpit() }
        }
        if (light != null) {
            fun finish() {
                index = 0
                onClose()
            }
            fun previous() {
                if (index > 0) index-- else finish()
            }
            BackHandler { previous() }
            val controls = model.controls
            val (title, hint) = when (light.step) {
                TourStep.ENGINE -> R.string.tour_engine_title to R.string.tour_engine
                TourStep.START -> R.string.tour_start_title to R.string.tour_start
                TourStep.MENU -> R.string.main_menu to R.string.tour_menu
                TourStep.CONTROLS -> when {
                    controls.mode == DriveMode.REAL -> R.string.guide_real_title to R.string.tour_live
                    controls.mode == DriveMode.MANUAL -> R.string.mode_manual to R.string.tour_dyno
                    controls.scenario != null -> R.string.guide_trip_title to R.string.tour_trip
                    controls.sprintActive -> R.string.sprint_tab to R.string.tour_sprint
                    controls.driveSettings.manualShift -> R.string.tour_drive_title to R.string.tour_manual
                    else -> R.string.tour_drive_title to R.string.tour_auto
                }
            }
            key(light) {
                TourOverlay(light, stringResource(title), stringResource(hint), ::previous, ::finish) {
                    if (index == TourStep.entries.lastIndex) finish() else index++
                }
            }
        }
    }
}

@Composable
private fun TourOverlay(
    light: Spotlight, title: String, hint: String, previous: () -> Unit, skip: () -> Unit, next: () -> Unit,
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    // This sibling covers the entire cockpit, including the transparent cutout.
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }
        .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }) {
        val target = light.bounds.translate(-origin)
        Canvas(Modifier.fillMaxSize()) {
            val hole = Path().apply { addRoundRect(RoundRect(target.inflate(3.dp.toPx()), CornerRadius(12.dp.toPx()))) }
            clipPath(hole, ClipOp.Difference) { drawRect(Ink.copy(alpha = .82f)) }
            drawPath(hole, Lime, style = Stroke(2.dp.toPx()))
        }
        val wide = maxWidth > maxHeight && maxWidth >= 440.dp
        val alignment = when {
            wide && target.center.x < constraints.maxWidth / 2f -> Alignment.CenterEnd
            wide -> Alignment.CenterStart
            target.center.y < constraints.maxHeight / 2f -> Alignment.BottomCenter
            else -> Alignment.TopCenter
        }
        Surface(
            modifier = Modifier.align(alignment).widthIn(max = if (wide) maxWidth / 2 else 440.dp)
                .fillMaxWidth().padding(10.dp).semantics { paneTitle = title },
            shape = RoundedCornerShape(18.dp), color = Panel, contentColor = Color.White,
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text("${light.step.ordinal + 1} / ${TourStep.entries.size}   ·   $title",
                        Modifier.padding(vertical = 6.dp).semantics { heading(); liveRegion = LiveRegionMode.Polite },
                        color = Lime, style = MaterialTheme.typography.titleMedium)
                    Text(hint, style = MaterialTheme.typography.bodyMedium)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = skip, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 2.dp)) {
                        FitText(stringResource(R.string.skip), 14, color = Mist)
                    }
                    if (light.step != TourStep.ENGINE) {
                        TextButton(onClick = previous, modifier = Modifier.weight(.72f),
                            contentPadding = PaddingValues(horizontal = 2.dp)) {
                            FitText(stringResource(R.string.back), 14, color = Lime)
                        }
                    }
                    Button(onClick = next, modifier = Modifier.weight(.85f),
                        contentPadding = PaddingValues(horizontal = 4.dp)) {
                        FitText(stringResource(if (light.step == TourStep.MENU) R.string.tour_done else R.string.tour_next),
                            14, color = Ink)
                    }
                }
            }
        }
    }
}
