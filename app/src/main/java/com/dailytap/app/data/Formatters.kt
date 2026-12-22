package com.dailytap.app.data

import android.content.Context
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object Formatters {

    val CATEGORIES = listOf("General", "Food", "Travel", "Shop", "Bills")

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
        "Shop" -> "🛍"
        "Bills" -> "⚡"
        else -> "💸"
    }

    private fun dateKeyFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun monthKeyFormat() = SimpleDateFormat("yyyy-MM", Locale.US)
}
