package com.s2by.files.feature.explorer.components

import androidx.compose.foundation.clickable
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
import com.s2by.files.core.model.FileItem
import com.s2by.files.feature.explorer.ClipboardState
import com.s2by.files.ui.Icon
import com.s2by.files.ui.asPath
import com.s2by.files.ui.isolated
import java.io.File

/** The basket: tap an item to paste only it, drop single items, or paste everything. */
@Composable
fun ClipboardDialog(
    clip: ClipboardState,
    destination: String,
    onPasteItem: (FileItem) -> Unit,
    onPasteAll: () -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    com.s2by.files.ui.expressive.ExpressiveDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.explorer_clip_title, clip.items.size),
        icon = Icons.Rounded.ContentPaste,
        text = {
            Column {
                Text(
                    stringResource(R.string.explorer_clip_into, File(destination).name.ifEmpty { destination }),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                LazyColumn(Modifier.heightIn(max = 360.dp).padding(top = 8.dp)) {
                    items(clip.items, key = { it.path }) { item ->
                        Row(Modifier.fillMaxWidth().clickable { onPasteItem(item) }, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                                Text(isolated(item.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    item.parentPath ?: item.path,
                                    style = MaterialTheme.typography.bodySmall.asPath(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                stringResource(if (clip.isCut(item)) R.string.explorer_clip_cut_tag else R.string.explorer_clip_copy_tag),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                            IconButton(onClick = { onRemove(item.path) }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_remove))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onPasteAll) { Text(stringResource(R.string.explorer_clip_paste_all)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
