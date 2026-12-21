package io.ak1.paper.data.mapper

import io.ak1.paper.data.entity.NoteVersionEntity
import io.ak1.paper.domain.model.BlockType
import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.model.NoteVersion
import io.ak1.paper.domain.model.VersionOrigin
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * One frozen block inside a version snapshot. Deliberately id-less: restored
 * blocks always get fresh blockIds (resurrecting old ids would fight the LWW
 * revision model), and keeping ids out makes the JSON — and therefore the
 * dedupe hash — stable across restores of the same content.
 */
@Serializable
internal data class VersionBlock(
    val type: String,
    val orderKey: String,
    val md: String = "",
    val checked: Boolean = false,
    val indent: Int = 0,
    val mediaId: String? = null,
    val width: Float = 1f,
)

private val versionJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
}

internal fun encodeVersionBlocks(blocks: List<NoteBlock>): String =
    versionJson.encodeToString(
        blocks.map {
            VersionBlock(
                type = it.type.wire,
                orderKey = it.orderKey,
                md = it.markdown,
                checked = it.checked,
                indent = it.indent,
                mediaId = it.mediaId,
                width = it.widthFraction,
            )
        },
    )

/** Fresh blockIds on every decode — see [VersionBlock]. Unknown kinds are skipped. */
internal fun decodeVersionBlocks(json: String, noteId: String): List<NoteBlock> =
    runCatching { versionJson.decodeFromString<List<VersionBlock>>(json) }
        .getOrElse { emptyList() }
        .mapNotNull { block ->
            val type = BlockType.fromWire(block.type) ?: return@mapNotNull null
            NoteBlock(
                noteId = noteId,
                type = type,
                orderKey = block.orderKey,
                markdown = block.md,
                checked = block.checked,
                indent = block.indent,
                mediaId = block.mediaId,
                widthFraction = block.width,
            )
        }

internal fun NoteVersionEntity.toDomain(): NoteVersion = NoteVersion(
    versionId = versionId,
    noteId = noteId,
    name = name,
    origin = VersionOrigin.fromWire(origin),
    createdOn = createdOn,
    sizeBytes = sizeBytes,
)

/** FNV-1a 64-bit over the snapshot JSON — dedupe only, not cryptographic. */
internal fun versionContentHash(json: String): String {
    var hash = -0x340d631b7bdddcdbL // FNV offset basis
    for (ch in json) {
        hash = hash xor ch.code.toLong()
        hash *= 0x100000001b3L // FNV prime
    }
    return hash.toULong().toString(16)
}

/**
 * Markdown-ish flattening of a snapshot's text blocks for the legacy
 * description field — mirrors the editor's derivedDescription (same prefixes
 * per kind) so a restored note previews and searches like an edited one.
 */
internal fun versionDescription(blocks: List<NoteBlock>): String =
    blocks.mapNotNull { block ->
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
            else -> null // media, dividers, pages — not text
        }
    }.joinToString("\n")
