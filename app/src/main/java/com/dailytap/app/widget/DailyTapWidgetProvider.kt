package com.dailytap.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.dailytap.app.R
import com.dailytap.app.data.ExpenseDbHelper
import com.dailytap.app.data.Formatters
import com.dailytap.app.data.Prefs
import com.dailytap.app.receiver.MidnightScheduler
import com.dailytap.app.ui.MainActivity
import com.dailytap.app.ui.QuickAddActivity
import kotlin.math.max
import kotlin.math.roundToInt

class DailyTapWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        runCatching { MidnightScheduler.scheduleNextMidnight(context) }
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        runCatching { MidnightScheduler.scheduleNextMidnight(context) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_QUICK_ADD -> {
                val amount = intent.getIntExtra(EXTRA_AMOUNT, 0)
                if (amount > 0) {
                    val paise = amount * 100L
                    runCatching {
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
            }

            ACTION_REFRESH_WIDGET -> {
                updateAllWidgets(context)
                runCatching { MidnightScheduler.scheduleNextMidnight(context) }
            }
        }
    }

    companion object {
        const val ACTION_QUICK_ADD = "com.dailytap.app.ACTION_QUICK_ADD"
        const val ACTION_REFRESH_WIDGET = "com.dailytap.app.ACTION_REFRESH_WIDGET"
        const val EXTRA_AMOUNT = "extra_amount"

        private val PAST_BAR_RES = intArrayOf(
            R.drawable.widget_bar_past_0,
            R.drawable.widget_bar_past_1,
            R.drawable.widget_bar_past_2,
            R.drawable.widget_bar_past_3,
            R.drawable.widget_bar_past_4,
            R.drawable.widget_bar_past_5,
            R.drawable.widget_bar_past_6,
            R.drawable.widget_bar_past_7,
            R.drawable.widget_bar_past_8
        )

        private val TODAY_BAR_RES = intArrayOf(
            R.drawable.widget_bar_today_0,
            R.drawable.widget_bar_today_1,
            R.drawable.widget_bar_today_2,
            R.drawable.widget_bar_today_3,
            R.drawable.widget_bar_today_4,
            R.drawable.widget_bar_today_5,
            R.drawable.widget_bar_today_6,
            R.drawable.widget_bar_today_7,
            R.drawable.widget_bar_today_8
        )

        private val BAR_IMG_IDS = intArrayOf(
            R.id.ivBar1, R.id.ivBar2, R.id.ivBar3,
            R.id.ivBar4, R.id.ivBar5, R.id.ivBar6, R.id.ivBar7
        )

        private val BAR_LBL_IDS = intArrayOf(
            R.id.tvBar1, R.id.tvBar2, R.id.tvBar3,
            R.id.tvBar4, R.id.tvBar5, R.id.tvBar6, R.id.tvBar7
        )

        fun updateAllWidgets(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, DailyTapWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                for (id in ids) {
                    updateWidget(context, manager, id)
                }
            }
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            overrideOptions: Bundle? = null
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_dailytap)
            try {
                // Responsive sizing: adapt widget sections cleanly to whatever space the user picks.
                val opts = overrideOptions ?: runCatching {
                    appWidgetManager.getAppWidgetOptions(appWidgetId)
                }.getOrNull()
                val minW = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250) ?: 250
                val minH = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160) ?: 160

                val showChart = minH >= 150 && minW >= 210
                val showDate = minH >= 85
                val showRightMeta = minW >= 185 && minH >= 85
                val showMetaSub = minH >= 105 && minW >= 210
                val visibleQuickCount = when {
                    minW >= 230 -> 4
                    minW >= 185 -> 3
                    minW >= 145 -> 2
                    else -> 1
                }

                views.setViewVisibility(R.id.widgetChartRow, if (showChart) View.VISIBLE else View.GONE)
                views.setViewVisibility(R.id.tvWidgetDate, if (showDate) View.VISIBLE else View.GONE)
                views.setViewVisibility(R.id.widgetRightMeta, if (showRightMeta) View.VISIBLE else View.GONE)
                views.setViewVisibility(R.id.tvWidgetMeta, if (showMetaSub) View.VISIBLE else View.GONE)

                val quickBtnIds = listOf(R.id.btnQuick1, R.id.btnQuick2, R.id.btnQuick3, R.id.btnQuick4)
                quickBtnIds.forEachIndexed { idx, id ->
                    views.setViewVisibility(id, if (idx < visibleQuickCount) View.VISIBLE else View.GONE)
                }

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

                // Pure XML 7-day bar graph (zero Bitmap / zero Binder IPC overflow risk)
                val maxVal = max(weeklySeries.maxOfOrNull { it.second } ?: 0L, budget)
                for (i in 0 until 7) {
                    val item = weeklySeries.getOrNull(i) ?: continue
                    val isToday = item.first == todayKey
                    val level = if (item.second <= 0L || maxVal <= 0L) {
                        0
                    } else {
                        ((item.second.toFloat() / maxVal.toFloat()) * 8f).roundToInt().coerceIn(1, 8)
                    }
                    val resId = if (isToday) TODAY_BAR_RES[level] else PAST_BAR_RES[level]
                    views.setImageViewResource(BAR_IMG_IDS[i], resId)
                    views.setTextViewText(BAR_LBL_IDS[i], Formatters.shortWeekdayLetter(item.first))
                    views.setTextColor(
                        BAR_LBL_IDS[i],
                        if (isToday) Color.WHITE else Color.parseColor("#737373")
                    )
                }

                // Bind open-app click
                val openAppIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openAppPi = PendingIntent.getActivity(
                    context,
                    100,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widgetHeader, openAppPi)
                views.setOnClickPendingIntent(R.id.widgetChartRow, openAppPi)

                // Bind 4 quick-add buttons (exact v1.0 working broadcast pattern)
                val btnIds = listOf(R.id.btnQuick1, R.id.btnQuick2, R.id.btnQuick3, R.id.btnQuick4)
                presets.forEachIndexed { index, amount ->
                    views.setTextViewText(btnIds[index], Formatters.formatCompactPreset(currency, amount))
                    val quickIntent = Intent(context, DailyTapWidgetProvider::class.java).apply {
                        action = ACTION_QUICK_ADD
                        putExtra(EXTRA_AMOUNT, amount)
                    }
                    val quickPi = PendingIntent.getBroadcast(
                        context,
                        200 + index,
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
                    300,
                    customIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btnQuickCustom, customPi)
            } catch (_: Throwable) {
                // Keep initialLayout visible if anything unexpected happens.
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
