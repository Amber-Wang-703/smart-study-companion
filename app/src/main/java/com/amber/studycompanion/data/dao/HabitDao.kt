package com.amber.studycompanion.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.amber.studycompanion.data.entity.Habit
import com.amber.studycompanion.data.entity.HabitCompletion

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE is_active = 1 ORDER BY created_at ASC")
    fun getActiveHabits(): LiveData<List<Habit>>

    @Query("SELECT * FROM habits ORDER BY created_at ASC")
    fun getAllHabits(): LiveData<List<Habit>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: Habit): Long

    @Update
    suspend fun updateHabit(habit: Habit)

    @Delete
    suspend fun deleteHabit(habit: Habit)

    // Completions
    @Query("SELECT * FROM habit_completions WHERE completion_date = :date")
    fun getCompletionsForDate(date: String): LiveData<List<HabitCompletion>>

    @Query("SELECT * FROM habit_completions WHERE habit_id = :habitId ORDER BY completion_date DESC")
    suspend fun getCompletionsForHabit(habitId: Long): List<HabitCompletion>

    @Query("SELECT completion_date FROM habit_completions WHERE habit_id = :habitId ORDER BY completion_date DESC")
    suspend fun getCompletionDatesForHabit(habitId: Long): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCompletion(completion: HabitCompletion): Long

    @Query("DELETE FROM habit_completions WHERE habit_id = :habitId AND completion_date = :date")
    suspend fun deleteCompletion(habitId: Long, date: String)

    @Query("SELECT COUNT(*) FROM habit_completions WHERE completion_date BETWEEN :startDate AND :endDate")
    suspend fun getCompletionCountInRange(startDate: String, endDate: String): Int

    @Query("SELECT COUNT(*) FROM habits WHERE is_active = 1")
    suspend fun getActiveHabitCount(): Int

    @Query("SELECT COUNT(*) FROM habit_completions WHERE completion_date = :date")
    suspend fun getCompletionCountForDate(date: String): Int

    /** For heatmap: number of habit completions per day since a given date */
    @Query("""
        SELECT completion_date AS date, COUNT(*) AS count
        FROM habit_completions
        WHERE completion_date >= :since
        GROUP BY completion_date
    """)
    suspend fun getCompletionCountsPerDay(since: String): List<DailyHabitCount>
}

data class DailyHabitCount(
    val date: String,
    val count: Int
)
