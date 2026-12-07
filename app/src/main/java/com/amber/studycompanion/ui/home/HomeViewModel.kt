package com.amber.studycompanion.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.amber.studycompanion.data.database.AppDatabase
import com.amber.studycompanion.data.entity.Assignment
import com.amber.studycompanion.data.repository.AssignmentRepository
import com.amber.studycompanion.data.repository.CourseRepository
import com.amber.studycompanion.data.repository.ReviewSessionRepository
import kotlinx.coroutines.launch

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val assignmentRepo = AssignmentRepository(db.assignmentDao())
    private val courseRepo = CourseRepository(db.courseDao())

    private val reviewRepo = ReviewSessionRepository(db.reviewSessionDao())

    val upcomingAssignments = assignmentRepo.getUpcoming(3)
    val pendingAssignments = assignmentRepo.pendingAssignments
    val allCourses = courseRepo.allCourses
    val dueReviewCount = reviewRepo.getDueCount(System.currentTimeMillis())

    fun toggleComplete(assignment: Assignment) = viewModelScope.launch {
        val updated = assignment.copy(
            isCompleted = !assignment.isCompleted,
            completedAt = if (!assignment.isCompleted) System.currentTimeMillis() else null
        )
        assignmentRepo.update(updated)
    }
}
