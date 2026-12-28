package io.ak1.paper.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.ak1.paper.data.entity.BlockEntity
import io.ak1.paper.data.local.AppDatabase
import io.ak1.paper.domain.util.OrderKeys
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/**
 * Pins schema-v8 block semantics: lexicographic orderKey ordering at the SQL
 * layer (must agree with OrderKeys' Kotlin comparison), and the v7 deletion
 * split (tombstone server-seen rows, purge never-synced rows) applied to
 * blocks.
 */
class BlockDaoTest {

    private lateinit var db: AppDatabase

    @BeforeTest
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder<AppDatabase>()
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.Default)
            .build()
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    private fun block(noteId: String, orderKey: String, type: String = "paragraph") =
        BlockEntity(attachedNoteId = noteId, type = type, orderKey = orderKey, payload = "{}")

    @Test
    fun blocksComeBackSortedByOrderKeyRegardlessOfInsertOrder() = runTest {
        val dao = db.blockDao()
        val first = OrderKeys.FIRST
        val third = OrderKeys.between(first, null)
        val second = OrderKeys.between(first, third)

        dao.insert(block("n1", third, type = "todo"))
        dao.insert(block("n1", first))
        dao.insert(block("n1", second, type = "image"))
        dao.insert(block("other", OrderKeys.FIRST))

        val blocks = dao.getBlocksByNote("n1")
        assertEquals(listOf(first, second, third), blocks.map { it.orderKey })
        assertEquals(listOf("paragraph", "image", "todo"), blocks.map { it.type })
    }

    @Test
    fun newBlocksAreBornDirtyAndVisible() = runTest {
        val dao = db.blockDao()
        val b = block("n1", OrderKeys.FIRST)
        dao.insert(b)

        assertEquals(1, db.syncDao().dirtyBlocks().size)
        assertEquals(1L, db.syncDao().dirtyCount().first())
        assertNotNull(dao.getBlockById(b.blockId))
    }

    @Test
    fun syncedBlocksTombstoneDirtyAndUnsyncedBlocksTombstoneQuietly() = runTest {
        val dao = db.blockDao()
        val unsynced = block("n1", OrderKeys.FIRST)
        val synced = block("n1", OrderKeys.between(OrderKeys.FIRST, null))
        dao.insert(unsynced)
        dao.insert(synced)
        db.syncDao().markBlockSynced(synced.blockId, synced.updatedOn, revision = 5)

        // both statements run unconditionally; they are disjoint on syncedRevision
        dao.tombstone(unsynced.blockId, now = 111)
        dao.tombstoneUnsyncedQuietly(unsynced.blockId, now = 111)
        dao.tombstone(synced.blockId, now = 222)
        dao.tombstoneUnsyncedQuietly(synced.blockId, now = 222)

        assertNull(dao.getBlockById(unsynced.blockId))
        assertNull(dao.getBlockById(synced.blockId))
        // only the server-seen tombstone is dirty; the quiet one never pushes
        val dirty = db.syncDao().dirtyBlocks()
        assertEquals(listOf(synced.blockId), dirty.map { it.blockId })
        assertEquals(true, dirty.single().deleted)
        assertEquals(222, dirty.single().updatedOn)
        // both rows survive as the lazy-backfill guard
        assertEquals(2L, dao.countAllForNote("n1"))
    }

    @Test
    fun noteWideDeletionSplitsPerRowLikeSingleDeletion() = runTest {
        val dao = db.blockDao()
        val unsynced = block("n1", OrderKeys.FIRST)
        val synced = block("n1", OrderKeys.between(OrderKeys.FIRST, null))
        dao.insert(unsynced)
        dao.insert(synced)
        db.syncDao().markBlockSynced(synced.blockId, synced.updatedOn, revision = 3)

        dao.tombstoneByNote("n1", now = 999)
        dao.tombstoneUnsyncedQuietlyByNote("n1", now = 999)

        assertEquals(0, dao.getBlocksByNote("n1").size)
        assertEquals(listOf(synced.blockId), db.syncDao().dirtyBlocks().map { it.blockId })
        assertEquals(2L, dao.countAllForNote("n1"))
    }
}
