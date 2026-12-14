package com.s2by.files.ui

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.s2by.files.ui.theme.LocalExtraColors

/** Which look the app's sliders and switches use. Chosen in Settings, Appearance. */
object ControlStyle {
    val SLIDERS = listOf("Pill", "Line", "Handle", "Ticks")
    val SWITCHES = listOf("Material", "Flat", "Square", "Outline")

    var slider by mutableIntStateOf(0)
        private set
    var switch by mutableIntStateOf(0)
        private set

    fun load(context: Context) {
        val p = context.getSharedPreferences("controls", Context.MODE_PRIVATE)
        slider = p.getInt("slider", 0).coerceIn(0, SLIDERS.size - 1)
        switch = p.getInt("switch", 0).coerceIn(0, SWITCHES.size - 1)
    }

    fun setSlider(context: Context, v: Int) {
        slider = v
        context.getSharedPreferences("controls", Context.MODE_PRIVATE).edit().putInt("slider", v).apply()
    }

    fun setSwitch(context: Context, v: Int) {
        switch = v
        context.getSharedPreferences("controls", Context.MODE_PRIVATE).edit().putInt("switch", v).apply()
    }
}

/** The app's switch, drawn in the style picked in Settings. Pass a null [onCheckedChange] for a display-only switch. */
@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: Boolean = false,
) {
    val ex = LocalExtraColors.current
    val cs = MaterialTheme.colorScheme
    val style = ControlStyle.switch
    if (style == 0) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = ex.switchOn, uncheckedTrackColor = ex.switchOff),
            thumbContent = if (icon && checked) {
                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
            } else {
                null
            },
        )
        return
    }
    val on = ex.switchOn.takeOrElse { cs.primary }
    val off = ex.switchOff.takeOrElse { cs.surfaceContainerHighest }
    val t by animateFloatAsState(if (checked) 1f else 0f, label = "switch")
    val click = if (onCheckedChange != null && enabled) {
        Modifier.clickable(role = Role.Switch, interactionSource = remember { MutableInteractionSource() }, indication = null) { onCheckedChange(!checked) }
    } else {
        Modifier
    }
    val base = modifier.alpha(if (enabled) 1f else 0.4f)
    when (style) {
        1 -> {
            // Flat: a plain pill with a round knob, no outline.
            val w = 46.dp
            val h = 26.dp
            val knob = 20.dp
            Box(base.width(w).height(h).clip(CircleShape).background(lerp(off, on, t)).then(click), contentAlignment = Alignment.CenterStart) {
                Box(Modifier.offset(x = 3.dp + (w - knob - 6.dp) * t).size(knob).clip(CircleShape).background(if (checked) cs.onPrimary else cs.onSurfaceVariant))
            }
        }
        2 -> {
            // Square: rounded rectangle track and knob.
            val w = 48.dp
            val h = 28.dp
            val knob = 20.dp
            Box(base.width(w).height(h).clip(RoundedCornerShape(8.dp)).background(lerp(off, on, t)).then(click), contentAlignment = Alignment.CenterStart) {
                Box(Modifier.offset(x = 4.dp + (w - knob - 8.dp) * t).size(knob).clip(RoundedCornerShape(5.dp)).background(if (checked) cs.onPrimary else cs.onSurfaceVariant))
            }
        }
        else -> {
            // Outline: only a border, with a dot that fills with colour when on.
            val w = 48.dp
            val h = 28.dp
            val line = lerp(cs.outline, on, t)
            Box(base.width(w).height(h).clip(CircleShape).border(2.dp, line, CircleShape).then(click), contentAlignment = Alignment.CenterStart) {
                val dot = 12.dp + 6.dp * t
                Box(Modifier.offset(x = 6.dp + 18.dp * t).size(dot).clip(CircleShape).background(line))
            }
        }
    }
}
