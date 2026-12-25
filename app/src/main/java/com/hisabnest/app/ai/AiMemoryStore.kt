package com.hisabnest.app.ai

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Local persistence for [AiMemory] in its own DataStore file, so it
 * needs no database migration and never enters cloud sync. The JSON
 * payload ([AiMemoryEngine.toJson]) is backup-ready: a backup writer
 * can store it under an "ai_memory" key and restore through
 * [importJson] without schema changes. Secrets are refused by
 * [AiMemoryEngine] before they can reach this store, and
 * [AiMemoryEngine.fromJson] drops secret-looking entries and
 * re-applies caps on every read/import, so a tampered or old
 * payload cannot smuggle a PIN/password/API key back in.
 */
private val Context.aiMemoryDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "ai_memory")

@Singleton
class AiMemoryStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val appContext = context.applicationContext
    private val key = stringPreferencesKey("ai_memory_json")

    val memory: Flow<AiMemory> = appContext.aiMemoryDataStore.data
        .map { prefs -> AiMemoryEngine.fromJson(prefs[key]) }

    suspend fun current(): AiMemory = memory.first()

    suspend fun update(transform: (AiMemory) -> AiMemory) {
        appContext.aiMemoryDataStore.edit { prefs ->
            val updated = transform(AiMemoryEngine.fromJson(prefs[key]))
            prefs[key] = AiMemoryEngine.toJson(updated)
        }
    }

    /** Clears everything learned; the enabled choice is kept. */
    suspend fun clear() {
        update { AiMemory(enabled = it.enabled) }
    }

    suspend fun setEnabled(enabled: Boolean) {
        update { it.copy(enabled = enabled) }
    }

    suspend fun exportJson(): String =
        AiMemoryEngine.toJson(current())

    suspend fun importJson(json: String) {
        val parsed = AiMemoryEngine.fromJson(json)
        appContext.aiMemoryDataStore.edit { prefs ->
            prefs[key] = AiMemoryEngine.toJson(parsed)
        }
    }
}
