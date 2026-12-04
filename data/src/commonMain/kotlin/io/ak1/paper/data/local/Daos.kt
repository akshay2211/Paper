package io.ak1.paper.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import io.ak1.paper.data.entity.DoodleEntity
import io.ak1.paper.data.entity.FolderEntity
import io.ak1.paper.data.entity.ImageEntity
import io.ak1.paper.data.entity.NoteEntity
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

    @Transaction
    @Query("SELECT * FROM notes_table WHERE description LIKE '%' || :query || '%' AND deleted = 0 ORDER BY updatedOn DESC")
    fun getNotesBySearch(query: String): Flow<List<NoteWithRelations>>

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
}
