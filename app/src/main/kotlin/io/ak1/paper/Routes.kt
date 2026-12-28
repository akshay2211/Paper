package io.ak1.paper

import io.ak1.paper.domain.model.DEFAULT_FOLDER_ID
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

/** [folderId] only matters for a note that doesn't exist yet (new-note flow). */
@Serializable
data class NoteRoute(val noteId: String, val folderId: String = DEFAULT_FOLDER_ID)

@Serializable
data object SearchRoute

@Serializable
data object AskRoute

@Serializable
data object SettingsRoute

/** [doodleId] empty means "create a new doodle on this note". */
@Serializable
data class DoodleRoute(val noteId: String, val doodleId: String = "")

/** [chooser] is an [io.ak1.paper.domain.model.ImageChooserType] name. */
@Serializable
data class ImageRoute(val noteId: String, val chooser: String)

@Serializable
data class PreviewRoute(val noteId: String, val index: Int)

/** Saved states of one note (version history). */
@Serializable
data class VersionHistoryRoute(val noteId: String)

// Lab prototype (block-based editor); entry lives behind Settings → Labs.
@Serializable
data object BlockEditorLabRoute
