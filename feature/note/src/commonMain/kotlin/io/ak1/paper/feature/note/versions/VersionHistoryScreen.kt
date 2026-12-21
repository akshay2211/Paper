package io.ak1.paper.feature.note.versions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.generated.resources.Res
import io.ak1.paper.core.ui.generated.resources.ic_back
import io.ak1.paper.domain.model.BlockType
import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.model.NoteVersion
import io.ak1.paper.domain.model.VersionOrigin
import io.ak1.paper.feature.note.platform.PlatformBackHandler
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Per-note saved states: a list of versions, a static read-only preview of a
 * selected one, and restore (which itself snapshots the replaced state).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionHistoryScreen(
    noteId: String,
    onRestored: () -> Unit,
    navigateUp: () -> Unit,
) {
    val viewModel = koinViewModel<VersionHistoryViewModel>(parameters = { parametersOf(noteId) })
    val versions by viewModel.versions.collectAsState()
    val preview by viewModel.preview.collectAsState()
    val restored by viewModel.restored.collectAsState()
    var confirmRestore by remember { mutableStateOf<NoteVersion?>(null) }

    LaunchedEffect(restored) {
        if (restored) onRestored()
    }

    // Back closes the preview before leaving the screen.
    PlatformBackHandler(enabled = preview != null) { viewModel.closePreview() }

    Scaffold(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = preview?.version?.let { it.name ?: "Saved state" } ?: "Version history",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                },
                navigationIcon = {
                    PaperIconButton(icon = Res.drawable.ic_back, contentDescription = "Back") {
                        if (preview != null) viewModel.closePreview() else navigateUp()
                    }
                },
                actions = {
                    preview?.let { open ->
                        TextButton(
                            onClick = { confirmRestore = open.version },
                            modifier = Modifier.testTag("version_restore"),
                        ) { Text("Restore") }
                    }
                },
            )
        },
    ) { padding ->
        val open = preview
        when {
            open != null -> VersionPreviewContent(
                blocks = open.blocks,
                modifier = Modifier.padding(padding),
            )
            versions.isEmpty() -> Box(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No saved states yet.\nUse \"Save version\" in the editor to keep one.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                )
            }
            else -> LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(versions, key = { it.versionId }) { version ->
                    VersionRow(version = version, onClick = { viewModel.openPreview(version.versionId) })
                }
            }
        }
    }

    confirmRestore?.let { version ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text("Restore this version?") },
            text = {
                Text(
                    "The note's current content is replaced by this saved state. " +
                        "What's there now is kept as an automatic snapshot, so nothing is lost.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRestore = null
                        viewModel.restore(version.versionId)
                    },
                    modifier = Modifier.testTag("version_restore_confirm"),
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun VersionRow(version: NoteVersion, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag("version_row")) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = version.name ?: "Saved state",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (version.origin == VersionOrigin.PRERESTORE) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "auto",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = "${versionAgeLabel(version.createdOn)} · ${versionSizeLabel(version.sizeBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            )
        }
    }
}

/**
 * Static render of a snapshot — plain styled text per block kind, no editor
 * machinery. Media and sub-pages are reference placeholders by design: a
 * snapshot never copies blobs, and the referenced media may be gone.
 */
@Composable
internal fun VersionPreviewContent(blocks: List<NoteBlock>, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(blocks, key = { it.blockId }) { block ->
            when (block.type) {
                BlockType.HEADING1 -> Text(block.markdown, style = MaterialTheme.typography.headlineMedium)
                BlockType.HEADING2 -> Text(block.markdown, style = MaterialTheme.typography.headlineSmall)
                BlockType.QUOTE -> Row {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                        modifier = Modifier.padding(end = 10.dp),
                    ) { Box(modifier = Modifier.padding(horizontal = 1.5.dp)) }
                    Text(block.markdown, style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
                }
                BlockType.CODE -> Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = block.markdown,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(10.dp),
                    )
                }
                BlockType.TODO -> IndentedLine(block.indent) {
                    Text(
                        text = "${if (block.checked) "☑" else "☐"}  ${block.markdown}",
                        style = MaterialTheme.typography.bodyLarge,
                        textDecoration = if (block.checked) TextDecoration.LineThrough else null,
                    )
                }
                BlockType.BULLET -> IndentedLine(block.indent) {
                    Text("•  ${block.markdown}", style = MaterialTheme.typography.bodyLarge)
                }
                BlockType.NUMBERED -> IndentedLine(block.indent) {
                    Text("1.  ${block.markdown}", style = MaterialTheme.typography.bodyLarge)
                }
                BlockType.DIVIDER -> HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                BlockType.IMAGE -> ReferencePlaceholder("Image")
                BlockType.DOODLE -> ReferencePlaceholder("Doodle")
                BlockType.PAGE -> ReferencePlaceholder(
                    if (block.markdown.isNotBlank()) "Sub-page · ${block.markdown}" else "Sub-page",
                )
                BlockType.PARAGRAPH -> Text(block.markdown, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun IndentedLine(indent: Int, content: @Composable () -> Unit) {
    Row(modifier = Modifier.padding(start = (indent * 18).dp)) { content() }
}

@Composable
private fun ReferencePlaceholder(label: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}
