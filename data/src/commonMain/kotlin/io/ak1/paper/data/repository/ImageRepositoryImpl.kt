package io.ak1.paper.data.repository

import io.ak1.paper.data.local.ImageDao
import io.ak1.paper.data.mapper.toDomain
import io.ak1.paper.data.mapper.toEntity
import io.ak1.paper.domain.model.Image
import io.ak1.paper.domain.repository.ImageRepository

class ImageRepositoryImpl(private val imageDao: ImageDao) : ImageRepository {
    override suspend fun create(image: Image) = imageDao.insert(image.toEntity())
    override suspend fun getImageById(imageId: String): Image? =
        imageDao.getImageById(imageId)?.toDomain()
    override suspend fun deleteImageById(imageId: String) = imageDao.deleteImage(imageId)
    override suspend fun deleteImageByNoteId(noteId: String) = imageDao.deleteImageByNote(noteId)
}
