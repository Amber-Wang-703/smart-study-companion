package com.amber.studycompanion.ui.timer

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.LinearInterpolator

/**
 * Circular progress ring for the Pomodoro timer.
 *
 * Draw order: track → glow halo → solid arc.
 * Arc starts at 12 o'clock (-90°) and sweeps clockwise.
 * BlurMaskFilter requires LAYER_TYPE_SOFTWARE.
 */
class TimerCircleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    companion object {
        private val COLOR_WORK        = Color.parseColor("#C2714F") // Terracotta
        private val COLOR_SHORT_BREAK = Color.parseColor("#4CAF50") // Green
        private val COLOR_LONG_BREAK  = Color.parseColor("#2196F3") // Blue
        private val COLOR_PAUSED      = Color.parseColor("#BDBDBD") // Mid-gray
    }

    // ── State ──────────────────────────────────────────────────────────────────
    private var phaseColor = COLOR_WORK   // color for the current phase
    private var drawColor  = COLOR_WORK   // actual rendered color (may be gray when paused)
    private var isRunning  = false

    // ── Geometry ──────────────────────────────────────────────────────────────
    private var sweepAngle = 360f         // currently rendered sweep degrees
    private val oval       = RectF()
    private var stroke     = 0f

    // ── Paints ────────────────────────────────────────────────────────────────
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style     = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style     = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style     = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    // ── Animators ─────────────────────────────────────────────────────────────

    /** Smooth arc transition on each timer tick (800 ms < 1 s tick). */
    private var sweepAnim: ValueAnimator? = null

    /** Pulsing glow while timer is running. */
    private var glowIntensity = 0f
    private val pulseAnim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration       = 1400L
        repeatCount    = ValueAnimator.INFINITE
        repeatMode     = ValueAnimator.REVERSE
        interpolator   = AccelerateDecelerateInterpolator()
        addUpdateListener { va ->
            glowIntensity = va.animatedValue as Float
            refreshGlowPaint()
            invalidate()
        }
    }

    /** Quick alpha flash when a phase completes. */
    private val flashAnim = ValueAnimator.ofFloat(1f, 0f, 1f, 0f, 1f).apply {
        duration     = 650L
        interpolator = LinearInterpolator()
        addUpdateListener { va -> alpha = va.animatedValue as Float }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) { alpha = 1f }
        })
    }

    init {
        // BlurMaskFilter is not supported on hardware-accelerated canvases.
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    // ── Geometry setup ────────────────────────────────────────────────────────

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val size = minOf(w, h).toFloat()
        stroke = (size * 0.068f).coerceAtLeast(8f)
        val pad = stroke
        oval.set(pad, pad, size - pad, size - pad)
        trackPaint.strokeWidth = stroke
        arcPaint.strokeWidth   = stroke
        glowPaint.strokeWidth  = stroke * 2.6f
        refreshGlowPaint()
    }

    // ── Drawing ───────────────────────────────────────────────────────────────

    override fun onDraw(canvas: Canvas) {
        // 1. Track — full ring at low alpha
        trackPaint.color = drawColor
        trackPaint.alpha = 45
        canvas.drawArc(oval, -90f, 360f, false, trackPaint)

        if (sweepAngle <= 0f) return

        // 2. Glow halo — wider blurred stroke behind the arc
        if (isRunning) {
            canvas.drawArc(oval, -90f, sweepAngle, false, glowPaint)
        }

        // 3. Solid arc
        arcPaint.color = drawColor
        arcPaint.alpha = if (isRunning) 255 else 195
        canvas.drawArc(oval, -90f, sweepAngle, false, arcPaint)
    }

    private fun refreshGlowPaint() {
        val blurR = stroke * (0.5f + glowIntensity * 2f)
        glowPaint.color      = drawColor
        glowPaint.alpha      = (35 + glowIntensity * 85).toInt().coerceIn(0, 120)
        glowPaint.maskFilter = BlurMaskFilter(blurR.coerceAtLeast(2f), BlurMaskFilter.Blur.OUTER)
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Update arc position. Both values are in the same unit (e.g. seconds).
     * Animates smoothly so the arc doesn't jump between 1-second ticks.
     */
    fun setProgress(current: Float, total: Float) {
        val target = if (total <= 0f) 360f else (current / total * 360f).coerceIn(0f, 360f)
        sweepAnim?.cancel()
        sweepAnim = ValueAnimator.ofFloat(sweepAngle, target).apply {
            duration     = 800L
            interpolator = LinearInterpolator()
            addUpdateListener { va ->
                sweepAngle = va.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    /** Set arc colour for the current Pomodoro phase. */
    fun setPhase(phase: TimerPhase) {
        phaseColor = when (phase) {
            TimerPhase.WORK        -> COLOR_WORK
            TimerPhase.SHORT_BREAK -> COLOR_SHORT_BREAK
            TimerPhase.LONG_BREAK  -> COLOR_LONG_BREAK
        }
        // Only apply immediately if running; idle/paused will apply on next setState call
        if (isRunning) {
            drawColor = phaseColor
            refreshGlowPaint()
            invalidate()
        }
    }

    /**
     * Drive visual state from the timer:
     * - RUNNING   → phase color, glow pulse on
     * - PAUSED / DISTRACTED → gray, no glow
     * - IDLE      → phase color, no glow
     */
    fun setTimerState(state: TimerState) {
        val wasRunning = isRunning
        isRunning = (state == TimerState.RUNNING)

        drawColor = when (state) {
            TimerState.RUNNING                       -> phaseColor
            TimerState.PAUSED, TimerState.DISTRACTED -> COLOR_PAUSED
            TimerState.IDLE                          -> phaseColor
        }

        when {
            isRunning && !wasRunning -> if (!pulseAnim.isRunning) pulseAnim.start()
            !isRunning               -> {
                pulseAnim.cancel()
                glowIntensity = 0f
                arcPaint.maskFilter = null
            }
        }
        refreshGlowPaint()
        invalidate()
    }

    /** Quick alpha-flash to signal phase completion. */
    fun flashComplete() {
        flashAnim.cancel()
        alpha = 1f
        flashAnim.start()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        sweepAnim?.cancel()
        pulseAnim.cancel()
        flashAnim.cancel()
    }
}
