package com.dailytap.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.dailytap.app.data.Formatters
import kotlin.math.max

object WidgetChartRenderer {

    /**
     * Renders a compact monochrome 7-day bar graph bitmap using RGB_565 so it stays
     * well under Android's RemoteViews Binder IPC limit (~100 KB vs ~560 KB).
     */
    fun renderWeeklyBarChart(
        series: List<Pair<String, Long>>,
        todayKey: String,
        budgetPaise: Long = 0L,
        widthPx: Int = 520,
        heightPx: Int = 112
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#0A0A0A"))

        if (series.isEmpty()) return bitmap

        val padLeft = 10f
        val padRight = 10f
        val padTop = 20f
        val padBottom = 28f

        val chartW = widthPx - padLeft - padRight
        val chartH = heightPx - padTop - padBottom
        val baselineY = padTop + chartH

        val rawMax = max(series.maxOf { it.second }, budgetPaise)
        val maxVal = if (rawMax > 0L) rawMax else 1L

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A2A2A")
            strokeWidth = 1.5f
        }
        canvas.drawLine(padLeft, baselineY, widthPx - padRight, baselineY, linePaint)

        if (budgetPaise > 0L) {
            val budgetY = baselineY - (budgetPaise.toFloat() / maxVal.toFloat()) * chartH
            val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#666666")
                strokeWidth = 1.5f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
            }
            canvas.drawLine(padLeft, budgetY, widthPx - padRight, budgetY, dashPaint)
        }

        val count = series.size
        val slotW = chartW / count
        val barW = slotW * 0.44f
        val corner = 7f

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D1D1D")
        }
        val pastBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B6B6B")
        }
        val todayBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFFFF")
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val highestPaise = series.maxOf { it.second }
        val rect = RectF()

        series.forEachIndexed { i, (dateKey, amountPaise) ->
            val centerX = padLeft + slotW * i + slotW / 2f
            val left = centerX - barW / 2f
            val right = centerX + barW / 2f
            val isToday = dateKey == todayKey

            rect.set(left, padTop, right, baselineY - 2f)
            canvas.drawRoundRect(rect, corner, corner, trackPaint)

            if (amountPaise > 0L) {
                val rawH = (amountPaise.toFloat() / maxVal.toFloat()) * (chartH - 4f)
                val barH = max(rawH, 8f)
                val top = baselineY - barH - 2f
                rect.set(left, top, right, baselineY - 2f)
                canvas.drawRoundRect(rect, corner, corner, if (isToday) todayBarPaint else pastBarPaint)

                if (isToday || amountPaise == highestPaise) {
                    valPaint.color = if (isToday) Color.WHITE else Color.parseColor("#A3A3A3")
                    canvas.drawText(
                        Formatters.formatCompactAmount(amountPaise),
                        centerX,
                        max(14f, top - 4f),
                        valPaint
                    )
                }
            } else if (isToday) {
                rect.set(left, baselineY - 6f, right, baselineY - 2f)
                canvas.drawRoundRect(rect, 3f, 3f, todayBarPaint)
            }

            labelPaint.color = if (isToday) Color.WHITE else Color.parseColor("#7A7A7A")
            canvas.drawText(
                Formatters.shortWeekdayLetter(dateKey),
                centerX,
                heightPx - 6f,
                labelPaint
            )
        }

        return bitmap
    }
}
