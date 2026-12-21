package io.ak1.paper.domain.util

import io.ak1.paper.domain.model.BlockType
import io.ak1.paper.domain.model.NoteBlock

/**
 * Markdown-ish flattening of text blocks for the legacy description field —
 * the same prefixes per kind as the editor's own derivedDescription, so a
 * note written back from a snapshot previews and searches like an edited one.
 * Media, dividers and page blocks are not text and are omitted.
 */
fun List<NoteBlock>.toDescriptionMarkdown(): String = mapNotNull { block ->
    val md = block.markdown.trim()
    if (md.isEmpty()) return@mapNotNull null
    val indent = "  ".repeat(block.indent)
    when (block.type) {
        BlockType.HEADING1 -> "# $md"
        BlockType.HEADING2 -> "## $md"
        BlockType.QUOTE -> "> $md"
        BlockType.CODE -> "```\n$md\n```"
        BlockType.TODO -> "$indent${if (block.checked) "[x]" else "[ ]"} $md"
        BlockType.BULLET -> "$indent- $md"
        BlockType.NUMBERED -> "${indent}1. $md"
        BlockType.PARAGRAPH -> md
        else -> null
    }
}.joinToString("\n")
