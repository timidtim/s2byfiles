package com.s2by.files.ui.expressive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay

private const val FOLDER_W = 0.69f
private const val FOLDER_H = 0.57f
private const val FOLDER_DROP = 0.06f
private const val LID_SQUASH = 0.2f

// Same proportions as the folder icons in the lists (FolderCanvas in FolderIcon.kt).
private const val ROUND = 0.114f

private fun DrawScope.folderRect(): Rect {
    val u = size.minDimension
    val w = FOLDER_W * u
    val h = FOLDER_H * u
    val left = (size.width - w) / 2f
    val top = size.height / 2f + FOLDER_DROP * u - h / 2f
    return Rect(left, top, left + w, top + h)
}

private fun DrawScope.drawFolderBack(deep: Color, open: Float) {
    val r = folderRect()
    val w = r.width
    val h = r.height
    val round = CornerRadius(ROUND * w)
    drawRoundRect(deep, Offset(r.left, r.top), Size(0.4545f * w, 0.351f * h), round)
    drawRoundRect(deep, Offset(r.left, r.top + 0.135f * h), Size(w, 0.82f * h), round)
    if (open > 0f) {
        // The inside of the folder, only visible once the lid is lifted.
        val inner = lerp(deep, Color.Black, 0.25f).copy(alpha = open)
        drawRoundRect(inner, Offset(r.left + 0.04f * w, r.top + 0.18f * h), Size(0.92f * w, 0.7f * h), CornerRadius(0.06f * w))
    }
}

private fun DrawScope.drawFolderFront(light: Color, open: Float) {
    val r = folderRect()
    val w = r.width
    val h = r.height
    val top = r.top + 0.351f * h
    val shape = Path().apply { addRoundRect(RoundRect(r.left, top, r.right, r.bottom, CornerRadius(ROUND * w))) }
    withTransform({ scale(1f, 1f - LID_SQUASH * open, Offset(r.center.x, r.bottom)) }) {
        drawPath(shape, light)
    }
}

/** An empty folder: the lid pops open a little, flies come out, the lid closes again. Nothing sits inside it. */
@Composable
internal fun EmptyFolderArt(colors: ToneColors, bob: Modifier, moving: Boolean, size: Dp) {
    val open = remember { Animatable(0f) }
    val flies = remember { FolderFlies() }
    val ink = MaterialTheme.colorScheme.onSurface
    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        flies.animate()
    }
    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        while (true) {
            delay(700)
            open.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
            flies.spawning = true
            delay(2800)
            flies.spawning = false
            delay(600)
            open.animateTo(0f, tween(320))
            delay(2200)
        }
    }
    val fill = Modifier.fillMaxSize(0.86f)
    Canvas(bob.then(fill)) { drawFolderBack(colors.deep, open.value) }
    Canvas(Modifier.requiredSize(size * 2f)) { flies.draw(this, behind = true, unit = this.size.minDimension / 2f * 0.86f, ink = ink) }
    Canvas(bob.then(fill)) { drawFolderFront(colors.light, open.value) }
    Canvas(Modifier.requiredSize(size * 2f)) { flies.draw(this, behind = false, unit = this.size.minDimension / 2f * 0.86f, ink = ink) }
}
