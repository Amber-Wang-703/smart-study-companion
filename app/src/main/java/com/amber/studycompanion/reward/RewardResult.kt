package com.amber.studycompanion.reward

data class RewardResult(
    val pointsEarned: Int = 0,
    val newBadgeIds: List<String> = emptyList(),
    val streakMilestone: Int? = null,
    val streakHabitId: Long = 0L
) {
    val hasRewards: Boolean
        get() = pointsEarned > 0 || newBadgeIds.isNotEmpty() || streakMilestone != null
}
