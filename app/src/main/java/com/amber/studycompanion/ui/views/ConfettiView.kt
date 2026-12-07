package com.amber.studycompanion.ui.views

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import java.util.Random

class ConfettiView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private data class Particle(
        var x: Float, var y: Float,
        val vx: Float, val vy: Float,
        val color: Int,
        var rotation: Float,
        val rotationSpeed: Float,
        val width: Float,
        val height: Float,
        val isCircle: Boolean
    )

    private val particles = mutableListOf<Particle>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var animator: ValueAnimator? = null
    private val rng = Random()

    private val palette = intArrayOf(
        Color.parseColor("#FF6B6B"), Color.parseColor("#FFD93D"),
        Color.parseColor("#6BCB77"), Color.parseColor("#4D96FF"),
        Color.parseColor("#FF922B"), Color.parseColor("#CC5DE8"),
        Color.parseColor("#F06595"), Color.parseColor("#74C0FC")
    )

    fun start() {
        particles.clear()
        val w = width.takeIf { it > 0 } ?: 1080
        repeat(120) {
            particles.add(
                Particle(
                    x            = rng.nextFloat() * w,
                    y            = -rng.nextFloat() * 400f,
                    vx           = (rng.nextFloat() - 0.5f) * 5f,
                    vy           = rng.nextFloat() * 5f + 3f,
                    color        = palette[rng.nextInt(palette.size)],
                    rotation     = rng.nextFloat() * 360f,
                    rotationSpeed = (rng.nextFloat() - 0.5f) * 12f,
                    width        = rng.nextFloat() * 14f + 8f,
                    height       = rng.nextFloat() * 8f + 4f,
                    isCircle     = rng.nextBoolean()
                )
            )
        }
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 4000L
            interpolator = LinearInterpolator()
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                val h = height.toFloat().takeIf { it > 0 } ?: 2000f
                particles.forEach { p ->
                    p.x += p.vx
                    p.y += p.vy
                    p.rotation += p.rotationSpeed
                    if (p.y > h + 50) p.y = -rng.nextFloat() * 200f
                }
                invalidate()
            }
            start()
        }
    }

    fun stop() {
        animator?.cancel()
        animator = null
    }

    override fun onDraw(canvas: Canvas) {
        particles.forEach { p ->
            paint.color = p.color
            canvas.save()
            canvas.translate(p.x, p.y)
            canvas.rotate(p.rotation)
            if (p.isCircle) {
                canvas.drawCircle(0f, 0f, p.width / 2f, paint)
            } else {
                canvas.drawRect(-p.width / 2f, -p.height / 2f, p.width / 2f, p.height / 2f, paint)
            }
            canvas.restore()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
    }
}
