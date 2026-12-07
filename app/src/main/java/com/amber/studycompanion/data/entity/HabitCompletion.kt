package com.amber.studycompanion.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "habit_completions",
    foreignKeys = [ForeignKey(
        entity = Habit::class,
        parentColumns = ["habit_id"],
        childColumns = ["habit_id"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["habit_id", "completion_date"], unique = true)]
)
data class HabitCompletion(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "completion_id") val completionId: Long = 0,
    @ColumnInfo(name = "habit_id") val habitId: Long,
    @ColumnInfo(name = "completion_date") val completionDate: String, // YYYY-MM-DD
    @ColumnInfo(name = "completed_at") val completedAt: Long = System.currentTimeMillis()
)
