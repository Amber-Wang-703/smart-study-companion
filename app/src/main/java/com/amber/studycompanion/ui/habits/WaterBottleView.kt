package com.amber.studycompanion.ui.habits

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

class WaterBottleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    var isFilled: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#4FC3F7") // light blue water
        style = Paint.Style.FILL
    }
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0288D1") // darker blue outline
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0288D1")
        style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        val pad = 6f

        // Proportions
        val capH = h * 0.06f
        val capW = w * 0.32f
        val neckH = h * 0.16f
        val neckW = w * 0.32f
        val shoulderH = h * 0.10f
        val bodyTop = capH + neckH + shoulderH
        val bodyW = w - pad * 2
        val bodyH = h - bodyTop - pad
        val cornerR = bodyW * 0.18f

        // Build bottle path (clip region)
        val bottlePath = Path().apply {
            val cx = w / 2f

            // cap top
            val capLeft = cx - capW / 2f
            val capRight = cx + capW / 2f
            moveTo(capLeft, pad)
            lineTo(capRight, pad)
            // neck
            lineTo(capRight, pad + capH + neckH)
            // shoulder (straight lines)
            lineTo(pad + bodyW, bodyTop)
            // body right side
            val bodyRect = RectF(pad, bodyTop, pad + bodyW, bodyTop + bodyH)
            arcTo(RectF(pad + bodyW - cornerR * 2, bodyTop, pad + bodyW, bodyTop + cornerR * 2), -90f, 90f)
            arcTo(RectF(pad + bodyW - cornerR * 2, bodyTop + bodyH - cornerR * 2, pad + bodyW, bodyTop + bodyH), 0f, 90f)
            arcTo(RectF(pad, bodyTop + bodyH - cornerR * 2, pad + cornerR * 2, bodyTop + bodyH), 90f, 90f)
            arcTo(RectF(pad, bodyTop, pad + cornerR * 2, bodyTop + cornerR * 2), 180f, 90f)
            // left shoulder
            lineTo(cx - neckW / 2f, pad + capH + neckH)
            // left neck
            lineTo(capLeft, pad + capH)
            lineTo(capLeft, pad)
            close()
        }

        // Simpler cleaner path approach
        val path = buildBottlePath(w, h, pad)

        // Draw fill if filled
        if (isFilled) {
            canvas.save()
            canvas.clipPath(path)
            // Fill entire bottle with water color
            canvas.drawRect(0f, 0f, w, h, fillPaint)
            canvas.restore()
        }

        // Draw outline
        canvas.drawPath(path, outlinePaint)

        // Draw cap filled
        val cx = w / 2f
        val capW2 = w * 0.32f
        val capRect = RectF(cx - capW2 / 2f, pad, cx + capW2 / 2f, pad + h * 0.06f)
        canvas.drawRoundRect(capRect, 4f, 4f, capPaint)
    }

    private fun buildBottlePath(w: Float, h: Float, pad: Float): Path {
        val cx = w / 2f
        val capH = h * 0.06f
        val neckW = w * 0.32f
        val neckH = h * 0.16f
        val shoulderH = h * 0.10f
        val bodyTop = pad + capH + neckH + shoulderH
        val bodyBottom = h - pad
        val bodyLeft = pad
        val bodyRight = w - pad
        val r = (bodyRight - bodyLeft) * 0.15f

        return Path().apply {
            // Start at top-left of neck
            moveTo(cx - neckW / 2f, pad + capH)
            lineTo(cx + neckW / 2f, pad + capH)
            // neck bottom right
            lineTo(cx + neckW / 2f, pad + capH + neckH)
            // shoulder right
            lineTo(bodyRight - r, bodyTop)
            // body top-right corner
            quadTo(bodyRight, bodyTop, bodyRight, bodyTop + r)
            // body right side
            lineTo(bodyRight, bodyBottom - r)
            // body bottom-right corner
            quadTo(bodyRight, bodyBottom, bodyRight - r, bodyBottom)
            // body bottom
            lineTo(bodyLeft + r, bodyBottom)
            // body bottom-left corner
            quadTo(bodyLeft, bodyBottom, bodyLeft, bodyBottom - r)
            // body left side
            lineTo(bodyLeft, bodyTop + r)
            // body top-left corner
            quadTo(bodyLeft, bodyTop, bodyLeft + r, bodyTop)
            // shoulder left
            lineTo(cx - neckW / 2f, pad + capH + neckH)
            close()
        }
    }
}
