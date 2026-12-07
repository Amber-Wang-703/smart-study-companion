package com.amber.studycompanion.data.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.amber.studycompanion.data.entity.ReviewSession

@Dao
interface ReviewSessionDao {

    /** Reviews that are overdue or due today (scheduledAt ≤ now). */
    @Query("SELECT * FROM review_sessions WHERE scheduled_at <= :now AND is_completed = 0 ORDER BY scheduled_at ASC")
    fun getDueReviews(now: Long): LiveData<List<ReviewSession>>

    /** Upcoming reviews that are not yet due. */
    @Query("SELECT * FROM review_sessions WHERE scheduled_at > :now AND is_completed = 0 ORDER BY scheduled_at ASC LIMIT :limit")
    fun getUpcomingReviews(now: Long, limit: Int = 20): LiveData<List<ReviewSession>>

    /** Count of reviews due now — used for the Home screen badge. */
    @Query("SELECT COUNT(*) FROM review_sessions WHERE scheduled_at <= :now AND is_completed = 0")
    fun getDueCount(now: Long): LiveData<Int>

    @Query("SELECT * FROM review_sessions WHERE assignment_id = :assignmentId ORDER BY interval_days ASC")
    suspend fun getReviewsForAssignmentSync(assignmentId: Long): List<ReviewSession>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(session: ReviewSession): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(sessions: List<ReviewSession>)

    @Update
    suspend fun update(session: ReviewSession)

    @Delete
    suspend fun delete(session: ReviewSession)

    @Query("DELETE FROM review_sessions WHERE assignment_id = :assignmentId")
    suspend fun deleteAllForAssignment(assignmentId: Long)
}
