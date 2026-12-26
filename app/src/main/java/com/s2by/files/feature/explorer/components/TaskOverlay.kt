package com.s2by.files.feature.explorer.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.s2by.files.R
import com.s2by.files.core.util.Formatters
import com.s2by.files.feature.explorer.TaskState
import com.s2by.files.ui.theme.glassDialog
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TaskOverlay(task: TaskState, onCancel: (() -> Unit)? = null) {
    val detailed = task.startedAt > 0 && !task.indeterminate
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var speed by remember { mutableDoubleStateOf(0.0) }
    val samples = remember { ArrayDeque<Pair<Long, Long>>() }

    if (detailed) {
        LaunchedEffect(task.startedAt) {
            while (true) {
                now = System.currentTimeMillis()
                delay(500)
            }
        }
        // Speed over the last few seconds, so it follows the copy instead of averaging the whole run.
        LaunchedEffect(task.doneBytes) {
            val t = System.currentTimeMillis()
            samples.addLast(t to task.doneBytes)
            while (samples.size > 2 && t - samples.first().first > 4000) samples.removeFirst()
            val first = samples.first()
            val dt = t - first.first
            if (dt >= 400) speed = (task.doneBytes - first.second) * 1000.0 / dt
        }
    }

    AlertDialog(
        modifier = Modifier.glassDialog(),
        onDismissRequest = { },
        confirmButton = {
            if (onCancel != null) TextButton(onClick = onCancel) { Text(stringResource(R.string.common_cancel)) }
        },
        title = { Text(task.title) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                if (task.detail.isNotEmpty()) {
                    Text(
                        task.detail,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                if (task.indeterminate) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(
                        progress = { task.fraction },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (detailed) {
                    val elapsed = (now - task.startedAt).coerceAtLeast(0)
                    val average = if (elapsed > 0) task.doneBytes * 1000.0 / elapsed else 0.0
                    val rate = if (speed > 0) speed else average
                    val remaining = when {
                        task.totalBytes > 0 && rate > 0 -> ((task.totalBytes - task.doneBytes).coerceAtLeast(0) / rate * 1000).toLong()
                        task.fraction > 0.02f -> (elapsed * (1 - task.fraction) / task.fraction).toLong()
                        else -> -1L
                    }
                    val dash = "–"
                    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatRow(
                            stringResource(R.string.task_progress) to stringResource(R.string.ui_percent, (task.fraction * 100).roundToInt()),
                            stringResource(R.string.task_files) to
                                if (task.totalFiles > 0) stringResource(R.string.task_of, task.doneFiles, task.totalFiles) else dash,
                        )
                        StatRow(
                            stringResource(R.string.task_left) to
                                if (task.totalFiles > 0) (task.totalFiles - task.doneFiles).coerceAtLeast(0).toString() else dash,
                            stringResource(R.string.task_size) to
                                if (task.totalBytes > 0) {
                                    stringResource(R.string.task_of_size, Formatters.size(task.doneBytes), Formatters.size(task.totalBytes))
                                } else {
                                    dash
                                },
                        )
                        StatRow(
                            stringResource(R.string.task_speed) to
                                if (task.totalBytes > 0 && rate > 0) stringResource(R.string.task_per_second, Formatters.size(rate.toLong())) else dash,
                            stringResource(R.string.task_elapsed) to duration(elapsed),
                        )
                        StatRow(stringResource(R.string.task_remaining) to if (remaining >= 0) duration(remaining) else dash)
                    }
                }
            }
        },
    )
}

@Composable
private fun StatRow(first: Pair<String, String>, second: Pair<String, String>? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Stat(first, Modifier.weight(1f))
        if (second != null) Stat(second, Modifier.weight(1f))
    }
}

@Composable
private fun Stat(item: Pair<String, String>, modifier: Modifier) {
    Column(modifier) {
        Text(item.first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(item.second, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun duration(millis: Long): String {
    val total = (millis / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
