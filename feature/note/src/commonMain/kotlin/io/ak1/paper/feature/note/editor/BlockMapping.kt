package io.ak1.paper.feature.note.editor

import io.ak1.paper.domain.model.BlockType
import io.ak1.paper.domain.model.NoteBlock

internal fun TextBlockKind.toBlockType(): BlockType = when (this) {
    TextBlockKind.PARAGRAPH -> BlockType.PARAGRAPH
    TextBlockKind.HEADING1 -> BlockType.HEADING1
    TextBlockKind.HEADING2 -> BlockType.HEADING2
    TextBlockKind.QUOTE -> BlockType.QUOTE
    TextBlockKind.CODE -> BlockType.CODE
    TextBlockKind.TODO -> BlockType.TODO
    TextBlockKind.BULLET -> BlockType.BULLET
    TextBlockKind.NUMBERED -> BlockType.NUMBERED
}

internal fun BlockType.toTextKind(): TextBlockKind? = when (this) {
    BlockType.PARAGRAPH -> TextBlockKind.PARAGRAPH
    BlockType.HEADING1 -> TextBlockKind.HEADING1
    BlockType.HEADING2 -> TextBlockKind.HEADING2
    BlockType.QUOTE -> TextBlockKind.QUOTE
    BlockType.CODE -> TextBlockKind.CODE
    BlockType.TODO -> TextBlockKind.TODO
    BlockType.BULLET -> TextBlockKind.BULLET
    BlockType.NUMBERED -> TextBlockKind.NUMBERED
    BlockType.DIVIDER, BlockType.IMAGE, BlockType.DOODLE, BlockType.PAGE -> null
}

internal fun NoteBlock.toProto(): ProtoBlock = when (type) {
    BlockType.IMAGE -> ImageBlock(id = blockId).also {
        it.mediaId = mediaId
        it.widthFraction = widthFraction
        it.orderKey = orderKey
    }
    BlockType.DOODLE -> DoodleBlock(id = blockId).also {
        it.mediaId = mediaId
        it.widthFraction = widthFraction
        it.orderKey = orderKey
    }
    BlockType.DIVIDER -> DividerBlock(id = blockId).also { it.orderKey = orderKey }
    BlockType.PAGE -> PageBlock(id = blockId).also {
        it.childNoteId = mediaId
        it.title = markdown
        it.orderKey = orderKey
    }
    else -> TextBlock(
        id = blockId,
        kind = type.toTextKind() ?: TextBlockKind.PARAGRAPH,
        checked = checked,
        indent = indent,
    ).also {
        it.state.setMarkdown(markdown)
        it.orderKey = orderKey
    }
}

/** [createdOn] survives round-trips via the caller's last-saved snapshot. */
internal fun ProtoBlock.toDomain(noteId: String, createdOn: Long?): NoteBlock {
    val base = NoteBlock(
        blockId = id,
        noteId = noteId,
        type = BlockType.PARAGRAPH,
        orderKey = orderKey,
    )
    val typed = when (this) {
        is TextBlock -> base.copy(
            type = kind.toBlockType(),
            markdown = state.toMarkdown().trim(),
            checked = checked,
            indent = indent,
        )
        is ImageBlock -> base.copy(type = BlockType.IMAGE, mediaId = mediaId, widthFraction = widthFraction)
        is DoodleBlock -> base.copy(type = BlockType.DOODLE, mediaId = mediaId, widthFraction = widthFraction)
        is DividerBlock -> base.copy(type = BlockType.DIVIDER)
        is PageBlock -> base.copy(type = BlockType.PAGE, mediaId = childNoteId, markdown = title)
    }
    return if (createdOn != null) typed.copy(createdOn = createdOn) else typed
}

/** Content comparison for dirty-diffing; ignores timestamps. */
internal fun NoteBlock.sameContent(other: NoteBlock): Boolean =
    type == other.type &&
        orderKey == other.orderKey &&
        markdown == other.markdown &&
        checked == other.checked &&
        indent == other.indent &&
        mediaId == other.mediaId &&
        widthFraction == other.widthFraction
