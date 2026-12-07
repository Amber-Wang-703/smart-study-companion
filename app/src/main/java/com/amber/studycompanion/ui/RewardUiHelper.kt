package com.amber.studycompanion.ui

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.amber.studycompanion.reward.BadgeInfo
import com.amber.studycompanion.reward.RewardManager
import com.amber.studycompanion.reward.RewardResult
import com.amber.studycompanion.ui.views.ConfettiView

// ── Points floating toast ──────────────────────────────────────────────────────

fun Fragment.showPointsFloat(points: Int) {
    val activity = activity ?: return
    val root = activity.window.decorView as ViewGroup
    val dp = resources.displayMetrics.density

    val tv = TextView(requireContext()).apply {
        text = "+$points pts ⭐"
        textSize = 18f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(Color.WHITE)
        setPadding((16 * dp).toInt(), (8 * dp).toInt(), (16 * dp).toInt(), (8 * dp).toInt())
        setBackgroundColor(Color.parseColor("#CC222222"))
        (background as? android.graphics.drawable.GradientDrawable)?.cornerRadius = 24 * dp
    }

    // Use a rounded background drawable
    val bg = android.graphics.drawable.GradientDrawable().apply {
        setColor(Color.parseColor("#CC1A1A1A"))
        cornerRadius = 24 * dp
    }
    tv.background = bg

    val params = FrameLayout.LayoutParams(
        FrameLayout.LayoutParams.WRAP_CONTENT,
        FrameLayout.LayoutParams.WRAP_CONTENT
    ).apply {
        gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM
        bottomMargin = (160 * dp).toInt()
    }
    root.addView(tv, params)

    tv.animate()
        .translationY(-(80 * dp))
        .alpha(0f)
        .setDuration(1500L)
        .setStartDelay(300L)
        .withEndAction { root.removeView(tv) }
        .start()
}

// ── Badge unlock dialog ────────────────────────────────────────────────────────

fun Fragment.showBadgeDialog(badgeId: String, onDismiss: () -> Unit) {
    val badge = BadgeInfo.fromId(badgeId) ?: run { onDismiss(); return }
    val ctx = requireContext()
    val dp = resources.displayMetrics.density

    val layout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding((24 * dp).toInt(), (24 * dp).toInt(), (24 * dp).toInt(), (16 * dp).toInt())
    }

    layout.addView(TextView(ctx).apply {
        text = "🏆 Achievement Unlocked!"
        textSize = 14f
        setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, (12 * dp).toInt())
    })

    layout.addView(TextView(ctx).apply {
        text = badge.icon
        textSize = 64f
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, (8 * dp).toInt())
    })

    layout.addView(TextView(ctx).apply {
        text = badge.name
        textSize = 20f
        setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, (6 * dp).toInt())
    })

    layout.addView(TextView(ctx).apply {
        text = badge.description
        textSize = 13f
        gravity = Gravity.CENTER
        setTextColor(Color.parseColor("#888888"))
        setPadding(0, 0, 0, (8 * dp).toInt())
    })

    layout.addView(TextView(ctx).apply {
        text = "+${RewardManager.PTS_BADGE} bonus pts added!"
        textSize = 12f
        gravity = Gravity.CENTER
        setTextColor(Color.parseColor("#E8936A"))
    })

    AlertDialog.Builder(ctx)
        .setView(layout)
        .setCancelable(false)
        .setPositiveButton("Awesome!") { _, _ -> onDismiss() }
        .setOnDismissListener { onDismiss() }
        .show()
}

// ── Streak celebration overlay ─────────────────────────────────────────────────

fun Fragment.showStreakCelebration(streak: Int, onDismiss: () -> Unit) {
    val activity = activity ?: run { onDismiss(); return }
    val root = activity.window.decorView as ViewGroup
    val dp = resources.displayMetrics.density

    val message = when {
        streak >= 100 -> "Legendary! $streak day streak! 🌟"
        streak >= 60  -> "Incredible! $streak day streak! 💎"
        streak >= 30  -> "You're on fire! $streak day streak! 🔥"
        streak >= 14  -> "Two weeks strong! $streak day streak! 💪"
        else          -> "One week done! $streak day streak! 🎉"
    }

    val overlay = FrameLayout(activity).apply {
        setBackgroundColor(Color.parseColor("#CC000000"))
        isClickable = true
    }

    val confetti = ConfettiView(activity).apply {
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
    }
    overlay.addView(confetti)

    val content = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding((32 * dp).toInt(), 0, (32 * dp).toInt(), 0)
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ).apply { gravity = Gravity.CENTER }
    }

    content.addView(TextView(activity).apply {
        text = "🔥"
        textSize = 72f
        gravity = Gravity.CENTER
    })

    content.addView(TextView(activity).apply {
        text = "$streak"
        textSize = 96f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(Color.parseColor("#FFD93D"))
        gravity = Gravity.CENTER
    })

    content.addView(TextView(activity).apply {
        text = "Day Streak!"
        textSize = 28f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, (8 * dp).toInt())
    })

    content.addView(TextView(activity).apply {
        text = message
        textSize = 16f
        setTextColor(Color.parseColor("#DDDDDD"))
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, (32 * dp).toInt())
    })

    val dismissBtn = Button(activity).apply {
        text = "Keep Going! 💪"
        textSize = 16f
        setTextColor(Color.parseColor("#1C1C1E"))
        val btnBg = android.graphics.drawable.GradientDrawable().apply {
            setColor(Color.parseColor("#FFD93D"))
            cornerRadius = 28 * dp
        }
        background = btnBg
        val hPad = (32 * dp).toInt()
        val vPad = (12 * dp).toInt()
        setPadding(hPad, vPad, hPad, vPad)
    }
    content.addView(dismissBtn)
    overlay.addView(content)

    val params = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT
    )
    root.addView(overlay, params)

    // Animate in
    overlay.alpha = 0f
    overlay.animate().alpha(1f).setDuration(300).start()

    overlay.post { confetti.start() }

    dismissBtn.setOnClickListener {
        confetti.stop()
        overlay.animate().alpha(0f).setDuration(200).withEndAction {
            root.removeView(overlay)
            onDismiss()
        }.start()
    }
}

// ── Reward result dispatcher ───────────────────────────────────────────────────

class RewardDelegate(private val fragment: Fragment) {
    private val pendingBadges = ArrayDeque<String>()
    private var pendingMilestone: Int? = null

    fun handle(result: RewardResult) {
        if (!result.hasRewards) return
        if (result.pointsEarned > 0) fragment.showPointsFloat(result.pointsEarned)
        pendingBadges.addAll(result.newBadgeIds)
        result.streakMilestone?.let { pendingMilestone = it }
        showNext()
    }

    private fun showNext() {
        val milestone = pendingMilestone?.also { pendingMilestone = null }
        if (milestone != null) {
            fragment.showStreakCelebration(milestone) { showNext() }
            return
        }
        val badgeId = pendingBadges.removeFirstOrNull() ?: return
        fragment.showBadgeDialog(badgeId) { showNext() }
    }
}
