@file:OptIn(ExperimentalUuidApi::class, ExperimentalTime::class)

package io.ak1.paper.domain.model

import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

const val DEFAULT_FOLDER_ID = "default"

private fun newId(): String = Uuid.random().toString()
private fun now(): Long = Clock.System.now().toEpochMilliseconds()

data class Note(
    val noteId: String = newId(),
    val folderId: String,
    val description: String,
    /** Parent note when this note is a nested sub-page; null for a root note. */
    val parentNoteId: String? = null,
    val createdOn: Long = now(),
    val updatedOn: Long = now(),
)

data class Doodle(
    val doodleId: String = newId(),
    val attachedNoteId: String,
    val rawText: String,
    val uri: String = "",
    val createdOn: Long = now(),
    val updatedOn: Long = now(),
)

data class Image(
    val imageId: String = newId(),
    val attachedNoteId: String,
    val imageDesc: String? = null,
    val uri: String = "",
    val createdOn: Long = now(),
    val updatedOn: Long = now(),
)

/**
 * A user folder (schema v11, synced). The default "Notes" folder is implicit —
 * it has no row, never syncs, and cannot be renamed or deleted; only folders
 * the user creates live here. [orderKey] is reserved for manual ordering.
 */
data class Folder(
    val id: String = newId(),
    val name: String,
    val orderKey: String = "",
    val createdOn: Long = now(),
    val updatedOn: Long = now(),
)

data class NoteWithDoodleAndImage(
    val note: Note,
    val imageList: List<Image> = emptyList(),
    val doodleList: List<Doodle> = emptyList(),
)

data class ClickableUri(
    val id: String,
    val uri: String,
    val updatedOn: Long,
    val isDoodle: Boolean,
    /** Doodle stroke data — doodles render from this, not from a PNG uri. */
    val rawText: String? = null,
)

fun NoteWithDoodleAndImage.getUriList(): MutableList<ClickableUri> {
    val list = doodleList
        .map { ClickableUri(it.doodleId, it.uri, it.updatedOn, isDoodle = true, rawText = it.rawText) }
        .toMutableList()
    list += imageList.map { ClickableUri(it.imageId, it.uri, it.updatedOn, isDoodle = false) }
    list.sortByDescending { it.updatedOn }
    return list
}
