package io.ak1.paper.domain.sync

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Sync-facing rows: the schema-v7 metadata the UI never sees. [deleted] rows
 * are tombstones awaiting propagation; [revision] is only meaningful on rows
 * coming back from a backend. Media uris are local artifacts and never sync.
 */
data class SyncNote(
    val noteId: String,
    val folderId: String,
    val description: String,
    val parentNoteId: String? = null,
    val createdOn: Long,
    val updatedOn: Long,
    val deleted: Boolean,
    val revision: Long = 0,
)

data class SyncDoodle(
    val doodleId: String,
    val attachedNoteId: String,
    val rawText: String,
    val createdOn: Long,
    val updatedOn: Long,
    val deleted: Boolean,
    val revision: Long = 0,
)

data class SyncImage(
    val imageId: String,
    val attachedNoteId: String,
    val imageDesc: String?,
    val createdOn: Long,
    val updatedOn: Long,
    val deleted: Boolean,
    val revision: Long = 0,
)

/** Schema-v11 folder row; the implicit default folder never appears here. */
data class SyncFolder(
    val folderId: String,
    val name: String,
    val orderKey: String,
    val createdOn: Long,
    val updatedOn: Long,
    val deleted: Boolean,
    val revision: Long = 0,
)

/**
 * Schema-v12 version snapshot. Rows are immutable once written (updatedOn
 * only moves when a tombstone is stamped); [blocksJson] is the frozen block
 * list, synced verbatim like a block payload.
 */
data class SyncVersion(
    val versionId: String,
    val noteId: String,
    val name: String?,
    val origin: String,
    val blocksJson: String,
    val contentHash: String,
    val sizeBytes: Long,
    val createdOn: Long,
    val updatedOn: Long,
    val deleted: Boolean,
    val revision: Long = 0,
)

/** Schema-v8 content block; [payload] is the kind-specific JSON, synced verbatim. */
data class SyncBlock(
    val blockId: String,
    val attachedNoteId: String,
    val type: String,
    val orderKey: String,
    val payload: String,
    val createdOn: Long,
    val updatedOn: Long,
    val deleted: Boolean,
    val revision: Long = 0,
)

/**
 * The local store's sync port. A backend (contributed via local modules)
 * drains dirty rows through it and applies remote state; implementations
 * must preserve the schema-v7 invariants:
 *
 *  - acks only clear the dirty flag when the row is unchanged since the push
 *    (guarded by updatedOn) — an edit during a push stays dirty;
 *  - an acked tombstone is purged: once the server owns the deletion, the
 *    local tombstone has done its job;
 *  - remote rows apply last-write-wins on updatedOn and never overwrite a
 *    dirty local row that is newer; applied rows arrive clean
 *    (pendingSync = false, syncedRevision = revision);
 *  - remote tombstones hard-delete locally.
 */
/**
 * Read-only sync visibility for the UI: which notes still carry unsynced
 * local state (row, media, blocks, or image bytes awaiting upload). Split
 * from [SyncLocalStore] so screens never see the engine-facing surface.
 */
interface SyncStatusSource {
    val pendingNoteIds: Flow<Set<String>>
}

/** For builds without a local sync store (web, open-source): nothing is ever pending. */
object NoOpSyncStatusSource : SyncStatusSource {
    override val pendingNoteIds: Flow<Set<String>> = flowOf(emptySet())
}

interface SyncLocalStore {
    /** Emits whenever the amount of unsynced local work changes. */
    val dirtyWork: Flow<Long>

    suspend fun dirtyNotes(): List<SyncNote>
    suspend fun dirtyDoodles(): List<SyncDoodle>
    suspend fun dirtyImages(): List<SyncImage>
    suspend fun dirtyBlocks(): List<SyncBlock>
    suspend fun dirtyFolders(): List<SyncFolder>
    suspend fun dirtyVersions(): List<SyncVersion>

    suspend fun applyNoteAck(noteId: String, pushedUpdatedOn: Long, revision: Long)
    suspend fun applyDoodleAck(doodleId: String, pushedUpdatedOn: Long, revision: Long)
    suspend fun applyImageAck(imageId: String, pushedUpdatedOn: Long, revision: Long)
    suspend fun applyBlockAck(blockId: String, pushedUpdatedOn: Long, revision: Long)
    suspend fun applyFolderAck(folderId: String, pushedUpdatedOn: Long, revision: Long)
    suspend fun applyVersionAck(versionId: String, pushedUpdatedOn: Long, revision: Long)

    suspend fun applyRemoteNote(row: SyncNote)
    suspend fun applyRemoteDoodle(row: SyncDoodle)
    suspend fun applyRemoteImage(row: SyncImage)
    suspend fun applyRemoteBlock(row: SyncBlock)
    suspend fun applyRemoteFolder(row: SyncFolder)
    suspend fun applyRemoteVersion(row: SyncVersion)

    // ---- image blobs ----
    // Rows carry metadata only; the bytes transfer separately. The store
    // tracks blob state per image (local-only, never on the wire).

    /** Images whose local bytes the server doesn't have yet (server-acked rows only). */
    suspend fun imagesNeedingBlobUpload(): List<String>

    /** Images whose row arrived over sync but whose bytes this device lacks. */
    suspend fun imagesNeedingBlobDownload(): List<String>

    /** Bytes of the local file behind [imageId], or null when unreadable. */
    suspend fun imageBlob(imageId: String): ByteArray?

    /** Server confirmed it has this image's bytes. */
    suspend fun markImageBlobSynced(imageId: String)

    /**
     * Store downloaded bytes as this device's file for [imageId] and point
     * the row's (local-only) uri at it — without dirtying the row.
     */
    suspend fun storeImageBlob(imageId: String, bytes: ByteArray)
}
