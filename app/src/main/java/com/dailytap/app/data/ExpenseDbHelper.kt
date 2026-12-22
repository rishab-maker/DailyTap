package com.dailytap.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class ExpenseDbHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_EXPENSES (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_AMOUNT_PAISE INTEGER NOT NULL,
                $COL_NOTE TEXT NOT NULL DEFAULT '',
                $COL_CATEGORY TEXT NOT NULL DEFAULT 'General',
                $COL_DATE_KEY TEXT NOT NULL,
                $COL_TIMESTAMP INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_expenses_date_key ON $TABLE_EXPENSES($COL_DATE_KEY)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Reserved for future schema migrations while keeping existing user data safe.
    }

    fun addExpense(
        amountPaise: Long,
        note: String = "",
        category: String = "General",
        dateKey: String = Formatters.todayDateKey(),
        timestamp: Long = System.currentTimeMillis()
    ): Long {
        val values = ContentValues().apply {
            put(COL_AMOUNT_PAISE, amountPaise)
            put(COL_NOTE, note.trim())
            put(COL_CATEGORY, category.ifBlank { "General" })
            put(COL_DATE_KEY, dateKey)
            put(COL_TIMESTAMP, timestamp)
        }
        return writableDatabase.insert(TABLE_EXPENSES, null, values)
    }

    fun updateExpense(id: Long, amountPaise: Long, note: String, category: String): Boolean {
        val values = ContentValues().apply {
            put(COL_AMOUNT_PAISE, amountPaise)
            put(COL_NOTE, note.trim())
            put(COL_CATEGORY, category.ifBlank { "General" })
        }
        return writableDatabase.update(
            TABLE_EXPENSES,
            values,
            "$COL_ID = ?",
            arrayOf(id.toString())
        ) > 0
    }

    fun deleteExpense(id: Long): Boolean =
        writableDatabase.delete(TABLE_EXPENSES, "$COL_ID = ?", arrayOf(id.toString())) > 0

    fun getTotalForDate(dateKey: String): Long {
        readableDatabase.rawQuery(
            "SELECT COALESCE(SUM($COL_AMOUNT_PAISE), 0) FROM $TABLE_EXPENSES WHERE $COL_DATE_KEY = ?",
            arrayOf(dateKey)
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }

    fun getTotalForMonth(monthKey: String): Long {
        readableDatabase.rawQuery(
            "SELECT COALESCE(SUM($COL_AMOUNT_PAISE), 0) FROM $TABLE_EXPENSES WHERE $COL_DATE_KEY LIKE ?",
            arrayOf("$monthKey-%")
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }

    fun getExpensesForDate(dateKey: String): List<Expense> {
        val list = mutableListOf<Expense>()
        readableDatabase.rawQuery(
            """
            SELECT $COL_ID, $COL_AMOUNT_PAISE, $COL_NOTE, $COL_CATEGORY, $COL_DATE_KEY, $COL_TIMESTAMP
            FROM $TABLE_EXPENSES
            WHERE $COL_DATE_KEY = ?
            ORDER BY $COL_TIMESTAMP DESC, $COL_ID DESC
            """.trimIndent(),
            arrayOf(dateKey)
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    Expense(
                        id = c.getLong(0),
                        amountPaise = c.getLong(1),
                        note = c.getString(2),
                        category = c.getString(3),
                        dateKey = c.getString(4),
                        timestamp = c.getLong(5)
                    )
                )
            }
        }
        return list
    }

    fun getExpensesForMonth(monthKey: String): List<Expense> {
        val list = mutableListOf<Expense>()
        readableDatabase.rawQuery(
            """
            SELECT $COL_ID, $COL_AMOUNT_PAISE, $COL_NOTE, $COL_CATEGORY, $COL_DATE_KEY, $COL_TIMESTAMP
            FROM $TABLE_EXPENSES
            WHERE $COL_DATE_KEY LIKE ?
            ORDER BY $COL_DATE_KEY DESC, $COL_TIMESTAMP DESC
            """.trimIndent(),
            arrayOf("$monthKey-%")
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    Expense(
                        id = c.getLong(0),
                        amountPaise = c.getLong(1),
                        note = c.getString(2),
                        category = c.getString(3),
                        dateKey = c.getString(4),
                        timestamp = c.getLong(5)
                    )
                )
            }
        }
        return list
    }

    fun getDaySummariesForMonth(monthKey: String): List<DaySummary> {
        val list = mutableListOf<DaySummary>()
        readableDatabase.rawQuery(
            """
            SELECT $COL_DATE_KEY, SUM($COL_AMOUNT_PAISE), COUNT(*)
            FROM $TABLE_EXPENSES
            WHERE $COL_DATE_KEY LIKE ?
            GROUP BY $COL_DATE_KEY
            ORDER BY $COL_DATE_KEY DESC
            """.trimIndent(),
            arrayOf("$monthKey-%")
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    DaySummary(
                        dateKey = c.getString(0),
                        totalPaise = c.getLong(1),
                        count = c.getInt(2)
                    )
                )
            }
        }
        return list
    }

    fun getMonthSummary(monthKey: String): MonthSummary {
        val days = getDaySummariesForMonth(monthKey)
        val total = days.sumOf { it.totalPaise }
        val activeDays = days.size
        val average = if (activeDays > 0) total / activeDays else 0L
        val highest = days.maxByOrNull { it.totalPaise }
        return MonthSummary(
            monthKey = monthKey,
            totalPaise = total,
            activeDays = activeDays,
            averagePerActiveDayPaise = average,
            highestDay = highest
        )
    }

    fun getTotalsMapForDates(dateKeys: List<String>): Map<String, Long> {
        if (dateKeys.isEmpty()) return emptyMap()
        val placeholders = dateKeys.joinToString(",") { "?" }
        val map = mutableMapOf<String, Long>()
        readableDatabase.rawQuery(
            """
            SELECT $COL_DATE_KEY, COALESCE(SUM($COL_AMOUNT_PAISE), 0)
            FROM $TABLE_EXPENSES
            WHERE $COL_DATE_KEY IN ($placeholders)
            GROUP BY $COL_DATE_KEY
            """.trimIndent(),
            dateKeys.toTypedArray()
        ).use { c ->
            while (c.moveToNext()) {
                map[c.getString(0)] = c.getLong(1)
            }
        }
        return map
    }

    fun getLastNDaysSeries(days: Int = 7): List<Pair<String, Long>> {
        val keys = Formatters.lastNDaysKeys(days)
        val totals = getTotalsMapForDates(keys)
        return keys.map { key -> key to (totals[key] ?: 0L) }
    }

    fun getMonthChartSeries(monthKey: String): List<Pair<String, Long>> {
        val keys = Formatters.allDayKeysInMonth(monthKey)
        val totals = getTotalsMapForDates(keys)
        return keys.map { key -> key to (totals[key] ?: 0L) }
    }

    companion object {
        private const val DB_NAME = "dailytap.db"
        private const val DB_VERSION = 1

        private const val TABLE_EXPENSES = "expenses"
        private const val COL_ID = "id"
        private const val COL_AMOUNT_PAISE = "amount_paise"
        private const val COL_NOTE = "note"
        private const val COL_CATEGORY = "category"
        private const val COL_DATE_KEY = "date_key"
        private const val COL_TIMESTAMP = "timestamp"

        @Volatile
        private var instance: ExpenseDbHelper? = null

        fun getInstance(context: Context): ExpenseDbHelper =
            instance ?: synchronized(this) {
                instance ?: ExpenseDbHelper(context).also { instance = it }
            }
    }
}
