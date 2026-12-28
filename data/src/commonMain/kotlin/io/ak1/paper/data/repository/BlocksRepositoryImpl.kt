@file:OptIn(ExperimentalTime::class)

package io.ak1.paper.data.repository

import io.ak1.paper.data.local.BlockDao
import io.ak1.paper.data.local.NoteDao
import io.ak1.paper.data.mapper.toDomain
import io.ak1.paper.data.mapper.toEntity
import io.ak1.paper.domain.model.BlockType
import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.repository.BlocksRepository
import io.ak1.paper.domain.util.OrderKeys
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class BlocksRepositoryImpl(
    private val blockDao: BlockDao,
    private val noteDao: NoteDao,
) : BlocksRepository {

    // One editor opens one note at a time, but ensure+insert isn't atomic —
    // serialize backfills so a double open can't duplicate them.
    private val backfillMutex = Mutex()

    override suspend fun ensureBlocks(noteId: String): Unit = backfillMutex.withLock {
        if (blockDao.countAllForNote(noteId) > 0L) return
        val note = noteDao.getNoteById(noteId) ?: return
        val blocks = mutableListOf<NoteBlock>()
        var key: String? = null

        fun nextKey(): String = OrderKeys.between(key, null).also { key = it }

        // One paragraph block per line. A block must not carry embedded
        // newlines: editing one would fire the newline-split handler, which
        // doesn't converge on web and froze the tab. The description is the
        // block editor's own line-joined writeback, so splitting on '\n'
        // round-trips it back into blocks.
        note.note.description.split('\n').filter { it.isNotBlank() }.forEach { line ->
            blocks += NoteBlock(
                noteId = noteId,
                type = BlockType.PARAGRAPH,
                orderKey = nextKey(),
                markdown = line,
            )
        }
        // @Relation can't carry a WHERE clause — skip tombstoned media here.
        note.doodleList.filter { !it.deleted }.forEach { doodle ->
            blocks += NoteBlock(
                noteId = noteId,
                type = BlockType.DOODLE,
                orderKey = nextKey(),
                mediaId = doodle.doodleid,
            )
        }
        note.imageList.filter { !it.deleted }.forEach { image ->
            blocks += NoteBlock(
                noteId = noteId,
                type = BlockType.IMAGE,
                orderKey = nextKey(),
                mediaId = image.imageId,
            )
        }
        if (blocks.isNotEmpty()) {
            withContext(NonCancellable) { blockDao.insertAll(blocks.map { it.toEntity() }) }
        }
    }

    override suspend fun getBlocks(noteId: String): List<NoteBlock> =
        blockDao.getBlocksByNote(noteId).mapNotNull { it.toDomain() }

    override suspend fun getAllBlocksIncludingDeleted(noteId: String): List<NoteBlock> =
        blockDao.getAllBlocksByNote(noteId).mapNotNull { it.toDomain() }

    override fun observeBlocks(noteId: String): Flow<List<NoteBlock>> =
        blockDao.getBlocksByNoteFlow(noteId).map { rows -> rows.mapNotNull { it.toDomain() } }

    override suspend fun save(block: NoteBlock) = withContext(NonCancellable) {
        blockDao.insert(block.toSyncPreservingEntity())
    }

    override suspend fun saveAll(blocks: List<NoteBlock>) = withContext(NonCancellable) {
        blocks.forEach { blockDao.insert(it.toSyncPreservingEntity()) }
    }

    override suspend fun delete(blockId: String) = withContext(NonCancellable) {
        val now = Clock.System.now().toEpochMilliseconds()
        blockDao.tombstone(blockId, now)
        blockDao.tombstoneUnsyncedQuietly(blockId, now)
    }

    override suspend fun deleteAllForNote(noteId: String) = withContext(NonCancellable) {
        val now = Clock.System.now().toEpochMilliseconds()
        blockDao.tombstoneByNote(noteId, now)
        blockDao.tombstoneUnsyncedQuietlyByNote(noteId, now)
    }

    // REPLACE writes the full row: carry the server revision across the upsert
    // (entity defaults re-mark it dirty), and stamp updatedOn for LWW.
    private suspend fun NoteBlock.toSyncPreservingEntity() =
        copy(updatedOn = Clock.System.now().toEpochMilliseconds()).toEntity().also {
            it.syncedRevision = blockDao.getSyncedRevision(blockId) ?: 0
        }
}
