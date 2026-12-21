@file:OptIn(ExperimentalCoroutinesApi::class)

package io.ak1.paper.feature.note

import io.ak1.paper.domain.model.BlockType
import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.model.NoteVersion
import io.ak1.paper.domain.model.VersionOrigin
import io.ak1.paper.domain.repository.VersionsRepository
import io.ak1.paper.feature.note.versions.VersionHistoryViewModel
import io.ak1.paper.feature.note.versions.versionAgeLabel
import io.ak1.paper.feature.note.versions.versionSizeLabel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

private class FakeVersionsRepository : VersionsRepository {
    val stored = MutableStateFlow<List<NoteVersion>>(emptyList())
    val blocksById = mutableMapOf<String, List<NoteBlock>>()
    val restoredIds = mutableListOf<String>()
    val deletedIds = mutableListOf<String>()

    override fun observeVersions(noteId: String): Flow<List<NoteVersion>> =
        stored.map { all -> all.filter { it.noteId == noteId } }

    override suspend fun capture(noteId: String, name: String?, origin: VersionOrigin): NoteVersion? = null

    override suspend fun getBlocks(versionId: String): List<NoteBlock>? = blocksById[versionId]

    override suspend fun restore(versionId: String) {
        restoredIds += versionId
    }

    override suspend fun delete(versionId: String) {
        deletedIds += versionId
        stored.value = stored.value.filterNot { it.versionId == versionId }
    }

    override suspend fun deleteAllForNote(noteId: String) {
        stored.value = stored.value.filterNot { it.noteId == noteId }
    }
}

private fun version(id: String, noteId: String = "n1", name: String? = null) = NoteVersion(
    versionId = id,
    noteId = noteId,
    name = name,
    origin = VersionOrigin.MANUAL,
    createdOn = 1_000,
    sizeBytes = 64,
)

class VersionHistoryViewModelTest {

    private val repo = FakeVersionsRepository()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = VersionHistoryViewModel("n1", repo)

    @Test
    fun listsOnlyThisNotesVersions() = runTest {
        repo.stored.value = listOf(version("v1"), version("v2", noteId = "other"))

        val versions = viewModel().versions.first { it.isNotEmpty() }

        assertEquals(listOf("v1"), versions.map { it.versionId })
    }

    @Test
    fun openPreviewLoadsFrozenBlocks() = runTest {
        repo.stored.value = listOf(version("v1", name = "draft"))
        repo.blocksById["v1"] = listOf(
            NoteBlock(noteId = "n1", type = BlockType.PARAGRAPH, orderKey = "a", markdown = "frozen"),
        )
        val vm = viewModel()
        vm.versions.first { it.isNotEmpty() }

        vm.openPreview("v1")

        val preview = vm.preview.value
        assertNotNull(preview)
        assertEquals("draft", preview.version.name)
        assertEquals("frozen", preview.blocks.single().markdown)

        vm.closePreview()
        assertNull(vm.preview.value)
    }

    @Test
    fun restoreDelegatesAndSignals() = runTest {
        repo.stored.value = listOf(version("v1"))
        val vm = viewModel()
        vm.versions.first { it.isNotEmpty() }
        assertFalse(vm.restored.value)

        vm.restore("v1")

        assertEquals(listOf("v1"), repo.restoredIds)
        assertTrue(vm.restored.value)
        assertNull(vm.preview.value)
    }

    @Test
    fun deleteClosesItsOwnPreview() = runTest {
        repo.stored.value = listOf(version("v1"))
        repo.blocksById["v1"] = emptyList()
        val vm = viewModel()
        vm.versions.first { it.isNotEmpty() }
        vm.openPreview("v1")
        assertNotNull(vm.preview.value)

        vm.delete("v1")

        assertEquals(listOf("v1"), repo.deletedIds)
        assertNull(vm.preview.value)
    }

    @Test
    fun ageLabelsBucketSensibly() {
        val now = 10_000_000_000L
        assertEquals("Just now", versionAgeLabel(now - 30_000, now))
        assertEquals("5m ago", versionAgeLabel(now - 5 * 60_000, now))
        assertEquals("3h ago", versionAgeLabel(now - 3 * 60 * 60_000, now))
        assertEquals("2d ago", versionAgeLabel(now - 2 * 24 * 60 * 60_000, now))
        assertEquals("3w ago", versionAgeLabel(now - 25L * 24 * 60 * 60_000, now))
        assertEquals("Just now", versionAgeLabel(now + 60_000, now), "clock skew clamps to now")
    }

    @Test
    fun sizeLabelsPickUnits() {
        assertEquals("512 B", versionSizeLabel(512))
        assertEquals("2.5 KB", versionSizeLabel(2_560))
        assertEquals("1.5 MB", versionSizeLabel(1_572_864))
    }
}
