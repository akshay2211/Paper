package io.ak1.paper.feature.note.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Content of the editor's AI sheet: transform picker → progress → result
 * preview with an explicit Insert/Discard choice. The sheet never writes into
 * the note itself; [onApply] does, as one undoable change.
 */
@Composable
fun AiSheetContent(
    state: AiUiState,
    onRun: (AiTransformKind) -> Unit,
    onApply: () -> Unit,
    onDiscard: () -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .navigationBarsPadding()
            .testTag("ai_sheet"),
    ) {
        when (state) {
            AiUiState.Idle -> {
                Text(
                    text = "✨ AI",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                AiTransformKind.entries.forEach { kind ->
                    TextButton(
                        onClick = { onRun(kind) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = kind.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            is AiUiState.Loading -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.padding(end = 14.dp))
                    Text("${state.kind.label}…", style = MaterialTheme.typography.bodyLarge)
                }
            }

            is AiUiState.Preview -> {
                Text(
                    text = state.kind.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = state.text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDiscard) { Text("Discard") }
                    Button(
                        onClick = onApply,
                        modifier = Modifier.padding(start = 8.dp).testTag("ai_apply"),
                    ) { Text(state.kind.applyLabel) }
                }
            }

            is AiUiState.Failure -> {
                Text(
                    text = state.kind.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDiscard) { Text("Close") }
                    if (!state.quota) {
                        Button(
                            onClick = { onRun(state.kind) },
                            modifier = Modifier.padding(start = 8.dp),
                        ) { Text("Retry") }
                    }
                }
            }
        }
    }
}
