package io.ak1.paper.data

import androidx.room.Room
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.ak1.paper.data.local.AppDatabase
import io.ak1.paper.data.repository.BlocksRepositoryImpl
import io.ak1.paper.data.repository.DoodlesRepositoryImpl
import io.ak1.paper.data.repository.ImageRepositoryImpl
import io.ak1.paper.data.repository.NotesRepositoryImpl
import io.ak1.paper.data.repository.UndoableNoteDeletionImpl
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Doodle
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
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

/**
 * Pins the schema-v7 sync semantics at the repository/DAO boundary:
 * never-synced rows hard-delete, server-seen rows tombstone (hidden from
 * every read, updatedOn bumped for LWW), and local writes stay dirty while
 * preserving the server revision across REPLACE upserts.
 */
class SyncMetadataTest {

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

    private fun notesRepo() = NotesRepositoryImpl(db.noteDao(), db.doodleDao(), db.imageDao(), db.blockDao(), db.versionDao())

    private fun note(id: String, text: String = "body") =
        Note(noteId = id, folderId = DEFAULT_FOLDER_ID, description = text)

    /** Simulates the sync engine acking a pushed row. */
    private suspend fun markNoteSynced(id: String, revision: Long) {
        db.useWriterConnection { conn ->
            conn.usePrepared(
                "UPDATE notes_table SET pendingSync = 0, syncedRevision = $revision WHERE noteId = '$id'",
            ) { it.step() }
        }
    }

    private suspend fun noteRow(id: String): Triple<Boolean, Boolean, Long>? =
        db.useReaderConnection { conn ->
            conn.usePrepared(
                "SELECT deleted, pendingSync, syncedRevision FROM notes_table WHERE noteId = '$id'",
            ) { stmt ->
                if (stmt.step()) {
                    Triple(stmt.getLong(0) == 1L, stmt.getLong(1) == 1L, stmt.getLong(2))
                } else {
                    null
                }
            }
        }

    @Test
    fun newRowsAreBornDirtyAndUnsynced() = runTest {
        notesRepo().create(note("n1"))

        val (deleted, dirty, revision) = assertNotNull(noteRow("n1"))
        assertEquals(false, deleted)
        assertEquals(true, dirty)
        assertEquals(0L, revision)
    }

    @Test
    fun deletingANeverSyncedNotePurgesTheRow() = runTest {
        val repo = notesRepo()
        repo.create(note("n1"))

        repo.delete("n1")

        assertNull(noteRow("n1"), "never-synced rows need no tombstone")
    }

    @Test
    fun deletingASyncedNoteLeavesADirtyTombstone() = runTest {
        val repo = notesRepo()
        repo.create(note("n1"))
        markNoteSynced("n1", revision = 7)

        repo.delete("n1")

        val (deleted, dirty, revision) = assertNotNull(noteRow("n1"))
        assertTrue(deleted, "server-seen rows must tombstone so the deletion syncs")
        assertTrue(dirty)
        assertEquals(7L, revision)
        assertNull(repo.getNote("n1"))
        assertTrue(repo.observeNotes().first().isEmpty())
        assertTrue(repo.getNotesBySearch("body").first().isEmpty())
        assertNull(repo.getNoteByFlow("n1").first())
    }

    @Test
    fun editingASyncedNoteKeepsItsRevisionAndMarksItDirty() = runTest {
        val repo = notesRepo()
        repo.create(note("n1"))
        markNoteSynced("n1", revision = 3)

        repo.create(note("n1", text = "edited"))

        val (deleted, dirty, revision) = assertNotNull(noteRow("n1"))
        assertEquals(false, deleted)
        assertTrue(dirty, "every local write must re-mark the row for sync")
        assertEquals(3L, revision, "REPLACE upserts must not reset the server revision")
    }

    @Test
    fun undoRestoresATombstonedNoteWithItsRevision() = runTest {
        val repo = notesRepo()
        val doodles = DoodlesRepositoryImpl(db.doodleDao())
        val undoable = UndoableNoteDeletionImpl(repo, doodles, ImageRepositoryImpl(db.imageDao()), BlocksRepositoryImpl(db.blockDao(), db.noteDao()))
        repo.create(note("n1"))
        doodles.create(Doodle(doodleId = "d1", attachedNoteId = "n1", rawText = "{}"))
        markNoteSynced("n1", revision = 5)
        val snapshot = assertNotNull(repo.getNote("n1"))

        undoable.delete(snapshot)
        assertNull(repo.getNote("n1"))
        undoable.undo()

        val restored = assertNotNull(repo.getNote("n1"))
        assertEquals("n1", restored.note.noteId)
        assertEquals(listOf("d1"), restored.doodleList.map { it.doodleId })
        val (deleted, _, revision) = assertNotNull(noteRow("n1"))
        assertEquals(false, deleted)
        assertEquals(5L, revision, "undo must not fork the note's sync identity")
    }

    @Test
    fun deletingANoteTombstonesItsSyncedMediaAndPurgesUnsyncedMedia() = runTest {
        val repo = notesRepo()
        val doodles = DoodlesRepositoryImpl(db.doodleDao())
        repo.create(note("n1"))
        doodles.create(Doodle(doodleId = "synced", attachedNoteId = "n1", rawText = "{}"))
        doodles.create(Doodle(doodleId = "local", attachedNoteId = "n1", rawText = "{}"))
        db.useWriterConnection { conn ->
            conn.usePrepared(
                "UPDATE doodle_table SET syncedRevision = 2 WHERE doodleid = 'synced'",
            ) { it.step() }
        }

        repo.delete("n1")

        assertNull(doodles.getDoodleById("synced"), "tombstoned media is hidden")
        assertNull(doodles.getDoodleById("local"))
        val rows = db.useReaderConnection { conn ->
            conn.usePrepared("SELECT doodleid, deleted FROM doodle_table") { stmt ->
                buildList {
                    while (stmt.step()) add(stmt.getText(0) to (stmt.getLong(1) == 1L))
                }
            }
        }
        assertEquals(listOf("synced" to true), rows, "synced media tombstones; local media purges")
    }
}
