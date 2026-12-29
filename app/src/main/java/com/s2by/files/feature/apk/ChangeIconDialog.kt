package com.s2by.files.feature.apk

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.s2by.files.R
import com.s2by.files.core.apk.IconSwap
import com.s2by.files.ui.Icon
import com.s2by.files.ui.theme.glassDialog

@Composable
internal fun ChangeIconDialog(
    label: String,
    icon: Bitmap?,
    assessment: IconSwap.Assessment?,
    onConfirm: (icon: Uri?, name: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var picture by remember { mutableStateOf<Uri?>(null) }
    var name by remember { mutableStateOf(label) }
    val newName = name.trim().takeIf { it.isNotEmpty() && it != label }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) picture = uri }
    AlertDialog(
        modifier = Modifier.glassDialog(),
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.iconswap_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    stringResource(R.string.iconswap_body, label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconBox {
                        if (icon != null) Image(icon.asImageBitmap(), contentDescription = stringResource(R.string.apk_clone_current_icon), modifier = Modifier.fillMaxSize())
                        else Icon(Icons.Rounded.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    IconBox {
                        val chosen = picture
                        if (chosen != null) AsyncImage(chosen, contentDescription = stringResource(R.string.apk_clone_new_icon), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { pick.launch(arrayOf("image/*")) }, modifier = Modifier.testTag("swap_icon")) {
                        Text(stringResource(if (picture == null) R.string.iconswap_choose else R.string.apk_clone_change))
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.apk_clone_app_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("swap_name"),
                )
                Chance(assessment, iconPicked = picture != null)
            }
        },
        confirmButton = {
            TextButton(
                enabled = (picture != null || newName != null) && assessment != null && !(assessment.blocked && picture != null),
                onClick = { onConfirm(picture, newName) },
            ) { Text(stringResource(R.string.iconswap_install)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun IconBox(content: @Composable () -> Unit) {
    Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun Chance(assessment: IconSwap.Assessment?, iconPicked: Boolean) {
    if (assessment == null) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.iconswap_checking), style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        return
    }
    if (assessment.blocked && iconPicked) {
        Text(
            stringResource(R.string.iconswap_f_no_table),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        return
    }
    val level = stringResource(
        when (assessment.level) {
            IconSwap.Level.LIKELY -> R.string.iconswap_level_likely
            IconSwap.Level.SHAKY -> R.string.iconswap_level_shaky
            IconSwap.Level.UNLIKELY -> R.string.iconswap_level_unlikely
        },
    )
    val color = when (assessment.level) {
        IconSwap.Level.LIKELY -> MaterialTheme.colorScheme.primary
        IconSwap.Level.SHAKY -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.error
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.iconswap_chance, assessment.percent, level),
            style = MaterialTheme.typography.titleSmall,
            color = color,
        )
        if (assessment.factors.isEmpty()) {
            Text(
                stringResource(R.string.iconswap_nothing_found),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        for (factor in assessment.factors) {
            Text(
                "• " + factor.text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
