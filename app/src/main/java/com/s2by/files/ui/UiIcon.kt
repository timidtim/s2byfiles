package com.s2by.files.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * The app's Icon. It draws exactly like the Material one, unless the person gave that icon its own look in Settings, Icons:
 * then its colour wins, and a background colour or shape puts it on a badge. Every screen uses this one, so a restyled icon
 * changes everywhere at once.
 */
@Composable
fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val style = IconStyles.styles[imageVector.name]
    if (style == null) {
        androidx.compose.material3.Icon(imageVector, contentDescription, modifier, tint)
        return
    }
    val fg = if (style.fg != 0) Color(style.fg) else tint
    if (style.bg == 0) {
        androidx.compose.material3.Icon(imageVector, contentDescription, modifier, fg)
        return
    }
    val shape = if (style.shape >= 0) iconShape(style.shape) else CircleShape
    Box(modifier.clip(shape).background(Color(style.bg)).padding(4.dp), contentAlignment = Alignment.Center) {
        androidx.compose.material3.Icon(imageVector, contentDescription, Modifier, fg)
    }
}

@Composable
fun Icon(
    bitmap: ImageBitmap,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) = androidx.compose.material3.Icon(bitmap, contentDescription, modifier, tint)

@Composable
fun Icon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) = androidx.compose.material3.Icon(painter, contentDescription, modifier, tint)
