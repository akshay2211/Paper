package io.ak1.paper.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import io.ak1.paper.domain.repository.PreferencesRepository
import io.ak1.paper.domain.repository.THEME_SYSTEM
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath

/**
 * File name matches the pre-KMP `preferencesDataStore(name = "settings")` delegate
 * so existing Android installs keep their preferences.
 */
internal const val PREFERENCES_FILE = "settings.preferences_pb"

private val themeKey = intPreferencesKey("list_theme")

fun createPreferencesDataStore(producePath: () -> String): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath(produceFile = { producePath().toPath() })

class PreferencesRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
) : PreferencesRepository {

    override val theme: Flow<Int> = dataStore.data.map { it[themeKey] ?: THEME_SYSTEM }

    override suspend fun setTheme(value: Int) {
        dataStore.edit { it[themeKey] = value }
    }
}
