package com.amber.studycompanion.ui.onboarding

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.animation.doOnEnd
import com.amber.studycompanion.R

class OnboardingOverlayView(context: Context) : FrameLayout(context) {

    data class Step(
        val title: String,
        val description: String,
        val targetViewFinder: () -> View?
    )

    // ── Paints ───────────────────────────────────────────────────────────────

    private val dimPaint = Paint().apply { color = 0xCC000000.toInt() }
    private val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }

    // ── Dimensions ───────────────────────────────────────────────────────────

    private val density = resources.displayMetrics.density
    private val spotlightPad    = 12f * density
    private val spotlightCorner = 16f * density
    private val tooltipMarginPx = (16 * density).toInt()
    private val tooltipMaxWidthPx = (320 * density).toInt()

    // ── Spotlight state ───────────────────────────────────────────────────────

    private val spotlightRect = RectF()
    private var spotlightAnimator: ValueAnimator? = null

    // ── Tooltip views ─────────────────────────────────────────────────────────

    private val tooltip: View
    private val tvTitle: TextView
    private val tvDesc: TextView
    private val btnNext: Button
    private val btnSkip: Button

    // ── Step state ────────────────────────────────────────────────────────────

    private var steps: List<Step> = emptyList()
    private var currentStep = 0

    var onComplete: () -> Unit = {}

    // ── Init ──────────────────────────────────────────────────────────────────

    init {
        // Software layer required for PorterDuff.CLEAR to work on hardware-accelerated canvas
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        isClickable = true
        isFocusable = true

        tooltip = LayoutInflater.from(context).inflate(R.layout.onboarding_tooltip, this, false)
        tvTitle = tooltip.findViewById(R.id.tvOnboardingTitle)
        tvDesc  = tooltip.findViewById(R.id.tvOnboardingDesc)
        btnNext = tooltip.findViewById(R.id.btnOnboardingNext)
        btnSkip = tooltip.findViewById(R.id.btnOnboardingSkip)
        addView(tooltip)

        btnNext.setOnClickListener { advance() }
        btnSkip.setOnClickListener { dismiss() }
    }

    // ── Public API ────────────────────────────────────────────────────────────

    fun show(steps: List<Step>) {
        this.steps = steps
        currentStep = 0
        alpha = 0f
        animate().alpha(1f).setDuration(300).start()
        // Wait one more frame so all target views have final positions
        post { applyStep(0) }
    }

    // ── Step logic ────────────────────────────────────────────────────────────

    private fun advance() {
        currentStep++
        if (currentStep < steps.size) applyStep(currentStep) else dismiss()
    }

    private fun dismiss() {
        animate().alpha(0f).setDuration(250).withEndAction {
            (parent as? ViewGroup)?.removeView(this)
            onComplete()
        }.start()
    }

    private fun applyStep(index: Int) {
        val step = steps[index]
        val isLast = index == steps.size - 1

        tvTitle.text = step.title
        tvDesc.text  = step.description
        btnNext.text = if (isLast) "Get Started" else "Next"
        btnSkip.visibility = if (isLast) View.GONE else View.VISIBLE

        val target = step.targetViewFinder()
        if (target != null && target.isAttachedToWindow && target.width > 0) {
            val screenPos = IntArray(2).also { target.getLocationOnScreen(it) }
            val overlayPos = IntArray(2).also { getLocationOnScreen(it) }
            animateSpotlight(
                RectF(
                    screenPos[0] - overlayPos[0] - spotlightPad,
                    screenPos[1] - overlayPos[1] - spotlightPad,
                    screenPos[0] - overlayPos[0] + target.width  + spotlightPad,
                    screenPos[1] - overlayPos[1] + target.height + spotlightPad
                )
            )
        } else {
            // No target (final welcome card) — collapse spotlight to nothing
            animateSpotlight(RectF())
        }
    }

    // ── Spotlight animation ───────────────────────────────────────────────────

    private fun animateSpotlight(newRect: RectF) {
        spotlightAnimator?.cancel()
        val startRect = RectF(spotlightRect)

        when {
            newRect.isEmpty && startRect.isEmpty -> {
                positionTooltip(); return
            }
            newRect.isEmpty -> {
                // Shrink current spotlight inward to its center point
                val cx = startRect.centerX()
                val cy = startRect.centerY()
                spotlightAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 300
                    addUpdateListener { v ->
                        val t = v.animatedFraction
                        spotlightRect.set(
                            lerp(startRect.left,   cx, t), lerp(startRect.top,    cy, t),
                            lerp(startRect.right,  cx, t), lerp(startRect.bottom, cy, t)
                        )
                        positionTooltip(); invalidate()
                    }
                    doOnEnd { spotlightRect.setEmpty(); positionTooltip(); invalidate() }
                    start()
                }
            }
            startRect.isEmpty -> {
                // No prior spotlight — snap into position immediately
                spotlightRect.set(newRect)
                positionTooltip(); invalidate()
            }
            else -> {
                // Smooth slide from current spotlight to new target
                spotlightAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 350
                    interpolator = DecelerateInterpolator()
                    addUpdateListener { v ->
                        val t = v.animatedFraction
                        spotlightRect.set(
                            lerp(startRect.left,   newRect.left,   t),
                            lerp(startRect.top,    newRect.top,    t),
                            lerp(startRect.right,  newRect.right,  t),
                            lerp(startRect.bottom, newRect.bottom, t)
                        )
                        positionTooltip(); invalidate()
                    }
                    start()
                }
            }
        }
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    // ── Tooltip positioning ───────────────────────────────────────────────────

    private fun positionTooltip() {
        if (width == 0 || height == 0) return

        val maxW = (width - tooltipMarginPx * 2).coerceIn(1, tooltipMaxWidthPx)
        tooltip.measure(
            MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        )
        val tw = tooltip.measuredWidth
        val th = tooltip.measuredHeight

        val left = ((width - tw) / 2)
            .coerceIn(tooltipMarginPx, (width - tw - tooltipMarginPx).coerceAtLeast(tooltipMarginPx))

        val top: Int = if (spotlightRect.isEmpty) {
            // Welcome card: vertically centered
            (height - th) / 2
        } else {
            val belowY = spotlightRect.bottom.toInt() + tooltipMarginPx
            val aboveY = spotlightRect.top.toInt()  - th - tooltipMarginPx
            when {
                belowY + th <= height - tooltipMarginPx -> belowY
                aboveY          >= tooltipMarginPx      -> aboveY
                else -> (height - th - tooltipMarginPx).coerceAtLeast(tooltipMarginPx)
            }
        }

        tooltip.layout(left, top, left + tw, top + th)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        positionTooltip()
    }

    // ── Drawing ───────────────────────────────────────────────────────────────

    override fun dispatchDraw(canvas: Canvas) {
        // Save a compositing layer so CLEAR mode punches a hole through the dim layer
        val sc = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
        if (!spotlightRect.isEmpty) {
            canvas.drawRoundRect(spotlightRect, spotlightCorner, spotlightCorner, clearPaint)
        }
        canvas.restoreToCount(sc)
        super.dispatchDraw(canvas) // draws tooltip card on top
    }
}
