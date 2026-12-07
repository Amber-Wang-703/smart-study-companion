package com.amber.studycompanion.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_sessions")
data class StudySession(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "session_id") val sessionId: Long = 0,
    @ColumnInfo(name = "course_id") val courseId: Long = 0,
    @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "duration_minutes") val durationMinutes: Int,
    @ColumnInfo(name = "energy_rating") val energyRating: Int,
    @ColumnInfo(name = "distraction_count") val distractionCount: Int,
    @ColumnInfo(name = "focus_score") val focusScore: Int,
    @ColumnInfo(name = "brain_dump") val brainDump: String = "",
    @ColumnInfo(name = "tags") val tags: String = "",  // comma-separated, e.g. "Focused,Questions"
    @ColumnInfo(name = "focused_minutes") val focusedMinutes: Int = 0,
    @ColumnInfo(name = "distracted_minutes") val distractedMinutes: Int = 0,
    @ColumnInfo(name = "distraction_reasons") val distractionReasons: String = ""
)
