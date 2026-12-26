package com.s2by.files.feature.explorer.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.s2by.files.R
import com.s2by.files.feature.explorer.ClipboardState
import com.s2by.files.ui.Icon
import com.s2by.files.ui.asPath
import com.s2by.files.ui.isolated

/** Lists what is on the clipboard so single items can be dropped from it before pasting. */
@Composable
fun ClipboardDialog(clip: ClipboardState, onRemove: (String) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit) {
    com.s2by.files.ui.expressive.ExpressiveDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.explorer_clip_title, clip.items.size),
        icon = Icons.Rounded.ContentPaste,
        text = {
            Column {
                Text(
                    stringResource(if (clip.move) R.string.explorer_clip_will_move else R.string.explorer_clip_will_copy),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                LazyColumn(Modifier.heightIn(max = 360.dp).padding(top = 8.dp)) {
                    items(clip.items, key = { it.path }) { item ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(isolated(item.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    item.parentPath ?: item.path,
                                    style = MaterialTheme.typography.bodySmall.asPath(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { onRemove(item.path) }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_remove))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) } },
        dismissButton = { TextButton(onClick = onClear) { Text(stringResource(R.string.explorer_clear_clipboard)) } },
    )
}
