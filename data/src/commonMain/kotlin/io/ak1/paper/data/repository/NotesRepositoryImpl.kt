@file:OptIn(ExperimentalTime::class)

package io.ak1.paper.data.repository

import io.ak1.paper.data.local.BlockDao
import io.ak1.paper.data.local.DoodleDao
import io.ak1.paper.data.local.ImageDao
import io.ak1.paper.data.local.NoteDao
import io.ak1.paper.data.local.VersionDao
import io.ak1.paper.data.mapper.toDomain
import io.ak1.paper.data.mapper.toEntity
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.NotesRepository
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class NotesRepositoryImpl(
    private val noteDao: NoteDao,
    private val doodleDao: DoodleDao,
    private val imageDao: ImageDao,
    private val blockDao: BlockDao,
    private val versionDao: VersionDao,
) : NotesRepository {

    // Mutations run NonCancellable: they're multi-statement now, and the caller
    // is often a ViewModel whose scope dies mid-write when its screen is popped
    // (save-on-back). A started write must land whole.

    override suspend fun create(note: Note) = withContext(NonCancellable) {
        // REPLACE writes the full row, so carry the server revision across the
        // upsert; the entity defaults re-mark it dirty and clear any tombstone
        // (which is exactly what undo-by-recreate relies on).
        val entity = note.toEntity()
        entity.syncedRevision = noteDao.getSyncedRevision(note.noteId) ?: 0
        noteDao.insert(entity)
    }

    override suspend fun getNote(noteId: String): NoteWithDoodleAndImage? =
        noteDao.getNoteById(noteId)?.toDomain()

    override suspend fun delete(noteId: String) = withContext(NonCancellable) {
        val now = Clock.System.now().toEpochMilliseconds()
        noteDao.tombstone(noteId, now)
        noteDao.purgeUnsynced(noteId)
        doodleDao.tombstoneByNote(noteId, now)
        doodleDao.purgeUnsyncedByNote(noteId)
        imageDao.tombstoneByNote(noteId, now)
        imageDao.purgeUnsyncedByNote(noteId)
        blockDao.tombstoneByNote(noteId, now)
        blockDao.tombstoneUnsyncedQuietlyByNote(noteId, now)
        // A deleted note keeps no history (schema v12).
        versionDao.tombstoneByNote(noteId, now)
        versionDao.purgeUnsyncedByNote(noteId)
    }

    override suspend fun childNoteIds(parentNoteId: String): List<String> =
        noteDao.childNoteIds(parentNoteId)

    override suspend fun reparentChildrenToRoot(parentNoteId: String) = withContext(NonCancellable) {
        noteDao.reparentChildrenToRoot(parentNoteId, Clock.System.now().toEpochMilliseconds())
    }

    // The tree is walked locally (this device drives the whole subtree
    // delete); each node tombstones through delete(), which the sync engine
    // propagates per-row. Iterative with a visited-set on purpose: nesting
    // depth is unbounded by design, and parentNoteId is untrusted sync input —
    // a cycle pushed by a buggy client must terminate, not recurse forever.
    override suspend fun deleteSubtree(noteId: String): Unit = withContext(NonCancellable) {
        val pending = ArrayDeque(listOf(noteId))
        val visited = mutableSetOf<String>()
        while (pending.isNotEmpty()) {
            val id = pending.removeFirst()
            if (!visited.add(id)) continue
            pending.addAll(noteDao.childNoteIds(id))
            delete(id)
        }
    }

    override fun observeNotes(folderId: String): Flow<List<NoteWithDoodleAndImage>> =
        (
            if (folderId == DEFAULT_FOLDER_ID) noteDao.getDefaultAndOrphanRootNotes(DEFAULT_FOLDER_ID)
            else noteDao.getRootNotesByFolderId(folderId)
            ).map { rows -> rows.map { it.toDomain() } }

    override fun getNotesBySearch(query: String): Flow<List<NoteWithDoodleAndImage>> =
        noteDao.getNotesBySearch(query).map { rows -> rows.map { it.toDomain() } }

    override fun getNoteByFlow(noteId: String): Flow<NoteWithDoodleAndImage?> =
        noteDao.getNoteByIdByFlow(noteId).map { it?.toDomain() }
}
