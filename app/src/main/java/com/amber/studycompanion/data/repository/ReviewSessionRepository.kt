package com.amber.studycompanion.data.repository

import com.amber.studycompanion.data.dao.ReviewSessionDao
import com.amber.studycompanion.data.entity.ReviewSession

class ReviewSessionRepository(private val dao: ReviewSessionDao) {

    fun getDueReviews(now: Long) = dao.getDueReviews(now)
    fun getUpcomingReviews(now: Long, limit: Int = 20) = dao.getUpcomingReviews(now, limit)
    fun getDueCount(now: Long) = dao.getDueCount(now)

    suspend fun getReviewsForAssignmentSync(assignmentId: Long) =
        dao.getReviewsForAssignmentSync(assignmentId)

    suspend fun insert(session: ReviewSession) = dao.insert(session)
    suspend fun insertAll(sessions: List<ReviewSession>) = dao.insertAll(sessions)
    suspend fun update(session: ReviewSession) = dao.update(session)
    suspend fun delete(session: ReviewSession) = dao.delete(session)
    suspend fun deleteAllForAssignment(assignmentId: Long) = dao.deleteAllForAssignment(assignmentId)
}
