@file:OptIn(ExperimentalTime::class, ExperimentalUuidApi::class)

package io.ak1.paper.data

import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.model.NoteVersion
import io.ak1.paper.domain.model.VersionOrigin
import io.ak1.paper.domain.model.VersionPolicy
import io.ak1.paper.domain.repository.BlocksRepository
import io.ak1.paper.domain.repository.NotesRepository
import io.ak1.paper.domain.repository.VersionsRepository
import io.ak1.paper.domain.util.toDescriptionMarkdown
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Web stand-in for the Room-backed VersionsRepositoryImpl: snapshots live in
 * the tab (like doodles/images here), stored as plain block lists instead of
 * JSON. Same semantics — content dedupe, prerestore safety snapshot, fresh
 * blockIds on restore, prerestore-first pruning.
 */
class InMemoryVersionsRepository(
    private val blocksRepository: BlocksRepository,
    private val notesRepository: NotesRepository,
    private val policy: VersionPolicy = VersionPolicy(),
) : VersionsRepository {

    private data class Stored(val version: NoteVersion, val blocks: List<NoteBlock>)

    private val versions = MutableStateFlow(mapOf<String, Stored>())

    /** Identity-free view of a block list — the dedupe key, mirroring the JSON hash. */
    private fun contentKey(blocks: List<NoteBlock>) = blocks.map {
        listOf(it.type.wire, it.orderKey, it.markdown, it.checked, it.indent, it.mediaId, it.widthFraction)
    }

    private fun liveForNote(noteId: String): List<Stored> =
        versions.value.values.filter { it.version.noteId == noteId }
            .sortedByDescending { it.version.createdOn }

    override fun observeVersions(noteId: String): Flow<List<NoteVersion>> =
        versions.map { all ->
            all.values.map { it.version }
                .filter { it.noteId == noteId }
                .sortedByDescending { it.createdOn }
        }

    override suspend fun capture(noteId: String, name: String?, origin: VersionOrigin): NoteVersion? {
        notesRepository.getNote(noteId) ?: return null
        val blocks = blocksRepository.getBlocks(noteId)
        val key = contentKey(blocks)
        val latest = liveForNote(noteId).firstOrNull()
        if (latest != null && contentKey(latest.blocks) == key) return null

        val version = NoteVersion(
            versionId = Uuid.random().toString(),
            noteId = noteId,
            name = name?.trim()?.takeIf { it.isNotEmpty() },
            origin = origin,
            createdOn = Clock.System.now().toEpochMilliseconds(),
            sizeBytes = blocks.sumOf { it.markdown.length.toLong() + 32 },
        )
        versions.update { it + (version.versionId to Stored(version, blocks)) }
        prune(noteId)
        return version
    }

    override suspend fun getBlocks(versionId: String): List<NoteBlock>? =
        versions.value[versionId]?.let { stored ->
            stored.blocks.map { it.copy(blockId = Uuid.random().toString()) }
        }

    override suspend fun restore(versionId: String) {
        val stored = versions.value[versionId] ?: return
        val note = notesRepository.getNote(stored.version.noteId)?.note ?: return
        capture(stored.version.noteId, name = null, origin = VersionOrigin.PRERESTORE)

        val blocks = stored.blocks.map { it.copy(blockId = Uuid.random().toString()) }
        blocksRepository.deleteAllForNote(stored.version.noteId)
        blocksRepository.saveAll(blocks)
        notesRepository.create(
            note.copy(
                description = blocks.toDescriptionMarkdown(),
                updatedOn = Clock.System.now().toEpochMilliseconds(),
            ),
        )
    }

    override suspend fun delete(versionId: String) {
        versions.update { it - versionId }
    }

    override suspend fun deleteAllForNote(noteId: String) {
        versions.update { all -> all.filterValues { it.version.noteId != noteId } }
    }

    private fun prune(noteId: String) {
        val live = liveForNote(noteId)
        val excess = live.size - policy.maxVersionsPerNote
        if (excess <= 0) return
        val (safety, saves) = live.partition { it.version.origin == VersionOrigin.PRERESTORE }
        val victims = (safety.sortedBy { it.version.createdOn } + saves.sortedBy { it.version.createdOn })
            .take(excess)
            .map { it.version.versionId }
            .toSet()
        versions.update { it - victims }
    }
}
