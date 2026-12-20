package io.ak1.paper.feature.search

import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeNotesRepository : NotesRepository {
    val notes = MutableStateFlow<List<NoteWithDoodleAndImage>>(emptyList())
    val created = mutableListOf<Note>()
    val deleted = mutableListOf<String>()

    override suspend fun create(note: Note) {
        created += note
    }

    override suspend fun getNote(noteId: String): NoteWithDoodleAndImage? =
        notes.value.find { it.note.noteId == noteId }

    override suspend fun delete(noteId: String) {
        deleted += noteId
    }

    override fun observeNotes(folderId: String): Flow<List<NoteWithDoodleAndImage>> = notes

    override fun getNotesBySearch(query: String): Flow<List<NoteWithDoodleAndImage>> =
        notes.map { list -> list.filter { it.note.description.contains(query) } }

    override fun getNoteByFlow(noteId: String): Flow<NoteWithDoodleAndImage?> =
        notes.map { list -> list.find { it.note.noteId == noteId } }

    override suspend fun childNoteIds(parentNoteId: String): List<String> =
        notes.value.filter { it.note.parentNoteId == parentNoteId }.map { it.note.noteId }

    override suspend fun reparentChildrenToRoot(parentNoteId: String) {}

    override suspend fun deleteSubtree(noteId: String) {
        deleted += noteId
    }
}
