package io.ak1.paper.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.ak1.paper.data.entity.BlockEntity
import io.ak1.paper.data.entity.DoodleEntity
import io.ak1.paper.data.entity.FolderEntity
import io.ak1.paper.data.entity.ImageEntity
import io.ak1.paper.data.entity.NoteEntity
import io.ak1.paper.data.entity.NoteVersionEntity
import kotlinx.coroutines.flow.Flow

/**
 * Sync-engine access: dirty-row drains, ack application, and remote applies.
 * Separate from the UI-facing DAOs because every query here is deliberate
 * about the v7 metadata (tombstones included, dirty guards on updatedOn).
 */
@Dao
interface SyncDao {

    // ---- dirty drains (tombstones included) ----

    @Query("SELECT * FROM notes_table WHERE pendingSync = 1")
    suspend fun dirtyNotes(): List<NoteEntity>

    @Query("SELECT * FROM doodle_table WHERE pendingSync = 1")
    suspend fun dirtyDoodles(): List<DoodleEntity>

    @Query("SELECT * FROM image_table WHERE pendingSync = 1")
    suspend fun dirtyImages(): List<ImageEntity>

    @Query("SELECT * FROM block_table WHERE pendingSync = 1")
    suspend fun dirtyBlocks(): List<BlockEntity>

    @Query("SELECT * FROM folder_table WHERE pendingSync = 1")
    suspend fun dirtyFolders(): List<FolderEntity>

    @Query("SELECT * FROM note_version_table WHERE pendingSync = 1")
    suspend fun dirtyVersions(): List<NoteVersionEntity>

    @Query(
        "SELECT (SELECT COUNT(*) FROM notes_table WHERE pendingSync = 1) + " +
            "(SELECT COUNT(*) FROM doodle_table WHERE pendingSync = 1) + " +
            "(SELECT COUNT(*) FROM image_table WHERE pendingSync = 1) + " +
            "(SELECT COUNT(*) FROM block_table WHERE pendingSync = 1) + " +
            "(SELECT COUNT(*) FROM folder_table WHERE pendingSync = 1) + " +
            "(SELECT COUNT(*) FROM note_version_table WHERE pendingSync = 1)",
    )
    fun dirtyCount(): Flow<Long>

    // ---- acks: only touch the row if it hasn't changed since the push ----

    @Query("DELETE FROM notes_table WHERE noteId = :id AND deleted = 1 AND updatedOn = :pushedUpdatedOn")
    suspend fun purgeAckedNoteTombstone(id: String, pushedUpdatedOn: Long)

    @Query("UPDATE notes_table SET pendingSync = 0, syncedRevision = :revision WHERE noteId = :id AND updatedOn = :pushedUpdatedOn")
    suspend fun markNoteSynced(id: String, pushedUpdatedOn: Long, revision: Long)

    @Query("DELETE FROM doodle_table WHERE doodleid = :id AND deleted = 1 AND updatedOn = :pushedUpdatedOn")
    suspend fun purgeAckedDoodleTombstone(id: String, pushedUpdatedOn: Long)

    @Query("UPDATE doodle_table SET pendingSync = 0, syncedRevision = :revision WHERE doodleid = :id AND updatedOn = :pushedUpdatedOn")
    suspend fun markDoodleSynced(id: String, pushedUpdatedOn: Long, revision: Long)

    @Query("DELETE FROM image_table WHERE imageId = :id AND deleted = 1 AND updatedOn = :pushedUpdatedOn")
    suspend fun purgeAckedImageTombstone(id: String, pushedUpdatedOn: Long)

    @Query("UPDATE image_table SET pendingSync = 0, syncedRevision = :revision WHERE imageId = :id AND updatedOn = :pushedUpdatedOn")
    suspend fun markImageSynced(id: String, pushedUpdatedOn: Long, revision: Long)

    @Query("DELETE FROM block_table WHERE blockId = :id AND deleted = 1 AND updatedOn = :pushedUpdatedOn")
    suspend fun purgeAckedBlockTombstone(id: String, pushedUpdatedOn: Long)

    @Query("UPDATE block_table SET pendingSync = 0, syncedRevision = :revision WHERE blockId = :id AND updatedOn = :pushedUpdatedOn")
    suspend fun markBlockSynced(id: String, pushedUpdatedOn: Long, revision: Long)

    @Query("DELETE FROM folder_table WHERE id = :id AND deleted = 1 AND updatedOn = :pushedUpdatedOn")
    suspend fun purgeAckedFolderTombstone(id: String, pushedUpdatedOn: Long)

    @Query("UPDATE folder_table SET pendingSync = 0, syncedRevision = :revision WHERE id = :id AND updatedOn = :pushedUpdatedOn")
    suspend fun markFolderSynced(id: String, pushedUpdatedOn: Long, revision: Long)

    @Query("DELETE FROM note_version_table WHERE versionId = :id AND deleted = 1 AND updatedOn = :pushedUpdatedOn")
    suspend fun purgeAckedVersionTombstone(id: String, pushedUpdatedOn: Long)

    @Query("UPDATE note_version_table SET pendingSync = 0, syncedRevision = :revision WHERE versionId = :id AND updatedOn = :pushedUpdatedOn")
    suspend fun markVersionSynced(id: String, pushedUpdatedOn: Long, revision: Long)

    // ---- remote applies ----

    @Query("SELECT updatedOn FROM notes_table WHERE noteId = :id AND pendingSync = 1")
    suspend fun dirtyNoteUpdatedOn(id: String): Long?

    @Query("SELECT updatedOn FROM doodle_table WHERE doodleid = :id AND pendingSync = 1")
    suspend fun dirtyDoodleUpdatedOn(id: String): Long?

    @Query("SELECT updatedOn FROM image_table WHERE imageId = :id AND pendingSync = 1")
    suspend fun dirtyImageUpdatedOn(id: String): Long?

    @Query("SELECT updatedOn FROM block_table WHERE blockId = :id AND pendingSync = 1")
    suspend fun dirtyBlockUpdatedOn(id: String): Long?

    @Query("SELECT updatedOn FROM folder_table WHERE id = :id AND pendingSync = 1")
    suspend fun dirtyFolderUpdatedOn(id: String): Long?

    @Query("SELECT updatedOn FROM note_version_table WHERE versionId = :id AND pendingSync = 1")
    suspend fun dirtyVersionUpdatedOn(id: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDoodle(doodle: DoodleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImage(image: ImageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlock(block: BlockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: FolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVersion(version: NoteVersionEntity)

    @Query("DELETE FROM notes_table WHERE noteId = :id")
    suspend fun hardDeleteNote(id: String)

    @Query("DELETE FROM doodle_table WHERE doodleid = :id")
    suspend fun hardDeleteDoodle(id: String)

    @Query("DELETE FROM image_table WHERE imageId = :id")
    suspend fun hardDeleteImage(id: String)

    @Query("DELETE FROM block_table WHERE blockId = :id")
    suspend fun hardDeleteBlock(id: String)

    @Query("DELETE FROM folder_table WHERE id = :id")
    suspend fun hardDeleteFolder(id: String)

    @Query("DELETE FROM note_version_table WHERE versionId = :id")
    suspend fun hardDeleteVersion(id: String)

    // Delete-wins cascade: a remote note tombstone removes the note's children
    // locally too (discards any in-flight local edits so they stop re-pushing).
    @Query("DELETE FROM block_table WHERE attachedNoteId = :noteId")
    suspend fun hardDeleteBlocksByNote(noteId: String)

    @Query("DELETE FROM doodle_table WHERE attachedNoteId = :noteId")
    suspend fun hardDeleteDoodlesByNote(noteId: String)

    @Query("DELETE FROM image_table WHERE attachedNoteId = :noteId")
    suspend fun hardDeleteImagesByNote(noteId: String)

    @Query("DELETE FROM note_version_table WHERE noteId = :noteId")
    suspend fun hardDeleteVersionsByNote(noteId: String)

    @Query("SELECT uri FROM doodle_table WHERE doodleid = :id")
    suspend fun doodleUri(id: String): String?

    @Query("SELECT uri FROM image_table WHERE imageId = :id")
    suspend fun imageUri(id: String): String?

    // ---- image blob queue (v9). blobSynced is local-only state ----

    @Query("SELECT imageId FROM image_table WHERE deleted = 0 AND blobSynced = 0 AND uri != '' AND syncedRevision > 0")
    suspend fun imagesNeedingBlobUpload(): List<String>

    @Query("SELECT imageId FROM image_table WHERE deleted = 0 AND uri = ''")
    suspend fun imagesNeedingBlobDownload(): List<String>

    @Query("UPDATE image_table SET blobSynced = 1 WHERE imageId = :id")
    suspend fun markImageBlobSynced(id: String)

    @Query("SELECT blobSynced FROM image_table WHERE imageId = :id")
    suspend fun imageBlobSynced(id: String): Boolean?

    // uri/blobSynced are local-only: no pendingSync, no updatedOn bump.
    @Query("UPDATE image_table SET uri = :uri, blobSynced = 1 WHERE imageId = :id")
    suspend fun setImageUriQuietly(id: String, uri: String)

    /**
     * Notes with ANY unsynced local state: a dirty note row, dirty attached
     * media/blocks, or image bytes still waiting for upload. Everything else
     * is fully on the server.
     */
    @Query(
        "SELECT noteId FROM notes_table WHERE pendingSync = 1 " +
            "UNION SELECT attachedNoteId FROM doodle_table WHERE pendingSync = 1 " +
            "UNION SELECT attachedNoteId FROM image_table WHERE pendingSync = 1 " +
            "OR (deleted = 0 AND blobSynced = 0 AND uri != '') " +
            "UNION SELECT attachedNoteId FROM block_table WHERE pendingSync = 1",
    )
    fun pendingNoteIds(): Flow<List<String>>
}
