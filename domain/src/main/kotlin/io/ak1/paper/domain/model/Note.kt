package io.ak1.paper.domain.model

import java.util.UUID

const val DEFAULT_FOLDER_ID = "default"

data class Note(
    val noteId: String = UUID.randomUUID().toString(),
    val folderId: String,
    val description: String,
    val createdOn: Long = System.currentTimeMillis(),
    val updatedOn: Long = System.currentTimeMillis(),
)

data class Doodle(
    val doodleId: String = UUID.randomUUID().toString(),
    val attachedNoteId: String,
    val rawText: String,
    val base64Text: String,
    val uri: String = "",
    val createdOn: Long = System.currentTimeMillis(),
    val updatedOn: Long = System.currentTimeMillis(),
)

data class Image(
    val imageId: String = UUID.randomUUID().toString(),
    val attachedNoteId: String,
    val imageText: String,
    val imageDesc: String? = null,
    val uri: String = "",
    val createdOn: Long = System.currentTimeMillis(),
    val updatedOn: Long = System.currentTimeMillis(),
)

data class Folder(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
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
)

fun NoteWithDoodleAndImage.getUriList(): MutableList<ClickableUri> {
    val list = doodleList
        .map { ClickableUri(it.doodleId, it.uri, it.updatedOn, isDoodle = true) }
        .toMutableList()
    list += imageList.map { ClickableUri(it.imageId, it.uri, it.updatedOn, isDoodle = false) }
    list.sortByDescending { it.updatedOn }
    return list
}
