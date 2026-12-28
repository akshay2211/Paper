package io.ak1.paper.domain.repository

import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import kotlinx.coroutines.flow.StateFlow

/**
 * Deletes a note while keeping it (and its media) in memory so the UI can
 * offer an Undo. Only one note is held at a time; a new deletion replaces
 * the previous pending one.
 */
interface UndoableNoteDeletion {
    val pending: StateFlow<NoteWithDoodleAndImage?>

    suspend fun delete(note: NoteWithDoodleAndImage)

    /** Re-inserts the pending note and its doodles/images. */
    suspend fun undo()

    /** Drops the pending note for good (snackbar dismissed/timed out). */
    fun clear()
}
