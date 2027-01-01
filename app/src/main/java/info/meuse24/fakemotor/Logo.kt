package info.meuse24.fakemotor

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Schräger M24-Schriftzug mit Drehzahlbalken. [progress] von 0 bis 1 lässt ihn hereinfahren. */
@Composable
internal fun M24Logo(modifier: Modifier = Modifier, progress: () -> Float = { 1f }) {
    val description = stringResource(R.string.logo)
    Spacer(modifier.aspectRatio(150f / 66f).semantics { contentDescription = description }.drawWithCache {
        val unit = size.width / 150f
        // Alle Punkte in einem Raster von 150 × 66, nach rechts geneigt.
        fun point(x: Float, y: Float) = Offset((x + (44f - y) * .26f) * unit, y * unit)
        fun line(vararg points: Pair<Float, Float>) = Path().apply {
            points.forEachIndexed { i, (x, y) ->
                val p = point(x, y)
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
        }
        val letterM = line(26f to 44f, 26f to 8f, 42f to 27f, 58f to 8f, 58f to 44f)
        val digits = listOf(
            line(70f to 8f, 94f to 8f, 94f to 26f, 70f to 26f, 70f to 44f, 97f to 44f),
            line(107f to 4f, 107f to 29f, 136f to 29f),
            line(129f to 4f, 129f to 48f),
        )
        val stripes = List(3) { i -> line(3f + i * 6f to 48f, 3f + i * 6f to 4f) }
        val pen = Stroke(8f * unit, join = StrokeJoin.Miter)
        val thin = Stroke(3f * unit)
        val chrome = Brush.verticalGradient(listOf(Color.White, Color(0xFFB7BFC6), Color.White), 4f * unit, 48f * unit)
        val blocks = 26
        val bars = List(blocks) { i ->
            val x = 1f + i * 5.3f
            Path().apply {
                listOf(point(x, 62f), point(x, 55f), point(x + 3.8f, 55f), point(x + 3.8f, 62f))
                    .forEachIndexed { k, p -> if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
                close()
            }
        }
        onDrawBehind {
            val p = progress()
            translate(left = -(1f - p) * size.width * .35f) {
                stripes.forEachIndexed { i, path -> drawPath(path, Lime.copy(alpha = p * (.3f + .3f * i)), style = thin) }
                drawPath(letterM, chrome, alpha = p, style = pen)
                digits.forEach { drawPath(it, Lime, alpha = p, style = pen) }
            }
            bars.forEachIndexed { i, path ->
                val color = if (i >= blocks - 5) Coral else Lime
                drawPath(path, if (i < p * blocks) color else Steel)
            }
        }
    })
}

/** Kurzer Auftakt beim Öffnen; Antippen überspringt ihn. */
@Composable
internal fun SplashScreen(onDone: () -> Unit) {
    val done by rememberUpdatedState(onDone)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        delay(400)
        done()
    }
    Column(
        Modifier.fillMaxSize().background(Ink)
            .clickable(interactionSource = null, indication = null, onClickLabel = stringResource(R.string.skip)) { done() },
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        M24Logo(Modifier.weight(1f, fill = false).widthIn(max = 300.dp).fillMaxWidth(.75f)) { progress.value }
        Column(
            Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FitText("FAKEMOTOR", 24, color = Mist, italic = true)
            FitText(stringResource(R.string.splash_tagline), 16, color = Lime)
        }
    }
}
