@file:OptIn(ExperimentalTime::class)

package io.ak1.paper.data.repository

import io.ak1.paper.data.local.FolderDao
import io.ak1.paper.data.local.NoteDao
import io.ak1.paper.data.mapper.toDomain
import io.ak1.paper.data.mapper.toEntity
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Folder
import io.ak1.paper.domain.repository.FoldersRepository
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class FoldersRepositoryImpl(
    private val folderDao: FolderDao,
    private val noteDao: NoteDao,
) : FoldersRepository {

    override fun observeFolders(): Flow<List<Folder>> =
        folderDao.observeFolders().map { rows -> rows.map { it.toDomain() } }

    override suspend fun save(folder: Folder) = withContext(NonCancellable) {
        // REPLACE writes the full row; carry the server revision across so a
        // rename of a synced folder stays an update, not a new row.
        val entity = folder.toEntity()
        entity.syncedRevision = folderDao.getSyncedRevision(folder.id) ?: 0
        folderDao.insert(entity)
    }

    override suspend fun delete(folderId: String) = withContext(NonCancellable) {
        val now = Clock.System.now().toEpochMilliseconds()
        // Notes survive their folder: move them (dirty, so the move syncs)
        // before the tombstone, then the folder follows the v7 delete split.
        noteDao.moveNotesToFolder(folderId, DEFAULT_FOLDER_ID, now)
        folderDao.tombstone(folderId, now)
        folderDao.purgeUnsynced(folderId)
    }
}
