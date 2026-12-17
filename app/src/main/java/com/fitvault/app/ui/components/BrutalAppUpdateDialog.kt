package com.fitvault.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.fitvault.app.data.remote.update.AvailableAppUpdate
import com.fitvault.app.ui.theme.BrutalColors

@Composable
fun BrutalAppUpdateDialog(
    update: AvailableAppUpdate,
    context: Context,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BrutalColors.Cream,
        title = {
            Text(
                text = "UPDATE AVAILABLE • v${update.versionName}",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "A newer Crinkle release is ready on GitHub${update.sizeMb?.let { " ($it MB)" } ?: ""}. Download to get the latest fixes.",
                    style = MaterialTheme.typography.bodyMedium
                )
                update.releaseNotes.take(3).forEach { note ->
                    Text(
                        text = "• $note",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrutalColors.MutedText
                    )
                }
            }
        },
        confirmButton = {
            BrutalButton(
                text = "Download Update",
                icon = Icons.Default.Download,
                compact = true,
                containerColor = BrutalColors.Lime,
                onClick = {
                    onDismiss()
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl))
                        )
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Later", color = BrutalColors.Black)
            }
        }
    )
}
