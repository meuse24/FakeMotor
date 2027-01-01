package info.meuse24.fakemotor

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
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
internal fun M24Logo(modifier: Modifier = Modifier, progress: (() -> Float)? = null) {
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
        if (progress != null && unit > 0f) {
            val silver = Brush.verticalGradient(
                0f to Color.White, .32f to Color(0xFFD4E3ED), .49f to Color(0xFF8499AD),
                .51f to Color(0xFFF9FFFF), .76f to Color(0xFFC9D8E5), 1f to Color.White,
                startY = 2 * unit, endY = 48 * unit,
            )
            val enamel = Brush.verticalGradient(
                0f to Color(0xFFF1FFB7), .32f to Lime, .49f to Color(0xFFA0C626),
                .51f to Color(0xFFD9FF5A), 1f to Color(0xFFB4EA1D),
                startY = 2 * unit, endY = 48 * unit,
            )
            val bevel = Stroke(8.65f * unit, join = StrokeJoin.Miter)
            fun DrawScope.letters(m: Color, number: Color, stroke: Stroke) {
                drawPath(letterM, m, style = stroke)
                digits.forEach { drawPath(it, number, style = stroke) }
                stripes.forEachIndexed { i, path -> drawPath(path, number.copy(alpha = .36f + .32f * i), style = thin) }
            }
            // Record the extruded edges once. Only the light and rev counter move.
            val badge = obtainGraphicsLayer()
            badge.record {
                translate(-1.6f * unit, 5f * unit) { letters(Color.Black, Color.Black, bevel) }
                for (i in 8 downTo 1) {
                    translate(-.19f * i * unit, .46f * i * unit) {
                        letters(Color(0xFF435363), Color(0xFF536B10), bevel)
                    }
                }
                letters(Color(0xFFE9F7FF), Color(0xFFE3FF83), bevel)
                drawPath(letterM, silver, style = pen)
                digits.forEach { drawPath(it, enamel, style = pen) }
            }
            val lamp = Brush.verticalGradient(listOf(Color.White.copy(.65f), Color.White.copy(0f)),
                55 * unit, 58 * unit)
            val haze = Brush.radialGradient(listOf(Lime.copy(.24f), Lime.copy(0f)),
                Offset.Zero, 12 * unit)
            onDrawBehind {
                val p = progress()
                drawLayer(badge)
                if (p >= .32f && p <= .97f) {
                    val x = ((p - .32f) / .65f * 200 - 30) * unit
                    val shine = Brush.linearGradient(listOf(Color.White.copy(0f), Color.White.copy(.85f),
                        Color.White.copy(0f)), Offset(x, 0f), Offset(x + 24 * unit, 8 * unit))
                    drawPath(letterM, shine, style = pen)
                    digits.forEach { drawPath(it, shine, style = pen) }
                }
                val lit = (p * blocks / .9f).coerceAtMost(blocks.toFloat())
                if (lit < blocks) translate(lit * 5.3f * unit, 58 * unit) {
                    drawCircle(haze, 12 * unit, Offset.Zero)
                }
                bars.forEachIndexed { i, path ->
                    val color = if (i >= blocks - 5) Coral else Lime
                    translate(0f, 1.1f * unit) { drawPath(path, Color.Black) }
                    drawPath(path, if (i < lit) color else Steel)
                    if (i < lit) drawPath(path, lamp)
                }
            }
        } else onDrawBehind {
            stripes.forEachIndexed { i, path -> drawPath(path, Lime.copy(alpha = .3f + .3f * i), style = thin) }
            drawPath(letterM, chrome, style = pen)
            digits.forEach { drawPath(it, Lime, style = pen) }
            bars.forEachIndexed { i, path -> drawPath(path, if (i >= blocks - 5) Coral else Lime) }
        }
    })
}

/** Kurzer Auftakt beim Öffnen; Antippen überspringt ihn. */
@Composable
internal fun SplashScreen(onDone: () -> Unit) {
    val done by rememberUpdatedState(onDone)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1100, easing = androidx.compose.animation.core.LinearEasing))
        delay(200)
        done()
    }
    Column(
        Modifier.fillMaxSize().cockpitFinish().drawWithCache {
            val r = size.minDimension.coerceAtLeast(1f)
            val halo = Brush.radialGradient(listOf(Color(0xFF293844), Color(0x0014202A)),
                Offset(size.width * .42f, size.height * .4f), r * .64f)
            val vignette = Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(.76f)),
                Offset(size.width / 2, size.height / 2), size.maxDimension.coerceAtLeast(1f) * .63f)
            onDrawBehind {
                drawRect(halo)
                drawRect(vignette)
            }
        }
            .clickable(interactionSource = null, indication = null, onClickLabel = stringResource(R.string.skip)) { done() },
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        M24Logo(Modifier.weight(1f, fill = false).widthIn(max = 380.dp).fillMaxWidth(.82f)
            .graphicsLayer {
                val t = FastOutSlowInEasing.transform((progress.value / .56f).coerceIn(0f, 1f))
                cameraDistance = size.width.coerceAtLeast(1f) * 3f
                rotationY = -54f * (1f - t)
                rotationX = 16f * (1f - t)
                translationX = -size.width * .16f * (1f - t)
                scaleX = .69f + .31f * t
                scaleY = scaleX
                alpha = (progress.value * 7).coerceAtMost(1f)
            }) { progress.value }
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
