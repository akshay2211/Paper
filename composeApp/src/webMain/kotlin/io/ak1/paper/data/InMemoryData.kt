package io.ak1.paper.data

import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Doodle
import io.ak1.paper.domain.model.Image
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.DoodlesRepository
import io.ak1.paper.domain.repository.ImageRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.PreferencesRepository
import io.ak1.paper.domain.repository.THEME_SYSTEM
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory stand-in for the Room/DataStore data layer: Room and DataStore
 * publish no js/wasmJs artifacts, so the web targets hold state for the tab's
 * lifetime only. Persistence (e.g. localStorage/IndexedDB) is a follow-up.
 */
class InMemoryNotesRepository(seed: List<Note> = emptyList()) : NotesRepository {

    private val notes = MutableStateFlow(seed.associateBy { it.noteId })

    override suspend fun create(note: Note) {
        notes.update { it + (note.noteId to note) }
    }

    override suspend fun getNote(noteId: String): NoteWithDoodleAndImage? =
        notes.value[noteId]?.let { NoteWithDoodleAndImage(it) }

    override suspend fun delete(noteId: String) {
        notes.update { it - noteId }
    }

    override fun observeNotes(): Flow<List<NoteWithDoodleAndImage>> =
        notes.map { all ->
            all.values
                .sortedByDescending { it.updatedOn }
                .map { NoteWithDoodleAndImage(it) }
        }

    override fun getNotesBySearch(query: String): Flow<List<NoteWithDoodleAndImage>> =
        notes.map { all ->
            all.values
                .filter { it.description.contains(query, ignoreCase = true) }
                .sortedByDescending { it.updatedOn }
                .map { NoteWithDoodleAndImage(it) }
        }

    override fun getNoteByFlow(noteId: String): Flow<NoteWithDoodleAndImage?> =
        notes.map { all -> all[noteId]?.let { NoteWithDoodleAndImage(it) } }
}

/** Doodles can't be created on web (editor is text-only) but the contract is honored. */
class InMemoryDoodlesRepository : DoodlesRepository {

    private val doodles = MutableStateFlow(mapOf<String, Doodle>())

    override suspend fun create(doodle: Doodle) {
        doodles.update { it + (doodle.doodleId to doodle) }
    }

    override suspend fun getDoodleById(doodleId: String): Doodle? = doodles.value[doodleId]

    override suspend fun deleteDoodleById(doodleId: String) {
        doodles.update { it - doodleId }
    }

    override suspend fun deleteDoodleByNoteId(noteId: String) {
        doodles.update { all -> all.filterValues { it.attachedNoteId != noteId } }
    }
}

/** Images can't be attached on web (no camera/file picker wired) but the contract is honored. */
class InMemoryImageRepository : ImageRepository {

    private val images = MutableStateFlow(mapOf<String, Image>())

    override suspend fun create(image: Image) {
        images.update { it + (image.imageId to image) }
    }

    override suspend fun getImageById(imageId: String): Image? = images.value[imageId]

    override suspend fun deleteImageById(imageId: String) {
        images.update { it - imageId }
    }

    override suspend fun deleteImageByNoteId(noteId: String) {
        images.update { all -> all.filterValues { it.attachedNoteId != noteId } }
    }
}

class InMemoryPreferencesRepository : PreferencesRepository {

    private val _theme = MutableStateFlow(THEME_SYSTEM)
    override val theme: Flow<Int> = _theme.asStateFlow()

    override suspend fun setTheme(value: Int) {
        _theme.value = value
    }
}

/** Same semantics as data's UndoableNoteDeletionImpl, over the in-memory repos. */
class InMemoryUndoableNoteDeletion(
    private val notesRepository: NotesRepository,
    private val doodlesRepository: DoodlesRepository,
    private val imageRepository: ImageRepository,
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
        note.doodleList.forEach { doodlesRepository.create(it) }
        note.imageList.forEach { imageRepository.create(it) }
    }

    override fun clear() {
        _pending.value = null
    }
}

internal fun welcomeNote(): Note = Note(
    folderId = DEFAULT_FOLDER_ID,
    description = "Welcome to Paper on the web!\n\n" +
        "Notes you write here live in this tab's memory and are gone on reload. " +
        "Install the Android, iOS or desktop app for notes that stick around — " +
        "plus doodles and image attachments.",
)
