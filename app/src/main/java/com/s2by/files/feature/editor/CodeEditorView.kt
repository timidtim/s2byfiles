package com.s2by.files.feature.editor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Typeface
import android.os.SystemClock
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.s2by.files.core.util.PerfLog
import io.github.rosemoe.sora.widget.CodeEditor
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

const val CODE_EDITOR_TAG = "strata-code-editor"

/**
 * The editor scrolls while the finger drags but stops dead when it lifts. This keeps it going: on lift it replays the
 * rest of the swipe as a drag that slows down, and a faster swipe is boosted so it travels further.
 */
private class FlingCodeEditor(context: Context) : CodeEditor(context) {
    private val config = ViewConfiguration.get(context)
    private var tracker: VelocityTracker? = null
    private var startX = 0f
    private var startY = 0f
    private var startTime = 0L
    private var running: Runnable? = null
    private var fakeDownTime = 0L
    private var fakeX = 0f
    private var fakeY = 0f
    private var moves = 0
    private var frames = 0

    private fun log(msg: String) {
        if (PerfLog.detailed) PerfLog.i("editor", msg)
    }

    init {
        log("editor view created")
    }

    /** Times every draw of the editor, so a slow screen shows up as a number. */
    override fun draw(canvas: Canvas) {
        val t = SystemClock.elapsedRealtime()
        super.draw(canvas)
        val ms = SystemClock.elapsedRealtime() - t
        PerfLog.stat("editorDraw", ms)
        if (ms >= 25) log("slow draw ${ms}ms")
    }

    private fun feed(action: Int, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val ev = MotionEvent.obtain(fakeDownTime, now, action, x, y, 0)
        super.onTouchEvent(ev)
        ev.recycle()
    }

    private fun stopFling(cancel: Boolean) {
        val r = running ?: return
        removeCallbacks(r)
        running = null
        if (cancel) feed(MotionEvent.ACTION_CANCEL, fakeX, fakeY)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                stopFling(cancel = true)
                tracker?.recycle()
                tracker = VelocityTracker.obtain()
                startX = event.x
                startY = event.y
                startTime = event.eventTime
                moves = 0
                log("touch down x=${event.x.toInt()} y=${event.y.toInt()}")
            }
            MotionEvent.ACTION_MOVE -> moves++
            MotionEvent.ACTION_CANCEL -> {
                log("touch CANCEL after $moves moves, ${event.eventTime - startTime}ms (something took the gesture away)")
                tracker?.recycle()
                tracker = null
            }
        }
        tracker?.addMovement(event)
        val handled = super.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            val t = tracker
            tracker = null
            if (t != null) {
                t.computeCurrentVelocity(1000, config.scaledMaximumFlingVelocity.toFloat())
                val vx = t.xVelocity
                val vy = t.yVelocity
                t.recycle()
                val slop = config.scaledTouchSlop
                val moved = abs(event.y - startY)
                val quick = event.eventTime - startTime < 700
                val vertical = abs(vy) > abs(vx) * 1.5f
                val fast = abs(vy) > config.scaledMinimumFlingVelocity * 3
                val go = quick && vertical && moved > slop * 3 && fast
                log(
                    "touch up moves=$moves moved=${moved.toInt()}px time=${event.eventTime - startTime}ms vy=${vy.toInt()} vx=${vx.toInt()} " +
                        if (go) "-> fling" else "-> no fling (quick=$quick vertical=$vertical far=${moved > slop * 3} fast=$fast)",
                )
                if (go) startFling(event.x, event.y, vy)
            }
        }
        return handled
    }

    private fun startFling(x: Float, y: Float, vy: Float) {
        val slop = config.scaledTouchSlop
        val sign = if (vy > 0) 1f else -1f
        var speed = abs(vy) * (1f + min(abs(vy) / 6000f, 1.5f))
        fakeDownTime = SystemClock.uptimeMillis()
        fakeX = x
        fakeY = y
        frames = 0
        log("fling start speed=${speed.toInt()}")
        feed(MotionEvent.ACTION_DOWN, fakeX, fakeY)
        fakeY += sign * slop * 2f
        feed(MotionEvent.ACTION_MOVE, fakeX, fakeY)
        var last = SystemClock.uptimeMillis()
        val step = object : Runnable {
            override fun run() {
                val now = SystemClock.uptimeMillis()
                val dt = ((now - last) / 1000f).coerceIn(0.004f, 0.05f)
                last = now
                fakeY += sign * speed * dt
                speed *= exp(-3.2f * dt)
                feed(MotionEvent.ACTION_MOVE, fakeX, fakeY)
                frames++
                if (speed < 40f) {
                    log("fling end after $frames frames, ${(fakeY - y).toInt()}px")
                    running = null
                    feed(MotionEvent.ACTION_UP, fakeX, fakeY)
                } else {
                    postOnAnimation(this)
                }
            }
        }
        running = step
        postOnAnimation(step)
    }

    override fun onDetachedFromWindow() {
        stopFling(cancel = false)
        super.onDetachedFromWindow()
    }
}

@Composable
fun CodeEditorView(controller: EditorController, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { context ->
            FlingCodeEditor(context).apply {
                tag = CODE_EDITOR_TAG
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                textDirection = View.TEXT_DIRECTION_LTR
                typefaceText = Typeface.MONOSPACE
                typefaceLineNumber = Typeface.MONOSPACE
                isHighlightCurrentLine = true
                isCursorAnimationEnabled = true
                setScalable(true)
                props.stickyScroll = true
                props.symbolPairAutoCompletion = true
                props.autoIndent = true
                props.highlightMatchingDelimiters = true
                controller.attach(this)
            }
        },
        modifier = modifier,
        onRelease = { view ->
            controller.detach()
            view.release()
        },
    )
}
