package com.amber.studycompanion.ui.views

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * GitHub-contribution-style heatmap. Shows the last [weeksToShow] weeks (Sun–Sat columns).
 * Call [setData] with a map of "YYYY-MM-DD" -> completion count and the max possible per day.
 */
class HeatmapCalendarView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.GRAY
        textSize = 24f
        textAlign = Paint.Align.CENTER
    }

    private val colors = intArrayOf(
        Color.parseColor("#EBEDF0"),  // 0 – empty
        Color.parseColor("#9BE9A8"),  // low
        Color.parseColor("#40C463"),  // mid
        Color.parseColor("#30A14E"),  // high
        Color.parseColor("#216E39")   // full
    )

    private var completions: Map<String, Int> = emptyMap()
    private var maxPerDay: Int = 1
    private val weeksToShow = 16
    private val days = 7
    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun setData(completions: Map<String, Int>, maxPerDay: Int) {
        this.completions = completions
        this.maxPerDay = maxPerDay.coerceAtLeast(1)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val labelH = 36f
        val gap = 4f
        val totalW = (width - gap).toFloat()
        val cellSize = (totalW / (weeksToShow + 0.5f)) - gap

        // Day-of-week labels on left
        val dayLabels = listOf("S", "M", "T", "W", "T", "F", "S")
        dayLabels.forEachIndexed { i, lbl ->
            val y = labelH + i * (cellSize + gap) + cellSize / 2 + labelPaint.textSize / 3
            canvas.drawText(lbl, cellSize / 2 + gap, y, labelPaint)
        }

        val today = LocalDate.now()
        // Start from the Sunday `weeksToShow` weeks ago
        val startDate = today.minusWeeks(weeksToShow.toLong())
            .let { it.minusDays(it.dayOfWeek.value % 7L) } // align to Sunday

        val xOffset = cellSize + gap * 2  // space for day labels

        for (week in 0 until weeksToShow) {
            for (day in 0 until days) {
                val date = startDate.plusDays((week * 7 + day).toLong())
                if (date.isAfter(today)) continue

                val dateStr = date.format(fmt)
                val count = completions[dateStr] ?: 0
                val intensity = when {
                    maxPerDay == 0 -> 0
                    count == 0 -> 0
                    count < maxPerDay * 0.25f -> 1
                    count < maxPerDay * 0.5f -> 2
                    count < maxPerDay * 0.75f -> 3
                    else -> 4
                }
                cellPaint.color = colors[intensity]

                val left = xOffset + week * (cellSize + gap)
                val top = labelH + day * (cellSize + gap)
                val rect = RectF(left, top, left + cellSize, top + cellSize)
                canvas.drawRoundRect(rect, 3f, 3f, cellPaint)
            }
        }

        // Month labels along the top
        labelPaint.textSize = 22f
        var prevMonth = -1
        for (week in 0 until weeksToShow) {
            val date = startDate.plusDays((week * 7).toLong())
            if (date.monthValue != prevMonth) {
                prevMonth = date.monthValue
                val x = xOffset + week * (cellSize + gap) + cellSize / 2
                canvas.drawText(date.month.name.take(3), x, labelH - 6f, labelPaint)
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = resolveSize(800, widthMeasureSpec)
        // 7 rows + label row
        val gap = 4f
        val cellSize = (w - gap) / (weeksToShow + 0.5f) - gap
        val h = (36f + 7 * (cellSize + gap) + 8f).toInt()
        setMeasuredDimension(w, resolveSize(h, heightMeasureSpec))
    }
}
