package com.amber.studycompanion.data.repository

import com.amber.studycompanion.data.dao.SubTaskDao
import com.amber.studycompanion.data.entity.SubTask

class SubTaskRepository(private val dao: SubTaskDao) {
    fun getSubTasksForAssignment(assignmentId: Long) = dao.getSubTasksForAssignment(assignmentId)
    suspend fun getSubTasksSync(assignmentId: Long) = dao.getSubTasksSync(assignmentId)
    suspend fun getSubTaskCountsForAll() = dao.getSubTaskCountsForAll()
    suspend fun insert(subTask: SubTask) = dao.insert(subTask)
    suspend fun update(subTask: SubTask) = dao.update(subTask)
    suspend fun delete(subTask: SubTask) = dao.delete(subTask)
    suspend fun deleteAllForAssignment(assignmentId: Long) = dao.deleteAllForAssignment(assignmentId)
}
