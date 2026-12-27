package com.s2by.files.feature.explorer.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.s2by.files.R
import com.s2by.files.feature.explorer.PasteLine
import com.s2by.files.feature.explorer.PasteReport
import com.s2by.files.ui.asPath
import com.s2by.files.ui.isolated

/** What a paste did: every item, the folder it came from, and where it went. */
@Composable
fun PasteReportDialog(report: PasteReport, onUndo: (List<PasteLine>) -> Unit, onDismiss: () -> Unit) {
    val problems = report.failed.isNotEmpty()
    val copied = report.lines.count { !it.moved }
    val moved = report.lines.count { it.moved }
    val groups = report.lines.groupBy { it.fromDir }
    val undoButton: (@Composable () -> Unit)? = if (report.lines.any { it.created != null && !it.undone }) {
        ({ TextButton(onClick = { onUndo(report.lines) }) { Text(stringResource(R.string.explorer_undo_all)) } })
    } else {
        null
    }
    com.s2by.files.ui.expressive.ExpressiveDialog(
        onDismissRequest = onDismiss,
        title = stringResource(if (problems) R.string.explorer_paste_problems else R.string.explorer_paste_done),
        icon = if (problems) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
        text = {
            Column {
                val summary = buildList {
                    if (copied > 0) add(stringResource(R.string.explorer_paste_n_copied, copied))
                    if (moved > 0) add(stringResource(R.string.explorer_paste_n_moved, moved))
                }.joinToString(" · ")
                if (summary.isNotEmpty()) Text(summary, style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.explorer_paste_to, report.destination),
                    style = MaterialTheme.typography.bodySmall.asPath(),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp),
                )
                LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 10.dp)) {
                    groups.forEach { (dir, lines) ->
                        item {
                            Text(
                                stringResource(R.string.explorer_paste_from, dir),
                                style = MaterialTheme.typography.labelMedium.asPath(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                            )
                        }
                        lines.forEach { line ->
                            item {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        isolated(line.name),
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textDecoration = if (line.undone) TextDecoration.LineThrough else null,
                                    )
                                    when {
                                        line.undone -> Text(
                                            stringResource(R.string.explorer_paste_undone),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(start = 8.dp),
                                        )
                                        line.created != null -> TextButton(
                                            onClick = { onUndo(listOf(line)) },
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            modifier = Modifier.height(36.dp),
                                        ) { Text(stringResource(R.string.explorer_undo)) }
                                    }
                                }
                            }
                        }
                    }
                    if (report.skipped.isNotEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.explorer_paste_skipped_title, report.skipped.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                        report.skipped.forEach { name -> item { Text(isolated(name), maxLines = 1, overflow = TextOverflow.Ellipsis) } }
                    }
                    if (problems) {
                        item {
                            Text(
                                stringResource(R.string.explorer_paste_failed_title, report.failed.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                        report.failed.forEach { msg -> item { Text(isolated(msg), color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis) } }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) } },
        dismissButton = undoButton,
    )
}
