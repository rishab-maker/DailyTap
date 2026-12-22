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
     * Renders a crisp monochrome 7-day bar graph bitmap for RemoteViews home screen widgets.
     */
    fun renderWeeklyBarChart(
        series: List<Pair<String, Long>>,
        todayKey: String,
        budgetPaise: Long = 0L,
        widthPx: Int = 780,
        heightPx: Int = 180
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (series.isEmpty()) return bitmap

        val padLeft = 18f
        val padRight = 18f
        val padTop = 30f
        val padBottom = 42f

        val chartW = widthPx - padLeft - padRight
        val chartH = heightPx - padTop - padBottom
        val baselineY = padTop + chartH

        val rawMax = max(series.maxOf { it.second }, budgetPaise)
        val maxVal = if (rawMax > 0L) rawMax else 1L

        // Subtle baseline
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2A2A2A")
            strokeWidth = 2f
        }
        canvas.drawLine(padLeft, baselineY, widthPx - padRight, baselineY, linePaint)

        // Optional dashed budget reference line
        if (budgetPaise > 0L) {
            val budgetY = baselineY - (budgetPaise.toFloat() / maxVal.toFloat()) * chartH
            val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#666666")
                strokeWidth = 2f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
            }
            canvas.drawLine(padLeft, budgetY, widthPx - padRight, budgetY, dashPaint)
        }

        val count = series.size
        val slotW = chartW / count
        val barW = slotW * 0.48f
        val corner = 10f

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
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 19f
            color = Color.parseColor("#D4D4D4")
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val highestPaise = series.maxOf { it.second }
        val rect = RectF()

        series.forEachIndexed { i, (dateKey, amountPaise) ->
            val centerX = padLeft + slotW * i + slotW / 2f
            val left = centerX - barW / 2f
            val right = centerX + barW / 2f
            val isToday = dateKey == todayKey

            // Subtle full-height track
            rect.set(left, padTop, right, baselineY - 2f)
            canvas.drawRoundRect(rect, corner, corner, trackPaint)

            // Value bar
            if (amountPaise > 0L) {
                val rawH = (amountPaise.toFloat() / maxVal.toFloat()) * (chartH - 4f)
                val barH = max(rawH, 10f)
                val top = baselineY - barH - 2f
                rect.set(left, top, right, baselineY - 2f)
                canvas.drawRoundRect(rect, corner, corner, if (isToday) todayBarPaint else pastBarPaint)

                // Show compact value above today or peak bar
                if (isToday || amountPaise == highestPaise) {
                    valPaint.color = if (isToday) Color.WHITE else Color.parseColor("#A3A3A3")
                    canvas.drawText(
                        Formatters.formatCompactAmount(amountPaise),
                        centerX,
                        max(18f, top - 8f),
                        valPaint
                    )
                }
            } else if (isToday) {
                // Crisp minimal dot indicator on today's slot when 0
                rect.set(left, baselineY - 8f, right, baselineY - 2f)
                canvas.drawRoundRect(rect, 4f, 4f, todayBarPaint)
            }

            // Weekday letter label
            labelPaint.color = if (isToday) Color.WHITE else Color.parseColor("#737373")
            canvas.drawText(
                Formatters.shortWeekdayLetter(dateKey),
                centerX,
                heightPx - 10f,
                labelPaint
            )
        }

        return bitmap
    }
}
