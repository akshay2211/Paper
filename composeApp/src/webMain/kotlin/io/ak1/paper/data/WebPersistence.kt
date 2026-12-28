package io.ak1.paper.data

import io.ak1.paper.domain.model.Folder
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.FoldersRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.PreferencesRepository
import io.ak1.paper.domain.repository.THEME_SYSTEM
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * localStorage-backed persistence over the in-memory repositories: notes and
 * the theme preference survive reloads; doodles/images can't be created on web
 * so they stay tab-scoped. Storage failures (privacy mode, quota) degrade to
 * in-memory behavior rather than crashing.
 */
private const val NOTES_KEY = "paper.notes.v1"
private const val FOLDERS_KEY = "paper.folders.v1"
private const val THEME_KEY = "paper.theme.v1"

/** Stable storage shape, decoupled from the domain model. Bump [NOTES_KEY] on breaking changes. */
@Serializable
private data class StoredNote(
    val noteId: String,
    val folderId: String,
    val description: String,
    val createdOn: Long,
    val updatedOn: Long,
    val parentNoteId: String? = null,
)

@Serializable
private data class StoredFolder(
    val id: String,
    val name: String,
    val orderKey: String = "",
    val createdOn: Long = 0,
    val updatedOn: Long = 0,
)

private val json = Json { ignoreUnknownKeys = true }

internal object WebNotesStore {

    fun load(): List<Note>? = try {
        localStorageGetItem(NOTES_KEY)?.let { raw ->
            json.decodeFromString<List<StoredNote>>(raw).map {
                Note(it.noteId, it.folderId, it.description, it.parentNoteId, it.createdOn, it.updatedOn)
            }
        }
    } catch (_: SerializationException) {
        null
    } catch (_: Throwable) {
        null // localStorage unavailable (privacy mode / sandboxed frame)
    }

    fun save(notes: List<Note>) {
        try {
            val stored = notes.map {
                StoredNote(it.noteId, it.folderId, it.description, it.createdOn, it.updatedOn, it.parentNoteId)
            }
            localStorageSetItem(NOTES_KEY, json.encodeToString(stored))
        } catch (_: Throwable) {
            // Quota exceeded or storage unavailable — keep running in-memory.
        }
    }
}

internal object WebFoldersStore {

    fun load(): List<Folder>? = try {
        localStorageGetItem(FOLDERS_KEY)?.let { raw ->
            json.decodeFromString<List<StoredFolder>>(raw).map {
                Folder(it.id, it.name, it.orderKey, it.createdOn, it.updatedOn)
            }
        }
    } catch (_: Throwable) {
        null
    }

    fun save(folders: List<Folder>) {
        try {
            val stored = folders.map { StoredFolder(it.id, it.name, it.orderKey, it.createdOn, it.updatedOn) }
            localStorageSetItem(FOLDERS_KEY, json.encodeToString(stored))
        } catch (_: Throwable) {
            // Storage unavailable — folders live for the tab only.
        }
    }
}

/** Delegates to the in-memory repo and writes the full note list through on every mutation. */
internal class PersistentNotesRepository(
    private val delegate: InMemoryNotesRepository,
) : NotesRepository {

    override suspend fun create(note: Note) {
        delegate.create(note)
        WebNotesStore.save(delegate.snapshot())
    }

    override suspend fun delete(noteId: String) {
        delegate.delete(noteId)
        WebNotesStore.save(delegate.snapshot())
    }

    override suspend fun getNote(noteId: String): NoteWithDoodleAndImage? = delegate.getNote(noteId)

    override fun observeNotes(folderId: String): Flow<List<NoteWithDoodleAndImage>> =
        delegate.observeNotes(folderId)

    override fun getNotesBySearch(query: String): Flow<List<NoteWithDoodleAndImage>> =
        delegate.getNotesBySearch(query)

    override fun getNoteByFlow(noteId: String): Flow<NoteWithDoodleAndImage?> =
        delegate.getNoteByFlow(noteId)

    override suspend fun childNoteIds(parentNoteId: String): List<String> =
        delegate.childNoteIds(parentNoteId)

    override suspend fun reparentChildrenToRoot(parentNoteId: String) {
        delegate.reparentChildrenToRoot(parentNoteId)
        WebNotesStore.save(delegate.snapshot())
    }

    override suspend fun deleteSubtree(noteId: String) {
        delegate.deleteSubtree(noteId)
        WebNotesStore.save(delegate.snapshot())
    }
}

/** Same write-through pattern for folders. */
internal class PersistentFoldersRepository(
    private val delegate: InMemoryFoldersRepository,
) : FoldersRepository {

    override fun observeFolders(): Flow<List<Folder>> = delegate.observeFolders()

    override suspend fun save(folder: Folder) {
        delegate.save(folder)
        WebFoldersStore.save(delegate.snapshot())
    }

    override suspend fun delete(folderId: String) {
        delegate.delete(folderId)
        WebFoldersStore.save(delegate.snapshot())
    }
}

internal class PersistentPreferencesRepository : PreferencesRepository {

    private val _theme = MutableStateFlow(loadTheme())
    override val theme: Flow<Int> = _theme.asStateFlow()

    override suspend fun setTheme(value: Int) {
        _theme.value = value
        try {
            localStorageSetItem(THEME_KEY, value.toString())
        } catch (_: Throwable) {
            // Storage unavailable — theme lives for the tab only.
        }
    }

    private fun loadTheme(): Int = try {
        localStorageGetItem(THEME_KEY)?.toIntOrNull() ?: THEME_SYSTEM
    } catch (_: Throwable) {
        THEME_SYSTEM
    }
}