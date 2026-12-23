package com.dailytap.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import com.dailytap.app.data.Formatters
import kotlin.math.max

class SpendBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var series: List<Pair<String, Long>> = emptyList()
    private var highlightKey: String = ""
    private var budgetPaise: Long = 0L
    private var compactMode: Boolean = false

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val boxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#333333")
        style = Paint.Style.STROKE
        strokeWidth = dp(1f)
    }
    private val boxBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0A0A0A")
        style = Paint.Style.FILL
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#222222")
        strokeWidth = dp(1f)
    }
    private val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#666666")
        strokeWidth = dp(1f)
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(dp(4f), dp(4f)), 0f)
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#222222")
        style = Paint.Style.FILL
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        strokeWidth = dp(2f)
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val yLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
        textSize = dp(9.5f)
        color = Color.parseColor("#8A8A8A")
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val xLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = dp(9.5f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val boxRect = RectF()
    private val linePath = Path()
    private val fillPath = Path()

    fun setData(
        data: List<Pair<String, Long>>,
        highlightDateKey: String,
        dailyBudgetPaise: Long = 0L,
        isMonthlyCompact: Boolean = false
    ) {
        series = data
        highlightKey = highlightDateKey
        budgetPaise = dailyBudgetPaise
        compactMode = isMonthlyCompact
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (series.isEmpty()) return

        val yAxisW = dp(38f)
        val boxLeft = yAxisW + dp(6f)
        val boxRight = width - dp(4f)
        val boxTop = dp(8f)
        val boxBottom = height - dp(22f)

        val boxW = boxRight - boxLeft
        val boxH = boxBottom - boxTop
        if (boxW <= 0f || boxH <= 0f) return

        val peakVal = series.maxOf { it.second }
        val scaleMax = max(max(peakVal, budgetPaise), 1000L) // minimum ₹10 scale
        val scaleMid = scaleMax / 2L

        // Bordered graph frame
        boxRect.set(boxLeft, boxTop, boxRight, boxBottom)
        canvas.drawRoundRect(boxRect, dp(10f), dp(10f), boxBgPaint)
        canvas.drawRoundRect(boxRect, dp(10f), dp(10f), boxBorderPaint)

        val innerPadL = dp(8f)
        val innerPadR = dp(10f)
        val innerPadT = dp(10f)
        val innerPadB = dp(10f)
        val chartW = boxW - innerPadL - innerPadR
        val chartH = boxH - innerPadT - innerPadB
        val chartLeft = boxLeft + innerPadL
        val chartTop = boxTop + innerPadT
        val chartBottom = chartTop + chartH
        val chartMid = chartTop + chartH / 2f

        // Horizontal gridlines
        canvas.drawLine(boxLeft + dp(2f), chartTop, boxRight - dp(2f), chartTop, gridPaint)
        canvas.drawLine(boxLeft + dp(2f), chartMid, boxRight - dp(2f), chartMid, gridPaint)
        canvas.drawLine(boxLeft + dp(2f), chartBottom, boxRight - dp(2f), chartBottom, gridPaint)

        // Optional dashed budget reference line
        if (budgetPaise > 0L) {
            val by = chartBottom - (budgetPaise.toFloat() / scaleMax.toFloat()).coerceIn(0f, 1f) * chartH
            canvas.drawLine(boxLeft + dp(2f), by, boxRight - dp(2f), by, dashPaint)
        }

        // Left Y-axis labels (max, mid, 0)
        canvas.drawText(Formatters.formatCompactAmount(scaleMax), yAxisW, chartTop + dp(3f), yLabelPaint)
        canvas.drawText(Formatters.formatCompactAmount(scaleMid), yAxisW, chartMid + dp(3f), yLabelPaint)
        canvas.drawText("0", yAxisW, chartBottom + dp(3f), yLabelPaint)

        // Zig-zag line + soft fill
        val n = series.size
        val stepX = if (n > 1) chartW / (n - 1) else 0f
        linePath.reset()
        fillPath.reset()

        var lastX = chartLeft
        var lastY = chartBottom

        series.forEachIndexed { i, (dateKey, amountPaise) ->
            val x = if (n > 1) chartLeft + i * stepX else chartLeft + chartW / 2f
            val ratio = (amountPaise.toFloat() / scaleMax.toFloat()).coerceIn(0f, 1f)
            val y = chartBottom - ratio * chartH

            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, chartBottom)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            lastX = x
            lastY = y

            // X-axis labels
            if (compactMode) {
                val dayNum = Formatters.shortDayNumber(dateKey).toIntOrNull() ?: 0
                if (dayNum == 1 || dayNum % 5 == 0 || i == n - 1) {
                    xLabelPaint.color = if (dateKey == highlightKey) Color.WHITE else Color.parseColor("#737373")
                    canvas.drawText(dayNum.toString(), x, height - dp(5f), xLabelPaint)
                }
            } else {
                xLabelPaint.color = if (dateKey == highlightKey) Color.WHITE else Color.parseColor("#737373")
                canvas.drawText(Formatters.shortWeekdayLetter(dateKey), x, height - dp(5f), xLabelPaint)
            }
        }

        fillPath.lineTo(lastX, chartBottom)
        fillPath.close()

        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, linePaint)

        // Small white dots on non-zero points (for weekly view) + larger dot on last point
        if (!compactMode) {
            series.forEachIndexed { i, (dateKey, amountPaise) ->
                val x = if (n > 1) chartLeft + i * stepX else chartLeft + chartW / 2f
                val ratio = (amountPaise.toFloat() / scaleMax.toFloat()).coerceIn(0f, 1f)
                val y = chartBottom - ratio * chartH
                if (dateKey == highlightKey || i == n - 1) {
                    canvas.drawCircle(x, y, dp(3.5f), dotPaint)
                } else if (amountPaise > 0L) {
                    canvas.drawCircle(x, y, dp(2f), dotPaint)
                }
            }
        } else {
            canvas.drawCircle(lastX, lastY, dp(3f), dotPaint)
        }
    }
}
