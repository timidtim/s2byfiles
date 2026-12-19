package com.s2by.files.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Styles of the animated background on the device and storage card. 0 is off. */
val DEVICE_FX_NAMES = listOf("Off", "HUD", "Aurora", "Circuit", "Grid")

private const val TAU = (2.0 * PI).toFloat()

/** 0..1, looping. Every effect uses whole multiples of it, so the loop has no jump. Only read it while drawing, so nothing recomposes. */
@Composable
fun rememberFxPhase(): State<Float> {
    val ms = when (HomeConfig.deviceFxSpeed) { 0 -> 26000; 2 -> 7000; else -> 14000 }
    val t = rememberInfiniteTransition(label = "deviceFx")
    return t.animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing)), label = "phase")
}

/** The animated background, drawn behind the card's content in theme colours. */
internal fun DrawScope.drawDeviceFx(style: Int, p: Float, a: Color, b: Color, c: Color) {
    when (style) {
        1 -> hud(p, a, b)
        2 -> aurora(p, a, b, c)
        3 -> circuit(p, a, b)
        4 -> neonGrid(p, a, b)
    }
}

/** Ticks and a sweeping arc inside the hole of the storage ring. */
internal fun DrawScope.drawRingHud(p: Float, a: Color, b: Color, center: Offset, radius: Float) {
    if (radius <= 12.dp.toPx()) return
    val line = 1.2.dp.toPx()
    rotate(p * 360f, center) {
        for (i in 0 until 60) {
            val ang = i * TAU / 60f
            val len = if (i % 5 == 0) 8.dp.toPx() else 4.dp.toPx()
            val dx = cos(ang)
            val dy = sin(ang)
            drawLine(
                a.copy(alpha = if (i % 5 == 0) 0.7f else 0.35f),
                Offset(center.x + dx * radius, center.y + dy * radius),
                Offset(center.x + dx * (radius - len), center.y + dy * (radius - len)),
                line,
            )
        }
    }
    val r2 = radius - 14.dp.toPx()
    if (r2 > 8.dp.toPx()) {
        rotate(-p * 720f, center) {
            drawArc(
                b.copy(alpha = 0.85f), 0f, 70f, false,
                Offset(center.x - r2, center.y - r2), Size(r2 * 2, r2 * 2),
                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                a.copy(alpha = 0.5f), 180f, 28f, false,
                Offset(center.x - r2, center.y - r2), Size(r2 * 2, r2 * 2),
                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

private fun DrawScope.hud(p: Float, a: Color, b: Color) {
    val w = size.width
    val h = size.height
    val s = 2.dp.toPx()
    val arm = 22.dp.toPx()
    val m = 10.dp.toPx()
    val pulse = 0.55f + 0.35f * sin(p * TAU * 2f)
    val col = a.copy(alpha = pulse)
    fun corner(x: Float, y: Float, dx: Float, dy: Float) {
        drawLine(col, Offset(x, y), Offset(x + dx * arm, y), s, StrokeCap.Round)
        drawLine(col, Offset(x, y), Offset(x, y + dy * arm), s, StrokeCap.Round)
    }
    corner(m, m, 1f, 1f)
    corner(w - m, m, -1f, 1f)
    corner(m, h - m, 1f, -1f)
    corner(w - m, h - m, -1f, -1f)
    // Slanted dashes beside the top right corner.
    val dash = b.copy(alpha = 0.8f)
    for (i in 0 until 3) {
        val x = w - m - arm - 10.dp.toPx() - i * 7.dp.toPx()
        drawLine(dash, Offset(x, m), Offset(x - 4.dp.toPx(), m + 6.dp.toPx()), s * 0.8f, StrokeCap.Round)
    }
    // A little level meter bottom left.
    for (i in 0 until 8) {
        val level = 0.5f + 0.5f * sin(p * TAU * 3f + i * 0.9f)
        val bh = 3.dp.toPx() + 11.dp.toPx() * level
        val x = m + arm + 10.dp.toPx() + i * 5.dp.toPx()
        drawLine(b.copy(alpha = 0.6f), Offset(x, h - m), Offset(x, h - m - bh), 2.dp.toPx(), StrokeCap.Round)
    }
    // A scan line travelling down the card.
    val y = p * (h + 60.dp.toPx()) - 30.dp.toPx()
    val band = 30.dp.toPx()
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, a.copy(alpha = 0.16f), Color.Transparent), startY = y - band, endY = y + band),
        topLeft = Offset(0f, y - band), size = Size(w, band * 2),
    )
    drawLine(a.copy(alpha = 0.3f), Offset(0f, y), Offset(w, y), 1.dp.toPx())
}

private fun DrawScope.aurora(p: Float, a: Color, b: Color, c: Color) {
    val w = size.width
    val h = size.height
    // Soft glow blobs drifting around.
    val c1 = Offset(w * (0.3f + 0.2f * sin(p * TAU)), h * (0.3f + 0.15f * cos(p * TAU)))
    drawCircle(Brush.radialGradient(listOf(b.copy(alpha = 0.20f), Color.Transparent), c1, w * 0.4f), w * 0.4f, c1)
    val c2 = Offset(w * (0.75f + 0.12f * cos(p * TAU)), h * (0.6f + 0.2f * sin(p * TAU)))
    drawCircle(Brush.radialGradient(listOf(a.copy(alpha = 0.18f), Color.Transparent), c2, w * 0.32f), w * 0.32f, c2)
    // Three waves flowing at different speeds.
    val waves = listOf(Triple(a, 0.62f, 1), Triple(b, 0.74f, 2), Triple(c, 0.86f, 3))
    for ((col, base, k) in waves) {
        val amp = h * 0.07f
        val path = Path()
        path.moveTo(0f, h)
        val step = w / 48f
        var x = 0f
        while (x <= w + step) {
            val y = h * base + amp * sin((x / w * 2.2f + p * k) * TAU) + amp * 0.5f * sin((x / w * 5f - p * (k + 1)) * TAU)
            path.lineTo(x, y)
            x += step
        }
        path.lineTo(w, h)
        path.close()
        drawPath(path, Brush.verticalGradient(listOf(col.copy(alpha = 0.30f), col.copy(alpha = 0f)), startY = h * (base - 0.1f), endY = h))
    }
}

private val TRACES: List<List<Pair<Float, Float>>> = listOf(
    listOf(0f to .18f, .12f to .18f, .17f to .28f, .40f to .28f, .46f to .20f, .50f to .20f),
    listOf(0f to .52f, .10f to .52f, .15f to .60f, .38f to .60f),
    listOf(0f to .82f, .20f to .82f, .26f to .74f, .46f to .74f, .52f to .82f, .60f to .82f),
    listOf(1f to .12f, .90f to .12f, .86f to .20f, .70f to .20f),
    listOf(1f to .88f, .88f to .88f, .84f to .80f, .72f to .80f),
    listOf(.30f to 1f, .30f to .92f, .34f to .88f, .34f to .78f),
)

private fun pointAlong(pts: List<Offset>, t: Float): Offset {
    var total = 0f
    for (i in 1 until pts.size) total += (pts[i] - pts[i - 1]).getDistance()
    var left = t * total
    for (i in 1 until pts.size) {
        val seg = (pts[i] - pts[i - 1]).getDistance()
        if (left <= seg && seg > 0f) {
            val f = left / seg
            return Offset(pts[i - 1].x + (pts[i].x - pts[i - 1].x) * f, pts[i - 1].y + (pts[i].y - pts[i - 1].y) * f)
        }
        left -= seg
    }
    return pts.last()
}

private fun DrawScope.circuit(p: Float, a: Color, b: Color) {
    val w = size.width
    val h = size.height
    val line = 1.5.dp.toPx()
    TRACES.forEachIndexed { i, tr ->
        val pts = tr.map { Offset(it.first * w, it.second * h) }
        val path = Path()
        path.moveTo(pts[0].x, pts[0].y)
        for (k in 1 until pts.size) path.lineTo(pts[k].x, pts[k].y)
        drawPath(path, a.copy(alpha = 0.28f), style = Stroke(line, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(a.copy(alpha = 0.65f), 3.dp.toPx(), pts.last(), style = Stroke(line))
        val t = (p * (1 + i % 2) + i * 0.17f) % 1f
        val pos = pointAlong(pts, t)
        val glow = 10.dp.toPx()
        drawCircle(Brush.radialGradient(listOf(b.copy(alpha = 0.9f), Color.Transparent), pos, glow), glow, pos)
        drawCircle(Color.White.copy(alpha = 0.9f), 1.8.dp.toPx(), pos)
    }
}

private fun DrawScope.neonGrid(p: Float, a: Color, b: Color) {
    val w = size.width
    val h = size.height
    val horizon = h * 0.42f
    val line = 1.dp.toPx()
    val glow = 26.dp.toPx()
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, b.copy(alpha = 0.2f), Color.Transparent), startY = horizon - glow, endY = horizon + glow),
        topLeft = Offset(0f, horizon - glow), size = Size(w, glow * 2),
    )
    // Stars above the horizon.
    for (i in 0 until 16) {
        val x = ((i * 37) % 100) / 100f * w
        val y = ((i * 53) % 100) / 100f * horizon * 0.9f
        val tw = 0.5f + 0.5f * sin(p * TAU * (1 + i % 2) + i)
        drawCircle(a.copy(alpha = 0.15f + 0.5f * tw), 1.2.dp.toPx(), Offset(x, y))
    }
    // Lines that run toward the viewer.
    val n = 9
    for (i in 0 until n) {
        val f = (i + p) / n
        val y = horizon + (h - horizon) * f * f
        drawLine(a.copy(alpha = 0.08f + 0.35f * f), Offset(0f, y), Offset(w, y), line)
    }
    // Lines that meet at the vanishing point.
    val vx = w * 0.5f
    for (k in -10..10) {
        drawLine(a.copy(alpha = 0.2f), Offset(vx + k * w * 0.03f, horizon), Offset(vx + k * w * 0.16f, h), line)
    }
}
