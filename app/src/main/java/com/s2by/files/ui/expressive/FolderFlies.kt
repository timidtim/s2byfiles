package com.s2by.files.ui.expressive

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * A few tiny flies that crawl out of the open folder, buzz around and leave. Positions are in units of the folder picture's size,
 * measured from its centre, so the swarm does not care how big the picture is drawn.
 */
internal class FolderFlies {
    private class Fly(val life: Float, val vx: Float, val vy: Float, val size: Float, var x: Float, var y: Float, var angle: Float, val phase: Float) {
        var age = 0f
        var out = false
    }

    private val flies = ArrayList<Fly>()
    private val rng = Random(System.nanoTime())
    private var spawnIn = 0f

    /** New flies only appear while this is on, i.e. while the lid is open. */
    var spawning = false

    /** Bumped every frame; reading it while drawing is what makes the canvas redraw. */
    var tick by mutableLongStateOf(0L)
        private set

    suspend fun animate() {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                update(dt)
                tick = now
            }
        }
    }

    private fun range(a: Float, b: Float) = a + rng.nextFloat() * (b - a)

    private fun update(dt: Float) {
        spawnIn -= dt
        if (spawning && spawnIn <= 0f && flies.size < 6 && flies.count { !it.out } < 3) {
            flies += Fly(
                life = range(3.5f, 5f),
                vx = range(-0.03f, 0.03f),
                vy = -range(0.115f, 0.18f),
                size = range(0.8f, 1.2f) * 1.7f,
                x = range(-0.22f, 0.22f),
                y = 0.06f,
                angle = -HALF_PI,
                phase = range(0f, 6.28f),
            )
            spawnIn = 0.7f * range(0.8f, 1.3f)
        }
        val it = flies.iterator()
        while (it.hasNext()) {
            val f = it.next()
            f.age += dt
            if (!f.out) {
                // Still inside: only ever travel up through the mouth of the folder, never out of its sides or bottom.
                f.angle = -HALF_PI + sin(f.age * 6f + f.phase) * 0.6f
                f.x = (f.x + cos(f.angle) * SPEED * dt * 0.6f + f.vx * dt * 0.3f).coerceIn(-MOUTH, MOUTH)
                f.y += sin(f.angle) * SPEED * dt + f.vy * dt * 0.9f
                if (f.y < SLIT) f.out = true
            } else {
                f.angle += range(-9f, 9f) * dt
                f.x += cos(f.angle) * SPEED * dt + f.vx * dt * 0.3f
                f.y += sin(f.angle) * SPEED * dt + f.vy * dt * 0.9f
                // Outside they stay above the folder and never dive back over its front.
                if (f.y > SLIT) {
                    f.y = SLIT
                    f.angle = -HALF_PI + range(-0.8f, 0.8f)
                }
            }
            if (f.age >= f.life || f.y < -1.1f || f.x < -1.3f || f.x > 1.3f) it.remove()
        }
    }

    /** [behind]: draws the flies still inside the folder (call before the picture); otherwise the ones that came out (after it). */
    fun draw(scope: DrawScope, behind: Boolean, unit: Float, ink: Color) {
        tick
        with(scope) {
            for (f in flies) {
                if (f.out == behind) continue
                val u = f.age / f.life
                val fade = minOf(1f, f.age / 0.5f, (1f - u) * 3f).coerceIn(0f, 1f)
                if (fade <= 0f) continue
                val s = f.size * unit / 190f
                val at = Offset(center.x + f.x * unit, center.y + f.y * unit)
                val flutter = sin(f.age * 90f)
                rotate(Math.toDegrees(f.angle.toDouble()).toFloat(), at) {
                    for (side in intArrayOf(-1, 1)) {
                        val mid = Offset(at.x - s, at.y + side * 3.2f * s)
                        val ry = (1.5f + side * flutter * 0.7f) * s
                        rotate(side * 28.6f, mid) {
                            drawOval(ink.copy(alpha = 0.35f * fade), Offset(mid.x - 3.4f * s, mid.y - ry), Size(6.8f * s, 2f * ry))
                        }
                    }
                    drawOval(ink.copy(alpha = fade), Offset(at.x - 3.2f * s, at.y - 2.1f * s), Size(6.4f * s, 4.2f * s))
                    drawCircle(ink.copy(alpha = 0.6f * fade), 1.5f * s, Offset(at.x + 3f * s, at.y))
                }
            }
        }
    }

    private companion object {
        const val SPEED = 0.32f
        const val SLIT = -0.17f
        const val MOUTH = 0.3f
        const val HALF_PI = 1.5708f
    }
}
