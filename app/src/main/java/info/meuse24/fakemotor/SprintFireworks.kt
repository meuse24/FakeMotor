package info.meuse24.fakemotor

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
    val bursts = remember {
        listOf(Burst(.21f, .44f, Gold, 0), Burst(.79f, .41f, Lime, 1), Burst(.48f, .32f, Gold, 2),
            Burst(.23f, .50f, Lime, 3), Burst(.77f, .49f, Gold, 4), Burst(.50f, .36f, Gold, 5))
    }
    Canvas(Modifier.fillMaxSize().padding(bottom = 33.dp).clipToBounds()) {
        val scale = size.minDimension
        for (burst in bursts) {
            val t = clock.value - burst.delay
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
                val width = spark.width.dp.toPx()
                drawLine(spark.color, end, head, width * 3f, StrokeCap.Round, alpha = fade * .21f)
                drawLine(spark.color, end, head, width, StrokeCap.Round, alpha = fade)
                drawCircle(Color.White, width * .58f, head, alpha = fade * .9f)
            }
        }
    }
}
