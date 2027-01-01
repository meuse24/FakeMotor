package info.meuse24.fakemotor

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp

internal fun Modifier.cockpitFinish() = drawWithCache {
    val graphite = Brush.linearGradient(listOf(Color(0xFF1A222B), Ink, Color(0xFF10161C)))
    // One small woven tile, repeated by the GPU across the whole panel.
    val pitch = 3.dp.roundToPx().coerceAtLeast(4)
    val tile = ImageBitmap(pitch * 4, pitch * 4)
    val canvas = Canvas(tile)
    val paint = Paint()
    val d = pitch.toFloat()
    for (x in -1..3) for (y in -1..3) {
        val phase = (x - y) and 3
        if (phase != 0 && phase != 1) continue
        val left = x * d
        val top = y * d
        val strand = if (phase == 0) Rect(left, top, left + d, top + 2 * d)
            else Rect(left, top, left + 2 * d, top + d)
        paint.color = Color.Black.copy(.19f)
        canvas.drawRect(strand, paint)
        paint.color = Color.White.copy(if (phase == 0) .042f else .022f)
        canvas.drawRect(strand.deflate(.09f * d), paint)
        paint.color = Color.Black.copy(.09f)
        if (phase == 0) canvas.drawLine(Offset(left + d / 2, top), Offset(left + d / 2, top + 2 * d), paint)
        else canvas.drawLine(Offset(left, top + d / 2), Offset(left + 2 * d, top + d / 2), paint)
    }
    val weave = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    onDrawBehind {
        drawRect(graphite)
        drawRect(weave, alpha = .66f)
    }
}

internal fun Modifier.gearDisplay() = drawWithCache {
    val u = minOf(1.dp.toPx(), size.minDimension / 10)
    val corner = CornerRadius(4 * u)
    val glass = Brush.verticalGradient(0f to Color.Black, .18f to Color(0xFF243122),
        .45f to Color(0xFF131F10), .47f to Color(0xFF081005), 1f to Color(0xFF172411))
    val reflection = Brush.verticalGradient(listOf(Color.Black, Steel, Color(0xFF62707A)))
    val edge = Stroke(u)
    onDrawBehind {
        if (u > 0) {
            drawRoundRect(glass, cornerRadius = corner)
            drawRoundRect(reflection, cornerRadius = corner, style = edge)
        }
    }
}

internal fun segmentLens() = Brush.verticalGradient(
    0f to Color.Black.copy(.48f), .12f to Color.White.copy(.08f),
    .26f to Color.White.copy(.32f), .47f to Color.White.copy(0f),
    .74f to Color.Black.copy(.07f), 1f to Color.Black.copy(.56f),
)

internal fun DrawScope.drawSegment(x: Float, step: Float, tint: Color, lens: Brush) {
    val h = size.height
    val width = step * .8f
    val left = x + step * .1f
    if (width < 4f || h < 6f) {
        drawRect(tint, Offset(left, 0f), Size(width, h))
        return
    }
    val lip = minOf(width * .12f, h * .08f)
    val corner = CornerRadius(lip * 1.6f)
    val pos = Offset(left, lip)
    val face = Size(width, h - 2 * lip)
    drawRoundRect(Color.Black, Offset(x, 0f), Size(step, h), corner)
    drawRoundRect(tint, pos, face, corner)
    drawRoundRect(lens, pos, face, corner)
}
