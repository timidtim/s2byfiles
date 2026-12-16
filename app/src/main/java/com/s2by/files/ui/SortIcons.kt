package com.s2by.files.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.s2by.files.core.model.SortBy

/**
 * Line icons for the sort button, one per sort and direction.
 * Name: the stock A-Z icon, or a drawn Z-A. Size: three bars growing or shrinking. Date and type: a symbol with an arrow,
 * pointing up when the newest comes first and down when the oldest does.
 */
private val cache = HashMap<Pair<SortBy, Boolean>, ImageVector>()

fun sortIcon(by: SortBy, descending: Boolean): ImageVector =
    if (by == SortBy.NAME && !descending) Icons.Rounded.SortByAlpha else cache.getOrPut(by to descending) { build(by, descending) }

private fun build(by: SortBy, desc: Boolean): ImageVector {
    val b = ImageVector.Builder("sort_${by.name.lowercase()}_${if (desc) "desc" else "asc"}", 24.dp, 24.dp, 24f, 24f)
    fun line(width: Float = 2f, body: PathBuilder.() -> Unit) {
        b.path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = body,
        )
    }
    fun arrow() = line {
        moveTo(20f, 6f); lineTo(20f, 18f)
        if (desc) {
            moveTo(17.5f, 8.5f); lineTo(20f, 6f); lineTo(22.5f, 8.5f)
        } else {
            moveTo(17.5f, 15.5f); lineTo(20f, 18f); lineTo(22.5f, 15.5f)
        }
    }
    when (by) {
        SortBy.NAME -> {
            // A-Z uses the stock Material icon (see sortIcon). Z-A has no stock icon, so it is drawn here: Z then A, side by side.
            line(2.3f) {
                moveTo(2.5f, 6.5f); lineTo(10.5f, 6.5f); lineTo(2.5f, 17.5f); lineTo(10.5f, 17.5f)
                moveTo(13f, 17.5f); lineTo(17f, 6.5f); lineTo(21f, 17.5f)
                moveTo(14.5f, 13.6f); lineTo(19.5f, 13.6f)
            }
        }
        SortBy.SIZE -> {
            val lengths = if (desc) floatArrayOf(16f, 11f, 6f) else floatArrayOf(6f, 11f, 16f)
            line(2.6f) {
                for (i in 0..2) {
                    val y = 6f + 6f * i
                    moveTo(4f, y); lineTo(4f + lengths[i], y)
                }
            }
        }
        SortBy.DATE -> {
            line {
                moveTo(16f, 12f)
                arcTo(7f, 7f, 0f, true, true, 2f, 12f)
                arcTo(7f, 7f, 0f, true, true, 16f, 12f)
                close()
                moveTo(9f, 7.5f); lineTo(9f, 12f); lineTo(12f, 13.8f)
            }
            arrow()
        }
        SortBy.TYPE -> {
            line {
                moveTo(12f, 7f)
                arcTo(4f, 4f, 0f, true, true, 4f, 7f)
                arcTo(4f, 4f, 0f, true, true, 12f, 7f)
                close()
                moveTo(4f, 13f); lineTo(12f, 13f); lineTo(12f, 21f); lineTo(4f, 21f); close()
            }
            arrow()
        }
    }
    return b.build()
}
