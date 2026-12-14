package com.s2by.files.ui

import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.s2by.files.ui.theme.LocalExtraColors
import kotlin.math.roundToInt

/**
 * The app's slider: a thick rounded bar that fills as you drag, with a small grip near the end of the fill.
 * Touch and drag anywhere on it. Uses the "Sliders" colour from the colour settings.
 */
@Composable
fun AppSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val extra = LocalExtraColors.current.slider
    val fill = if (extra == Color.Unspecified) MaterialTheme.colorScheme.primary else extra
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val density = LocalDensity.current
    val height = 32.dp
    var widthPx by remember { mutableIntStateOf(0) }
    val change by rememberUpdatedState(onValueChange)
    val finished by rememberUpdatedState(onValueChangeFinished)
    val range by rememberUpdatedState(valueRange)

    fun at(x: Float): Float {
        val frac = if (widthPx > 0) (x / widthPx).coerceIn(0f, 1f) else 0f
        val lo = range.start
        val hi = range.endInclusive
        var v = lo + frac * (hi - lo)
        if (steps > 0) {
            val step = (hi - lo) / (steps + 1)
            v = lo + ((v - lo) / step).roundToInt() * step
        }
        return v.coerceIn(lo, hi)
    }

    val span = valueRange.endInclusive - valueRange.start
    val fraction = if (span > 0f) ((value - valueRange.start) / span).coerceIn(0f, 1f) else 0f
    val style = ControlStyle.slider
    val wDp = with(density) { widthPx.toDp() }
    val boxHeight = when (style) {
        1 -> 28.dp
        2 -> 40.dp
        else -> height
    }
    val shapeMod = if (style == 0) Modifier.clip(CircleShape).background(track) else Modifier

    Box(
        modifier
            .fillMaxWidth()
            .height(boxHeight)
            .alpha(if (enabled) 1f else 0.4f)
            .then(shapeMod)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(onTap = { change(at(it.x)); finished?.invoke() })
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                    if (slop != null) {
                        change(at(slop.position.x))
                        horizontalDrag(slop.id) { drag ->
                            drag.consume()
                            change(at(drag.position.x))
                        }
                        finished?.invoke()
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        when (style) {
            1 -> {
                // Line: thin track, round knob.
                val knob = 22.dp
                val x = (wDp - knob) * fraction
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(track))
                Box(Modifier.width(x + knob / 2).height(4.dp).clip(CircleShape).background(fill))
                Box(Modifier.offset(x = x).size(knob).clip(CircleShape).background(fill))
            }
            2 -> {
                // Handle: the fill and the empty part are separate bars with a gap and a tall handle between them.
                val x = (wDp - 4.dp) * fraction
                Box(Modifier.width((x - 6.dp).coerceAtLeast(0.dp)).height(16.dp).clip(CircleShape).background(fill))
                Box(Modifier.offset(x = x + 10.dp).width((wDp - x - 10.dp).coerceAtLeast(0.dp)).height(16.dp).clip(CircleShape).background(track))
                Box(Modifier.offset(x = x).width(4.dp).height(36.dp).clip(CircleShape).background(fill))
            }
            3 -> {
                // Ticks: a thin track with tick marks and a rounded block knob.
                val knob = 14.dp
                val x = (wDp - knob) * fraction
                Row(Modifier.fillMaxWidth().padding(horizontal = knob / 2), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    repeat(11) { Box(Modifier.width(2.dp).height(if (it % 5 == 0) 16.dp else 9.dp).clip(CircleShape).background(track.copy(alpha = 0.3f))) }
                }
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(track))
                Box(Modifier.width(x + knob / 2).height(6.dp).clip(CircleShape).background(fill))
                Box(Modifier.offset(x = x).width(knob).height(28.dp).clip(RoundedCornerShape(6.dp)).background(fill))
            }
            else -> {
                val fillWidth = maxOf(height, wDp * fraction)
                Box(Modifier.fillMaxHeight().width(fillWidth).clip(CircleShape).background(fill))
                Box(
                    Modifier
                        .offset(x = fillWidth - 14.dp)
                        .width(4.dp)
                        .height(16.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)),
                )
            }
        }
    }
}
