package com.amber.studycompanion.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "assignments",
    foreignKeys = [ForeignKey(
        entity = Course::class,
        parentColumns = ["course_id"],
        childColumns = ["course_id"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("course_id")]
)
data class Assignment(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "assignment_id") val assignmentId: Long = 0,
    @ColumnInfo(name = "course_id") val courseId: Long,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "description") val description: String = "",
    @ColumnInfo(name = "deadline") val deadline: Long,
    @ColumnInfo(name = "is_completed") val isCompleted: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "completed_at") val completedAt: Long? = null,
    @ColumnInfo(name = "grade") val grade: Float? = null,
    @ColumnInfo(name = "estimated_minutes") val estimatedMinutes: Int = 0,
    @ColumnInfo(name = "actual_minutes") val actualMinutes: Int = 0,
    @ColumnInfo(name = "assignment_type") val assignmentType: String = AssignmentType.OTHER.name
)
