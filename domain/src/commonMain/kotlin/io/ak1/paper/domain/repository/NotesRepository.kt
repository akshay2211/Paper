package io.ak1.paper.domain.repository

import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import kotlinx.coroutines.flow.Flow

interface NotesRepository {
    suspend fun create(note: Note)
    suspend fun getNote(noteId: String): NoteWithDoodleAndImage?
    suspend fun delete(noteId: String)
    fun observeNotes(): Flow<List<NoteWithDoodleAndImage>>
    fun getNotesBySearch(query: String): Flow<List<NoteWithDoodleAndImage>>
    fun getNoteByFlow(noteId: String): Flow<NoteWithDoodleAndImage?>

    /** Ids of the direct sub-pages of [parentNoteId] (non-deleted). */
    suspend fun childNoteIds(parentNoteId: String): List<String>

    /** Promote the direct sub-pages of [parentNoteId] to root notes. */
    suspend fun reparentChildrenToRoot(parentNoteId: String)

    /** Delete [noteId] and every note nested under it (recursive). */
    suspend fun deleteSubtree(noteId: String)
}
