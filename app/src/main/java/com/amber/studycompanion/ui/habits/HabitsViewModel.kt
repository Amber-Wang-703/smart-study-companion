package com.amber.studycompanion.ui.habits

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.amber.studycompanion.data.database.AppDatabase
import com.amber.studycompanion.data.entity.Habit
import com.amber.studycompanion.data.entity.HabitCompletion
import com.amber.studycompanion.data.repository.HabitRepository
import com.amber.studycompanion.reward.RewardManager
import com.amber.studycompanion.reward.RewardResult
import kotlinx.coroutines.launch
import java.time.LocalDate

class HabitsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = HabitRepository(AppDatabase.getDatabase(application).habitDao())

    // ── Water tracker ──────────────────────────────────────────────────────────
    companion object {
        const val DEFAULT_WATER_GOAL = 8
        const val MIN_WATER_GOAL = 4
        const val MAX_WATER_GOAL = 12
        private const val PREFS = "water_prefs"
        private const val KEY_DATE = "water_date"
        private const val KEY_COUNT = "water_count"
        const val KEY_WATER_GOAL = "water_goal"
    }

    private val prefs = application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val today get() = LocalDate.now().toString()

    private val _waterGoal = MutableLiveData(prefs.getInt(KEY_WATER_GOAL, DEFAULT_WATER_GOAL))
    val waterGoal: LiveData<Int> = _waterGoal

    private val _waterCount = MutableLiveData(loadWaterCount())
    val waterCount: LiveData<Int> = _waterCount

    private fun loadWaterCount(): Int {
        val savedDate = prefs.getString(KEY_DATE, "")
        return if (savedDate == today) prefs.getInt(KEY_COUNT, 0) else 0
    }

    fun setWaterGoal(goal: Int) {
        val clamped = goal.coerceIn(MIN_WATER_GOAL, MAX_WATER_GOAL)
        prefs.edit().putInt(KEY_WATER_GOAL, clamped).apply()
        _waterGoal.value = clamped
        // Clamp the current count so it never exceeds the new goal
        val current = _waterCount.value ?: 0
        if (current > clamped) setWaterBottle(clamped - 1, true)
    }

    // ──────────────────────────────────────────────────────────────────────────

    val activeHabits = repository.activeHabits

    val todayCompletions: LiveData<List<HabitCompletion>> = repository.getCompletionsForDate(today)

    private val _streaks = MutableLiveData<Map<Long, Int>>()
    val streaks: LiveData<Map<Long, Int>> = _streaks

    private val _rewardEvent = MutableLiveData<RewardResult?>(null)
    val rewardEvent: LiveData<RewardResult?> = _rewardEvent
    fun consumeReward() { _rewardEvent.value = null }

    fun insert(habit: Habit) = viewModelScope.launch { repository.insertHabit(habit) }
    fun update(habit: Habit) = viewModelScope.launch { repository.updateHabit(habit) }
    fun delete(habit: Habit) = viewModelScope.launch { repository.deleteHabit(habit) }

    fun toggleCompletion(habitId: Long, isCurrentlyDone: Boolean) = viewModelScope.launch {
        repository.toggleCompletion(habitId, today, isCurrentlyDone)
        if (!isCurrentlyDone) {
            val streak = repository.getStreakForHabit(habitId)
            _rewardEvent.value = RewardManager.onHabitCompleted(getApplication(), habitId, streak)
        }
    }

    fun setWaterBottle(index: Int, filled: Boolean) {
        val newCount = if (filled) index + 1 else index
        _waterCount.value = newCount
        prefs.edit().putString(KEY_DATE, today).putInt(KEY_COUNT, newCount).apply()
        val goal = _waterGoal.value ?: DEFAULT_WATER_GOAL
        if (newCount == goal) {
            val result = RewardManager.onWaterGoalHit(getApplication())
            _rewardEvent.value = result
        }
    }

    fun loadStreaks(habitIds: List<Long>) = viewModelScope.launch {
        val map = habitIds.associateWith { repository.getStreakForHabit(it) }
        _streaks.postValue(map)
    }
}
