package io.ak1.paper.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import io.ak1.paper.data.entity.BlockEntity
import io.ak1.paper.data.entity.DoodleEntity
import io.ak1.paper.data.entity.FolderEntity
import io.ak1.paper.data.entity.ImageEntity
import io.ak1.paper.data.entity.NoteEntity
import io.ak1.paper.data.entity.NoteVersionEntity
import io.ak1.paper.data.entity.NoteWithRelations
import kotlinx.coroutines.flow.Flow

// Deletion is split per the v7 sync model: rows the server has seen are
// tombstoned (deleted = 1, dirty, updatedOn bumped so the deletion wins LWW);
// rows it never saw are purged outright — no one needs their tombstone. The
// two statements are disjoint on syncedRevision, so callers just run both.

@Dao
interface DoodleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(doodle: DoodleEntity)

    @Query("SELECT * FROM doodle_table WHERE doodleid = :id AND deleted = 0")
    suspend fun getDoodleById(id: String): DoodleEntity?

    @Query("SELECT syncedRevision FROM doodle_table WHERE doodleid = :id")
    suspend fun getSyncedRevision(id: String): Long?

    @Query("UPDATE doodle_table SET deleted = 1, pendingSync = 1, updatedOn = :now WHERE doodleid = :id AND syncedRevision > 0")
    suspend fun tombstone(id: String, now: Long)

    @Query("DELETE FROM doodle_table WHERE doodleid = :id AND syncedRevision = 0")
    suspend fun purgeUnsynced(id: String)

    @Query("UPDATE doodle_table SET deleted = 1, pendingSync = 1, updatedOn = :now WHERE attachedNoteId = :noteId AND syncedRevision > 0")
    suspend fun tombstoneByNote(noteId: String, now: Long)

    @Query("DELETE FROM doodle_table WHERE attachedNoteId = :noteId AND syncedRevision = 0")
    suspend fun purgeUnsyncedByNote(noteId: String)
}

@Dao
interface ImageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(image: ImageEntity)

    @Query("SELECT * FROM image_table WHERE imageId = :id AND deleted = 0")
    suspend fun getImageById(id: String): ImageEntity?

    @Query("SELECT syncedRevision FROM image_table WHERE imageId = :id")
    suspend fun getSyncedRevision(id: String): Long?

    @Query("UPDATE image_table SET deleted = 1, pendingSync = 1, updatedOn = :now WHERE imageId = :id AND syncedRevision > 0")
    suspend fun tombstone(id: String, now: Long)

    @Query("DELETE FROM image_table WHERE imageId = :id AND syncedRevision = 0")
    suspend fun purgeUnsynced(id: String)

    @Query("UPDATE image_table SET deleted = 1, pendingSync = 1, updatedOn = :now WHERE attachedNoteId = :noteId AND syncedRevision > 0")
    suspend fun tombstoneByNote(noteId: String, now: Long)

    @Query("DELETE FROM image_table WHERE attachedNoteId = :noteId AND syncedRevision = 0")
    suspend fun purgeUnsyncedByNote(noteId: String)
}

@Dao
interface NoteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: NoteEntity)

    @Transaction
    @Query("SELECT * FROM notes_table WHERE noteId = :id AND deleted = 0")
    suspend fun getNoteById(id: String): NoteWithRelations?

    @Transaction
    @Query("SELECT * FROM notes_table WHERE noteId = :id AND deleted = 0")
    fun getNoteByIdByFlow(id: String): Flow<NoteWithRelations?>

    @Transaction
    @Query("SELECT * FROM notes_table WHERE folderId = :id AND deleted = 0 ORDER BY updatedOn DESC")
    fun getAllNotesByFolderId(id: String): Flow<List<NoteWithRelations>>

    // Home shows root notes only; sub-pages (parentNoteId set) are reached
    // through their parent's PAGE block, not the top-level list.
    @Transaction
    @Query("SELECT * FROM notes_table WHERE folderId = :id AND parentNoteId IS NULL AND deleted = 0 ORDER BY updatedOn DESC")
    fun getRootNotesByFolderId(id: String): Flow<List<NoteWithRelations>>

    // The default "Notes" list also adopts orphans — notes whose folderId
    // points at no live folder (e.g. created on another device while this one
    // deleted the folder). They stay reachable until the move lands over sync.
    @Transaction
    @Query(
        "SELECT * FROM notes_table WHERE parentNoteId IS NULL AND deleted = 0 " +
            "AND (folderId = :defaultId OR folderId NOT IN (SELECT id FROM folder_table WHERE deleted = 0)) " +
            "ORDER BY updatedOn DESC",
    )
    fun getDefaultAndOrphanRootNotes(defaultId: String): Flow<List<NoteWithRelations>>

    @Query("UPDATE notes_table SET folderId = :targetId, pendingSync = 1, updatedOn = :now WHERE folderId = :sourceId AND deleted = 0")
    suspend fun moveNotesToFolder(sourceId: String, targetId: String, now: Long)

    @Transaction
    @Query("SELECT * FROM notes_table WHERE description LIKE '%' || :query || '%' AND deleted = 0 ORDER BY updatedOn DESC")
    fun getNotesBySearch(query: String): Flow<List<NoteWithRelations>>

    @Query("SELECT noteId FROM notes_table WHERE parentNoteId = :parentId AND deleted = 0")
    suspend fun childNoteIds(parentId: String): List<String>

    @Query("UPDATE notes_table SET parentNoteId = NULL, pendingSync = 1, updatedOn = :now WHERE parentNoteId = :parentId AND deleted = 0")
    suspend fun reparentChildrenToRoot(parentId: String, now: Long)

    @Query("SELECT syncedRevision FROM notes_table WHERE noteId = :id")
    suspend fun getSyncedRevision(id: String): Long?

    @Query("UPDATE notes_table SET deleted = 1, pendingSync = 1, updatedOn = :now WHERE noteId = :id AND syncedRevision > 0")
    suspend fun tombstone(id: String, now: Long)

    @Query("DELETE FROM notes_table WHERE noteId = :id AND syncedRevision = 0")
    suspend fun purgeUnsynced(id: String)
}

@Dao
interface FolderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: FolderEntity)

    @Query("SELECT * FROM folder_table WHERE deleted = 0 ORDER BY orderKey, name COLLATE NOCASE")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folder_table WHERE id = :id AND deleted = 0")
    suspend fun getFolderById(id: String): FolderEntity?

    @Query("SELECT syncedRevision FROM folder_table WHERE id = :id")
    suspend fun getSyncedRevision(id: String): Long?

    @Query("UPDATE folder_table SET deleted = 1, pendingSync = 1, updatedOn = :now WHERE id = :id AND syncedRevision > 0")
    suspend fun tombstone(id: String, now: Long)

    @Query("DELETE FROM folder_table WHERE id = :id AND syncedRevision = 0")
    suspend fun purgeUnsynced(id: String)
}

@Dao
interface BlockDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(block: BlockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(blocks: List<BlockEntity>)

    @Query("SELECT * FROM block_table WHERE attachedNoteId = :noteId AND deleted = 0 ORDER BY orderKey")
    fun getBlocksByNoteFlow(noteId: String): Flow<List<BlockEntity>>

    @Query("SELECT * FROM block_table WHERE attachedNoteId = :noteId AND deleted = 0 ORDER BY orderKey")
    suspend fun getBlocksByNote(noteId: String): List<BlockEntity>

    /** Tombstones included — consumers deciding "was this ever a block" need them. */
    @Query("SELECT * FROM block_table WHERE attachedNoteId = :noteId ORDER BY orderKey")
    suspend fun getAllBlocksByNote(noteId: String): List<BlockEntity>

    @Query("SELECT * FROM block_table WHERE blockId = :id AND deleted = 0")
    suspend fun getBlockById(id: String): BlockEntity?

    /**
     * Counts every row including tombstones — the lazy-backfill guard must
     * distinguish "never had blocks" from "user deleted them all".
     */
    @Query("SELECT COUNT(*) FROM block_table WHERE attachedNoteId = :noteId")
    suspend fun countAllForNote(noteId: String): Long

    @Query("SELECT syncedRevision FROM block_table WHERE blockId = :id")
    suspend fun getSyncedRevision(id: String): Long?

    @Query("UPDATE block_table SET deleted = 1, pendingSync = 1, updatedOn = :now WHERE blockId = :id AND syncedRevision > 0")
    suspend fun tombstone(id: String, now: Long)

    // Blocks deviate from the v7 purge rule: a never-synced deletion keeps a
    // QUIET tombstone (deleted, but not dirty — the server never saw the row,
    // so there is nothing to push). The row survives purely as the lazy
    // backfill's "this note has had blocks" marker; purging it would let a
    // reopen resurrect the legacy description.
    @Query("UPDATE block_table SET deleted = 1, pendingSync = 0, updatedOn = :now WHERE blockId = :id AND syncedRevision = 0")
    suspend fun tombstoneUnsyncedQuietly(id: String, now: Long)

    @Query("UPDATE block_table SET deleted = 1, pendingSync = 1, updatedOn = :now WHERE attachedNoteId = :noteId AND syncedRevision > 0")
    suspend fun tombstoneByNote(noteId: String, now: Long)

    @Query("UPDATE block_table SET deleted = 1, pendingSync = 0, updatedOn = :now WHERE attachedNoteId = :noteId AND syncedRevision = 0")
    suspend fun tombstoneUnsyncedQuietlyByNote(noteId: String, now: Long)
}

@Dao
interface VersionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(version: NoteVersionEntity)

    @Query("SELECT * FROM note_version_table WHERE noteId = :noteId AND deleted = 0 ORDER BY createdOn DESC")
    fun observeByNote(noteId: String): Flow<List<NoteVersionEntity>>

    @Query("SELECT * FROM note_version_table WHERE noteId = :noteId AND deleted = 0 ORDER BY createdOn DESC")
    suspend fun liveByNote(noteId: String): List<NoteVersionEntity>

    @Query("SELECT * FROM note_version_table WHERE versionId = :id AND deleted = 0")
    suspend fun getById(id: String): NoteVersionEntity?

    @Query("SELECT * FROM note_version_table WHERE noteId = :noteId AND deleted = 0 ORDER BY createdOn DESC LIMIT 1")
    suspend fun latestForNote(noteId: String): NoteVersionEntity?

    @Query("UPDATE note_version_table SET deleted = 1, pendingSync = 1, updatedOn = :now WHERE versionId = :id AND syncedRevision > 0")
    suspend fun tombstone(id: String, now: Long)

    @Query("DELETE FROM note_version_table WHERE versionId = :id AND syncedRevision = 0")
    suspend fun purgeUnsynced(id: String)

    @Query("UPDATE note_version_table SET deleted = 1, pendingSync = 1, updatedOn = :now WHERE noteId = :noteId AND syncedRevision > 0")
    suspend fun tombstoneByNote(noteId: String, now: Long)

    @Query("DELETE FROM note_version_table WHERE noteId = :noteId AND syncedRevision = 0")
    suspend fun purgeUnsyncedByNote(noteId: String)
}
