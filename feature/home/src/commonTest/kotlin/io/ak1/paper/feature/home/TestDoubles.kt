package io.ak1.paper.feature.home

import io.ak1.paper.domain.model.Folder
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.FoldersRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import io.ak1.paper.domain.sync.SyncAccount
import io.ak1.paper.domain.sync.SyncBackend
import io.ak1.paper.domain.sync.SyncStatusSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

class FakeUndoableNoteDeletion(
    private val notesRepository: FakeNotesRepository,
) : UndoableNoteDeletion {
    private val _pending = MutableStateFlow<NoteWithDoodleAndImage?>(null)
    override val pending: StateFlow<NoteWithDoodleAndImage?> = _pending.asStateFlow()

    override suspend fun delete(note: NoteWithDoodleAndImage) {
        _pending.value = note
        notesRepository.delete(note.note.noteId)
    }

    override suspend fun undo() {
        val note = _pending.value ?: return
        _pending.value = null
        notesRepository.create(note.note)
    }

    override fun clear() {
        _pending.value = null
    }
}

class FakeSyncBackend : SyncBackend {
    val accountFlow = MutableStateFlow<SyncAccount?>(null)
    override val account: StateFlow<SyncAccount?> = accountFlow.asStateFlow()
}

class FakeSyncStatusSource : SyncStatusSource {
    val pending = MutableStateFlow<Set<String>>(emptySet())
    override val pendingNoteIds: Flow<Set<String>> = pending
}

class FakeFoldersRepository : FoldersRepository {
    val folders = MutableStateFlow<List<Folder>>(emptyList())
    val saved = mutableListOf<Folder>()
    val deleted = mutableListOf<String>()

    override fun observeFolders(): Flow<List<Folder>> = folders

    override suspend fun save(folder: Folder) {
        saved += folder
        folders.value = folders.value.filter { it.id != folder.id } + folder
    }

    override suspend fun delete(folderId: String) {
        deleted += folderId
        folders.value = folders.value.filter { it.id != folderId }
    }
}
