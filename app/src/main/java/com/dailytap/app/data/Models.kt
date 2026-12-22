package com.dailytap.app.data

data class Expense(
    val id: Long,
    val amountPaise: Long,
    val note: String,
    val category: String,
    val dateKey: String,   // yyyy-MM-dd (local date)
    val timestamp: Long    // epoch millis
)

data class DaySummary(
    val dateKey: String,   // yyyy-MM-dd
    val totalPaise: Long,
    val count: Int
)

data class MonthSummary(
    val monthKey: String,  // yyyy-MM
    val totalPaise: Long,
    val activeDays: Int,
    val averagePerActiveDayPaise: Long,
    val highestDay: DaySummary?
)
