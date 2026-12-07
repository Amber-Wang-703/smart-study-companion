package com.amber.studycompanion.data.repository

import com.amber.studycompanion.data.dao.AssignmentDao
import com.amber.studycompanion.data.entity.Assignment

class AssignmentRepository(private val assignmentDao: AssignmentDao) {
    val allAssignments = assignmentDao.getAllAssignments()
    val pendingAssignments = assignmentDao.getPendingAssignments()
    fun getUpcoming(limit: Int = 3) = assignmentDao.getUpcomingAssignments(limit)
    fun getByCourse(courseId: Long) = assignmentDao.getAssignmentsByCourse(courseId)

    suspend fun insert(assignment: Assignment) = assignmentDao.insert(assignment)
    suspend fun update(assignment: Assignment) = assignmentDao.update(assignment)
    suspend fun delete(assignment: Assignment) = assignmentDao.delete(assignment)
    suspend fun getTotalCount() = assignmentDao.getTotalCount()
    suspend fun getCompletedCount() = assignmentDao.getCompletedCount()
    suspend fun getPendingCount() = assignmentDao.getPendingCount()
    suspend fun getAverageGrade() = assignmentDao.getAverageGrade()
}
