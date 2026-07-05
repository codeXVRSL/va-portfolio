package com.save.uimnotifier.model

enum class TimerType(
    val id: String,
    val label: String,
    val defaultMinutes: Long,
    val pausable: Boolean = false,
    val editable: Boolean = true
) {
    BIRDHOUSE("birdhouse", "Birdhouse Run", 50),
    HERB("herb", "Herb Run", 80),
    TREE("tree", "Tree Run", 480),
    DEATH_PILE("deathpile", "Death Pile", 60, pausable = true, editable = false);
}

data class TimerState(
    val type: TimerType,
    val running: Boolean = false,
    val paused: Boolean = false,
    val endTimeMillis: Long = 0L,
    val pausedRemainingMillis: Long = 0L,
    val durationMinutes: Long = type.defaultMinutes
) {
    fun remainingMillis(now: Long = System.currentTimeMillis()): Long = when {
        paused -> pausedRemainingMillis
        running -> (endTimeMillis - now).coerceAtLeast(0)
        else -> durationMinutes * 60_000
    }
}

fun formatMillis(ms: Long): String {
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
