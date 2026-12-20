package io.ak1.paper.data

import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Doodle
import io.ak1.paper.domain.model.Folder
import io.ak1.paper.domain.model.Image
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.DoodlesRepository
import io.ak1.paper.domain.repository.FoldersRepository
import io.ak1.paper.domain.repository.ImageRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory stand-in for the Room/DataStore data layer: Room and DataStore
 * publish no js/wasmJs artifacts. Notes and the theme preference are persisted
 * through the wrappers in WebPersistence.kt; doodles/images (and their data:
 * URI previews) are tab-scoped.
 */
class InMemoryNotesRepository(
    seed: List<Note> = emptyList(),
    private val doodlesRepository: InMemoryDoodlesRepository = InMemoryDoodlesRepository(),
    private val imageRepository: InMemoryImageRepository = InMemoryImageRepository(),
    private val foldersRepository: InMemoryFoldersRepository = InMemoryFoldersRepository(),
) : NotesRepository {

    private val notes = MutableStateFlow(seed.associateBy { it.noteId })

    internal fun snapshot(): List<Note> = notes.value.values.toList()

    private fun Note.withMedia(
        doodles: Map<String, Doodle>,
        images: Map<String, Image>,
    ) = NoteWithDoodleAndImage(
        note = this,
        imageList = images.values.filter { it.attachedNoteId == noteId },
        doodleList = doodles.values.filter { it.attachedNoteId == noteId },
    )

    private fun joined(): Flow<List<NoteWithDoodleAndImage>> =
        combine(notes, doodlesRepository.all, imageRepository.all) { all, doodles, images ->
            all.values.map { it.withMedia(doodles, images) }
        }

    override suspend fun create(note: Note) {
        notes.update { it + (note.noteId to note) }
    }

    override suspend fun getNote(noteId: String): NoteWithDoodleAndImage? =
        notes.value[noteId]?.withMedia(doodlesRepository.all.value, imageRepository.all.value)

    override suspend fun delete(noteId: String) {
        notes.update { it - noteId }
    }

    override suspend fun childNoteIds(parentNoteId: String): List<String> =
        notes.value.values.filter { it.parentNoteId == parentNoteId }.map { it.noteId }

    override suspend fun reparentChildrenToRoot(parentNoteId: String) {
        notes.update { all ->
            all.mapValues { (_, note) ->
                if (note.parentNoteId == parentNoteId) note.copy(parentNoteId = null) else note
            }
        }
    }

    override suspend fun deleteSubtree(noteId: String) {
        // Iterative + visited: unbounded nesting is by design, and a cycle in
        // parentNoteId (corrupt/synced data) must terminate. Mirrors Room.
        val pending = ArrayDeque(listOf(noteId))
        val visited = mutableSetOf<String>()
        while (pending.isNotEmpty()) {
            val id = pending.removeFirst()
            if (!visited.add(id)) continue
            pending.addAll(childNoteIds(id))
            delete(id)
        }
    }

    // Home shows root notes only; sub-pages are reached through their parent.
    // The default folder also adopts orphans (notes whose folder is gone),
    // mirroring the Room query — folder deletion on web relies on this.
    override fun observeNotes(folderId: String): Flow<List<NoteWithDoodleAndImage>> =
        combine(joined(), foldersRepository.all) { list, folders ->
            list.filter { item ->
                item.note.parentNoteId == null && if (folderId == DEFAULT_FOLDER_ID) {
                    item.note.folderId == DEFAULT_FOLDER_ID || item.note.folderId !in folders
                } else {
                    item.note.folderId == folderId
                }
            }.sortedByDescending { it.note.updatedOn }
        }

    override fun getNotesBySearch(query: String): Flow<List<NoteWithDoodleAndImage>> =
        joined().map { list ->
            list.filter { it.note.description.contains(query, ignoreCase = true) }
                .sortedByDescending { it.note.updatedOn }
        }

    override fun getNoteByFlow(noteId: String): Flow<NoteWithDoodleAndImage?> =
        joined().map { list -> list.find { it.note.noteId == noteId } }
}

/**
 * Web folders. Deleting one just removes the row — its notes surface again
 * through the default list's orphan adoption, no note rewriting needed.
 */
class InMemoryFoldersRepository(seed: List<Folder> = emptyList()) : FoldersRepository {

    private val folders = MutableStateFlow(seed.associateBy { it.id })

    internal val all: StateFlow<Map<String, Folder>> = folders.asStateFlow()

    internal fun snapshot(): List<Folder> = folders.value.values.toList()

    override fun observeFolders(): Flow<List<Folder>> =
        folders.map { all -> all.values.sortedWith(compareBy({ it.orderKey }, { it.name.lowercase() })) }

    override suspend fun save(folder: Folder) {
        folders.update { it + (folder.id to folder) }
    }

    override suspend fun delete(folderId: String) {
        folders.update { it - folderId }
    }
}

class InMemoryDoodlesRepository : DoodlesRepository {

    private val doodles = MutableStateFlow(mapOf<String, Doodle>())

    internal val all: StateFlow<Map<String, Doodle>> = doodles.asStateFlow()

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

    internal val all: StateFlow<Map<String, Image>> = images.asStateFlow()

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
        "Notes you write here are saved in this browser's local storage. " +
        "Install the Android, iOS or desktop app for doodles, image " +
        "attachments and notes that follow you across devices.",
)
