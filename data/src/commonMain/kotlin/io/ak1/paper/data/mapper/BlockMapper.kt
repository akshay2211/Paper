package io.ak1.paper.data.mapper

import io.ak1.paper.data.entity.BlockEntity
import io.ak1.paper.domain.model.BlockType
import io.ak1.paper.domain.model.NoteBlock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Kind-specific block payload. One schemaless-ish DTO for all kinds: fields at
 * their defaults are omitted from the JSON, and unknown fields written by
 * newer clients are ignored on read but survive in the database because this
 * client never rewrites blocks it doesn't understand.
 */
@Serializable
internal data class BlockPayload(
    val md: String = "",
    val checked: Boolean = false,
    val indent: Int = 0,
    val mediaId: String? = null,
    val width: Float = 1f,
)

private val payloadJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
}

internal fun BlockEntity.toDomain(): NoteBlock? {
    val type = BlockType.fromWire(type) ?: return null
    val payload = runCatching { payloadJson.decodeFromString<BlockPayload>(payload) }
        .getOrElse { BlockPayload() }
    return NoteBlock(
        blockId = blockId,
        noteId = attachedNoteId,
        type = type,
        orderKey = orderKey,
        markdown = payload.md,
        checked = payload.checked,
        indent = payload.indent,
        mediaId = payload.mediaId,
        widthFraction = payload.width,
        createdOn = createdOn,
        updatedOn = updatedOn,
    )
}

internal fun NoteBlock.toEntity(): BlockEntity = BlockEntity(
    attachedNoteId = noteId,
    type = type.wire,
    orderKey = orderKey,
    payload = payloadJson.encodeToString(
        BlockPayload(
            md = markdown,
            checked = checked,
            indent = indent,
            mediaId = mediaId,
            width = widthFraction,
        ),
    ),
).also {
    it.blockId = blockId
    it.createdOn = createdOn
    it.updatedOn = updatedOn
}
