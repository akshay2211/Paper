package io.ak1.paper.domain.repository

import io.ak1.paper.domain.model.Folder
import kotlinx.coroutines.flow.Flow

interface FoldersRepository {
    /** Live user folders (the implicit default "Notes" folder is not listed). */
    fun observeFolders(): Flow<List<Folder>>

    /** Create or rename (same id upserts, carrying the sync revision across). */
    suspend fun save(folder: Folder)

    /**
     * Delete the folder; its notes move to the default "Notes" folder rather
     * than being deleted with it.
     */
    suspend fun delete(folderId: String)
}
