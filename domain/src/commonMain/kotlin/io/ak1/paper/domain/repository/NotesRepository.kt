package io.ak1.paper.domain.repository

import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import kotlinx.coroutines.flow.Flow

interface NotesRepository {
    suspend fun create(note: Note)
    suspend fun getNote(noteId: String): NoteWithDoodleAndImage?
    suspend fun delete(noteId: String)
    /**
     * Root notes of [folderId]. The default folder also lists orphans — notes
     * whose folder no longer exists (deleted on another device) — so nothing
     * ever silently disappears.
     */
    fun observeNotes(folderId: String = DEFAULT_FOLDER_ID): Flow<List<NoteWithDoodleAndImage>>
    fun getNotesBySearch(query: String): Flow<List<NoteWithDoodleAndImage>>
    fun getNoteByFlow(noteId: String): Flow<NoteWithDoodleAndImage?>

    /** Ids of the direct sub-pages of [parentNoteId] (non-deleted). */
    suspend fun childNoteIds(parentNoteId: String): List<String>

    /** Promote the direct sub-pages of [parentNoteId] to root notes. */
    suspend fun reparentChildrenToRoot(parentNoteId: String)

    /** Delete [noteId] and every note nested under it (recursive). */
    suspend fun deleteSubtree(noteId: String)
}
