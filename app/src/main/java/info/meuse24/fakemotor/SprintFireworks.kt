package info.meuse24.fakemotor

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import info.meuse24.fakemotor.core.RecordFireworks
import kotlin.math.*
import kotlin.random.Random

private data class Spark(val velocity: Offset, val lifetime: Float, val width: Float, val color: Color)

private class Burst(val x: Float, val y: Float, val color: Color, index: Int) {
    val delay = RecordFireworks.bursts[index] / 1000f
    val finale = index == RecordFireworks.bursts.lastIndex
    private val random = Random(index + 11)
    private val count = if (finale) 100 else 64
    val sparks = List(count) { i ->
        val angle = (2 * PI * (i + random.nextFloat()) / count).toFloat()
        val speed = (.44f + random.nextFloat() * .55f) * if (finale) 1.22f else 1f
        val tint = when {
            i % 6 == 0 -> Color.White
            finale && i % 2 == 0 -> Lime
            else -> color
        }
        Spark(Offset(cos(angle), sin(angle)) * speed, .85f + random.nextFloat() * .6f,
            1.1f + random.nextFloat() * 1.65f, tint)
    }
}

// Nur beim Übergang ins Ziel auslösen, nie beim Wiederöffnen der Ansicht.
@Composable
internal fun SprintFireworks(record: IntArray?, celebrate: (IntArray) -> Unit) {
    var previous by remember { mutableStateOf(record) }
    val clock = remember { Animatable(RecordFireworks.DURATION / 1000f) }
    LaunchedEffect(record) {
        val play = record != null && previous !== record
        previous = record
        if (play) {
            clock.snapTo(0f)
            celebrate(record)
            clock.animateTo(RecordFireworks.DURATION / 1000f, tween(RecordFireworks.DURATION, easing = LinearEasing))
        }
    }
    if (record == null) return
    val title = stringResource(R.string.record_banner)
    val badge = remember(title, record) { RecordBadge(title, sprintTime(record.last())) }
    val bursts = remember {
        listOf(Burst(.19f, .29f, Gold, 0), Burst(.81f, .26f, Lime, 1), Burst(.48f, .22f, Gold, 2),
            Burst(.16f, .62f, Lime, 3), Burst(.84f, .59f, Gold, 4), Burst(.50f, .32f, Gold, 5))
    }
    Canvas(Modifier.fillMaxSize().clipToBounds()) {
        val seconds = clock.value
        val remaining = RecordFireworks.DURATION / 1000f - seconds
        if (remaining <= 0f) return@Canvas
        val fade = minOf(seconds / .18f, remaining / .48f, 1f)
        drawRect(Color(0xFF02060E), alpha = .81f * fade)
        val scale = size.minDimension
        for (burst in bursts) {
            val t = seconds - burst.delay
            if (t !in -.3f..1.45f) continue
            val center = Offset(size.width * burst.x, size.height * burst.y)
            if (t < 0f) {
                val lift = -t / .3f
                val head = center + Offset(0f, lift * lift * (size.height - center.y))
                drawLine(burst.color, head, head + Offset(0f, scale * .14f), 2.dp.toPx(), StrokeCap.Round)
                drawCircle(Color.White, 2.dp.toPx(), head)
                continue
            }
            val flash = (1f - 5f * t).coerceAtLeast(0f)
            if (flash > 0) {
                drawCircle(burst.color, scale * .17f * flash, center, alpha = flash * .38f)
                drawCircle(Color.White, scale * .055f * flash, center, alpha = flash)
            }
            // Gemeinsame Flugbahn mit Luftwiderstand und Schwerkraft für alle Funken.
            val tail = (t - .13f).coerceAtLeast(0f)
            val travel = scale * (1f - exp(-1.9f * t)) / 1.9f
            val trail = scale * (1f - exp(-1.9f * tail)) / 1.9f
            val headOrigin = center + Offset(0f, .24f * scale * t * t)
            val tailOrigin = center + Offset(0f, .24f * scale * tail * tail)
            for (spark in burst.sparks) {
                if (t > spark.lifetime) continue
                val head = headOrigin + spark.velocity * travel
                val end = tailOrigin + spark.velocity * trail
                val fade = ((spark.lifetime - t) * 2f).coerceAtMost(1f)
                val width = spark.width.dp.toPx() * (scale / 420.dp.toPx()).coerceIn(.75f, 1.5f)
                drawLine(spark.color, end, head, width * 3f, StrokeCap.Round, alpha = fade * .21f)
                drawLine(spark.color, end, head, width, StrokeCap.Round, alpha = fade)
                drawCircle(Color.White, width * .58f, head, alpha = fade * .9f)
            }
        }
        val unit = minOf(size.width / 400f, size.height / 340f, 1.7.dp.toPx())
        badge.draw(drawContext.canvas.nativeCanvas, center, unit, seconds, fade)
    }
}

// Lokale Koordinaten um die Mitte der Plakette. Schriften und Verläufe nur einmal anlegen.
private class RecordBadge(private val title: String, private val time: String) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-black", Typeface.ITALIC)
        textAlign = Paint.Align.CENTER
        textSize = 76f
    }
    private val digits = min(76f, 76f * 270f / ink.measureText(time))
    private val metal = android.graphics.LinearGradient(
        0f, -65f, 0f, -29f, intArrayOf(0xfffff5bc.toInt(), Gold.toArgb(), 0xffed981a.toInt()),
        null, android.graphics.Shader.TileMode.CLAMP,
    )

    fun draw(canvas: android.graphics.Canvas, center: Offset, unit: Float, seconds: Float, fade: Float) {
        val progress = ((seconds - .12f) / .48f).coerceIn(0f, 1f)
        if (progress <= 0f) return
        val rest = 1f - progress
        val zoom = unit * (1f + rest * rest * (1.55f - 2.1f * rest))
        val alpha = (255 * min(fade, progress * 3f)).toInt()
        fun tint(argb: Int) {
            ink.color = argb
            ink.alpha = alpha
        }
        canvas.save()
        canvas.translate(center.x, center.y + unit * (52f * rest * rest - 16f * (1f - fade)))
        canvas.scale(zoom, zoom)
        canvas.save()
        canvas.skew(-.19f, 0f)
        tint(0xff080e19.toInt())
        canvas.drawRect(-151f, -43f, 151f, 61f, ink)
        tint(Gold.toArgb())
        canvas.drawRect(-151f, 59f, 151f, 61f, ink)
        ink.shader = metal
        canvas.drawRect(-151f, -65f, 151f, -29f, ink)
        ink.shader = null
        tint(0xff101521.toInt())
        for (side in -1..1 step 2) {
            for (row in 0..3) for (col in 0..3) {
                if ((row + col) % 2 == 0) {
                    val x = side * (119.5f + col * 9f)
                    val y = -65f + row * 9f
                    canvas.drawRect(x - 4.5f, y, x + 4.5f, y + 9f, ink)
                }
            }
        }
        canvas.restore()
        ink.textSize = 22f
        canvas.drawText(title, 8f, -39f, ink)
        ink.textSize = digits
        val baseline = 40f - 24f * rest
        tint(0xff66512b.toInt())
        canvas.drawText(time, 0f, baseline + 3f, ink)
        tint(0xfffffcf0.toInt())
        canvas.drawText(time, 0f, baseline, ink)
        // Ein Lichtpunkt läuft beim Finale über die untere Goldkante.
        val sweep = (seconds - 2.15f) / .75f
        if (sweep in 0f..1f) {
            val x = -162f + 302f * sweep
            val radius = 5f * sin(PI.toFloat() * sweep)
            canvas.drawOval(x - radius * 4, 60f - radius * .4f, x + radius * 4, 60f + radius * .4f, ink)
            canvas.drawOval(x - radius * .3f, 60f - radius * 2, x + radius * .3f, 60f + radius * 2, ink)
        }
        canvas.restore()
    }
}
