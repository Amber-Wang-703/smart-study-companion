package com.amber.studycompanion.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "courses")
data class Course(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "course_id") val courseId: Long = 0,
    @ColumnInfo(name = "course_name") val courseName: String,
    @ColumnInfo(name = "course_code") val courseCode: String = "",
    @ColumnInfo(name = "color") val color: String = "#4CAF50",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "professor") val professor: String = "",
    // Study debt: how many minutes/week the user wants to study for this course
    @ColumnInfo(name = "weekly_goal_minutes") val weeklyGoalMinutes: Int = 0
)
