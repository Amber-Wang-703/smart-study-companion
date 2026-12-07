package com.amber.studycompanion.data.repository

import com.amber.studycompanion.data.dao.StudySessionDao
import com.amber.studycompanion.data.entity.StudySession

class StudySessionRepository(private val dao: StudySessionDao) {
    suspend fun insert(session: StudySession) = dao.insert(session)
    suspend fun getAverageFocusScore() = dao.getAverageFocusScore()
    suspend fun getWeeklyMinutesForCourse(courseId: Long, since: String) =
        dao.getWeeklyMinutesForCourse(courseId, since) ?: 0
    suspend fun getTotalMinutesSince(since: String) = dao.getTotalMinutesSince(since) ?: 0
    suspend fun getMinutesPerCourse() = dao.getMinutesPerCourse()
    suspend fun getFocusTrend(since: String) = dao.getFocusTrend(since)
    suspend fun getSessionsSince(since: String) = dao.getSessionsSince(since)
}
