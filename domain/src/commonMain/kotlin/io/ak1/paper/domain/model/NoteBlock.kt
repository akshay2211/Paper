@file:OptIn(ExperimentalUuidApi::class, ExperimentalTime::class)

package io.ak1.paper.domain.model

import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Block kinds with their wire names (stored in block_table.type and synced).
 * Unknown wire values from newer clients are preserved in the database but
 * skipped by [BlockType.fromWire] consumers — this client neither renders nor
 * rewrites them.
 */
enum class BlockType(val wire: String) {
    PARAGRAPH("paragraph"),
    HEADING1("heading1"),
    HEADING2("heading2"),
    QUOTE("quote"),
    CODE("code"),
    TODO("todo"),
    BULLET("bullet"),
    NUMBERED("numbered"),
    DIVIDER("divider"),
    IMAGE("image"),
    DOODLE("doodle"),
    PAGE("page"),
    ;

    companion object {
        fun fromWire(wire: String): BlockType? = entries.firstOrNull { it.wire == wire }
    }
}

/**
 * One content block of a note. Text kinds carry [markdown] (inline spans in
 * Markdown, the same dialect the legacy note body uses); TODO adds [checked];
 * list kinds add [indent]; IMAGE/DOODLE reference their media row via
 * [mediaId] and carry the user-set [widthFraction]. PAGE (a nested sub-page)
 * reuses [mediaId] for the child note's id and [markdown] for its cached
 * display title — so it needs no new column and no payload migration.
 */
data class NoteBlock(
    val blockId: String = Uuid.random().toString(),
    val noteId: String,
    val type: BlockType,
    val orderKey: String,
    val markdown: String = "",
    val checked: Boolean = false,
    val indent: Int = 0,
    val mediaId: String? = null,
    val widthFraction: Float = 1f,
    val createdOn: Long = Clock.System.now().toEpochMilliseconds(),
    val updatedOn: Long = Clock.System.now().toEpochMilliseconds(),
)
