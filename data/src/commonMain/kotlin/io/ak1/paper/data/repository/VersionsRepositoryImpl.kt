@file:OptIn(ExperimentalTime::class)

package io.ak1.paper.data.repository

import io.ak1.paper.data.entity.NoteVersionEntity
import io.ak1.paper.data.local.VersionDao
import io.ak1.paper.data.mapper.decodeVersionBlocks
import io.ak1.paper.data.mapper.encodeVersionBlocks
import io.ak1.paper.data.mapper.toDomain
import io.ak1.paper.data.mapper.versionContentHash
import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.model.NoteVersion
import io.ak1.paper.domain.model.VersionOrigin
import io.ak1.paper.domain.model.VersionPolicy
import io.ak1.paper.domain.repository.BlocksRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.VersionsRepository
import io.ak1.paper.domain.util.toDescriptionMarkdown
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Built on the domain repositories rather than raw DAOs where it can be:
 * [BlocksRepository.deleteAllForNote] already knows the tombstone-vs-purge
 * split and [NotesRepository.create] carries the server revision across the
 * description write-back, so restore inherits the sync rules for free.
 */
class VersionsRepositoryImpl(
    private val versionDao: VersionDao,
    private val blocksRepository: BlocksRepository,
    private val notesRepository: NotesRepository,
    private val policy: VersionPolicy,
) : VersionsRepository {

    // capture-inside-restore plus a concurrent manual capture must not
    // interleave their read-blocks/write-version steps.
    private val mutationMutex = Mutex()

    override fun observeVersions(noteId: String): Flow<List<NoteVersion>> =
        versionDao.observeByNote(noteId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun capture(noteId: String, name: String?, origin: VersionOrigin): NoteVersion? =
        mutationMutex.withLock { captureLocked(noteId, name, origin) }

    private suspend fun captureLocked(noteId: String, name: String?, origin: VersionOrigin): NoteVersion? =
        withContext(NonCancellable) {
            notesRepository.getNote(noteId) ?: return@withContext null
            val json = encodeVersionBlocks(blocksRepository.getBlocks(noteId))
            val hash = versionContentHash(json)
            if (versionDao.latestForNote(noteId)?.contentHash == hash) return@withContext null

            val entity = NoteVersionEntity(
                noteId = noteId,
                name = name?.trim()?.takeIf { it.isNotEmpty() },
                origin = origin.wire,
                blocksJson = json,
                contentHash = hash,
                sizeBytes = json.encodeToByteArray().size.toLong(),
            )
            versionDao.insert(entity)
            prune(noteId)
            entity.toDomain()
        }

    override suspend fun getBlocks(versionId: String): List<NoteBlock>? {
        val version = versionDao.getById(versionId) ?: return null
        return decodeVersionBlocks(version.blocksJson, version.noteId)
    }

    override suspend fun restore(versionId: String): Unit = mutationMutex.withLock {
        withContext(NonCancellable) {
            val version = versionDao.getById(versionId) ?: return@withContext
            val note = notesRepository.getNote(version.noteId)?.note ?: return@withContext

            // Safety net first: the state being replaced becomes a version
            // itself (deduped away if the latest version already equals it).
            captureLocked(version.noteId, name = null, origin = VersionOrigin.PRERESTORE)

            val blocks = decodeVersionBlocks(version.blocksJson, version.noteId)
            blocksRepository.deleteAllForNote(version.noteId)
            blocksRepository.saveAll(blocks)
            notesRepository.create(
                note.copy(
                    description = blocks.toDescriptionMarkdown(),
                    updatedOn = Clock.System.now().toEpochMilliseconds(),
                ),
            )
        }
    }

    override suspend fun delete(versionId: String): Unit = withContext(NonCancellable) {
        val now = Clock.System.now().toEpochMilliseconds()
        versionDao.tombstone(versionId, now)
        versionDao.purgeUnsynced(versionId)
    }

    override suspend fun deleteAllForNote(noteId: String): Unit = withContext(NonCancellable) {
        val now = Clock.System.now().toEpochMilliseconds()
        versionDao.tombstoneByNote(noteId, now)
        versionDao.purgeUnsyncedByNote(noteId)
    }

    // Evict past the cap: PRERESTORE snapshots first (oldest first), then the
    // oldest of the rest — named manual saves survive longest.
    private suspend fun prune(noteId: String) {
        val live = versionDao.liveByNote(noteId)
        val excess = live.size - policy.maxVersionsPerNote
        if (excess <= 0) return
        val (safety, saves) = live.partition { it.origin == VersionOrigin.PRERESTORE.wire }
        (safety.sortedBy { it.createdOn } + saves.sortedBy { it.createdOn })
            .take(excess)
            .forEach { delete(it.versionId) }
    }
}
