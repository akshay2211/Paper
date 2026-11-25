@file:OptIn(ExperimentalUuidApi::class, ExperimentalTime::class)

package io.ak1.paper.data.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private fun newId(): String = Uuid.random().toString()
private fun now(): Long = Clock.System.now().toEpochMilliseconds()

open class ParentEntity {
    var createdOn: Long = now()
    var updatedOn: Long = now()
}

@Entity(tableName = "notes_table", indices = [Index(value = ["noteId"], unique = true)])
data class NoteEntity(
    var folderId: String,
    var description: String,
) : ParentEntity() {
    @PrimaryKey
    var noteId: String = newId()
}

@Entity(tableName = "doodle_table", indices = [Index(value = ["doodleid"], unique = true)])
data class DoodleEntity(
    var attachedNoteId: String,
    var rawText: String,
    var base64Text: String,
    @ColumnInfo(defaultValue = "") var uri: String,
) : ParentEntity() {
    @PrimaryKey
    var doodleid: String = newId()
}

@Entity(tableName = "image_table", indices = [Index(value = ["imageId"], unique = true)])
data class ImageEntity(
    var attachedNoteId: String,
    var imageText: String,
    var imageDesc: String?,
    @ColumnInfo(defaultValue = "") var uri: String,
) : ParentEntity() {
    @PrimaryKey
    var imageId: String = newId()
}

@Entity(tableName = "folder_table", indices = [Index(value = ["id"], unique = true)])
data class FolderEntity(
    var name: String,
) {
    @PrimaryKey
    var id: String = newId()
}

data class NoteWithRelations(
    @Embedded val note: NoteEntity,
    @Relation(parentColumn = "noteId", entityColumn = "attachedNoteId")
    val imageList: List<ImageEntity>,
    @Relation(parentColumn = "noteId", entityColumn = "attachedNoteId")
    val doodleList: List<DoodleEntity>,
)
