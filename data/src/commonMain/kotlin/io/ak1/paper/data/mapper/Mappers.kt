package io.ak1.paper.data.mapper

import io.ak1.paper.data.entity.DoodleEntity
import io.ak1.paper.data.entity.FolderEntity
import io.ak1.paper.data.entity.ImageEntity
import io.ak1.paper.data.entity.NoteEntity
import io.ak1.paper.data.entity.NoteWithRelations
import io.ak1.paper.domain.model.Doodle
import io.ak1.paper.domain.model.Folder
import io.ak1.paper.domain.model.Image
import io.ak1.paper.domain.model.Note
import io.ak1.paper.domain.model.NoteWithDoodleAndImage

internal fun NoteEntity.toDomain(): Note = Note(
    noteId = noteId,
    folderId = folderId,
    description = description,
    parentNoteId = parentNoteId,
    createdOn = createdOn,
    updatedOn = updatedOn,
)

internal fun Note.toEntity(): NoteEntity = NoteEntity(
    folderId = folderId,
    description = description,
).also {
    it.noteId = noteId
    it.parentNoteId = parentNoteId
    it.createdOn = createdOn
    it.updatedOn = updatedOn
}

internal fun DoodleEntity.toDomain(): Doodle = Doodle(
    doodleId = doodleid,
    attachedNoteId = attachedNoteId,
    rawText = rawText,
    uri = uri,
    createdOn = createdOn,
    updatedOn = updatedOn,
)

internal fun Doodle.toEntity(): DoodleEntity = DoodleEntity(
    attachedNoteId = attachedNoteId,
    rawText = rawText,
    uri = uri,
).also {
    it.doodleid = doodleId
    it.createdOn = createdOn
    it.updatedOn = updatedOn
}

internal fun ImageEntity.toDomain(): Image = Image(
    imageId = imageId,
    attachedNoteId = attachedNoteId,
    imageDesc = imageDesc,
    uri = uri,
    createdOn = createdOn,
    updatedOn = updatedOn,
)

internal fun Image.toEntity(): ImageEntity = ImageEntity(
    attachedNoteId = attachedNoteId,
    imageDesc = imageDesc,
    uri = uri,
).also {
    it.imageId = imageId
    it.createdOn = createdOn
    it.updatedOn = updatedOn
}

internal fun FolderEntity.toDomain(): Folder = Folder(
    id = id,
    name = name,
    orderKey = orderKey,
    createdOn = createdOn,
    updatedOn = updatedOn,
)

internal fun Folder.toEntity(): FolderEntity = FolderEntity(name).also {
    it.id = id
    it.orderKey = orderKey
    it.createdOn = createdOn
    it.updatedOn = updatedOn
}

internal fun NoteWithRelations.toDomain(): NoteWithDoodleAndImage = NoteWithDoodleAndImage(
    note = note.toDomain(),
    // @Relation can't carry a WHERE clause — tombstoned media is filtered here.
    imageList = imageList.filter { !it.deleted }.map { it.toDomain() },
    doodleList = doodleList.filter { !it.deleted }.map { it.toDomain() },
)
