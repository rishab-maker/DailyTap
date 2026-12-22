package com.dailytap.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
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

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1A1A1A")
    }
    private val pastPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#595959")
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
    }
    private val baselinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2B2B2B")
        strokeWidth = dp(1f)
    }
    private val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#666666")
        strokeWidth = dp(1f)
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(dp(4f), dp(4f)), 0f)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = dp(10.5f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = dp(9.5f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val rect = RectF()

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

        val padL = dp(6f)
        val padR = dp(6f)
        val padT = dp(20f)
        val padB = dp(24f)

        val chartW = width - padL - padR
        val chartH = height - padT - padB
        if (chartW <= 0f || chartH <= 0f) return

        val baselineY = padT + chartH
        val peakVal = series.maxOf { it.second }
        val maxVal = max(peakVal, budgetPaise).let { if (it > 0L) it else 1L }

        canvas.drawLine(padL, baselineY, width - padR, baselineY, baselinePaint)

        if (budgetPaise > 0L) {
            val by = baselineY - (budgetPaise.toFloat() / maxVal.toFloat()) * chartH
            canvas.drawLine(padL, by, width - padR, by, dashPaint)
        }

        val count = series.size
        val slotW = chartW / count
        val barW = if (compactMode) slotW * 0.62f else slotW * 0.50f
        val corner = if (compactMode) dp(2.5f) else dp(6f)

        series.forEachIndexed { i, (dateKey, amountPaise) ->
            val cx = padL + slotW * i + slotW / 2f
            val left = cx - barW / 2f
            val right = cx + barW / 2f
            val isHighlight = dateKey == highlightKey || (compactMode && peakVal > 0L && amountPaise == peakVal)

            if (!compactMode) {
                rect.set(left, padT, right, baselineY - dp(1f))
                canvas.drawRoundRect(rect, corner, corner, trackPaint)
            }

            if (amountPaise > 0L) {
                val rawH = (amountPaise.toFloat() / maxVal.toFloat()) * (chartH - dp(2f))
                val barH = max(rawH, dp(4f))
                val top = baselineY - barH - dp(1f)
                rect.set(left, top, right, baselineY - dp(1f))
                canvas.drawRoundRect(rect, corner, corner, if (isHighlight) highlightPaint else pastPaint)

                if (!compactMode) {
                    valuePaint.color = if (dateKey == highlightKey) Color.WHITE else Color.parseColor("#A3A3A3")
                    canvas.drawText(
                        Formatters.formatCompactAmount(amountPaise),
                        cx,
                        max(dp(10f), top - dp(5f)),
                        valuePaint
                    )
                }
            } else if (!compactMode && dateKey == highlightKey) {
                rect.set(left, baselineY - dp(4f), right, baselineY - dp(1f))
                canvas.drawRoundRect(rect, dp(2f), dp(2f), highlightPaint)
            }

            // Labels
            if (compactMode) {
                val dayNum = Formatters.shortDayNumber(dateKey).toIntOrNull() ?: 0
                if (dayNum == 1 || dayNum % 5 == 0 || i == count - 1) {
                    labelPaint.color = if (isHighlight) Color.WHITE else Color.parseColor("#737373")
                    canvas.drawText(dayNum.toString(), cx, height - dp(6f), labelPaint)
                }
            } else {
                labelPaint.color = if (dateKey == highlightKey) Color.WHITE else Color.parseColor("#737373")
                val lbl = "${Formatters.shortWeekdayLetter(dateKey)} ${Formatters.shortDayNumber(dateKey)}"
                canvas.drawText(lbl, cx, height - dp(6f), labelPaint)
            }
        }
    }
}
