package com.save.uimnotifier.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.save.uimnotifier.model.TimerState
import com.save.uimnotifier.model.TimerType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.timerDataStore by preferencesDataStore(name = "uim_timers")

class TimerRepository(private val context: Context) {

    private fun keyEnd(t: TimerType) = longPreferencesKey("${t.id}_end")
    private fun keyRunning(t: TimerType) = booleanPreferencesKey("${t.id}_running")
    private fun keyPaused(t: TimerType) = booleanPreferencesKey("${t.id}_paused")
    private fun keyPausedRemaining(t: TimerType) = longPreferencesKey("${t.id}_paused_rem")
    private fun keyDuration(t: TimerType) = longPreferencesKey("${t.id}_duration_min")

    val timers: Flow<List<TimerState>> = context.timerDataStore.data.map { prefs ->
        TimerType.entries.map { prefs.toState(it) }
    }

    suspend fun snapshot(): List<TimerState> =
        context.timerDataStore.data.first().let { prefs ->
            TimerType.entries.map { prefs.toState(it) }
        }

    private fun Preferences.toState(t: TimerType) = TimerState(
        type = t,
        running = this[keyRunning(t)] ?: false,
        paused = this[keyPaused(t)] ?: false,
        endTimeMillis = this[keyEnd(t)] ?: 0L,
        pausedRemainingMillis = this[keyPausedRemaining(t)] ?: 0L,
        durationMinutes = this[keyDuration(t)] ?: t.defaultMinutes
    )

    suspend fun start(t: TimerType) {
        context.timerDataStore.edit { prefs ->
            val duration = prefs[keyDuration(t)] ?: t.defaultMinutes
            prefs[keyEnd(t)] = System.currentTimeMillis() + duration * 60_000
            prefs[keyRunning(t)] = true
            prefs[keyPaused(t)] = false
        }
    }

    suspend fun reset(t: TimerType) {
        context.timerDataStore.edit { prefs ->
            prefs[keyRunning(t)] = false
            prefs[keyPaused(t)] = false
            prefs[keyEnd(t)] = 0L
            prefs[keyPausedRemaining(t)] = 0L
        }
    }

    /** Death pile: pause while logged out (the pile timer only ticks while you're logged in). */
    suspend fun pause(t: TimerType) {
        context.timerDataStore.edit { prefs ->
            val end = prefs[keyEnd(t)] ?: return@edit
            prefs[keyPausedRemaining(t)] = (end - System.currentTimeMillis()).coerceAtLeast(0)
            prefs[keyPaused(t)] = true
        }
    }

    suspend fun resume(t: TimerType) {
        context.timerDataStore.edit { prefs ->
            val rem = prefs[keyPausedRemaining(t)] ?: return@edit
            prefs[keyEnd(t)] = System.currentTimeMillis() + rem
            prefs[keyPaused(t)] = false
        }
    }

    suspend fun setDuration(t: TimerType, minutes: Long) {
        context.timerDataStore.edit { prefs ->
            prefs[keyDuration(t)] = minutes.coerceIn(1, 24 * 60)
        }
    }
}
