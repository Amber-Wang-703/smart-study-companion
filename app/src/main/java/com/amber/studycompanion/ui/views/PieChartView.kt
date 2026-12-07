package com.amber.studycompanion.ui.views

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

data class PieSlice(val label: String, val value: Float, val color: Int)

class PieChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        textSize = 32f
    }
    private val legendTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        textSize = 30f
    }
    private val legendDotPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var slices: List<PieSlice> = emptyList()
    private val rectF = RectF()

    fun setData(data: List<PieSlice>) {
        slices = data
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (slices.isEmpty()) {
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("No data yet", width / 2f, height / 2f, textPaint)
            return
        }

        val total = slices.sumOf { it.value.toDouble() }.toFloat()
        if (total == 0f) return

        // Reserve bottom area for legend
        val legendHeight = (slices.size * 40f) + 16f
        val diameter = (minOf(width, height - legendHeight.toInt()) * 0.85f)
        val cx = width / 2f
        val cy = (height - legendHeight) / 2f
        val r = diameter / 2f

        rectF.set(cx - r, cy - r, cx + r, cy + r)

        var startAngle = -90f
        slices.forEach { slice ->
            val sweep = (slice.value / total) * 360f
            slicePaint.color = slice.color
            canvas.drawArc(rectF, startAngle, sweep, true, slicePaint)
            startAngle += sweep
        }

        // Draw center hole (donut)
        slicePaint.color = Color.WHITE
        val holeR = r * 0.5f
        canvas.drawCircle(cx, cy, holeR, slicePaint)

        // Draw legend below the pie
        var legendY = height - legendHeight + 24f
        slices.forEach { slice ->
            legendDotPaint.color = slice.color
            canvas.drawCircle(24f, legendY - 6f, 10f, legendDotPaint)
            val minutes = slice.value.toInt()
            val label = "${slice.label}  ${if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"}"
            canvas.drawText(label, 44f, legendY, legendTextPaint)
            legendY += 40f
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desired = 600 + (slices.size * 40)
        val w = resolveSize(600, widthMeasureSpec)
        val h = resolveSize(desired, heightMeasureSpec)
        setMeasuredDimension(w, h)
    }
}
