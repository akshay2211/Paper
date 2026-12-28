package io.ak1.paper.data.repository

import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.model.NoteWithDoodleAndImage
import io.ak1.paper.domain.repository.BlocksRepository
import io.ak1.paper.domain.repository.DoodlesRepository
import io.ak1.paper.domain.repository.ImageRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.UndoableNoteDeletion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class UndoableNoteDeletionImpl(
    private val notesRepository: NotesRepository,
    private val doodlesRepository: DoodlesRepository,
    private val imageRepository: ImageRepository,
    private val blocksRepository: BlocksRepository,
) : UndoableNoteDeletion {

    private val _pending = MutableStateFlow<NoteWithDoodleAndImage?>(null)
    override val pending: StateFlow<NoteWithDoodleAndImage?> = _pending.asStateFlow()

    // Blocks ride along with the pending note: restored via REPLACE upserts,
    // which revive the tombstones and re-mark the rows dirty.
    private var pendingBlocks: List<NoteBlock> = emptyList()

    override suspend fun delete(note: NoteWithDoodleAndImage) {
        pendingBlocks = blocksRepository.getBlocks(note.note.noteId)
        _pending.value = note
        notesRepository.delete(note.note.noteId)
    }

    override suspend fun undo() {
        val note = _pending.value ?: return
        _pending.value = null
        notesRepository.create(note.note)
        note.doodleList.forEach { doodlesRepository.create(it) }
        note.imageList.forEach { imageRepository.create(it) }
        blocksRepository.saveAll(pendingBlocks)
        pendingBlocks = emptyList()
    }

    override fun clear() {
        _pending.value = null
        pendingBlocks = emptyList()
    }
}
