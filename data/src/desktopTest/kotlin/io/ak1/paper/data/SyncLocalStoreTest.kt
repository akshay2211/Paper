package io.ak1.paper.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.ak1.paper.data.local.AppDatabase
import io.ak1.paper.data.repository.NotesRepositoryImpl
import io.ak1.paper.data.repository.SyncLocalStoreImpl
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.sync.SyncNote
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

    private fun store() = SyncLocalStoreImpl(db.syncDao())
    private fun notesRepo() = NotesRepositoryImpl(db.noteDao(), db.doodleDao(), db.imageDao(), db.blockDao())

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
}
