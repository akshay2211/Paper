@file:OptIn(ExperimentalTime::class)

package io.ak1.paper.data.repository

import io.ak1.paper.data.local.DoodleDao
import io.ak1.paper.data.mapper.toDomain
import io.ak1.paper.data.mapper.toEntity
import io.ak1.paper.domain.model.Doodle
import io.ak1.paper.domain.repository.DoodlesRepository
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class DoodlesRepositoryImpl(private val doodleDao: DoodleDao) : DoodlesRepository {

    override suspend fun create(doodle: Doodle) = withContext(NonCancellable) {
        val entity = doodle.toEntity()
        entity.syncedRevision = doodleDao.getSyncedRevision(doodle.doodleId) ?: 0
        doodleDao.insert(entity)
    }

    override suspend fun getDoodleById(doodleId: String): Doodle? =
        doodleDao.getDoodleById(doodleId)?.toDomain()

    override suspend fun deleteDoodleById(doodleId: String) = withContext(NonCancellable) {
        doodleDao.tombstone(doodleId, Clock.System.now().toEpochMilliseconds())
        doodleDao.purgeUnsynced(doodleId)
    }

    override suspend fun deleteDoodleByNoteId(noteId: String) = withContext(NonCancellable) {
        doodleDao.tombstoneByNote(noteId, Clock.System.now().toEpochMilliseconds())
        doodleDao.purgeUnsyncedByNote(noteId)
    }
}
