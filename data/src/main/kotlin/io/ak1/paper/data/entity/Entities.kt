package io.ak1.paper.data.entity

import android.os.Parcelable
import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parcelize
import java.util.UUID

@Parcelize
open class ParentEntity : Parcelable {
    @IgnoredOnParcel var createdOn: Long = System.currentTimeMillis()
    @IgnoredOnParcel var updatedOn: Long = System.currentTimeMillis()
}

@Parcelize
@Entity(tableName = "notes_table", indices = [Index(value = ["noteId"], unique = true)])
data class NoteEntity(
    var folderId: String,
    var description: String,
) : ParentEntity() {
    @PrimaryKey
    var noteId: String = UUID.randomUUID().toString()
}

@Parcelize
@Entity(tableName = "doodle_table", indices = [Index(value = ["doodleid"], unique = true)])
data class DoodleEntity(
    var attachedNoteId: String,
    var rawText: String,
    var base64Text: String,
    @ColumnInfo(defaultValue = "") var uri: String,
) : ParentEntity() {
    @PrimaryKey
    var doodleid: String = UUID.randomUUID().toString()
}

@Parcelize
@Entity(tableName = "image_table", indices = [Index(value = ["imageId"], unique = true)])
data class ImageEntity(
    var attachedNoteId: String,
    var imageText: String,
    var imageDesc: String?,
    @ColumnInfo(defaultValue = "") var uri: String,
) : ParentEntity() {
    @PrimaryKey
    var imageId: String = UUID.randomUUID().toString()
}

@Parcelize
@Entity(tableName = "folder_table", indices = [Index(value = ["id"], unique = true)])
data class FolderEntity(
    var name: String,
) : Parcelable {
    @PrimaryKey
    var id: String = UUID.randomUUID().toString()
}

data class NoteWithRelations(
    @Embedded val note: NoteEntity,
    @Relation(parentColumn = "noteId", entityColumn = "attachedNoteId")
    val imageList: List<ImageEntity>,
    @Relation(parentColumn = "noteId", entityColumn = "attachedNoteId")
    val doodleList: List<DoodleEntity>,
)
