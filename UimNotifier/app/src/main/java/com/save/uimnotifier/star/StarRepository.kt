package com.save.uimnotifier.star

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.save.uimnotifier.data.timerDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class StarRepository(private val context: Context) {

    private val keyStarsJson = stringPreferencesKey("stars_json")
    private val keyLastSync = longPreferencesKey("stars_last_sync")
    private val keyEndpoint = stringPreferencesKey("stars_endpoint")
    private val keySharedKey = stringPreferencesKey("stars_shared_key")
    private val keyNotify = booleanPreferencesKey("stars_notify")
    private val keyNotified = stringSetPreferencesKey("stars_notified")
    private val keyLiveMode = booleanPreferencesKey("stars_live_mode")

    data class StarSettings(
        val endpoint: String,
        val sharedKey: String,
        val notifyOnLanding: Boolean,
        val liveMode: Boolean
    )

    val settings: Flow<StarSettings> = context.timerDataStore.data.map { p ->
        StarSettings(
            endpoint = p[keyEndpoint] ?: StarApi.DEFAULT_ENDPOINT,
            sharedKey = p[keySharedKey] ?: StarApi.DEFAULT_KEY,
            notifyOnLanding = p[keyNotify] ?: true,
            liveMode = p[keyLiveMode] ?: false
        )
    }

    val stars: Flow<List<Star>> = context.timerDataStore.data.map { p ->
        decode(p[keyStarsJson] ?: "[]")
    }

    val lastSync: Flow<Long> = context.timerDataStore.data.map { p -> p[keyLastSync] ?: 0L }

    suspend fun settingsSnapshot(): StarSettings = settings.first()
    suspend fun starsSnapshot(): List<Star> = stars.first()

    suspend fun saveSettings(endpoint: String, sharedKey: String, notify: Boolean) {
        context.timerDataStore.edit { p ->
            p[keyEndpoint] = endpoint.trim()
            p[keySharedKey] = sharedKey.trim()
            p[keyNotify] = notify
        }
    }

    suspend fun setLiveMode(enabled: Boolean) {
        context.timerDataStore.edit { p -> p[keyLiveMode] = enabled }
    }

    suspend fun saveStars(stars: List<Star>) {
        context.timerDataStore.edit { p ->
            p[keyStarsJson] = encode(stars)
            p[keyLastSync] = System.currentTimeMillis()
        }
    }

    /** Returns the subset of [candidates] not yet notified, and marks them notified. */
    suspend fun filterUnnotified(candidates: List<Star>): List<Star> {
        var fresh: List<Star> = emptyList()
        context.timerDataStore.edit { p ->
            val seen = p[keyNotified] ?: emptySet()
            fresh = candidates.filter { it.key !in seen }
            // keep the set bounded: only remember recent keys
            p[keyNotified] = (seen + fresh.map { it.key }).takeLast(200).toSet()
        }
        return fresh
    }

    private fun encode(stars: List<Star>): String {
        val arr = JSONArray()
        stars.forEach { s ->
            arr.put(
                JSONObject()
                    .put("location", s.location)
                    .put("world", s.world)
                    .put("minTime", s.minTime)
                    .put("maxTime", s.maxTime)
            )
        }
        return arr.toString()
    }

    private fun decode(json: String): List<Star> = runCatching {
        StarApi.parse(json)
    }.getOrDefault(emptyList())

    private fun <T> Collection<T>.takeLast(n: Int): List<T> = toList().let {
        if (it.size <= n) it else it.subList(it.size - n, it.size)
    }
}
