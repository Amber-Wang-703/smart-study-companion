package com.amber.studycompanion.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One scheduled review entry for an assignment, based on the Ebbinghaus forgetting curve.
 * Intervals: 1, 3, 7, 14, 30 days after the assignment was created.
 */
@Entity(
    tableName = "review_sessions",
    foreignKeys = [ForeignKey(
        entity = Assignment::class,
        parentColumns = ["assignment_id"],
        childColumns = ["assignment_id"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("assignment_id")]
)
data class ReviewSession(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "review_id") val reviewId: Long = 0,
    @ColumnInfo(name = "assignment_id") val assignmentId: Long,
    /** Which Ebbinghaus interval this represents (1, 3, 7, 14, or 30). */
    @ColumnInfo(name = "interval_days") val intervalDays: Int,
    /** Unix timestamp at which this review becomes due. */
    @ColumnInfo(name = "scheduled_at") val scheduledAt: Long,
    @ColumnInfo(name = "is_completed") val isCompleted: Boolean = false,
    @ColumnInfo(name = "completed_at") val completedAt: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
