package info.meuse24.fakemotor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp

internal fun Modifier.shiftHousing() = background(Ink, RoundedCornerShape(14.dp))
    .border(
        2.dp, Brush.linearGradient(listOf(Mist, Steel, Color(0xFF778491), Steel)),
        RoundedCornerShape(14.dp),
    )

/** Nur die Zeichnung rückt nach innen, die gesamte Tastenhälfte bleibt bedienbar. */
internal fun Modifier.shiftKey(first: Boolean, highlight: Float, horizontal: Boolean = false) = fillMaxSize()
    .clip(RoundedCornerShape(14.dp)).drawWithCache {
        val unit = minOf(1.dp.toPx(), size.minDimension / 24f)
        val inset = 5 * unit
        val width = if (horizontal) size.height else size.width
        val length = if (horizontal) size.width else size.height
        val face = Size(width - 2 * inset, length - 7 * unit)
        val travel = if (horizontal) 0f else highlight * unit
        val origin = Offset(inset, (if (first) inset else 2 * unit) + travel)
        val radius = CornerRadius(9 * unit)
        val metal = Brush.verticalGradient(
            listOf(Color(0xFF63707D), Steel, Panel, Color(0xFF252E38)),
            startY = if (first) origin.y else origin.y + face.height,
            endY = if (first) origin.y + face.height else origin.y,
        )
        val bevel = Brush.linearGradient(listOf(Color.White.copy(.6f), Color.Transparent, Color.Black.copy(.65f)),
            origin, origin + Offset(face.width, face.height))
        val rib = Size(face.width * .48f, 2 * unit)
        val direction = if (first) 1f else -1f
        val outer = if (first) origin.y else origin.y + face.height
        val rim = lerp(Mist.copy(.45f), Lime, highlight)
        val indicator = lerp(Ink, Lime, highlight)
        // Für Auto/Hand nur die Zeichnung drehen. Text und Trefferfläche bleiben unverändert.
        onDrawBehind {
            withTransform({
                if (horizontal) {
                    translate(0f, size.height)
                    rotate(-90f, Offset.Zero)
                }
            }) {
                val depth = (1f - highlight) * unit * 1.8f
                drawRoundRect(Color.Black, origin + Offset(0f, depth), face, radius)
                drawRoundRect(metal, origin, face, radius)
                drawRoundRect(bevel, origin, face, radius, style = Stroke(2.5f * unit))
                drawRoundRect(rim, origin, face, radius, style = Stroke(unit))
                drawRoundRect(Lime.copy(.09f * highlight), origin, face, radius)
                val ribs = if (horizontal) 1 else if (face.height > 68 * unit) 3 else 1
                for (i in 0 until ribs) {
                    val y = outer + direction * (6 + i * 5) * unit
                    val pos = Offset(width / 2 - rib.width / 2, y - unit)
                    drawRoundRect(Color.White.copy(.28f), pos + Offset(0f, unit), rib, CornerRadius(unit))
                    drawRoundRect(if (i == 0) indicator else Ink, pos, rib, CornerRadius(unit))
                }
            }
        }
    }.then(if (horizontal) Modifier.padding(start = if (first) 16.dp else 5.dp, end = if (first) 5.dp else 16.dp)
           else Modifier.padding(horizontal = 7.dp, vertical = 8.dp))
