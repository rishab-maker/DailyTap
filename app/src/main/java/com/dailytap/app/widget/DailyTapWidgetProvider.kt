package com.dailytap.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import android.widget.Toast
import com.dailytap.app.R
import com.dailytap.app.data.ExpenseDbHelper
import com.dailytap.app.data.Formatters
import com.dailytap.app.data.Prefs
import com.dailytap.app.receiver.MidnightScheduler
import com.dailytap.app.ui.MainActivity
import com.dailytap.app.ui.QuickAddActivity

class DailyTapWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        MidnightScheduler.scheduleNextMidnight(context)
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        MidnightScheduler.scheduleNextMidnight(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_QUICK_ADD -> {
                val amount = intent.getIntExtra(EXTRA_AMOUNT, 0)
                    .takeIf { it > 0 }
                    ?: intent.data?.lastPathSegment?.toIntOrNull()
                    ?: 0
                if (amount > 0) {
                    val paise = amount * 100L
                    ExpenseDbHelper.getInstance(context).addExpense(
                        amountPaise = paise,
                        note = "Quick tap",
                        category = "General"
                    )
                    val currency = Prefs.getCurrency(context)
                    Toast.makeText(
                        context,
                        "Added ${Formatters.formatAmount(currency, paise)}",
                        Toast.LENGTH_SHORT
                    ).show()
                    updateAllWidgets(context)
                    MidnightScheduler.scheduleNextMidnight(context)
                }
            }

            ACTION_REFRESH_WIDGET -> {
                updateAllWidgets(context)
                MidnightScheduler.scheduleNextMidnight(context)
            }
        }
    }

    companion object {
        const val ACTION_QUICK_ADD = "com.dailytap.app.ACTION_QUICK_ADD"
        const val ACTION_REFRESH_WIDGET = "com.dailytap.app.ACTION_REFRESH_WIDGET"
        const val EXTRA_AMOUNT = "extra_amount"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, DailyTapWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                for (id in ids) {
                    updateWidget(context, manager, id)
                }
            }
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val db = ExpenseDbHelper.getInstance(context)
            val todayKey = Formatters.todayDateKey()
            val monthKey = Formatters.monthKeyFromDateKey(todayKey)
            val currency = Prefs.getCurrency(context)
            val presets = Prefs.getQuickPresets(context)

            val todayTotal = db.getTotalForDate(todayKey)
            val monthTotal = db.getTotalForMonth(monthKey)
            val budget = Prefs.getDailyBudgetPaise(context)
            val weeklySeries = db.getLastNDaysSeries(7)
            val activeCount = weeklySeries.count { it.second > 0L }
            val weeklyAvg = if (activeCount > 0) {
                weeklySeries.sumOf { it.second } / activeCount
            } else {
                0L
            }

            val views = RemoteViews(context.packageName, R.layout.widget_dailytap)
            views.setTextViewText(R.id.tvWidgetDate, Formatters.formatWidgetDate(todayKey))
            views.setTextViewText(R.id.tvWidgetToday, Formatters.formatAmount(currency, todayTotal))
            views.setTextViewText(
                R.id.tvWidgetMonth,
                "MONTH ${Formatters.formatAmount(currency, monthTotal)}"
            )

            val metaText = when {
                budget > 0L && todayTotal > budget -> "OVER LIMIT"
                budget > 0L && todayTotal >= (budget * 8) / 10 -> "NEAR LIMIT"
                else -> "7D AVG ${Formatters.formatAmount(currency, weeklyAvg)}"
            }
            views.setTextViewText(R.id.tvWidgetMeta, metaText)
            views.setTextColor(
                R.id.tvWidgetMeta,
                if (budget > 0L && todayTotal > budget) Color.WHITE else Color.parseColor("#8A8A8A")
            )

            // Attach compact RGB_565 bitmap safely so IPC errors never break button PendingIntents.
            runCatching {
                val chartBitmap = WidgetChartRenderer.renderWeeklyBarChart(
                    series = weeklySeries,
                    todayKey = todayKey,
                    budgetPaise = budget
                )
                views.setImageViewBitmap(R.id.ivWidgetChart, chartBitmap)
            }

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPi = PendingIntent.getActivity(
                context,
                100 + appWidgetId,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetHeader, openAppPi)
            views.setOnClickPendingIntent(R.id.ivWidgetChart, openAppPi)

            // Unique data URI + unique requestCode per button so Android never merges taps.
            val btnIds = listOf(R.id.btnQuick1, R.id.btnQuick2, R.id.btnQuick3, R.id.btnQuick4)
            presets.forEachIndexed { index, amount ->
                views.setTextViewText(btnIds[index], Formatters.formatCompactPreset(currency, amount))
                val quickIntent = Intent(context, DailyTapWidgetProvider::class.java).apply {
                    action = ACTION_QUICK_ADD
                    data = Uri.parse("dailytap://quick/$amount")
                    putExtra(EXTRA_AMOUNT, amount)
                }
                val quickPi = PendingIntent.getBroadcast(
                    context,
                    2000 + index * 100 + appWidgetId,
                    quickIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(btnIds[index], quickPi)
            }

            val customIntent = Intent(context, QuickAddActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val customPi = PendingIntent.getActivity(
                context,
                300 + appWidgetId,
                customIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btnQuickCustom, customPi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
