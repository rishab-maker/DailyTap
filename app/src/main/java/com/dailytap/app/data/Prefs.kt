package com.dailytap.app.data

import android.content.Context

object Prefs {
    private const val PREF_NAME = "dailytap_prefs"
    private const val KEY_CURRENCY = "currency"
    private const val KEY_DAILY_BUDGET_PAISE = "daily_budget_paise"
    private const val KEY_PRESETS = "quick_presets"
    private const val KEY_LAST_UPDATE_CHECK_MS = "last_update_check_ms"
    private const val KEY_RECENT_NOTES = "recent_notes"
    private const val NOTE_SEP = "\u001F"
    private const val MAX_RECENT_NOTES = 12

    const val DEFAULT_CURRENCY = "₹"
    const val DEFAULT_PRESETS_CSV = "10,50,100,1000"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getCurrency(context: Context): String =
        prefs(context).getString(KEY_CURRENCY, DEFAULT_CURRENCY)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_CURRENCY

    fun setCurrency(context: Context, symbol: String) {
        val clean = symbol.trim().take(3).ifEmpty { DEFAULT_CURRENCY }
        prefs(context).edit().putString(KEY_CURRENCY, clean).apply()
    }

    fun getDailyBudgetPaise(context: Context): Long =
        prefs(context).getLong(KEY_DAILY_BUDGET_PAISE, 0L)

    fun setDailyBudgetPaise(context: Context, paise: Long) {
        prefs(context).edit().putLong(KEY_DAILY_BUDGET_PAISE, paise.coerceAtLeast(0L)).apply()
    }

    fun getQuickPresets(context: Context): List<Int> {
        val raw = prefs(context).getString(KEY_PRESETS, DEFAULT_PRESETS_CSV) ?: DEFAULT_PRESETS_CSV
        val parsed = raw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..100000 }
        return if (parsed.size == 4) parsed else listOf(10, 50, 100, 1000)
    }

    fun setQuickPresets(context: Context, values: List<Int>) {
        if (values.size != 4) return
        val csv = values.joinToString(",") { it.coerceIn(1, 100000).toString() }
        prefs(context).edit().putString(KEY_PRESETS, csv).apply()
    }

    fun getLastUpdateCheckMs(context: Context): Long =
        prefs(context).getLong(KEY_LAST_UPDATE_CHECK_MS, 0L)

    fun setLastUpdateCheckMs(context: Context, timestampMs: Long) {
        prefs(context).edit().putLong(KEY_LAST_UPDATE_CHECK_MS, timestampMs).apply()
    }

    fun getRecentNotes(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_RECENT_NOTES, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(NOTE_SEP)
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("Quick tap", ignoreCase = true) }
    }

    fun addRecentNote(context: Context, note: String) {
        val clean = note.trim().replace(NOTE_SEP, " ").take(40)
        if (clean.isEmpty() || clean.equals("Quick tap", ignoreCase = true)) return
        val updated = mutableListOf(clean)
        getRecentNotes(context).forEach { existing ->
            if (!existing.equals(clean, ignoreCase = true) && updated.size < MAX_RECENT_NOTES) {
                updated.add(existing)
            }
        }
        prefs(context).edit().putString(KEY_RECENT_NOTES, updated.joinToString(NOTE_SEP)).apply()
    }

    fun removeRecentNote(context: Context, note: String) {
        val updated = getRecentNotes(context)
            .filterNot { it.equals(note.trim(), ignoreCase = true) }
        prefs(context).edit().putString(KEY_RECENT_NOTES, updated.joinToString(NOTE_SEP)).apply()
    }
}
