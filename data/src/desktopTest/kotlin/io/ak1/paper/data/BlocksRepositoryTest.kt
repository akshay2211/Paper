package io.ak1.paper.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.ak1.paper.data.entity.DoodleEntity
import io.ak1.paper.data.entity.ImageEntity
import io.ak1.paper.data.entity.NoteEntity
import io.ak1.paper.data.local.AppDatabase
import io.ak1.paper.data.repository.BlocksRepositoryImpl
import io.ak1.paper.domain.model.BlockType
import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.util.OrderKeys
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest

class BlocksRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: BlocksRepositoryImpl

    @BeforeTest
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder<AppDatabase>()
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.Default)
            .build()
        repo = BlocksRepositoryImpl(db.blockDao(), db.noteDao())
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    private suspend fun seedLegacyNote(id: String, description: String = "hello **world**") {
        db.noteDao().insert(NoteEntity(folderId = "default", description = description).also { it.noteId = id })
    }

    @Test
    fun backfillDerivesBlocksFromLegacyFields() = runTest {
        seedLegacyNote("n1")
        val doodle = DoodleEntity(attachedNoteId = "n1", rawText = "strokes", uri = "")
        val image = ImageEntity(attachedNoteId = "n1", imageDesc = null, uri = "")
        db.doodleDao().insert(doodle)
        db.imageDao().insert(image)

        repo.ensureBlocks("n1")
        val blocks = repo.getBlocks("n1")

        assertEquals(
            listOf(BlockType.PARAGRAPH, BlockType.DOODLE, BlockType.IMAGE),
            blocks.map { it.type },
        )
        assertEquals("hello **world**", blocks[0].markdown)
        assertEquals(doodle.doodleid, blocks[1].mediaId)
        assertEquals(image.imageId, blocks[2].mediaId)
        assertEquals(blocks.map { it.orderKey }.sorted(), blocks.map { it.orderKey })
    }

    @Test
    fun backfillSkipsTombstonedMediaAndBlankBody() = runTest {
        seedLegacyNote("n1", description = "   ")
        val doodle = DoodleEntity(attachedNoteId = "n1", rawText = "strokes", uri = "").also { it.deleted = true }
        db.doodleDao().insert(doodle)

        repo.ensureBlocks("n1")
        assertEquals(emptyList(), repo.getBlocks("n1"))
    }

    @Test
    fun backfillRunsOnceEvenAfterUserDeletesEverything() = runTest {
        seedLegacyNote("n1")
        repo.ensureBlocks("n1")
        val block = repo.getBlocks("n1").single()

        repo.delete(block.blockId)
        assertEquals(emptyList(), repo.getBlocks("n1"))

        // reopening must not resurrect the legacy description
        repo.ensureBlocks("n1")
        assertEquals(emptyList(), repo.getBlocks("n1"))
    }

    @Test
    fun savePreservesServerRevisionAndRemarksDirty() = runTest {
        val block = NoteBlock(
            noteId = "n1",
            type = BlockType.TODO,
            orderKey = OrderKeys.FIRST,
            markdown = "task",
            checked = false,
            indent = 1,
        )
        repo.save(block)
        val pushed = db.syncDao().dirtyBlocks().single()
        db.syncDao().markBlockSynced(block.blockId, pushed.updatedOn, revision = 9)
        assertEquals(0, db.syncDao().dirtyBlocks().size)

        repo.save(block.copy(checked = true))

        val row = db.syncDao().dirtyBlocks().single()
        assertEquals(9, row.syncedRevision)
        assertEquals(true, row.pendingSync)
        val reloaded = repo.getBlocks("n1").single()
        assertEquals(true, reloaded.checked)
        assertEquals(1, reloaded.indent)
        assertEquals("task", reloaded.markdown)
    }

    @Test
    fun payloadRoundTripsEveryField() = runTest {
        val block = NoteBlock(
            noteId = "n1",
            type = BlockType.IMAGE,
            orderKey = OrderKeys.FIRST,
            mediaId = "img-7",
            widthFraction = 0.55f,
        )
        repo.save(block)
        val reloaded = repo.getBlocks("n1").single()
        assertEquals("img-7", reloaded.mediaId)
        assertEquals(0.55f, reloaded.widthFraction)
        assertEquals(BlockType.IMAGE, reloaded.type)
        assertTrue(reloaded.updatedOn >= block.createdOn)
    }

    @Test
    fun deleteAllForNoteAppliesDeletionSplit() = runTest {
        val a = NoteBlock(noteId = "n1", type = BlockType.PARAGRAPH, orderKey = OrderKeys.FIRST)
        val b = NoteBlock(noteId = "n1", type = BlockType.PARAGRAPH, orderKey = OrderKeys.between(OrderKeys.FIRST, null))
        repo.save(a)
        repo.save(b)
        val pushedA = db.syncDao().dirtyBlocks().first { it.blockId == a.blockId }
        db.syncDao().markBlockSynced(a.blockId, pushedA.updatedOn, revision = 2)

        repo.deleteAllForNote("n1")

        assertEquals(emptyList(), repo.getBlocks("n1"))
        // synced row tombstoned (still dirty), unsynced row purged outright
        assertEquals(listOf(a.blockId), db.syncDao().dirtyBlocks().map { it.blockId })
    }
}
