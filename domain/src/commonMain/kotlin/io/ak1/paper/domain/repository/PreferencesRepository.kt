package io.ak1.paper.domain.repository

import kotlinx.coroutines.flow.Flow

const val THEME_SYSTEM = 0
const val THEME_LIGHT = 1
const val THEME_DARK = 2

interface PreferencesRepository {
    /** One of [THEME_SYSTEM], [THEME_LIGHT], [THEME_DARK]. */
    val theme: Flow<Int>
    suspend fun setTheme(value: Int)
}
