package com.amber.studycompanion.ui.views

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

data class ChartPoint(val label: String, val value: Float)

class LineChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6200EE")
        strokeWidth = 4f
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1A6200EE")
        style = Paint.Style.FILL
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6200EE")
        style = Paint.Style.FILL
    }
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.LTGRAY
        strokeWidth = 2f
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.GRAY
        textSize = 24f
        textAlign = Paint.Align.CENTER
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        textSize = 24f
        textAlign = Paint.Align.CENTER
    }
    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.GRAY
        textSize = 32f
        textAlign = Paint.Align.CENTER
    }

    private var points: List<ChartPoint> = emptyList()
    private val path = Path()
    private val fillPath = Path()

    fun setData(data: List<ChartPoint>) {
        points = data
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (points.isEmpty()) {
            canvas.drawText("No data yet", width / 2f, height / 2f, emptyPaint)
            return
        }

        val padL = 16f
        val padR = 16f
        val padT = 32f
        val padB = 48f   // label area
        val chartW = width - padL - padR
        val chartH = height - padT - padB

        val maxVal = (points.maxOf { it.value } * 1.1f).coerceAtLeast(10f)
        val minVal = 0f

        fun xOf(i: Int): Float = padL + i * (chartW / (points.size - 1).coerceAtLeast(1))
        fun yOf(v: Float): Float = padT + chartH - ((v - minVal) / (maxVal - minVal)) * chartH

        // Horizontal grid lines
        for (i in 0..4) {
            val y = padT + chartH * i / 4f
            canvas.drawLine(padL, y, padL + chartW, y, axisPaint)
        }

        // Build paths
        path.reset()
        fillPath.reset()
        points.forEachIndexed { i, pt ->
            val x = xOf(i)
            val y = yOf(pt.value)
            if (i == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, padT + chartH)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        val lastX = xOf(points.size - 1)
        fillPath.lineTo(lastX, padT + chartH)
        fillPath.close()

        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(path, linePaint)

        // Dots + labels
        val labelStep = if (points.size <= 7) 1 else (points.size / 7).coerceAtLeast(1)
        points.forEachIndexed { i, pt ->
            val x = xOf(i)
            val y = yOf(pt.value)
            canvas.drawCircle(x, y, 6f, dotPaint)
            // Value label above dot
            if (i % labelStep == 0 || i == points.size - 1) {
                canvas.drawText("${pt.value.toInt()}", x, y - 12f, valuePaint)
                canvas.drawText(pt.label, x, height - 8f, labelPaint)
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = resolveSize(600, widthMeasureSpec)
        val h = resolveSize(300, heightMeasureSpec)
        setMeasuredDimension(w, h)
    }
}
