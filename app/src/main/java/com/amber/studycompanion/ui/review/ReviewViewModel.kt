package com.amber.studycompanion.ui.review

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.amber.studycompanion.data.database.AppDatabase
import com.amber.studycompanion.data.entity.Assignment
import com.amber.studycompanion.data.entity.ReviewSession
import com.amber.studycompanion.data.repository.ReviewSessionRepository
import com.amber.studycompanion.util.SpacedRepetitionScheduler
import com.amber.studycompanion.workers.ReviewNotificationWorker
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class ReviewViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repo = ReviewSessionRepository(db.reviewSessionDao())

    val now get() = System.currentTimeMillis()

    val dueReviews = repo.getDueReviews(now)
    val upcomingReviews = repo.getUpcomingReviews(now)
    val dueCount = repo.getDueCount(now)

    /** Schedule all 5 Ebbinghaus review sessions for a newly inserted assignment. */
    fun scheduleReviews(assignment: Assignment) = viewModelScope.launch {
        // Avoid duplicates — only create if none exist yet
        val existing = repo.getReviewsForAssignmentSync(assignment.assignmentId)
        if (existing.isNotEmpty()) return@launch

        val sessions = SpacedRepetitionScheduler.scheduleTimes(assignment.createdAt).map { (days, time) ->
            ReviewSession(
                assignmentId = assignment.assignmentId,
                intervalDays = days,
                scheduledAt = time
            )
        }
        repo.insertAll(sessions)

        // Schedule WorkManager notifications
        sessions.forEach { session ->
            val delay = session.scheduledAt - System.currentTimeMillis()
            if (delay <= 0) return@forEach
            val data = Data.Builder()
                .putString("assignmentTitle", assignment.title)
                .putInt("intervalDays", session.intervalDays)
                .putString("intervalLabel", SpacedRepetitionScheduler.intervalLabel(session.intervalDays))
                .build()
            val request = OneTimeWorkRequestBuilder<ReviewNotificationWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(data)
                .build()
            WorkManager.getInstance(getApplication()).enqueueUniqueWork(
                "review_${assignment.assignmentId}_${session.intervalDays}",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    fun markDone(session: ReviewSession) = viewModelScope.launch {
        repo.update(session.copy(isCompleted = true, completedAt = System.currentTimeMillis()))
        // Cancel the pending notification for this review
        WorkManager.getInstance(getApplication())
            .cancelUniqueWork("review_${session.assignmentId}_${session.intervalDays}")
    }

    fun cancelReviews(assignmentId: Long) = viewModelScope.launch {
        val sessions = repo.getReviewsForAssignmentSync(assignmentId)
        sessions.forEach { s ->
            WorkManager.getInstance(getApplication())
                .cancelUniqueWork("review_${s.assignmentId}_${s.intervalDays}")
        }
        repo.deleteAllForAssignment(assignmentId)
    }
}
