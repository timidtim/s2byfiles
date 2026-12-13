package com.s2by.files.feature.explorer.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class TabChip(val id: Int, val title: String, val active: Boolean)

@Composable
fun TabStrip(
    tabs: List<TabChip>,
    onSelect: (Int) -> Unit,
    onClose: (Int) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
              key(tab.id) {
                val requester = remember { BringIntoViewRequester() }
                LaunchedEffect(tab.active) { if (tab.active) requester.bringIntoView() }
                val container by animateColorAsState(if (tab.active) colors.secondaryContainer else colors.surfaceContainerHigh, label = "tabContainer")
                val content by animateColorAsState(if (tab.active) colors.onSecondaryContainer else colors.onSurfaceVariant, label = "tabContent")
                Row(
                    Modifier
                        .bringIntoViewRequester(requester)
                        .clip(RoundedCornerShape(50))
                        .background(container)
                        .clickable { onSelect(tab.id) }
                        .padding(start = 12.dp, end = if (tabs.size > 1) 6.dp else 12.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        tab.title,
                        color = content,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 140.dp),
                    )
                    if (tabs.size > 1) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Close tab",
                            tint = content,
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .clickable { onClose(tab.id) }
                                .padding(2.dp),
                        )
                    }
                }
              }
            }
        }
        IconButton(onClick = onNew) { Icon(Icons.Rounded.Add, contentDescription = "New tab") }
    }
}
