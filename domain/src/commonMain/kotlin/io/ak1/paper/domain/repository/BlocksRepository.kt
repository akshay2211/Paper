package io.ak1.paper.domain.repository

import io.ak1.paper.domain.model.NoteBlock
import kotlinx.coroutines.flow.Flow

interface BlocksRepository {

    /**
     * Lazy backfill: if the note has never had block rows (not even deleted
     * ones), derive them from the legacy fields — description becomes one
     * paragraph block, attached doodles/images get wrapper blocks. Covers both
     * the v7→v8 upgrade and notes arriving over sync from devices that still
     * write only `description`. No-op otherwise.
     */
    suspend fun ensureBlocks(noteId: String)

    suspend fun getBlocks(noteId: String): List<NoteBlock>

    /**
     * Including tombstoned blocks — used to decide whether a media row has
     * ever been represented as a block (deleted counts: a deleted media block
     * must not be re-adopted).
     */
    suspend fun getAllBlocksIncludingDeleted(noteId: String): List<NoteBlock>

    fun observeBlocks(noteId: String): Flow<List<NoteBlock>>

    /** Upsert; marks the row dirty for sync while preserving its server revision. */
    suspend fun save(block: NoteBlock)

    suspend fun saveAll(blocks: List<NoteBlock>)

    /** v7 deletion split: tombstone if the server has seen the row, else purge. */
    suspend fun delete(blockId: String)

    suspend fun deleteAllForNote(noteId: String)
}
