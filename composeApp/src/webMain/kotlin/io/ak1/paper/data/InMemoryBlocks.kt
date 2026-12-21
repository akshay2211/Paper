package io.ak1.paper.data

import io.ak1.paper.domain.model.BlockType
import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.repository.BlocksRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.util.OrderKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-memory blocks for the web build (no Room). Mirrors the behaviour the
 * editor relies on: lazy backfill of a note's legacy fields into blocks on
 * first open, per-block CRUD, and an observable list. Not persisted across a
 * reload (web is the lite, in-memory target); a note's blocks simply re-derive
 * from its description on next open.
 */
class InMemoryBlocksRepository(
    private val notes: NotesRepository,
) : BlocksRepository {

    // noteId -> its blocks. A present-but-empty entry means "already
    // backfilled", so deleting everything never resurrects the body. No
    // tombstones here — web has no sync, so delete just removes the block.
    private val byNote = mutableMapOf<String, MutableList<NoteBlock>>()
    private val flows = mutableMapOf<String, MutableStateFlow<List<NoteBlock>>>()

    private fun live(noteId: String): List<NoteBlock> =
        byNote[noteId].orEmpty().sortedBy { it.orderKey }

    private fun flowFor(noteId: String) =
        flows.getOrPut(noteId) { MutableStateFlow(live(noteId)) }

    private fun emit(noteId: String) {
        flowFor(noteId).value = live(noteId)
    }

    override suspend fun ensureBlocks(noteId: String) {
        if (byNote.containsKey(noteId)) return
        val note = notes.getNote(noteId) ?: return
        val list = mutableListOf<NoteBlock>()
        var key: String? = null
        fun nextKey(): String = OrderKeys.between(key, null).also { key = it }

        // One paragraph block per line — a block must not carry embedded
        // newlines (editing one fires the newline-split handler, which doesn't
        // converge on web). The description is the editor's line-joined
        // writeback, so splitting on '\n' round-trips it back into blocks.
        note.note.description.split('\n').filter { it.isNotBlank() }.forEach { line ->
            list += NoteBlock(noteId = noteId, type = BlockType.PARAGRAPH, orderKey = nextKey(), markdown = line)
        }
        note.doodleList.forEach { list += NoteBlock(noteId = noteId, type = BlockType.DOODLE, orderKey = nextKey(), mediaId = it.doodleId) }
        note.imageList.forEach { list += NoteBlock(noteId = noteId, type = BlockType.IMAGE, orderKey = nextKey(), mediaId = it.imageId) }

        byNote[noteId] = list
        emit(noteId)
    }

    override suspend fun getBlocks(noteId: String): List<NoteBlock> = live(noteId)

    override suspend fun getAllBlocksIncludingDeleted(noteId: String): List<NoteBlock> =
        byNote[noteId].orEmpty()

    override fun observeBlocks(noteId: String): Flow<List<NoteBlock>> = flowFor(noteId)

    override suspend fun save(block: NoteBlock) {
        val list = byNote.getOrPut(block.noteId) { mutableListOf() }
        list.removeAll { it.blockId == block.blockId }
        list += block
        emit(block.noteId)
    }

    override suspend fun saveAll(blocks: List<NoteBlock>) {
        blocks.forEach { block ->
            val list = byNote.getOrPut(block.noteId) { mutableListOf() }
            list.removeAll { it.blockId == block.blockId }
            list += block
        }
        blocks.map { it.noteId }.toSet().forEach { emit(it) }
    }

    override suspend fun delete(blockId: String) {
        byNote.forEach { (noteId, list) ->
            if (list.removeAll { it.blockId == blockId }) emit(noteId)
        }
    }

    override suspend fun deleteAllForNote(noteId: String) {
        // Keep the (now empty) entry so the backfill guard still holds.
        byNote[noteId] = mutableListOf()
        emit(noteId)
    }
}
