@file:OptIn(ExperimentalTime::class)

package io.ak1.paper.data.repository

import io.ak1.paper.data.local.ImageDao
import io.ak1.paper.data.mapper.toDomain
import io.ak1.paper.data.mapper.toEntity
import io.ak1.paper.domain.model.Image
import io.ak1.paper.domain.repository.ImageRepository
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class ImageRepositoryImpl(private val imageDao: ImageDao) : ImageRepository {

    override suspend fun create(image: Image) = withContext(NonCancellable) {
        val entity = image.toEntity()
        entity.syncedRevision = imageDao.getSyncedRevision(image.imageId) ?: 0
        imageDao.insert(entity)
    }

    override suspend fun getImageById(imageId: String): Image? =
        imageDao.getImageById(imageId)?.toDomain()

    override suspend fun deleteImageById(imageId: String) = withContext(NonCancellable) {
        imageDao.tombstone(imageId, Clock.System.now().toEpochMilliseconds())
        imageDao.purgeUnsynced(imageId)
    }

    override suspend fun deleteImageByNoteId(noteId: String) = withContext(NonCancellable) {
        imageDao.tombstoneByNote(noteId, Clock.System.now().toEpochMilliseconds())
        imageDao.purgeUnsyncedByNote(noteId)
    }
}
