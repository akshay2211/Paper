@file:OptIn(ExperimentalTime::class)

package io.ak1.paper.feature.note.versions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.ak1.paper.domain.model.NoteBlock
import io.ak1.paper.domain.model.NoteVersion
import io.ak1.paper.domain.repository.VersionsRepository
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A version opened for inspection: its metadata plus the frozen blocks. */
data class VersionPreview(
    val version: NoteVersion,
    val blocks: List<NoteBlock>,
)

class VersionHistoryViewModel(
    private val noteId: String,
    private val versionsRepository: VersionsRepository,
) : ViewModel() {

    val versions: StateFlow<List<NoteVersion>> = versionsRepository
        .observeVersions(noteId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _preview = MutableStateFlow<VersionPreview?>(null)
    val preview: StateFlow<VersionPreview?> = _preview.asStateFlow()

    /** Set once a restore completes; the screen navigates back to the editor. */
    private val _restored = MutableStateFlow(false)
    val restored: StateFlow<Boolean> = _restored.asStateFlow()

    fun openPreview(versionId: String) {
        viewModelScope.launch {
            val version = versions.value.firstOrNull { it.versionId == versionId } ?: return@launch
            val blocks = versionsRepository.getBlocks(versionId) ?: return@launch
            _preview.value = VersionPreview(version, blocks)
        }
    }

    fun closePreview() {
        _preview.value = null
    }

    fun restore(versionId: String) {
        viewModelScope.launch {
            versionsRepository.restore(versionId)
            _preview.value = null
            _restored.value = true
        }
    }

    fun delete(versionId: String) {
        viewModelScope.launch {
            versionsRepository.delete(versionId)
            if (_preview.value?.version?.versionId == versionId) _preview.value = null
        }
    }
}

/**
 * Compact relative age for the history list — pure for tests. [now] defaults
 * to the wall clock.
 */
fun versionAgeLabel(createdOn: Long, now: Long = Clock.System.now().toEpochMilliseconds()): String {
    val minutes = ((now - createdOn).coerceAtLeast(0)) / 60_000
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 60 * 24 -> "${minutes / 60}h ago"
        minutes < 60 * 24 * 7 -> "${minutes / (60 * 24)}d ago"
        else -> "${minutes / (60 * 24 * 7)}w ago"
    }
}

/** "2.4 KB" style size for the list row. */
fun versionSizeLabel(sizeBytes: Long): String = when {
    sizeBytes < 1024 -> "$sizeBytes B"
    sizeBytes < 1024 * 1024 -> {
        val tenths = sizeBytes * 10 / 1024
        "${tenths / 10}.${tenths % 10} KB"
    }
    else -> {
        val tenths = sizeBytes * 10 / (1024 * 1024)
        "${tenths / 10}.${tenths % 10} MB"
    }
}
