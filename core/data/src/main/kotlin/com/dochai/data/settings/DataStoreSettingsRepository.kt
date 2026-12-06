package com.dochai.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dochai.domain.settings.AppSettings
import com.dochai.domain.settings.HistoryRetention
import com.dochai.domain.settings.SettingsRepository
import com.dochai.domain.settings.ThemeChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DataStoreSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {

    override val settings: Flow<AppSettings> = store.data.map { p ->
        AppSettings(
            theme = p[THEME].toEnum(ThemeChoice.SYSTEM),
            dynamicColor = p[DYNAMIC] ?: false,
            haptics = p[HAPTICS] ?: true,
            retention = p[RETENTION].toEnum(HistoryRetention.FOREVER),
            incognito = p[INCOGNITO] ?: false,
        )
    }

    override suspend fun setTheme(value: ThemeChoice) { store.edit { it[THEME] = value.name } }
    override suspend fun setDynamicColor(value: Boolean) { store.edit { it[DYNAMIC] = value } }
    override suspend fun setHaptics(value: Boolean) { store.edit { it[HAPTICS] = value } }
    override suspend fun setRetention(value: HistoryRetention) { store.edit { it[RETENTION] = value.name } }
    override suspend fun setIncognito(value: Boolean) { store.edit { it[INCOGNITO] = value } }
    override suspend fun clear() { store.edit { it.clear() } }

    private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
        enumValues<E>().firstOrNull { it.name == this } ?: default

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val HAPTICS = booleanPreferencesKey("haptics")
        val RETENTION = stringPreferencesKey("history_retention")
        val INCOGNITO = booleanPreferencesKey("incognito")
    }
}
