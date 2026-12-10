package com.deriniptv.playerpro.ui.components

import android.content.Context

object PlaybackProgressManager {
    private const val PREF_NAME = "derin_playback_progress"

    fun saveProgress(context: Context, contentId: String, positionMs: Long, durationMs: Long) {
        if (contentId.isBlank() || positionMs < 5_000L) return
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

        // Video %95'ten fazla izlendiyse (bitti sayılır) kaydı sıfırla
        if (durationMs > 0L && positionMs.toFloat() / durationMs.toFloat() >= 0.95f) {
            clearProgress(context, contentId)
            return
        }

        prefs.edit()
            .putLong("pos_$contentId", positionMs)
            .putLong("dur_$contentId", durationMs)
            .putLong("time_$contentId", System.currentTimeMillis())
            .apply()
    }

    fun getSavedPosition(context: Context, contentId: String): Long {
        if (contentId.isBlank()) return 0L
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getLong("pos_$contentId", 0L)
    }

    fun getProgressRatio(context: Context, contentId: String): Float {
        if (contentId.isBlank()) return 0f
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val pos = prefs.getLong("pos_$contentId", 0L)
        val dur = prefs.getLong("dur_$contentId", 0L)
        return if (pos > 0L && dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
    }

    fun clearProgress(context: Context, contentId: String) {
        if (contentId.isBlank()) return
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("pos_$contentId")
            .remove("dur_$contentId")
            .remove("time_$contentId")
            .apply()
    }
}
