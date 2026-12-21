package io.ak1.paper.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.ak1.paper.data.entity.NoteEntity
import io.ak1.paper.data.local.AppDatabase
import io.ak1.paper.data.repository.BlocksRepositoryImpl
import io.ak1.paper.data.repository.NotesRepositoryImpl
import io.ak1.paper.data.repository.VersionsRepositoryImpl
import io.ak1.paper.domain.model.BlockType
import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.model.VersionOrigin
import io.ak1.paper.domain.model.VersionPolicy
import io.ak1.paper.domain.util.OrderKeys
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class VersionsRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var blocks: BlocksRepositoryImpl
    private lateinit var notes: NotesRepositoryImpl
    private lateinit var versions: VersionsRepositoryImpl

    @BeforeTest
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder<AppDatabase>()
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.Default)
            .build()
        blocks = BlocksRepositoryImpl(db.blockDao(), db.noteDao())
        notes = NotesRepositoryImpl(db.noteDao(), db.doodleDao(), db.imageDao(), db.blockDao(), db.versionDao())
        versions = VersionsRepositoryImpl(db.versionDao(), blocks, notes, VersionPolicy(maxVersionsPerNote = 3))
    }

    @AfterTest
    fun tearDown() {
        db.close()
    }

    private suspend fun seedNote(id: String, vararg lines: String) {
        db.noteDao().insert(NoteEntity(folderId = "default", description = "").also { it.noteId = id })
        var key: String? = null
        blocks.saveAll(
            lines.map { line ->
                key = OrderKeys.between(key, null)
                NoteBlock(noteId = id, type = BlockType.PARAGRAPH, orderKey = key!!, markdown = line)
            },
        )
    }

    @Test
    fun captureStoresSnapshotMetadata() = runTest {
        seedNote("n1", "alpha", "beta")

        val version = versions.capture("n1", name = "  first draft  ")

        assertNotNull(version)
        assertEquals("first draft", version.name)
        assertEquals(VersionOrigin.MANUAL, version.origin)
        assertTrue(version.sizeBytes > 0)
        assertEquals(listOf(version.versionId), versions.observeVersions("n1").first().map { it.versionId })
    }

    @Test
    fun captureDedupesUnchangedContent() = runTest {
        seedNote("n1", "alpha")

        assertNotNull(versions.capture("n1"))
        assertNull(versions.capture("n1"), "identical content must not create a second version")

        blocks.save(NoteBlock(noteId = "n1", type = BlockType.PARAGRAPH, orderKey = "zz", markdown = "more"))
        assertNotNull(versions.capture("n1"), "changed content captures again")
        assertEquals(2, versions.observeVersions("n1").first().size)
    }

    @Test
    fun captureUnknownNoteIsNull() = runTest {
        assertNull(versions.capture("ghost"))
    }

    @Test
    fun versionBlocksRoundTripWithFreshIds() = runTest {
        seedNote("n1", "alpha")
        blocks.save(
            NoteBlock(noteId = "n1", type = BlockType.TODO, orderKey = "m", markdown = "task", checked = true, indent = 1),
        )
        val liveIds = blocks.getBlocks("n1").map { it.blockId }.toSet()

        val version = versions.capture("n1")!!
        val frozen = versions.getBlocks(version.versionId)!!

        assertEquals(listOf(BlockType.PARAGRAPH, BlockType.TODO), frozen.map { it.type })
        val todo = frozen.single { it.type == BlockType.TODO }
        assertEquals("task", todo.markdown)
        assertTrue(todo.checked)
        assertEquals(1, todo.indent)
        assertTrue(frozen.none { it.blockId in liveIds }, "snapshot decode mints fresh blockIds")
    }

    @Test
    fun pruneEvictsPrerestoreFirstThenOldest() = runTest {
        seedNote("n1", "v1")

        // Oldest version is a PRERESTORE safety snapshot…
        val safety = versions.capture("n1", origin = VersionOrigin.PRERESTORE)!!
        // …then three manual saves, each after a content change (cap is 3).
        val manuals = (1..3).map { i ->
            blocks.save(NoteBlock(noteId = "n1", type = BlockType.PARAGRAPH, orderKey = "z$i", markdown = "edit $i"))
            versions.capture("n1", name = "save $i")!!
        }

        val live = versions.observeVersions("n1").first()
        assertEquals(3, live.size)
        assertTrue(live.none { it.versionId == safety.versionId }, "safety snapshot evicted before any manual save")
        assertEquals(manuals.map { it.versionId }.toSet(), live.map { it.versionId }.toSet())
    }

    @Test
    fun restoreReplacesBlocksAndWritesDescription() = runTest {
        seedNote("n1", "old line")
        val version = versions.capture("n1", name = "good state")!!

        // Mutate past the snapshot.
        blocks.deleteAllForNote("n1")
        blocks.save(NoteBlock(noteId = "n1", type = BlockType.HEADING1, orderKey = "a", markdown = "new title"))

        versions.restore(version.versionId)

        val restored = blocks.getBlocks("n1")
        assertEquals(listOf("old line"), restored.map { it.markdown })
        assertEquals("old line", notes.getNote("n1")!!.note.description)

        // The replaced state survived as an automatic safety snapshot.
        val history = versions.observeVersions("n1").first()
        assertTrue(history.any { it.origin == VersionOrigin.PRERESTORE })
    }

    @Test
    fun restoredBlocksAreNewRowsNotResurrectedOnes() = runTest {
        seedNote("n1", "alpha")
        val originalIds = blocks.getBlocks("n1").map { it.blockId }.toSet()
        val version = versions.capture("n1")!!

        versions.restore(version.versionId)

        val afterIds = blocks.getBlocks("n1").map { it.blockId }.toSet()
        assertTrue(afterIds.intersect(originalIds).isEmpty(), "restore must mint new blockIds")
        assertNotEquals(0, afterIds.size)
    }

    @Test
    fun noteDeleteCascadesToVersions() = runTest {
        seedNote("n1", "alpha")
        versions.capture("n1")
        assertEquals(1, versions.observeVersions("n1").first().size)

        notes.delete("n1")

        assertTrue(versions.observeVersions("n1").first().isEmpty())
    }

    @Test
    fun deleteRemovesASingleVersion() = runTest {
        seedNote("n1", "alpha")
        val version = versions.capture("n1")!!

        versions.delete(version.versionId)

        assertTrue(versions.observeVersions("n1").first().isEmpty())
        assertNull(versions.getBlocks(version.versionId))
    }
}
