package io.ak1.paper.data.repository

import io.ak1.paper.data.local.DoodleDao
import io.ak1.paper.data.mapper.toDomain
import io.ak1.paper.data.mapper.toEntity
import io.ak1.paper.domain.model.Doodle
import io.ak1.paper.domain.repository.DoodlesRepository

class DoodlesRepositoryImpl(private val doodleDao: DoodleDao) : DoodlesRepository {
    override suspend fun create(doodle: Doodle) = doodleDao.insert(doodle.toEntity())
    override suspend fun getDoodleById(doodleId: String): Doodle? =
        doodleDao.getDoodleById(doodleId)?.toDomain()
    override suspend fun deleteDoodleById(doodleId: String) = doodleDao.deleteDoodle(doodleId)
    override suspend fun deleteDoodleByNoteId(noteId: String) = doodleDao.deleteDoodleByNote(noteId)
}
