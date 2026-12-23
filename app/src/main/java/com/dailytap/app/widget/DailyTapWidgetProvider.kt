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
                // Responsive sizing for every launcher cell size (4x3, 4x2, 4x1, 2x2)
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

                // Y-axis ticks + compact zig-zag line graph bitmap (only rendered when visible)
                if (showChart) {
                    val values = weeklySeries.map { it.second }
                    val rawMax = values.maxOrNull() ?: 0L
                    val scaleMax = max(rawMax, 1000L) // minimum ₹10 scale so axis looks crisp
                    val scaleMid = scaleMax / 2L

                    views.setTextViewText(R.id.tvYMax, Formatters.formatCompactAmount(scaleMax))
                    views.setTextViewText(R.id.tvYMid, Formatters.formatCompactAmount(scaleMid))
                    views.setTextViewText(R.id.tvYMin, "0")

                    runCatching {
                        val bmp = LineChartRenderer.renderLineGraph(
                            valuesPaise = values.map { if (scaleMax > 0L) (it * 1000L / scaleMax) else 0L },
                            widthPx = 340,
                            heightPx = 88
                        )
                        views.setImageViewBitmap(R.id.ivLineChart, bmp)
                    }
                }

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

                presets.forEachIndexed { index, amount ->
                    views.setTextViewText(quickBtnIds[index], Formatters.formatCompactPreset(currency, amount))
                    val quickIntent = Intent(context, QuickAddActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        putExtra(QuickAddActivity.EXTRA_PREFILL_AMOUNT, amount)
                    }
                    val quickPi = PendingIntent.getActivity(
                        context,
                        310 + index,
                        quickIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(quickBtnIds[index], quickPi)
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
                // Keep widget visible even if a single render step fails.
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
