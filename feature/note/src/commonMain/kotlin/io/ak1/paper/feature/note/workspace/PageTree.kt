package io.ak1.paper.feature.note.workspace

/** One row of the page-tree sidebar: a note, its depth, and its expand state. */
data class PageTreeNode(
    val noteId: String,
    val title: String,
    val depth: Int,
    val hasChildren: Boolean,
    val expanded: Boolean,
)

/** The resolved shape of a document's page tree, independent of expand state. */
data class PageTree(
    val rootId: String,
    val children: Map<String, List<String>>,
    val titles: Map<String, String>,
)

/**
 * Resolve the document tree that [hintNoteId] belongs to: walk parent links up
 * to the root, then collect the subtree. Pure (no repository) so it is unit
 * testable; both walks carry a visited-set so a corrupt parent/child cycle
 * can't loop forever.
 */
suspend fun buildPageTree(
    hintNoteId: String,
    parentOf: suspend (String) -> String?,
    childrenOf: suspend (String) -> List<String>,
    titleOf: suspend (String) -> String,
): PageTree {
    var root = hintNoteId
    val climbed = mutableSetOf(root)
    while (true) {
        val parent = parentOf(root) ?: break
        if (!climbed.add(parent)) break // cycle guard
        root = parent
    }

    val children = mutableMapOf<String, List<String>>()
    val titles = mutableMapOf<String, String>()
    val visited = mutableSetOf<String>()
    suspend fun walk(id: String) {
        if (!visited.add(id)) return
        titles[id] = titleOf(id)
        val kids = childrenOf(id).filter { it !in visited }
        children[id] = kids
        kids.forEach { walk(it) }
    }
    walk(root)
    return PageTree(root, children, titles)
}

/** Flatten a [PageTree] to the visible rows given the set of expanded ids. */
fun PageTree.flatten(expanded: Set<String>): List<PageTreeNode> {
    val out = mutableListOf<PageTreeNode>()
    fun walk(id: String, depth: Int) {
        val kids = children[id].orEmpty()
        val isExpanded = id in expanded
        out += PageTreeNode(
            noteId = id,
            title = titles[id]?.ifBlank { "Untitled" } ?: "Untitled",
            depth = depth,
            hasChildren = kids.isNotEmpty(),
            expanded = isExpanded,
        )
        if (isExpanded) kids.forEach { walk(it, depth + 1) }
    }
    walk(rootId, 0)
    return out
}
