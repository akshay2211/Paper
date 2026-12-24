package io.ak1.paper.feature.note.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.feature.note.editor.pageTitleOf
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Wide-screen page-tree for the current document. Each row is a page; indent is
 * nesting depth, the chevron collapses/expands a branch, and tapping a row
 * selects that page in the detail pane. Reloads whenever the document or the
 * selection changes so freshly created or renamed pages appear.
 *
 * State is plain Compose snapshot state loaded in a [LaunchedEffect] (no
 * ViewModel): a read-only derived view that always recomposes on write.
 */
@Composable
fun PageTreeSidebar(
    documentNoteId: String,
    selectedNoteId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val notesRepository = koinInject<NotesRepository>()
    val scope = rememberCoroutineScope()
    var tree by remember(documentNoteId) { mutableStateOf<PageTree?>(null) }
    var expanded by remember(documentNoteId) { mutableStateOf(emptySet<String>()) }

    LaunchedEffect(documentNoteId, selectedNoteId) {
        val loaded = buildPageTree(
            hintNoteId = documentNoteId,
            parentOf = { notesRepository.getNote(it)?.note?.parentNoteId },
            childrenOf = { notesRepository.childNoteIds(it) },
            titleOf = { pageTitleOf(notesRepository.getNote(it)?.note?.description.orEmpty()) },
        )
        // First load expands the whole document; later loads keep the user's
        // collapse choices.
        if (expanded.isEmpty()) expanded = loaded.titles.keys.toSet()
        tree = loaded
    }

    // Create a blank sub-page under [parentId] (inheriting its folder), reveal
    // the branch, and open it. The selection change reloads the tree.
    fun addPageUnder(parentId: String) {
        scope.launch {
            val folder = notesRepository.getNote(parentId)?.note?.folderId ?: DEFAULT_FOLDER_ID
            val child = Note(folderId = folder, description = "", parentNoteId = parentId)
            notesRepository.create(child)
            expanded = expanded + parentId
            onSelect(child.noteId)
        }
    }

    val nodes = tree?.flatten(expanded).orEmpty()

    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
    ) {
        Text(
            text = "Pages",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 8.dp),
        )
        nodes.forEach { node ->
            PageTreeRow(
                node = node,
                selected = node.noteId == selectedNoteId,
                onSelect = { onSelect(node.noteId) },
                onToggle = {
                    expanded = expanded.toMutableSet().apply {
                        if (!add(node.noteId)) remove(node.noteId)
                    }
                },
                onAddChild = { addPageUnder(node.noteId) },
            )
        }
    }
}

@Composable
private fun PageTreeRow(
    node: PageTreeNode,
    selected: Boolean,
    onSelect: () -> Unit,
    onToggle: () -> Unit,
    onAddChild: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(onClick = onSelect)
            .padding(start = (8 + node.depth * 16).dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (node.hasChildren) {
            Text(
                text = if (node.expanded) "▾" else "▸",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onToggle)
                    .semantics { contentDescription = if (node.expanded) "Collapse page" else "Expand page" }
                    .padding(4.dp),
            )
            Spacer(Modifier.width(4.dp))
        } else {
            Spacer(Modifier.width(22.dp)) // align leaf titles under expandable ones
        }
        Text(text = "📄", fontSize = 13.sp, modifier = Modifier.padding(end = 6.dp))
        Text(
            text = node.title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        // Trailing affordance: add a sub-page under this row.
        Text(
            text = "＋",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 16.sp,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onAddChild)
                .semantics { contentDescription = "Add sub-page" }
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
