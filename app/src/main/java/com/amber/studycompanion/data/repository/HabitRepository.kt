package com.amber.studycompanion.data.repository

import com.amber.studycompanion.data.dao.HabitDao
import com.amber.studycompanion.data.entity.Habit
import com.amber.studycompanion.data.entity.HabitCompletion

class HabitRepository(private val habitDao: HabitDao) {
    val activeHabits = habitDao.getActiveHabits()

    fun getCompletionsForDate(date: String) = habitDao.getCompletionsForDate(date)

    suspend fun insertHabit(habit: Habit) = habitDao.insertHabit(habit)
    suspend fun updateHabit(habit: Habit) = habitDao.updateHabit(habit)
    suspend fun deleteHabit(habit: Habit) = habitDao.deleteHabit(habit)

    suspend fun toggleCompletion(habitId: Long, date: String, currentlyCompleted: Boolean) {
        if (currentlyCompleted) {
            habitDao.deleteCompletion(habitId, date)
        } else {
            habitDao.insertCompletion(HabitCompletion(habitId = habitId, completionDate = date))
        }
    }

    suspend fun getStreakForHabit(habitId: Long): Int {
        val dates = habitDao.getCompletionDatesForHabit(habitId)
        if (dates.isEmpty()) return 0
        var streak = 0
        val today = java.time.LocalDate.now()
        var checkDate = today
        for (date in dates) {
            val completionDate = java.time.LocalDate.parse(date)
            if (completionDate == checkDate || (streak == 0 && completionDate == today.minusDays(1))) {
                if (streak == 0 && completionDate == today.minusDays(1)) checkDate = today.minusDays(1)
                if (completionDate == checkDate) {
                    streak++
                    checkDate = checkDate.minusDays(1)
                }
            } else {
                break
            }
        }
        return streak
    }

    suspend fun getCompletionCountForDate(date: String) = habitDao.getCompletionCountForDate(date)

    suspend fun getWeeklyCompletionRate(startDate: String, endDate: String, activeHabitCount: Int): Float {
        if (activeHabitCount == 0) return 0f
        val completions = habitDao.getCompletionCountInRange(startDate, endDate)
        val maxPossible = activeHabitCount * 7
        return if (maxPossible == 0) 0f else (completions.toFloat() / maxPossible) * 100f
    }
}
