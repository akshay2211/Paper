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

@Dao
interface DoodleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(doodle: DoodleEntity)

    @Query("SELECT * FROM doodle_table WHERE doodleid = :id")
    suspend fun getDoodleById(id: String): DoodleEntity?

    @Query("DELETE FROM doodle_table WHERE doodleid = :id")
    suspend fun deleteDoodle(id: String)

    @Query("DELETE FROM doodle_table WHERE attachedNoteId = :id")
    suspend fun deleteDoodleByNote(id: String)
}

@Dao
interface ImageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(image: ImageEntity)

    @Query("SELECT * FROM image_table WHERE imageId = :id")
    suspend fun getImageById(id: String): ImageEntity?

    @Query("DELETE FROM image_table WHERE imageId = :id")
    suspend fun deleteImage(id: String)

    @Query("DELETE FROM image_table WHERE attachedNoteId = :id")
    suspend fun deleteImageByNote(id: String)
}

@Dao
interface NoteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: NoteEntity)

    @Transaction
    @Query("SELECT * FROM notes_table WHERE noteId = :id")
    suspend fun getNoteById(id: String): NoteWithRelations?

    @Transaction
    @Query("SELECT * FROM notes_table WHERE noteId = :id")
    fun getNoteByIdByFlow(id: String): Flow<NoteWithRelations?>

    @Transaction
    @Query("SELECT * FROM notes_table WHERE folderId = :id ORDER BY updatedOn DESC")
    fun getAllNotesByFolderId(id: String): Flow<List<NoteWithRelations>>

    @Transaction
    @Query("SELECT * FROM notes_table WHERE description LIKE '%' || :query || '%' ORDER BY updatedOn DESC")
    fun getNotesBySearch(query: String): Flow<List<NoteWithRelations>>

    @Query("DELETE FROM notes_table WHERE noteId = :id")
    suspend fun deleteNote(id: String)
}

@Dao
interface FolderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: FolderEntity)
}
