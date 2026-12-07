package com.amber.studycompanion.reward

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.LocalTime

object RewardManager {

    private const val PREFS               = "reward_prefs"
    private const val KEY_POINTS          = "total_points"
    private const val KEY_UNLOCKED        = "unlocked_badges"
    private const val KEY_POMODORO_COUNT  = "pomodoro_count"
    private const val KEY_ASSIGN_COUNT    = "assignment_count"
    private const val KEY_WATER_STREAK    = "water_goal_streak"
    private const val KEY_WATER_LAST_DATE = "water_goal_last_date"
    private const val KEY_SHOWN_MILESTONES = "shown_streak_milestones"

    val STREAK_MILESTONES = listOf(7, 14, 30, 60, 100)

    const val PTS_ASSIGNMENT = 10
    const val PTS_HABIT      = 5
    const val PTS_POMODORO   = 8
    const val PTS_WATER_GOAL = 5
    const val PTS_BADGE      = 20

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ── Queries ────────────────────────────────────────────────────────────────

    fun getTotalPoints(ctx: Context): Int = prefs(ctx).getInt(KEY_POINTS, 0)

    fun getLevel(ctx: Context): String = when (getTotalPoints(ctx)) {
        in 0..99   -> "Beginner"
        in 100..299 -> "Focused"
        in 300..699 -> "Scholar"
        else        -> "Master"
    }

    fun getUnlockedBadgeIds(ctx: Context): Set<String> =
        prefs(ctx).getStringSet(KEY_UNLOCKED, emptySet()) ?: emptySet()

    // ── Internal helpers ───────────────────────────────────────────────────────

    private fun addPoints(ctx: Context, pts: Int) {
        val p = prefs(ctx)
        p.edit().putInt(KEY_POINTS, p.getInt(KEY_POINTS, 0) + pts).apply()
    }

    /** Returns true only the first time this badge is unlocked. */
    private fun unlockBadge(ctx: Context, badgeId: String): Boolean {
        val current = prefs(ctx).getStringSet(KEY_UNLOCKED, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (badgeId in current) return false
        current.add(badgeId)
        prefs(ctx).edit().putStringSet(KEY_UNLOCKED, current).apply()
        addPoints(ctx, PTS_BADGE)
        return true
    }

    private fun getShownMilestones(ctx: Context): Set<String> =
        prefs(ctx).getStringSet(KEY_SHOWN_MILESTONES, emptySet()) ?: emptySet()

    private fun markMilestoneShown(ctx: Context, milestone: Int) {
        val current = getShownMilestones(ctx).toMutableSet().apply { add(milestone.toString()) }
        prefs(ctx).edit().putStringSet(KEY_SHOWN_MILESTONES, current).apply()
    }

    // ── Public reward actions ──────────────────────────────────────────────────

    fun onAssignmentCompleted(ctx: Context): RewardResult {
        val count = prefs(ctx).getInt(KEY_ASSIGN_COUNT, 0) + 1
        prefs(ctx).edit().putInt(KEY_ASSIGN_COUNT, count).apply()
        addPoints(ctx, PTS_ASSIGNMENT)
        var pts = PTS_ASSIGNMENT
        val newBadges = mutableListOf<String>()

        if (count == 1 && unlockBadge(ctx, "first_assignment")) {
            newBadges.add("first_assignment"); pts += PTS_BADGE
        }
        if (count >= 10 && unlockBadge(ctx, "assignment_10")) {
            newBadges.add("assignment_10"); pts += PTS_BADGE
        }
        return RewardResult(pointsEarned = pts, newBadgeIds = newBadges)
    }

    fun onHabitCompleted(ctx: Context, habitId: Long, streak: Int): RewardResult {
        addPoints(ctx, PTS_HABIT)
        var pts = PTS_HABIT
        val newBadges = mutableListOf<String>()

        if (streak >= 7 && unlockBadge(ctx, "habit_streak_7"))  { newBadges.add("habit_streak_7");  pts += PTS_BADGE }
        if (streak >= 30 && unlockBadge(ctx, "habit_streak_30")) { newBadges.add("habit_streak_30"); pts += PTS_BADGE }

        val shown = getShownMilestones(ctx)
        val milestone = STREAK_MILESTONES.lastOrNull { streak >= it && it.toString() !in shown }
        if (milestone != null) markMilestoneShown(ctx, milestone)

        return RewardResult(
            pointsEarned  = pts,
            newBadgeIds   = newBadges,
            streakMilestone = milestone,
            streakHabitId = habitId
        )
    }

    fun onPomodoroCompleted(ctx: Context): RewardResult {
        val count = prefs(ctx).getInt(KEY_POMODORO_COUNT, 0) + 1
        prefs(ctx).edit().putInt(KEY_POMODORO_COUNT, count).apply()
        addPoints(ctx, PTS_POMODORO)
        var pts = PTS_POMODORO
        val newBadges = mutableListOf<String>()

        if (count >= 10 && unlockBadge(ctx, "pomodoro_10")) {
            newBadges.add("pomodoro_10"); pts += PTS_BADGE
        }
        return RewardResult(pointsEarned = pts, newBadgeIds = newBadges)
    }

    fun onWaterGoalHit(ctx: Context): RewardResult {
        val today     = LocalDate.now().toString()
        val lastDate  = prefs(ctx).getString(KEY_WATER_LAST_DATE, "") ?: ""
        if (lastDate == today) return RewardResult()   // already counted today

        val yesterday = LocalDate.now().minusDays(1).toString()
        val streak = if (lastDate == yesterday) prefs(ctx).getInt(KEY_WATER_STREAK, 0) + 1 else 1

        prefs(ctx).edit()
            .putString(KEY_WATER_LAST_DATE, today)
            .putInt(KEY_WATER_STREAK, streak)
            .apply()

        addPoints(ctx, PTS_WATER_GOAL)
        var pts = PTS_WATER_GOAL
        val newBadges = mutableListOf<String>()

        if (streak >= 7 && unlockBadge(ctx, "water_goal_7")) {
            newBadges.add("water_goal_7"); pts += PTS_BADGE
        }
        return RewardResult(pointsEarned = pts, newBadgeIds = newBadges)
    }

    fun checkEarlyBird(ctx: Context): RewardResult {
        if (LocalTime.now().hour >= 8) return RewardResult()
        var pts = 0
        val newBadges = mutableListOf<String>()
        if (unlockBadge(ctx, "early_bird")) {
            newBadges.add("early_bird"); pts += PTS_BADGE
        }
        return RewardResult(pointsEarned = pts, newBadgeIds = newBadges)
    }
}
