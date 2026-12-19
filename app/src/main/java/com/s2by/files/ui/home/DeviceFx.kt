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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Styles of the animated background on the device and storage card. 0 is off. */
val DEVICE_FX_NAMES = listOf("Off", "HUD", "Aurora", "Circuit", "Grid", "Starfield", "Matrix", "Radar", "Ripples", "Fireflies", "Equalizer", "Plasma", "Helix")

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
        5 -> starfield(p, a, b, c)
        6 -> matrixRain(p, a, b)
        7 -> radar(p, a, b)
        8 -> ripples(p, a, b)
        9 -> fireflies(p, a, b, c)
        10 -> equalizer(p, a, b)
        11 -> plasma(p, a, b, c)
        12 -> helix(p, a, b)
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

/** A repeatable pseudo-random number in 0..1 for a given index. */
private fun rnd(i: Int): Float {
    val x = sin(i * 12.9898f + 78.233f) * 43758.547f
    return x - floor(x)
}

/** Flying through space: stars stream out of the middle and streak as they pass. */
private fun DrawScope.starfield(p: Float, a: Color, b: Color, c: Color) {
    val w = size.width
    val h = size.height
    val center = Offset(w / 2f, h / 2f)
    val maxR = hypot(w, h) / 2f
    for (i in 0 until 70) {
        val ang = rnd(i) * TAU
        val f = (p * (1 + i % 3) + rnd(i + 100)) % 1f
        val dir = Offset(cos(ang), sin(ang))
        val r = f * f * maxR
        val pos = center + dir * r
        val tail = pos - dir * (f * 18.dp.toPx())
        val col = when (i % 3) { 0 -> Color.White; 1 -> a; else -> b }
        drawLine(col.copy(alpha = (f * 1.2f).coerceAtMost(0.85f)), tail, pos, (0.6f + f * 1.6f).dp.toPx(), StrokeCap.Round)
    }
    drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.12f), Color.Transparent), center, maxR * 0.4f), maxR * 0.4f, center)
}

/** Digital rain: columns of glowing blocks falling at different speeds. */
private fun DrawScope.matrixRain(p: Float, a: Color, b: Color) {
    val w = size.width
    val h = size.height
    val gap = 13.dp.toPx()
    val cols = (w / gap).toInt()
    val bw = 4.dp.toPx()
    val bh = 7.dp.toPx()
    for (i in 0 until cols) {
        val k = 1 + i % 3
        val trail = 70.dp.toPx() + rnd(i) * 60.dp.toPx()
        val head = ((p * k + rnd(i + 50)) % 1f) * (h + trail)
        val x = i * gap + gap / 2f - bw / 2f
        for (j in 0 until 8) {
            val y = head - j * 9.dp.toPx()
            if (y < -bh || y > h) continue
            val alpha = (1f - j / 8f) * 0.55f
            val flicker = 0.7f + 0.3f * sin(p * TAU * 6f + i * 1.3f + j)
            drawRect((if (j == 0) b else a).copy(alpha = if (j == 0) 0.9f else alpha * flicker), Offset(x, y), Size(bw, bh))
        }
    }
}

/** A radar: a sweeping beam over rings, and blips that light up when it passes and fade after. */
private fun DrawScope.radar(p: Float, a: Color, b: Color) {
    val w = size.width
    val h = size.height
    val center = Offset(w * 0.74f, h * 0.46f)
    val radius = minOf(w * 0.24f, h * 0.42f)
    val line = 1.dp.toPx()
    for (i in 1..3) drawCircle(a.copy(alpha = 0.22f), radius * i / 3f, center, style = Stroke(line))
    drawLine(a.copy(alpha = 0.2f), Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), line)
    drawLine(a.copy(alpha = 0.2f), Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), line)
    val sweep = p * 360f
    rotate(sweep, center) {
        for (s in 0 until 24) {
            drawArc(
                a.copy(alpha = 0.26f * (1f - s / 24f)), -s * 3f, 3.4f, true,
                Offset(center.x - radius, center.y - radius), Size(radius * 2, radius * 2),
            )
        }
        drawLine(b.copy(alpha = 0.9f), center, Offset(center.x + radius, center.y), 1.6.dp.toPx(), StrokeCap.Round)
    }
    for (i in 0 until 6) {
        val ang = rnd(i + 7) * 360f
        val dist = (0.25f + 0.7f * rnd(i + 21)) * radius
        val delta = ((sweep - ang) % 360f + 360f) % 360f
        val alpha = (1f - delta / 360f).let { it * it }
        val rad = ang / 360f * TAU
        val pos = Offset(center.x + cos(rad) * dist, center.y + sin(rad) * dist)
        drawCircle(b.copy(alpha = 0.9f * alpha), (2f + 3f * alpha).dp.toPx(), pos)
    }
}

/** Sonar: rings spreading out from two points and fading away. */
private fun DrawScope.ripples(p: Float, a: Color, b: Color) {
    val w = size.width
    val h = size.height
    val sources = listOf(Offset(w * 0.74f, h * 0.46f) to a, Offset(w * 0.18f, h * 0.82f) to b)
    val maxR = hypot(w, h) * 0.55f
    sources.forEachIndexed { s, (pos, col) ->
        for (i in 0 until 4) {
            val f = (p + i / 4f + s * 0.37f) % 1f
            drawCircle(col.copy(alpha = (1f - f) * 0.4f), f * maxR, pos, style = Stroke((2.2f - f * 1.4f).dp.toPx()))
        }
        drawCircle(col.copy(alpha = 0.6f), 3.dp.toPx(), pos)
    }
}

/** Glowing specks drifting about and twinkling. */
private fun DrawScope.fireflies(p: Float, a: Color, b: Color, c: Color) {
    val w = size.width
    val h = size.height
    for (i in 0 until 30) {
        val x = rnd(i) * w + sin(p * TAU * (1 + i % 3) + i) * 22.dp.toPx()
        val y = rnd(i + 40) * h + cos(p * TAU * (1 + (i + 1) % 3) + i * 2f) * 16.dp.toPx()
        val tw = 0.5f + 0.5f * sin(p * TAU * (2 + i % 3) + i * 1.7f)
        val col = when (i % 3) { 0 -> a; 1 -> b; else -> c }
        val glow = (5f + 5f * tw).dp.toPx()
        val pos = Offset(x, y)
        drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.55f * tw + 0.1f), Color.Transparent), pos, glow), glow, pos)
        drawCircle(Color.White.copy(alpha = 0.25f + 0.6f * tw), 1.3.dp.toPx(), pos)
    }
}

/** Bars bouncing along the bottom edge like a sound meter. */
private fun DrawScope.equalizer(p: Float, a: Color, b: Color) {
    val w = size.width
    val h = size.height
    val bw = 5.dp.toPx()
    val gap = 3.dp.toPx()
    val n = (w / (bw + gap)).toInt()
    val corner = CornerRadius(2.dp.toPx())
    for (i in 0 until n) {
        val v = (0.5f + 0.5f * sin(p * TAU * (1 + i % 3) + i * 0.6f)) * (0.6f + 0.4f * sin(p * TAU * 2f + i * 0.3f))
        val bh = h * 0.38f * (0.12f + 0.88f * v.coerceIn(0f, 1f))
        val x = i * (bw + gap) + gap / 2f
        drawRoundRect(lerp(a, b, i / n.toFloat()).copy(alpha = 0.32f), Offset(x, h - bh), Size(bw, bh), corner)
        drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(x, h - bh), Size(bw, 2.dp.toPx()), corner)
    }
}

/** Slow lava-lamp colour clouds. */
private fun DrawScope.plasma(p: Float, a: Color, b: Color, c: Color) {
    val w = size.width
    val h = size.height
    val cols = listOf(a, b, c, a)
    for (i in 0 until 4) {
        val k = 1 + i % 2
        val pos = Offset(
            w * (0.5f + 0.38f * sin(p * TAU * k + i * 1.7f)),
            h * (0.5f + 0.4f * cos(p * TAU * (3 - k) + i * 2.3f)),
        )
        val r = w * (0.34f + 0.06f * sin(p * TAU * 2f + i))
        drawCircle(Brush.radialGradient(listOf(cols[i].copy(alpha = 0.30f), Color.Transparent), pos, r), r, pos)
    }
}

/** A double helix turning slowly along the bottom of the card. */
private fun DrawScope.helix(p: Float, a: Color, b: Color) {
    val w = size.width
    val h = size.height
    val base = h - 30.dp.toPx()
    val amp = 14.dp.toPx()
    val step = 9.dp.toPx()
    var x = 8.dp.toPx()
    var i = 0
    while (x < w - 8.dp.toPx()) {
        val ph = x / w * 3f * TAU - p * TAU * 2f
        val y1 = base + amp * sin(ph)
        val y2 = base - amp * sin(ph)
        val depth = cos(ph)
        drawLine(Color.White.copy(alpha = 0.10f + 0.08f * (1f - kotlin.math.abs(depth))), Offset(x, y1), Offset(x, y2), 1.dp.toPx())
        drawCircle(a.copy(alpha = 0.45f + 0.4f * depth.coerceAtLeast(0f)), (2f + 1.6f * depth.coerceAtLeast(0f)).dp.toPx(), Offset(x, y1))
        drawCircle(b.copy(alpha = 0.45f + 0.4f * (-depth).coerceAtLeast(0f)), (2f + 1.6f * (-depth).coerceAtLeast(0f)).dp.toPx(), Offset(x, y2))
        x += step
        i++
    }
}
