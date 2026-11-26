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
