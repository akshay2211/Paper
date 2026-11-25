@file:OptIn(ExperimentalUuidApi::class)

package io.ak1.paper.data.repository

import io.ak1.paper.domain.model.ClickableUri
import io.ak1.paper.domain.model.ImageChooserType
import io.ak1.paper.domain.repository.LocalRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class LocalRepositoryImpl : LocalRepository {

    override val currentNote = MutableStateFlow("")
    override suspend fun saveCurrentNote(currentNote: String) {
        this.currentNote.value = currentNote
    }

    override val currentDoodleId = MutableStateFlow(Uuid.random().toString())
    override suspend fun saveCurrentDoodleId(currentDoodleId: String) {
        this.currentDoodleId.value = currentDoodleId
    }

    override val currentImageId = MutableStateFlow(Uuid.random().toString())
    override suspend fun saveCurrentImageId(currentImageId: String) {
        this.currentImageId.value = currentImageId
    }

    override val currentImageType = MutableStateFlow(ImageChooserType.NONE)
    override suspend fun saveCurrentImageType(imageChooserType: ImageChooserType) {
        this.currentImageType.value = imageChooserType
    }

    override val currentMediaList = MutableStateFlow(emptyList<ClickableUri>())
    override suspend fun saveCurrentMediaList(list: List<ClickableUri>) {
        currentMediaList.value = list
    }

    override val currentSelectedPosition = MutableStateFlow(0)
    override suspend fun saveSelectedPosition(position: Int) {
        currentSelectedPosition.value = position
    }
}
