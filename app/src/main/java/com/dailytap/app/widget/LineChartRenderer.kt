package com.dailytap.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.max

object LineChartRenderer {

    /**
     * Renders a crisp monochrome zig-zag line graph inside a tiny RGB_565 bitmap (~58 KB)
     * so RemoteViews stays way below Android's Binder IPC limit and never fails to load.
     */
    fun renderLineGraph(
        valuesPaise: List<Long>,
        widthPx: Int = 340,
        heightPx: Int = 88
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#0A0A0A"))

        if (valuesPaise.isEmpty()) return bitmap

        val padL = 8f
        val padR = 12f
        val padT = 10f
        val padB = 10f

        val chartW = widthPx - padL - padR
        val chartH = heightPx - padT - padB
        val bottomY = padT + chartH

        // Subtle horizontal gridlines matching the 3 Y-axis labels (top, mid, bottom)
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#242424")
            strokeWidth = 1f
        }
        canvas.drawLine(padL, padT, widthPx - padR, padT, gridPaint)
        canvas.drawLine(padL, padT + chartH / 2f, widthPx - padR, padT + chartH / 2f, gridPaint)
        canvas.drawLine(padL, bottomY, widthPx - padR, bottomY, gridPaint)

        val maxVal = max(valuesPaise.maxOrNull() ?: 0L, 1L)
        val n = valuesPaise.size
        val stepX = if (n > 1) chartW / (n - 1) else 0f

        val xs = FloatArray(n)
        val ys = FloatArray(n)
        for (i in 0 until n) {
            xs[i] = if (n > 1) padL + i * stepX else padL + chartW / 2f
            val ratio = (valuesPaise[i].toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            ys[i] = bottomY - ratio * chartH
        }

        val linePath = Path()
        val fillPath = Path()
        for (i in 0 until n) {
            if (i == 0) {
                linePath.moveTo(xs[i], ys[i])
                fillPath.moveTo(xs[i], bottomY)
                fillPath.lineTo(xs[i], ys[i])
            } else {
                linePath.lineTo(xs[i], ys[i])
                fillPath.lineTo(xs[i], ys[i])
            }
        }
        fillPath.lineTo(xs[n - 1], bottomY)
        fillPath.close()

        // Soft monochrome fill beneath the line
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#242424")
            style = Paint.Style.FILL
        }
        canvas.drawPath(fillPath, fillPaint)

        // Crisp pure-white zig-zag line
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = 3f
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawPath(linePath, linePaint)

        // Highlight latest point with a clean white dot
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(xs[n - 1], ys[n - 1], 4.5f, dotPaint)

        return bitmap
    }
}
