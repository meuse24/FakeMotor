package info.meuse24.fakemotor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp

internal fun Modifier.cockpitFrame(shape: Shape = RoundedCornerShape(9.dp), edge: Color = Steel) =
    background(Panel, shape).border(1.dp, edge, shape)

internal fun Modifier.cockpitFinish() = drawWithCache {
    val graphite = Brush.linearGradient(listOf(Color(0xFF1A222B), Ink, Color(0xFF10161C)))
    // One small woven tile, repeated by the GPU across the whole panel.
    val pitch = 4.dp.roundToPx().coerceAtLeast(4)
    val tile = ImageBitmap(pitch * 4, pitch * 4)
    val canvas = Canvas(tile)
    val paint = Paint()
    val d = pitch.toFloat()
    // The light catches the upright bundles more strongly than the cross weave.
    fun sheen(vertical: Boolean, peak: Float) = LinearGradientShader(
        from = Offset.Zero,
        to = if (vertical) Offset(0f, 2 * d) else Offset(2 * d, 0f),
        colors = listOf(.2f, 1f, .65f, .08f).map { Color(0xFFDCE8F5).copy(alpha = peak * it) },
        colorStops = listOf(0f, .32f, .68f, 1f),
    )
    val warp = sheen(true, .145f)
    val weft = sheen(false, .065f)
    paint.strokeWidth = (d * .075f).coerceAtLeast(1f)
    for (x in -1..3) for (y in -1..3) {
        val phase = (x - y) and 3
        if (phase != 0 && phase != 1) continue
        val vertical = phase == 0
        val strand = if (vertical) Rect(0f, 0f, d, 2 * d) else Rect(0f, 0f, 2 * d, d)
        canvas.save()
        canvas.translate(x * d, y * d)
        paint.color = Color.Black.copy(.35f)
        canvas.drawRect(strand, paint)
        paint.color = Color.White
        paint.shader = if (vertical) warp else weft
        canvas.drawRect(strand.deflate(.065f * d), paint)
        paint.shader = null
        paint.color = Color.Black.copy(.24f)
        for (i in 1..2) {
            val pos = d * i / 3
            if (vertical) canvas.drawLine(Offset(pos, 0f), Offset(pos, 2 * d), paint)
            else canvas.drawLine(Offset(0f, pos), Offset(2 * d, pos), paint)
        }
        canvas.restore()
    }
    val weave = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    onDrawBehind {
        drawRect(graphite)
        drawRect(weave, alpha = .88f)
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
