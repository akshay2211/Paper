package io.ak1.paper.domain.repository

import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.model.NoteVersion
import io.ak1.paper.domain.model.VersionOrigin
import kotlinx.coroutines.flow.Flow

/**
 * Per-note version history: immutable snapshots of a note's blocks, captured
 * manually by the user (plus an automatic pre-restore safety snapshot).
 * Media and nested-page blocks are stored by reference — a snapshot never
 * copies blobs, and restoring never resurrects deleted media or child notes.
 */
interface VersionsRepository {

    /** Live versions of a note, newest first. */
    fun observeVersions(noteId: String): Flow<List<NoteVersion>>

    /**
     * Snapshot the note's current blocks. Returns null without writing when
     * the note doesn't exist or the content is identical to the latest
     * version (hash compare). Capturing prunes past the retention cap —
     * PRERESTORE rows are evicted first, named manual saves last.
     */
    suspend fun capture(
        noteId: String,
        name: String? = null,
        origin: VersionOrigin = VersionOrigin.MANUAL,
    ): NoteVersion?

    /** The frozen blocks of a version (fresh blockIds), or null if it's gone. */
    suspend fun getBlocks(versionId: String): List<NoteBlock>?

    /**
     * Replace the note's live blocks with a version's. Captures a PRERESTORE
     * snapshot of the current state first, then tombstones the live blocks and
     * inserts the version's blocks as new rows (never resurrecting old
     * blockIds), and writes the derived description back to the note row.
     */
    suspend fun restore(versionId: String)

    suspend fun delete(versionId: String)

    /** Cascade from note deletion — a deleted note keeps no history. */
    suspend fun deleteAllForNote(noteId: String)
}
