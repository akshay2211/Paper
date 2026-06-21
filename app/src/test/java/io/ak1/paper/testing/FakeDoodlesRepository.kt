package io.ak1.paper.testing

import io.ak1.paper.domain.repository.DoodlesRepository
import io.ak1.paper.models.Doodle

class FakeDoodlesRepository : DoodlesRepository {

    val store = mutableMapOf<String, Doodle>()

    override suspend fun create(doodle: Doodle) {
        store[doodle.doodleid] = doodle
    }

    override suspend fun getDoodleById(doodleId: String): Doodle? = store[doodleId]

    override suspend fun deleteDoodleById(doodleId: String) {
        store.remove(doodleId)
    }

    override suspend fun deleteDoodleByNoteId(noteId: String) {
        store.values.removeAll { it.attachedNoteId == noteId }
    }
}
