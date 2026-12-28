package io.ak1.paper.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.ak1.paper.data.entity.BlockEntity
import io.ak1.paper.data.entity.DoodleEntity
import io.ak1.paper.data.entity.ImageEntity
import io.ak1.paper.data.local.AppDatabase
import io.ak1.paper.data.media.MediaFileStore
import io.ak1.paper.data.repository.FoldersRepositoryImpl
import io.ak1.paper.data.repository.NotesRepositoryImpl
import io.ak1.paper.data.repository.SyncLocalStoreImpl
import io.ak1.paper.data.repository.VersionsRepositoryImpl
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Folder
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.sync.SyncBlock
import io.ak1.paper.domain.sync.SyncDoodle
import io.ak1.paper.domain.sync.SyncFolder
import io.ak1.paper.domain.sync.SyncNote
import io.ak1.paper.domain.sync.SyncVersion
import io.ak1.paper.domain.model.VersionPolicy
import io.ak1.paper.domain.repository.BlocksRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** In-memory media files keyed by the uri this fake hands out. */
internal class FakeMediaFiles : MediaFileStore {
    val files = mutableMapOf<String, ByteArray>()

    override suspend fun read(uri: String): ByteArray? = files[uri]

    override suspend fun write(mediaId: String, bytes: ByteArray): String {
        val uri = "fake://$mediaId"
        files[uri] = bytes
        return uri
    }
}

/** Pins the SyncLocalStore invariants the sync engine relies on. */
class SyncLocalStoreTest {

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

    private fun store() = SyncLocalStoreImpl(db.syncDao(), FakeMediaFiles())
    private fun notesRepo() = NotesRepositoryImpl(db.noteDao(), db.doodleDao(), db.imageDao(), db.blockDao(), db.versionDao())

    private fun note(id: String, text: String = "body", updatedOn: Long = 100) =
        Note(noteId = id, folderId = DEFAULT_FOLDER_ID, description = text, updatedOn = updatedOn)

    @Test
    fun ackClearsDirtyAndStampsRevision() = runTest {
        notesRepo().create(note("n1"))
        val pushed = store().dirtyNotes().single()

        store().applyNoteAck("n1", pushed.updatedOn, revision = 9)

        assertTrue(store().dirtyNotes().isEmpty())
        assertEquals(0, store().dirtyWork.first())
    }

    @Test
    fun ackDoesNotClearARowEditedDuringThePush() = runTest {
        notesRepo().create(note("n1", updatedOn = 100))
        val pushed = store().dirtyNotes().single()
        // user edits while the batch is in flight
        notesRepo().create(note("n1", text = "edited", updatedOn = 200))

        store().applyNoteAck("n1", pushed.updatedOn, revision = 9)

        val stillDirty = store().dirtyNotes().single()
        assertEquals("edited", stillDirty.description)
    }

    @Test
    fun ackedTombstoneIsPurged() = runTest {
        val repo = notesRepo()
        repo.create(note("n1"))
        val pushed = store().dirtyNotes().single()
        store().applyNoteAck("n1", pushed.updatedOn, revision = 1) // synced
        repo.delete("n1") // tombstones (revision > 0)
        val tombstone = store().dirtyNotes().single()
        assertTrue(tombstone.deleted)

        store().applyNoteAck("n1", tombstone.updatedOn, revision = 2)

        assertTrue(store().dirtyNotes().isEmpty())
        assertNull(repo.getNote("n1"))
    }

    @Test
    fun remoteRowAppliesCleanAndVisible() = runTest {
        store().applyRemoteNote(
            SyncNote("n9", DEFAULT_FOLDER_ID, "from server", createdOn = 1, updatedOn = 50, deleted = false, revision = 7),
        )

        val visible = assertNotNull(notesRepo().getNote("n9"))
        assertEquals("from server", visible.note.description)
        assertTrue(store().dirtyNotes().isEmpty(), "remote rows must arrive clean")
    }

    @Test
    fun remoteRowLosesToNewerDirtyLocal() = runTest {
        notesRepo().create(note("n1", text = "local newer", updatedOn = 300))

        store().applyRemoteNote(
            SyncNote("n1", DEFAULT_FOLDER_ID, "server older", createdOn = 1, updatedOn = 200, deleted = false, revision = 3),
        )

        assertEquals("local newer", notesRepo().getNote("n1")?.note?.description)
        assertEquals(1, store().dirtyNotes().size, "local edit must stay queued for push")
    }

    @Test
    fun remoteRowOverwritesOlderDirtyLocal() = runTest {
        notesRepo().create(note("n1", text = "local older", updatedOn = 100))

        store().applyRemoteNote(
            SyncNote("n1", DEFAULT_FOLDER_ID, "server newer", createdOn = 1, updatedOn = 200, deleted = false, revision = 3),
        )

        assertEquals("server newer", notesRepo().getNote("n1")?.note?.description)
        assertTrue(store().dirtyNotes().isEmpty())
    }

    @Test
    fun remoteTombstoneHardDeletes() = runTest {
        notesRepo().create(note("n1", updatedOn = 100))
        val pushed = store().dirtyNotes().single()
        store().applyNoteAck("n1", pushed.updatedOn, revision = 1)

        store().applyRemoteNote(
            SyncNote("n1", DEFAULT_FOLDER_ID, "", createdOn = 1, updatedOn = 200, deleted = true, revision = 5),
        )

        assertNull(notesRepo().getNote("n1"))
        assertTrue(store().dirtyNotes().isEmpty())
    }

    // ---- nested pages (schema v10) ----

    private fun child(id: String, parent: String, updatedOn: Long = 100) =
        Note(noteId = id, folderId = DEFAULT_FOLDER_ID, description = "", parentNoteId = parent, updatedOn = updatedOn)

    @Test
    fun observeNotesShowsRootsOnly() = runTest {
        val repo = notesRepo()
        repo.create(note("root"))
        repo.create(child("sub", parent = "root"))

        assertEquals(listOf("root"), repo.observeNotes().first().map { it.note.noteId })
    }

    @Test
    fun childNoteIdsReturnsDirectChildrenOnly() = runTest {
        val repo = notesRepo()
        repo.create(note("root"))
        repo.create(child("a", parent = "root"))
        repo.create(child("b", parent = "root"))
        repo.create(child("grand", parent = "a"))

        assertEquals(setOf("a", "b"), repo.childNoteIds("root").toSet())
        assertEquals(listOf("grand"), repo.childNoteIds("a"))
    }

    @Test
    fun reparentChildrenPromotesThemToRoot() = runTest {
        val repo = notesRepo()
        repo.create(note("root"))
        repo.create(child("sub", parent = "root"))

        repo.reparentChildrenToRoot("root")

        assertEquals(setOf("root", "sub"), repo.observeNotes().first().map { it.note.noteId }.toSet())
        assertNull(repo.getNote("sub")?.note?.parentNoteId)
        assertTrue(store().dirtyNotes().any { it.noteId == "sub" && it.parentNoteId == null })
    }

    @Test
    fun deleteSubtreeTerminatesOnParentCycle() = runTest {
        val repo = notesRepo()
        // A cycle can only arrive via sync (creation always makes fresh
        // children); the walk must terminate and remove both notes.
        repo.create(child("a", parent = "b"))
        repo.create(child("b", parent = "a"))

        repo.deleteSubtree("a")

        assertNull(repo.getNote("a"))
        assertNull(repo.getNote("b"))
    }

    @Test
    fun deleteSubtreeHandlesDeepChains() = runTest {
        val repo = notesRepo()
        repo.create(note("level0"))
        (1..200).forEach { depth ->
            repo.create(child("level$depth", parent = "level${depth - 1}"))
        }

        repo.deleteSubtree("level0")

        assertNull(repo.getNote("level0"))
        assertNull(repo.getNote("level200"))
    }

    @Test
    fun deleteSubtreeRemovesWholeTreeButNotParent() = runTest {
        val repo = notesRepo()
        repo.create(note("root"))
        repo.create(child("sub", parent = "root"))
        repo.create(child("grand", parent = "sub"))

        repo.deleteSubtree("sub")

        assertNotNull(repo.getNote("root"))
        assertNull(repo.getNote("sub"))
        assertNull(repo.getNote("grand"))
    }

    @Test
    fun parentNoteIdSyncsBothDirections() = runTest {
        val repo = notesRepo()
        repo.create(child("sub", parent = "root"))
        assertEquals("root", store().dirtyNotes().single { it.noteId == "sub" }.parentNoteId)

        store().applyRemoteNote(
            SyncNote(
                "s2", DEFAULT_FOLDER_ID, "server child", parentNoteId = "root",
                createdOn = 1, updatedOn = 50, deleted = false, revision = 7,
            ),
        )
        assertEquals("root", repo.getNote("s2")?.note?.parentNoteId)
    }

    // ---- folders (schema v11) ----

    private fun foldersRepo() = FoldersRepositoryImpl(db.folderDao(), db.noteDao())

    private fun versionsRepo(blocks: BlocksRepository) =
        VersionsRepositoryImpl(db.versionDao(), blocks, notesRepo(), VersionPolicy())

    @Test
    fun versionCaptureIsDirtyAndSyncsBothDirections() = runTest {
        val notes = notesRepo()
        notes.create(note("n1"))
        val blocks = io.ak1.paper.data.repository.BlocksRepositoryImpl(db.blockDao(), db.noteDao())
        blocks.save(
            io.ak1.paper.domain.model.NoteBlock(
                noteId = "n1",
                type = io.ak1.paper.domain.model.BlockType.PARAGRAPH,
                orderKey = "V",
                markdown = "hello",
            ),
        )
        val versions = versionsRepo(blocks)
        val captured = versions.capture("n1", name = "draft")!!

        val dirty = store().dirtyVersions().single()
        assertEquals(captured.versionId, dirty.versionId)
        assertEquals("draft", dirty.name)
        assertTrue(dirty.blocksJson.contains("hello"))

        store().applyVersionAck(dirty.versionId, dirty.updatedOn, revision = 4)
        assertTrue(store().dirtyVersions().isEmpty())

        store().applyRemoteVersion(
            SyncVersion(
                "v-remote", "n1", name = null, origin = "manual",
                blocksJson = "[]", contentHash = "x", sizeBytes = 2,
                createdOn = 1, updatedOn = 50, deleted = false, revision = 7,
            ),
        )
        assertEquals(
            setOf(captured.versionId, "v-remote"),
            versions.observeVersions("n1").first().map { it.versionId }.toSet(),
        )
        assertTrue(store().dirtyVersions().isEmpty(), "remote versions must arrive clean")
    }

    @Test
    fun remoteNoteTombstoneCascadesToVersions() = runTest {
        val notes = notesRepo()
        notes.create(note("n1"))
        val blocks = io.ak1.paper.data.repository.BlocksRepositoryImpl(db.blockDao(), db.noteDao())
        val versions = versionsRepo(blocks)
        versions.capture("n1")

        store().applyRemoteNote(
            SyncNote("n1", DEFAULT_FOLDER_ID, "", null, createdOn = 1, updatedOn = 999, deleted = true, revision = 9),
        )

        assertTrue(versions.observeVersions("n1").first().isEmpty())
        assertTrue(store().dirtyVersions().isEmpty())
    }

    @Test
    fun folderSaveIsDirtyAndSyncsBothDirections() = runTest {
        val repo = foldersRepo()
        repo.save(Folder(id = "f1", name = "Work", updatedOn = 100))

        val dirty = store().dirtyFolders().single()
        assertEquals("Work", dirty.name)

        store().applyFolderAck("f1", dirty.updatedOn, revision = 4)
        assertTrue(store().dirtyFolders().isEmpty())

        store().applyRemoteFolder(
            SyncFolder("f2", "Travel", orderKey = "", createdOn = 1, updatedOn = 50, deleted = false, revision = 7),
        )
        assertEquals(
            setOf("f1", "f2"),
            repo.observeFolders().first().map { it.id }.toSet(),
        )
        assertTrue(store().dirtyFolders().isEmpty(), "remote folders must arrive clean")
    }

    @Test
    fun renameCarriesRevisionAcross() = runTest {
        val repo = foldersRepo()
        repo.save(Folder(id = "f1", name = "Work", updatedOn = 100))
        val pushed = store().dirtyFolders().single()
        store().applyFolderAck("f1", pushed.updatedOn, revision = 9)

        repo.save(Folder(id = "f1", name = "Projects", updatedOn = 200))

        val dirty = store().dirtyFolders().single()
        assertEquals("Projects", dirty.name)
        assertEquals(9, db.folderDao().getSyncedRevision("f1"))
    }

    @Test
    fun deleteFolderMovesNotesToDefaultAndTombstones() = runTest {
        val folders = foldersRepo()
        val notes = notesRepo()
        folders.save(Folder(id = "f1", name = "Work", updatedOn = 100))
        val pushed = store().dirtyFolders().single()
        store().applyFolderAck("f1", pushed.updatedOn, revision = 2) // synced → tombstone path
        notes.create(Note(noteId = "n1", folderId = "f1", description = "in work", updatedOn = 100))

        folders.delete("f1")

        // note moved home and queued for push
        val moved = notes.getNote("n1")!!.note
        assertEquals(DEFAULT_FOLDER_ID, moved.folderId)
        assertEquals(listOf("n1"), notes.observeNotes().first().map { it.note.noteId })
        // folder is a dirty tombstone awaiting propagation
        val tombstone = store().dirtyFolders().single()
        assertTrue(tombstone.deleted)
        assertTrue(folders.observeFolders().first().isEmpty())
    }

    @Test
    fun unsyncedFolderDeleteIsPurgedOutright() = runTest {
        val folders = foldersRepo()
        folders.save(Folder(id = "f1", name = "Scratch"))

        folders.delete("f1")

        assertTrue(store().dirtyFolders().isEmpty(), "never-synced folder needs no tombstone")
    }

    @Test
    fun defaultListAdoptsOrphanedNotes() = runTest {
        val folders = foldersRepo()
        val notes = notesRepo()
        // a note pointing at a folder this device doesn't have (yet, or anymore)
        notes.create(Note(noteId = "n1", folderId = "ghost-folder", description = "orphan", updatedOn = 100))
        notes.create(Note(noteId = "n2", folderId = DEFAULT_FOLDER_ID, description = "home", updatedOn = 90))
        folders.save(Folder(id = "f1", name = "Live", updatedOn = 100))
        notes.create(Note(noteId = "n3", folderId = "f1", description = "filed", updatedOn = 80))

        assertEquals(listOf("n1", "n2"), notes.observeNotes().first().map { it.note.noteId })
        assertEquals(listOf("n3"), notes.observeNotes("f1").first().map { it.note.noteId })
    }

    @Test
    fun remoteFolderTombstoneHardDeletes() = runTest {
        val folders = foldersRepo()
        folders.save(Folder(id = "f1", name = "Work", updatedOn = 100))
        val pushed = store().dirtyFolders().single()
        store().applyFolderAck("f1", pushed.updatedOn, revision = 2)

        store().applyRemoteFolder(
            SyncFolder("f1", "", orderKey = "", createdOn = 1, updatedOn = 200, deleted = true, revision = 5),
        )

        assertTrue(folders.observeFolders().first().isEmpty())
        assertTrue(store().dirtyFolders().isEmpty())
    }

    // ---- image blob queue (schema v9) ----

    private suspend fun seedImage(id: String, uri: String): ImageEntity {
        val image = ImageEntity(attachedNoteId = "n1", imageDesc = null, uri = uri)
            .also { it.imageId = id }
        db.imageDao().insert(image)
        return image
    }

    @Test
    fun blobUploadsOnlyAfterRowIsServerAcked() = runTest {
        val media = FakeMediaFiles()
        val store = SyncLocalStoreImpl(db.syncDao(), media)
        val image = seedImage("i1", uri = "fake://i1")
        media.files["fake://i1"] = byteArrayOf(5)

        // row not acked yet: bytes would orphan on the server
        assertEquals(emptyList(), store.imagesNeedingBlobUpload())

        db.syncDao().markImageSynced("i1", image.updatedOn, revision = 3)
        assertEquals(listOf("i1"), store.imagesNeedingBlobUpload())
        assertTrue(store.imageBlob("i1").contentEquals(byteArrayOf(5)))

        store.markImageBlobSynced("i1")
        assertEquals(emptyList(), store.imagesNeedingBlobUpload())
    }

    @Test
    fun remoteImageWithoutBytesQueuesDownloadAndStoreDoesNotDirtyRow() = runTest {
        val media = FakeMediaFiles()
        val store = SyncLocalStoreImpl(db.syncDao(), media)
        store.applyRemoteImage(
            io.ak1.paper.domain.sync.SyncImage("i2", "n1", null, 1, 50, deleted = false, revision = 7),
        )

        assertEquals(listOf("i2"), store.imagesNeedingBlobDownload())

        store.storeImageBlob("i2", byteArrayOf(1, 2))

        assertEquals(emptyList(), store.imagesNeedingBlobDownload())
        val row = db.imageDao().getImageById("i2")
        assertEquals("fake://i2", row?.uri)
        assertEquals(true, row?.blobSynced)
        assertEquals(false, row?.pendingSync, "blob download must not dirty the row")
        assertTrue(store.dirtyImages().isEmpty())
    }

    @Test
    fun pendingNoteIdsCoverEveryKindOfLocalState() = runTest {
        val store = SyncLocalStoreImpl(db.syncDao(), FakeMediaFiles())
        val repo = notesRepo()

        // n-note: dirty note row. n-block: clean note, dirty block.
        // n-blob: clean rows but image bytes not uploaded. n-clean: all synced.
        repo.create(note("n-note"))
        repo.create(note("n-block"))
        repo.create(note("n-blob"))
        repo.create(note("n-clean"))
        db.blockDao().insert(
            io.ak1.paper.data.entity.BlockEntity(
                attachedNoteId = "n-block", type = "paragraph", orderKey = "V", payload = "{}",
            ),
        )
        val image = ImageEntity(attachedNoteId = "n-blob", imageDesc = null, uri = "fake://i9")
            .also { it.imageId = "i9" }
        db.imageDao().insert(image)

        suspend fun ackNote(id: String) {
            val updatedOn = db.syncDao().dirtyNotes().first { it.noteId == id }.updatedOn
            db.syncDao().markNoteSynced(id, updatedOn, revision = 1)
        }
        ackNote("n-block")
        ackNote("n-blob")
        ackNote("n-clean")
        db.syncDao().markImageSynced("i9", image.updatedOn, revision = 2)

        // i9's bytes still haven't uploaded (blobSynced = 0) → n-blob pending
        assertEquals(setOf("n-note", "n-block", "n-blob"), store.pendingNoteIds.first())

        db.syncDao().markImageBlobSynced("i9")
        val block = db.syncDao().dirtyBlocks().single()
        db.syncDao().markBlockSynced(block.blockId, block.updatedOn, revision = 3)

        assertEquals(setOf("n-note"), store.pendingNoteIds.first())
    }

    @Test
    fun remoteRowUpdateKeepsLocalBlobState() = runTest {
        val media = FakeMediaFiles()
        val store = SyncLocalStoreImpl(db.syncDao(), media)
        val image = seedImage("i3", uri = "fake://i3")
        db.syncDao().markImageSynced("i3", image.updatedOn, revision = 1)
        store.markImageBlobSynced("i3")

        // a newer remote row (e.g. imageDesc edit elsewhere) must not reset blob state
        store.applyRemoteImage(
            io.ak1.paper.domain.sync.SyncImage("i3", "n1", "desc", 1, 999, deleted = false, revision = 9),
        )

        val row = db.imageDao().getImageById("i3")
        assertEquals("fake://i3", row?.uri)
        assertEquals(true, row?.blobSynced, "REPLACE must not re-queue an upload")
    }

    // ---- delete-wins: a remote tombstone discards a newer local edit ----

    @Test
    fun remoteNoteTombstoneWinsOverLocalEditAndCascadesToChildren() = runTest {
        val store = store()
        // Local note + block + doodle, freshly edited (dirty, newer than the
        // incoming delete) — the "device B edited after device A deleted" case.
        notesRepo().create(note("n1", text = "edited on B", updatedOn = 5_000))
        db.blockDao().insert(
            BlockEntity(attachedNoteId = "n1", type = "paragraph", orderKey = "V", payload = "{}")
                .also { it.blockId = "b1"; it.updatedOn = 5_000 },
        )
        db.doodleDao().insert(
            DoodleEntity(attachedNoteId = "n1", rawText = "strokes", uri = "")
                .also { it.doodleid = "d1"; it.updatedOn = 5_000 },
        )

        // Remote tombstone with an OLDER timestamp than the local edits.
        store.applyRemoteNote(
            SyncNote("n1", DEFAULT_FOLDER_ID, "", createdOn = 1, updatedOn = 100, deleted = true, revision = 9),
        )

        assertNull(notesRepo().getNote("n1"))
        assertEquals(emptyList(), db.blockDao().getBlocksByNote("n1"))
        assertNull(db.doodleDao().getDoodleById("d1"))
        // nothing left dirty to re-push — the local edits are discarded
        assertTrue(store.dirtyNotes().isEmpty())
        assertTrue(store.dirtyBlocks().isEmpty())
        assertTrue(store.dirtyDoodles().isEmpty())
    }

    @Test
    fun remoteBlockTombstoneWinsOverNewerLocalBlockEdit() = runTest {
        val store = store()
        db.blockDao().insert(
            BlockEntity(attachedNoteId = "n1", type = "paragraph", orderKey = "V", payload = "{}")
                .also { it.blockId = "b1"; it.updatedOn = 9_999 },
        )

        // Older tombstone still wins — delete is authoritative regardless of LWW.
        store.applyRemoteBlock(SyncBlock("b1", "n1", "paragraph", "V", "{}", 1, 100, deleted = true, revision = 3))

        assertNull(db.blockDao().getBlockById("b1"))
        assertTrue(store.dirtyBlocks().isEmpty())
    }
}
