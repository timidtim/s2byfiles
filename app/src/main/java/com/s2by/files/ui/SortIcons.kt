package com.s2by.files.ui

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
 * Name: A-Z or Z-A. Size: three bars growing or shrinking. Date and type: a symbol with an arrow,
 * pointing up when the newest comes first and down when the oldest does.
 */
private val cache = HashMap<Pair<SortBy, Boolean>, ImageVector>()

fun sortIcon(by: SortBy, descending: Boolean): ImageVector =
    cache.getOrPut(by to descending) { build(by, descending) }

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
            val a = if (desc) 10f else 0f
            val z = if (desc) -11f else 0f
            line {
                moveTo(7f, 11f + a); lineTo(12f, 3f + a); lineTo(17f, 11f + a)
                moveTo(8.8f, 8.2f + a); lineTo(15.2f, 8.2f + a)
            }
            line {
                moveTo(7f, 14f + z); lineTo(17f, 14f + z); lineTo(7f, 21f + z); lineTo(17f, 21f + z)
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
