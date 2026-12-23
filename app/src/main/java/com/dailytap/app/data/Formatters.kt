package com.dailytap.app.data

import android.content.Context
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object Formatters {

    val CATEGORIES = listOf("General", "Food", "Travel", "Entertainment", "Shop", "Bills")

    fun todayDateKey(): String = dateKeyFormat().format(Date())

    fun monthKeyFromDateKey(dateKey: String): String =
        if (dateKey.length >= 7) dateKey.substring(0, 7) else currentMonthKey()

    fun currentMonthKey(): String = monthKeyFormat().format(Date())

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        val cal = Calendar.getInstance()
        val parsed = runCatching { monthKeyFormat().parse(monthKey) }.getOrNull()
        if (parsed != null) cal.time = parsed
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, deltaMonths)
        return monthKeyFormat().format(cal.time)
    }

    fun formatMonthLabel(monthKey: String): String {
        val parsed = runCatching { monthKeyFormat().parse(monthKey) }.getOrNull() ?: return monthKey
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(parsed)
    }

    fun formatDayLabel(dateKey: String): String {
        if (dateKey == todayDateKey()) return "Today"
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (dateKey == dateKeyFormat().format(yesterday.time)) return "Yesterday"
        val parsed = runCatching { dateKeyFormat().parse(dateKey) }.getOrNull() ?: return dateKey
        return SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(parsed)
    }

    fun formatWidgetDate(dateKey: String = todayDateKey()): String {
        val parsed = runCatching { dateKeyFormat().parse(dateKey) }.getOrNull() ?: return dateKey
        return SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(parsed).uppercase(Locale.getDefault())
    }

    fun lastNDaysKeys(days: Int = 7): List<String> {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(days - 1))
        val out = mutableListOf<String>()
        repeat(days) {
            out.add(dateKeyFormat().format(cal.time))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return out
    }

    fun allDayKeysInMonth(monthKey: String): List<String> {
        val parsed = runCatching { monthKeyFormat().parse(monthKey) }.getOrNull() ?: return emptyList()
        val cal = Calendar.getInstance().apply {
            time = parsed
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val out = mutableListOf<String>()
        for (d in 1..maxDay) {
            cal.set(Calendar.DAY_OF_MONTH, d)
            out.add(dateKeyFormat().format(cal.time))
        }
        return out
    }

    fun shortWeekdayLetter(dateKey: String): String {
        val parsed = runCatching { dateKeyFormat().parse(dateKey) }.getOrNull() ?: return ""
        return SimpleDateFormat("EEE", Locale.getDefault()).format(parsed).take(1).uppercase(Locale.getDefault())
    }

    fun shortDayNumber(dateKey: String): String =
        if (dateKey.length >= 10) dateKey.substring(8, 10).trimStart('0').ifEmpty { "0" } else ""

    fun formatCompactAmount(paise: Long): String {
        val value = paise / 100.0
        return when {
            value >= 100000.0 -> String.format(Locale.US, "%.1fL", value / 100000.0)
            value >= 1000.0 -> String.format(Locale.US, "%.1fk", value / 1000.0)
            paise % 100L == 0L -> (paise / 100L).toString()
            else -> String.format(Locale.US, "%.0f", value)
        }
    }

    fun formatTime(timestamp: Long): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))

    fun formatAmount(context: Context, paise: Long): String =
        formatAmount(Prefs.getCurrency(context), paise)

    fun formatAmount(currency: String, paise: Long): String {
        val whole = paise % 100L == 0L
        val locale = if (currency == "₹") Locale("en", "IN") else Locale.getDefault()
        val formatter = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = if (whole) 0 else 2
            maximumFractionDigits = if (whole) 0 else 2
        }
        return "$currency${formatter.format(paise / 100.0)}"
    }

    fun formatCompactPreset(currency: String, amount: Int): String = "+$currency$amount"

    fun parseAmountToPaise(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value <= 0.0 || value > 10_000_000.0) return null
        return (value * 100.0).roundToLong()
    }

    fun categoryIcon(category: String): String = when (category) {
        "Food" -> "🍜"
        "Travel" -> "🚌"
        "Entertainment" -> "🎬"
        "Shop" -> "🛍"
        "Bills" -> "⚡"
        else -> "💸"
    }

    private fun dateKeyFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun monthKeyFormat() = SimpleDateFormat("yyyy-MM", Locale.US)
}
