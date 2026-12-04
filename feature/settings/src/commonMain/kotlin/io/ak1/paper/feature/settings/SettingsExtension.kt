package io.ak1.paper.feature.settings

import androidx.compose.runtime.Composable

/**
 * A section contributed to the settings screen by another module. Bind
 * instances in Koin (any qualifier) — the screen collects them all via
 * `getAll` and renders them between the built-in preferences and the footer
 * links, ordered by [order]. The open-source app contributes none.
 */
interface SettingsExtension {
    val order: Int get() = 0

    @Composable
    fun Section()
}
