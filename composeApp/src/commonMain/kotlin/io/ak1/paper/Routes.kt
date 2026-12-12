package io.ak1.paper

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class NoteRoute(val noteId: String)

@Serializable
data class DoodleRoute(val noteId: String, val doodleId: String)

@Serializable
data class PreviewRoute(val noteId: String, val index: Int)

@Serializable
data object SearchRoute

@Serializable
data object SettingsRoute

// Lab prototype (block-based editor); entry lives behind Settings → Labs.
@Serializable
data object BlockEditorLabRoute
