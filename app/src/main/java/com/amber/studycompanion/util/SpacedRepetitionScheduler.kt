package com.amber.studycompanion.util

import java.util.concurrent.TimeUnit

/**
 * Ebbinghaus forgetting curve review intervals.
 * After an assignment is created, schedule reviews at day 1, 3, 7, 14, and 30.
 */
object SpacedRepetitionScheduler {

    /** Review intervals in days, based on the Ebbinghaus forgetting curve. */
    val INTERVALS_DAYS = listOf(1, 3, 7, 14, 30)

    /**
     * Returns a list of (intervalDays, scheduledTimestamp) pairs for the given creation time.
     */
    fun scheduleTimes(createdAt: Long): List<Pair<Int, Long>> =
        INTERVALS_DAYS.map { days ->
            days to (createdAt + TimeUnit.DAYS.toMillis(days.toLong()))
        }

    /** Human-readable label for a given interval. */
    fun intervalLabel(intervalDays: Int): String = when (intervalDays) {
        1  -> "Day 1 Review"
        3  -> "Day 3 Review"
        7  -> "Week 1 Review"
        14 -> "Week 2 Review"
        30 -> "Month Review"
        else -> "Review (${intervalDays}d)"
    }
}
