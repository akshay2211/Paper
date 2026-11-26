package io.ak1.paper.feature.search

import io.ak1.paper.domain.model.ClickableUri
import io.ak1.paper.domain.model.ImageChooserType
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.LocalRepository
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

    override fun observeNotes(): Flow<List<NoteWithDoodleAndImage>> = notes

    override fun getNotesBySearch(query: String): Flow<List<NoteWithDoodleAndImage>> =
        notes.map { list -> list.filter { it.note.description.contains(query) } }

    override fun getNoteByFlow(noteId: String): Flow<NoteWithDoodleAndImage?> =
        notes.map { list -> list.find { it.note.noteId == noteId } }
}

class FakeLocalRepository : LocalRepository {
    override val currentNote = MutableStateFlow("")
    override suspend fun saveCurrentNote(currentNote: String) {
        this.currentNote.value = currentNote
    }

    override val currentDoodleId = MutableStateFlow("")
    override suspend fun saveCurrentDoodleId(currentDoodleId: String) {
        this.currentDoodleId.value = currentDoodleId
    }

    override val currentImageId = MutableStateFlow("")
    override suspend fun saveCurrentImageId(currentImageId: String) {
        this.currentImageId.value = currentImageId
    }

    override val currentImageType = MutableStateFlow(ImageChooserType.NONE)
    override suspend fun saveCurrentImageType(imageChooserType: ImageChooserType) {
        currentImageType.value = imageChooserType
    }

    override val currentMediaList = MutableStateFlow(emptyList<ClickableUri>())
    override suspend fun saveCurrentMediaList(list: List<ClickableUri>) {
        currentMediaList.value = list
    }

    override val currentSelectedPosition = MutableStateFlow(0)
    override suspend fun saveSelectedPosition(position: Int) {
        currentSelectedPosition.value = position
    }
}
