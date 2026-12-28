package io.ak1.paper.core.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun CustomAlertDialog(
    title: StringResource,
    showDialog: Boolean,
    setShowDialog: (Boolean) -> Unit,
    callback: () -> Unit,
) {
    if (!showDialog) return
    AlertDialog(
        onDismissRequest = { setShowDialog(false) },
        title = {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    setShowDialog(false)
                    callback()
                },
                modifier = Modifier.padding(8.dp, 0.dp),
            ) {
                Text(text = "OK", style = MaterialTheme.typography.labelMedium)
            }
        },
        dismissButton = {
            Button(
                onClick = { setShowDialog(false) },
                modifier = Modifier.padding(8.dp),
            ) {
                Text(text = "Cancel", style = MaterialTheme.typography.labelMedium)
            }
        },
    )
}
