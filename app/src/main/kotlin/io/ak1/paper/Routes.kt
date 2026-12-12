package io.ak1.paper

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class NoteRoute(val noteId: String)

@Serializable
data object SearchRoute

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

// Lab prototype (block-based editor); entry lives behind Settings → Labs.
@Serializable
data object BlockEditorLabRoute
