package com.dirtymangotini.secondbrain.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.updateDataStore by preferencesDataStore(name = "update_prefs")

/** Small local store for the daily update-check time and a dismissed update. */
class UpdatePrefs(private val context: Context) {

    private val lastCheckKey = longPreferencesKey("last_check_day")
    private val dismissedKey = stringPreferencesKey("dismissed_update")

    private val data: Flow<androidx.datastore.preferences.core.Preferences> =
        context.updateDataStore.data.catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }

    val lastCheckDay: Flow<Long?> = data.map { it[lastCheckKey] }
    val dismissedUpdate: Flow<String?> = data.map { it[dismissedKey] }

    suspend fun setLastCheckDay(day: Long) {
        context.updateDataStore.edit { it[lastCheckKey] = day }
    }

    suspend fun setDismissedUpdate(key: String) {
        context.updateDataStore.edit { it[dismissedKey] = key }
    }

    suspend fun clearDismissedUpdate() {
        context.updateDataStore.edit { it.remove(dismissedKey) }
    }
}
