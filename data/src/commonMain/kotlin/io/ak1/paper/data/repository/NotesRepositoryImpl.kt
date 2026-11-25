package io.ak1.paper.data.repository

import io.ak1.paper.data.local.DoodleDao
import io.ak1.paper.data.local.ImageDao
import io.ak1.paper.data.local.NoteDao
import io.ak1.paper.data.mapper.toDomain
import io.ak1.paper.data.mapper.toEntity
import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.NotesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NotesRepositoryImpl(
    private val noteDao: NoteDao,
    private val doodleDao: DoodleDao,
    private val imageDao: ImageDao,
) : NotesRepository {

    override suspend fun create(note: Note) {
        noteDao.insert(note.toEntity())
    }

    override suspend fun getNote(noteId: String): NoteWithDoodleAndImage? =
        noteDao.getNoteById(noteId)?.toDomain()

    override suspend fun delete(noteId: String) {
        noteDao.deleteNote(noteId)
        doodleDao.deleteDoodleByNote(noteId)
        imageDao.deleteImageByNote(noteId)
    }

    override fun observeNotes(): Flow<List<NoteWithDoodleAndImage>> =
        noteDao.getAllNotesByFolderId(DEFAULT_FOLDER_ID).map { rows -> rows.map { it.toDomain() } }

    override fun getNotesBySearch(query: String): Flow<List<NoteWithDoodleAndImage>> =
        noteDao.getNotesBySearch(query).map { rows -> rows.map { it.toDomain() } }

    override fun getNoteByFlow(noteId: String): Flow<NoteWithDoodleAndImage?> =
        noteDao.getNoteByIdByFlow(noteId).map { it?.toDomain() }
}
