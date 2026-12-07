@file:Suppress("ktlint:standard:filename")

package com.toshlol.personalfinance.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

@Composable
internal fun ConfirmArchiveDialog(
    itemName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    BackHandler { onDismiss() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Archive $itemName?", Modifier.testTag("archive-confirmation-title")) },
        text = {
            Text(
                "$itemName will remain in past records, but won't be available for new use.",
                Modifier.testTag("archive-confirmation-message"),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("archive-confirmation-confirm")) {
                Text("Archive")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("archive-confirmation-cancel")) {
                Text("Cancel")
            }
        },
    )
}
