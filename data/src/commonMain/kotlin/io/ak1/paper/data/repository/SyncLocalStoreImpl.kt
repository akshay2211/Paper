package io.ak1.paper.data.repository

import io.ak1.paper.data.entity.BlockEntity
import io.ak1.paper.data.entity.DoodleEntity
import io.ak1.paper.data.entity.FolderEntity
import io.ak1.paper.data.entity.ImageEntity
import io.ak1.paper.data.entity.NoteEntity
import io.ak1.paper.data.entity.NoteVersionEntity
import io.ak1.paper.data.local.SyncDao
import io.ak1.paper.data.media.MediaFileStore
import io.ak1.paper.domain.sync.SyncBlock
import io.ak1.paper.domain.sync.SyncDoodle
import io.ak1.paper.domain.sync.SyncFolder
import io.ak1.paper.domain.sync.SyncImage
import io.ak1.paper.domain.sync.SyncLocalStore
import io.ak1.paper.domain.sync.SyncNote
import io.ak1.paper.domain.sync.SyncStatusSource
import io.ak1.paper.domain.sync.SyncVersion
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SyncLocalStoreImpl(
    private val syncDao: SyncDao,
    private val mediaFiles: MediaFileStore,
) : SyncLocalStore, SyncStatusSource {

    override val dirtyWork: Flow<Long> = syncDao.dirtyCount().distinctUntilChanged()

    override val pendingNoteIds: Flow<Set<String>> =
        syncDao.pendingNoteIds().map { it.toSet() }.distinctUntilChanged()

    override suspend fun dirtyNotes(): List<SyncNote> =
        syncDao.dirtyNotes().map {
            SyncNote(it.noteId, it.folderId, it.description, it.parentNoteId, it.createdOn, it.updatedOn, it.deleted)
        }

    override suspend fun dirtyDoodles(): List<SyncDoodle> =
        syncDao.dirtyDoodles().map {
            SyncDoodle(it.doodleid, it.attachedNoteId, it.rawText, it.createdOn, it.updatedOn, it.deleted)
        }

    override suspend fun dirtyImages(): List<SyncImage> =
        syncDao.dirtyImages().map {
            SyncImage(it.imageId, it.attachedNoteId, it.imageDesc, it.createdOn, it.updatedOn, it.deleted)
        }

    override suspend fun dirtyBlocks(): List<SyncBlock> =
        syncDao.dirtyBlocks().map {
            SyncBlock(it.blockId, it.attachedNoteId, it.type, it.orderKey, it.payload, it.createdOn, it.updatedOn, it.deleted)
        }

    override suspend fun dirtyFolders(): List<SyncFolder> =
        syncDao.dirtyFolders().map {
            SyncFolder(it.id, it.name, it.orderKey, it.createdOn, it.updatedOn, it.deleted)
        }

    override suspend fun dirtyVersions(): List<SyncVersion> =
        syncDao.dirtyVersions().map {
            SyncVersion(
                it.versionId, it.noteId, it.name, it.origin, it.blocksJson,
                it.contentHash, it.sizeBytes, it.createdOn, it.updatedOn, it.deleted,
            )
        }

    // Acks guard on updatedOn: a row edited while its push was in flight
    // keeps its dirty flag (the purge/update predicates simply don't match).
    // An acked tombstone is purged — the server owns the deletion now.

    override suspend fun applyNoteAck(noteId: String, pushedUpdatedOn: Long, revision: Long) =
        withContext(NonCancellable) {
            syncDao.purgeAckedNoteTombstone(noteId, pushedUpdatedOn)
            syncDao.markNoteSynced(noteId, pushedUpdatedOn, revision)
        }

    override suspend fun applyDoodleAck(doodleId: String, pushedUpdatedOn: Long, revision: Long) =
        withContext(NonCancellable) {
            syncDao.purgeAckedDoodleTombstone(doodleId, pushedUpdatedOn)
            syncDao.markDoodleSynced(doodleId, pushedUpdatedOn, revision)
        }

    override suspend fun applyImageAck(imageId: String, pushedUpdatedOn: Long, revision: Long) =
        withContext(NonCancellable) {
            syncDao.purgeAckedImageTombstone(imageId, pushedUpdatedOn)
            syncDao.markImageSynced(imageId, pushedUpdatedOn, revision)
        }

    override suspend fun applyBlockAck(blockId: String, pushedUpdatedOn: Long, revision: Long) =
        withContext(NonCancellable) {
            syncDao.purgeAckedBlockTombstone(blockId, pushedUpdatedOn)
            syncDao.markBlockSynced(blockId, pushedUpdatedOn, revision)
        }

    override suspend fun applyFolderAck(folderId: String, pushedUpdatedOn: Long, revision: Long) =
        withContext(NonCancellable) {
            syncDao.purgeAckedFolderTombstone(folderId, pushedUpdatedOn)
            syncDao.markFolderSynced(folderId, pushedUpdatedOn, revision)
        }

    override suspend fun applyVersionAck(versionId: String, pushedUpdatedOn: Long, revision: Long) =
        withContext(NonCancellable) {
            syncDao.purgeAckedVersionTombstone(versionId, pushedUpdatedOn)
            syncDao.markVersionSynced(versionId, pushedUpdatedOn, revision)
        }

    // Remote applies: last-write-wins on updatedOn. A dirty local row that is
    // strictly newer wins for now — it pushes later and the server decides.
    // Applied rows land clean; remote tombstones hard-delete.

    override suspend fun applyRemoteNote(row: SyncNote) = withContext(NonCancellable) {
        // Delete-wins: a remote tombstone is authoritative. It is applied
        // BEFORE the dirty-local guard, so a newer local edit can't skip it
        // (that was the hole that resurrected a note deleted on another
        // device), and it cascades to the note's children locally.
        if (row.deleted) {
            syncDao.hardDeleteNote(row.noteId)
            syncDao.hardDeleteBlocksByNote(row.noteId)
            syncDao.hardDeleteDoodlesByNote(row.noteId)
            syncDao.hardDeleteImagesByNote(row.noteId)
            syncDao.hardDeleteVersionsByNote(row.noteId)
            return@withContext
        }
        val dirtyLocal = syncDao.dirtyNoteUpdatedOn(row.noteId)
        if (dirtyLocal != null && dirtyLocal > row.updatedOn) return@withContext
        run {
            syncDao.upsertNote(
                NoteEntity(folderId = row.folderId, description = row.description).also {
                    it.noteId = row.noteId
                    it.parentNoteId = row.parentNoteId
                    it.createdOn = row.createdOn
                    it.updatedOn = row.updatedOn
                    it.deleted = false
                    it.pendingSync = false
                    it.syncedRevision = row.revision
                },
            )
        }
    }

    override suspend fun applyRemoteDoodle(row: SyncDoodle) = withContext(NonCancellable) {
        if (row.deleted) {
            syncDao.hardDeleteDoodle(row.doodleId)
            return@withContext
        }
        val dirtyLocal = syncDao.dirtyDoodleUpdatedOn(row.doodleId)
        if (dirtyLocal != null && dirtyLocal > row.updatedOn) return@withContext
        run {
            // uris are local render artifacts and never sync; keep whatever
            // this device already has (empty on a fresh pull).
            val localUri = syncDao.doodleUri(row.doodleId).orEmpty()
            syncDao.upsertDoodle(
                DoodleEntity(
                    attachedNoteId = row.attachedNoteId,
                    rawText = row.rawText,
                    uri = localUri,
                ).also {
                    it.doodleid = row.doodleId
                    it.createdOn = row.createdOn
                    it.updatedOn = row.updatedOn
                    it.deleted = false
                    it.pendingSync = false
                    it.syncedRevision = row.revision
                },
            )
        }
    }

    override suspend fun applyRemoteBlock(row: SyncBlock) = withContext(NonCancellable) {
        if (row.deleted) {
            syncDao.hardDeleteBlock(row.blockId)
            return@withContext
        }
        val dirtyLocal = syncDao.dirtyBlockUpdatedOn(row.blockId)
        if (dirtyLocal != null && dirtyLocal > row.updatedOn) return@withContext
        run {
            syncDao.upsertBlock(
                BlockEntity(
                    attachedNoteId = row.attachedNoteId,
                    type = row.type,
                    orderKey = row.orderKey,
                    payload = row.payload,
                ).also {
                    it.blockId = row.blockId
                    it.createdOn = row.createdOn
                    it.updatedOn = row.updatedOn
                    it.deleted = false
                    it.pendingSync = false
                    it.syncedRevision = row.revision
                },
            )
        }
    }

    override suspend fun applyRemoteFolder(row: SyncFolder) = withContext(NonCancellable) {
        // Folder tombstones carry no cascade: the deleting device moves the
        // folder's notes to the default folder itself, and those moves sync as
        // ordinary dirty note rows. Until they land, the default list adopts
        // the orphans (see NoteDao.getDefaultAndOrphanRootNotes).
        if (row.deleted) {
            syncDao.hardDeleteFolder(row.folderId)
            return@withContext
        }
        val dirtyLocal = syncDao.dirtyFolderUpdatedOn(row.folderId)
        if (dirtyLocal != null && dirtyLocal > row.updatedOn) return@withContext
        syncDao.upsertFolder(
            FolderEntity(name = row.name).also {
                it.id = row.folderId
                it.orderKey = row.orderKey
                it.createdOn = row.createdOn
                it.updatedOn = row.updatedOn
                it.deleted = false
                it.pendingSync = false
                it.syncedRevision = row.revision
            },
        )
    }

    override suspend fun applyRemoteVersion(row: SyncVersion) = withContext(NonCancellable) {
        if (row.deleted) {
            syncDao.hardDeleteVersion(row.versionId)
            return@withContext
        }
        val dirtyLocal = syncDao.dirtyVersionUpdatedOn(row.versionId)
        if (dirtyLocal != null && dirtyLocal > row.updatedOn) return@withContext
        syncDao.upsertVersion(
            NoteVersionEntity(
                noteId = row.noteId,
                name = row.name,
                origin = row.origin,
                blocksJson = row.blocksJson,
                contentHash = row.contentHash,
                sizeBytes = row.sizeBytes,
            ).also {
                it.versionId = row.versionId
                it.createdOn = row.createdOn
                it.updatedOn = row.updatedOn
                it.deleted = false
                it.pendingSync = false
                it.syncedRevision = row.revision
            },
        )
    }

    // ---- image blobs ----

    override suspend fun imagesNeedingBlobUpload(): List<String> =
        syncDao.imagesNeedingBlobUpload()

    override suspend fun imagesNeedingBlobDownload(): List<String> =
        syncDao.imagesNeedingBlobDownload()

    override suspend fun imageBlob(imageId: String): ByteArray? =
        syncDao.imageUri(imageId)?.takeIf { it.isNotEmpty() }?.let { mediaFiles.read(it) }

    override suspend fun markImageBlobSynced(imageId: String) = withContext(NonCancellable) {
        syncDao.markImageBlobSynced(imageId)
    }

    override suspend fun storeImageBlob(imageId: String, bytes: ByteArray) =
        withContext(NonCancellable) {
            val uri = mediaFiles.write(imageId, bytes)
            syncDao.setImageUriQuietly(imageId, uri)
        }

    override suspend fun applyRemoteImage(row: SyncImage) = withContext(NonCancellable) {
        if (row.deleted) {
            syncDao.hardDeleteImage(row.imageId)
            return@withContext
        }
        val dirtyLocal = syncDao.dirtyImageUpdatedOn(row.imageId)
        if (dirtyLocal != null && dirtyLocal > row.updatedOn) return@withContext
        run {
            val localUri = syncDao.imageUri(row.imageId).orEmpty()
            // blobSynced is local-only like uri: REPLACE must not reset it,
            // or every row update would trigger a pointless blob re-upload.
            val blobSynced = syncDao.imageBlobSynced(row.imageId) ?: false
            syncDao.upsertImage(
                ImageEntity(
                    attachedNoteId = row.attachedNoteId,
                    imageDesc = row.imageDesc,
                    uri = localUri,
                ).also {
                    it.imageId = row.imageId
                    it.createdOn = row.createdOn
                    it.updatedOn = row.updatedOn
                    it.deleted = false
                    it.pendingSync = false
                    it.syncedRevision = row.revision
                    it.blobSynced = blobSynced
                },
            )
        }
    }
}
