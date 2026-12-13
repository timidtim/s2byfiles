package com.s2by.files.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** How far from the screen edge a swipe has to start to open the drawer. The rest of the screen is for switching tabs. */
val DRAWER_EDGE: Dp = 32.dp

/**
 * Lets only swipes that start at the screen edge reach the drawer. Put it on the content inside the drawer:
 * horizontal drags that start elsewhere are consumed here, so the drawer never sees them.
 */
@Composable
fun Modifier.drawerEdgeOnly(edge: Dp = DRAWER_EDGE): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return pointerInput(edge, rtl) {
        val edgePx = edge.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val atEdge = if (rtl) down.position.x > size.width - edgePx else down.position.x < edgePx
            if (atEdge) return@awaitEachGesture
            val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
            if (drag != null) horizontalDrag(drag.id) { it.consume() }
        }
    }
}

/** A horizontal swipe that does not start at the drawer edge. [forward] is true for a swipe towards the start of the screen. */
@Composable
fun Modifier.sideSwipe(edge: Dp = DRAWER_EDGE, onSwipe: (forward: Boolean) -> Unit): Modifier {
    val swipe by rememberUpdatedState(onSwipe)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    return pointerInput(edge, rtl) {
        val edgePx = edge.toPx()
        val threshold = 56.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val atEdge = if (rtl) down.position.x > size.width - edgePx else down.position.x < edgePx
            if (atEdge) return@awaitEachGesture
            var dx = 0f
            var dy = 0f
            val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                change.consume()
                dx += over
            } ?: return@awaitEachGesture
            horizontalDrag(drag.id) { change ->
                val delta = change.position - change.previousPosition
                dx += delta.x
                dy += delta.y
                change.consume()
            }
            if (abs(dx) > threshold && abs(dx) > 1.5f * abs(dy)) swipe((dx < 0) != rtl)
        }
    }
}
