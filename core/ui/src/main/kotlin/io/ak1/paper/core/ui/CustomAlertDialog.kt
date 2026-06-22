package io.ak1.paper.core.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
fun CustomAlertDialog(
    @StringRes titleId: Int,
    showDialog: Boolean,
    setShowDialog: (Boolean) -> Unit,
    callback: () -> Unit,
) {
    if (!showDialog) return
    AlertDialog(
        onDismissRequest = { setShowDialog(false) },
        title = {
            Text(
                text = stringResource(id = titleId),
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
                Text(
                    text = stringResource(id = android.R.string.ok),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        },
        dismissButton = {
            Button(
                onClick = { setShowDialog(false) },
                modifier = Modifier.padding(8.dp),
            ) {
                Text(
                    text = stringResource(id = android.R.string.cancel),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        },
    )
}
