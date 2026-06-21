package io.ak1.paper.testing

import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.models.Note
import io.ak1.paper.models.NoteWithDoodleAndImage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeNotesRepository : NotesRepository {

    val store = MutableStateFlow<Map<String, NoteWithDoodleAndImage>>(emptyMap())

    fun seed(vararg notes: NoteWithDoodleAndImage) {
        store.value = notes.associateBy { it.note.noteId }
    }

    override suspend fun create(note: Note) {
        store.value = store.value + (note.noteId to NoteWithDoodleAndImage(note, emptyList(), emptyList()))
    }

    override suspend fun getNote(noteId: String): NoteWithDoodleAndImage? = store.value[noteId]

    override suspend fun delete(noteId: String) {
        store.value = store.value - noteId
    }

    override fun observeNotes(): Flow<List<NoteWithDoodleAndImage>> =
        store.map { it.values.toList() }

    override fun getNotesBySearch(query: String): Flow<List<NoteWithDoodleAndImage>> =
        store.map { all ->
            all.values.filter { it.note.description.contains(query, ignoreCase = true) }
        }

    override fun getNoteByFlow(noteId: String): Flow<NoteWithDoodleAndImage?> =
        store.map { it[noteId] }
}
