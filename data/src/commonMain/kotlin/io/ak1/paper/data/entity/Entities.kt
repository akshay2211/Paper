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

    // Sync metadata (schema v7). Rows are soft-deleted once the server has
    // seen them (`deleted` tombstones propagate the deletion on next sync);
    // never-synced rows (syncedRevision == 0) are hard-deleted instead.
    // Every local write marks the row dirty; the sync engine clears
    // pendingSync and stamps syncedRevision when the server acks.
    @ColumnInfo(defaultValue = "0")
    var deleted: Boolean = false

    // Existing (pre-v7) rows have never synced, so the migration default is dirty.
    @ColumnInfo(defaultValue = "1")
    var pendingSync: Boolean = true

    @ColumnInfo(defaultValue = "0")
    var syncedRevision: Long = 0
}

@Entity(tableName = "notes_table", indices = [Index(value = ["noteId"], unique = true)])
data class NoteEntity(
    var folderId: String,
    var description: String,
) : ParentEntity() {
    @PrimaryKey
    var noteId: String = newId()

    // Schema v10: nested pages. Null for a root note; set to the containing
    // note's id when this note is a sub-page. Synced like description.
    @ColumnInfo(defaultValue = "NULL")
    var parentNoteId: String? = null
}

@Entity(tableName = "doodle_table", indices = [Index(value = ["doodleid"], unique = true)])
data class DoodleEntity(
    var attachedNoteId: String,
    var rawText: String,
    @ColumnInfo(defaultValue = "") var uri: String,
) : ParentEntity() {
    @PrimaryKey
    var doodleid: String = newId()
}

@Entity(tableName = "image_table", indices = [Index(value = ["imageId"], unique = true)])
data class ImageEntity(
    var attachedNoteId: String,
    var imageDesc: String?,
    @ColumnInfo(defaultValue = "") var uri: String,
) : ParentEntity() {
    @PrimaryKey
    var imageId: String = newId()

    // Schema v9: blob transfer state, separate from row sync. 0 = this
    // device has bytes the server may not have (or none at all); 1 = bytes
    // and server agree. Local-only, never on the wire.
    @ColumnInfo(defaultValue = "0")
    var blobSynced: Boolean = false
}

/**
 * Schema v8: one row per content block of a note (the block-based editor).
 * [type] names the block kind ("paragraph", "todo", "image", ...), [payload]
 * carries the kind-specific JSON (rich text, checked state, media refs) so new
 * kinds never need a schema migration. [orderKey] is a fractional index
 * (see OrderKeys): inserting between neighbours writes one row and sorting is
 * plain lexicographic ORDER BY.
 */
@Entity(
    tableName = "block_table",
    indices = [
        Index(value = ["blockId"], unique = true),
        Index(value = ["attachedNoteId"]),
    ],
)
data class BlockEntity(
    var attachedNoteId: String,
    var type: String,
    var orderKey: String,
    var payload: String,
) : ParentEntity() {
    @PrimaryKey
    var blockId: String = newId()
}

/**
 * Schema v12: one row per saved version of a note — a frozen snapshot of its
 * blocks. [blocksJson] is the serialized block list (media and nested pages by
 * reference, never blob copies), [contentHash] dedupes back-to-back saves of
 * identical content, [sizeBytes] feeds per-user storage accounting, [origin]
 * is a VersionOrigin wire name. Rows are immutable once written; tombstones
 * exist only so pruning and note-delete cascades propagate over sync.
 */
@Entity(
    tableName = "note_version_table",
    indices = [
        Index(value = ["versionId"], unique = true),
        Index(value = ["noteId"]),
    ],
)
data class NoteVersionEntity(
    var noteId: String,
    var name: String?,
    var origin: String,
    var blocksJson: String,
    var contentHash: String,
    var sizeBytes: Long,
) : ParentEntity() {
    @PrimaryKey
    var versionId: String = newId()
}

/**
 * Schema v11: folders become the fifth synced collection. The sync metadata is
 * declared inline rather than via [ParentEntity]: these columns are NEW on
 * folder_table, so the automigration needs column defaults — and putting
 * defaults on ParentEntity would silently change every other table's expected
 * schema. [orderKey] is a fractional index reserved for manual folder ordering
 * (synced now so reordering later needs no further migration).
 */
@Entity(tableName = "folder_table", indices = [Index(value = ["id"], unique = true)])
data class FolderEntity(
    var name: String,
) {
    @PrimaryKey
    var id: String = newId()

    @ColumnInfo(defaultValue = "")
    var orderKey: String = ""

    @ColumnInfo(defaultValue = "0")
    var createdOn: Long = now()

    @ColumnInfo(defaultValue = "0")
    var updatedOn: Long = now()

    @ColumnInfo(defaultValue = "0")
    var deleted: Boolean = false

    @ColumnInfo(defaultValue = "1")
    var pendingSync: Boolean = true

    @ColumnInfo(defaultValue = "0")
    var syncedRevision: Long = 0
}

data class NoteWithRelations(
    @Embedded val note: NoteEntity,
    @Relation(parentColumn = "noteId", entityColumn = "attachedNoteId")
    val imageList: List<ImageEntity>,
    @Relation(parentColumn = "noteId", entityColumn = "attachedNoteId")
    val doodleList: List<DoodleEntity>,
)
