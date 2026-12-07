package com.amber.studycompanion.ui.assignments

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.amber.studycompanion.data.database.AppDatabase
import com.amber.studycompanion.data.entity.Assignment
import com.amber.studycompanion.data.entity.Course
import com.amber.studycompanion.data.entity.ReviewSession
import com.amber.studycompanion.data.entity.SubTask
import com.amber.studycompanion.data.repository.AssignmentRepository
import com.amber.studycompanion.data.repository.CourseRepository
import com.amber.studycompanion.data.repository.ReviewSessionRepository
import com.amber.studycompanion.data.repository.SubTaskRepository
import com.amber.studycompanion.reward.RewardManager
import com.amber.studycompanion.reward.RewardResult
import com.amber.studycompanion.util.SpacedRepetitionScheduler
import com.amber.studycompanion.workers.DeadlineNotificationWorker
import com.amber.studycompanion.workers.ReviewNotificationWorker
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

enum class AssignmentFilter { ALL, PENDING, COMPLETED }
enum class AssignmentSort { DEADLINE, PRIORITY }

class AssignmentsViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val assignmentRepo = AssignmentRepository(db.assignmentDao())
    val courseRepo = CourseRepository(db.courseDao())
    private val subTaskRepo = SubTaskRepository(db.subTaskDao())
    private val reviewRepo = ReviewSessionRepository(db.reviewSessionDao())

    val allAssignments = assignmentRepo.allAssignments
    val allCourses = courseRepo.allCourses

    private val _filter = MutableLiveData(AssignmentFilter.ALL)
    private val _sort = MutableLiveData(AssignmentSort.DEADLINE)

    val filteredAssignments = MediatorLiveData<List<Assignment>>().apply {
        fun update() {
            val list = allAssignments.value ?: return
            val courses = allCourses.value ?: emptyList()
            val filtered = when (_filter.value) {
                AssignmentFilter.PENDING -> list.filter { !it.isCompleted }
                AssignmentFilter.COMPLETED -> list.filter { it.isCompleted }
                else -> list
            }
            value = when (_sort.value) {
                AssignmentSort.PRIORITY -> sortByPriority(filtered, courses)
                else -> filtered
            }
        }
        addSource(allAssignments) { update() }
        addSource(allCourses) { update() }
        addSource(_filter) { update() }
        addSource(_sort) { update() }
    }

    private val _rewardEvent = MutableLiveData<RewardResult?>(null)
    val rewardEvent: LiveData<RewardResult?> = _rewardEvent
    fun consumeReward() { _rewardEvent.value = null }

    val subTaskCounts = MutableLiveData<Map<Long, Pair<Int, Int>>>(emptyMap())

    fun loadSubTaskCounts() = viewModelScope.launch {
        val counts = subTaskRepo.getSubTaskCountsForAll()
        subTaskCounts.value = counts.associate { it.assignment_id to Pair(it.completed, it.total) }
    }

    fun setFilter(filter: AssignmentFilter) { _filter.value = filter }
    fun setSort(sort: AssignmentSort) { _sort.value = sort }
    fun getCurrentSort() = _sort.value ?: AssignmentSort.DEADLINE

    fun getSubTasksForAssignment(assignmentId: Long) = subTaskRepo.getSubTasksForAssignment(assignmentId)

    fun insertSubTask(subTask: SubTask) = viewModelScope.launch {
        subTaskRepo.insert(subTask)
        loadSubTaskCounts()
    }

    fun updateSubTask(subTask: SubTask) = viewModelScope.launch {
        subTaskRepo.update(subTask)
        loadSubTaskCounts()
    }

    fun deleteSubTask(subTask: SubTask) = viewModelScope.launch {
        subTaskRepo.delete(subTask)
        loadSubTaskCounts()
    }

    fun insert(assignment: Assignment) = viewModelScope.launch {
        val id = assignmentRepo.insert(assignment)
        val saved = assignment.copy(assignmentId = id)
        val courseName = courseRepo.getCourseById(assignment.courseId)?.courseName ?: ""
        scheduleNotification(saved, courseName)
        scheduleSpacedReviews(saved)
    }

    fun update(assignment: Assignment) = viewModelScope.launch {
        assignmentRepo.update(assignment)
        val courseName = courseRepo.getCourseById(assignment.courseId)?.courseName ?: ""
        scheduleNotification(assignment, courseName)
    }

    fun delete(assignment: Assignment) = viewModelScope.launch {
        // Cancel all review notifications for this assignment
        SpacedRepetitionScheduler.INTERVALS_DAYS.forEach { days ->
            WorkManager.getInstance(getApplication())
                .cancelUniqueWork("review_${assignment.assignmentId}_$days")
        }
        assignmentRepo.delete(assignment)
        WorkManager.getInstance(getApplication()).cancelUniqueWork("deadline_${assignment.assignmentId}")
        loadSubTaskCounts()
    }

    fun toggleComplete(assignment: Assignment) = viewModelScope.launch {
        val completing = !assignment.isCompleted
        val updated = assignment.copy(
            isCompleted = completing,
            completedAt = if (completing) System.currentTimeMillis() else null
        )
        assignmentRepo.update(updated)
        if (completing) {
            val wm = WorkManager.getInstance(getApplication())
            wm.cancelUniqueWork("deadline_${assignment.assignmentId}")
            SpacedRepetitionScheduler.INTERVALS_DAYS.forEach { days ->
                wm.cancelUniqueWork("review_${assignment.assignmentId}_$days")
            }
            _rewardEvent.value = RewardManager.onAssignmentCompleted(getApplication())
        }
    }

    // ── Spaced Repetition ──────────────────────────────────────────────────────
    private suspend fun scheduleSpacedReviews(assignment: Assignment) {
        val existing = reviewRepo.getReviewsForAssignmentSync(assignment.assignmentId)
        if (existing.isNotEmpty()) return

        val sessions = SpacedRepetitionScheduler.scheduleTimes(assignment.createdAt).map { (days, time) ->
            ReviewSession(
                assignmentId = assignment.assignmentId,
                intervalDays = days,
                scheduledAt = time
            )
        }
        reviewRepo.insertAll(sessions)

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
                .addTag("review_reminder")
                .build()
            WorkManager.getInstance(getApplication()).enqueueUniqueWork(
                "review_${assignment.assignmentId}_${session.intervalDays}",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
    // ──────────────────────────────────────────────────────────────────────────

    private fun scheduleNotification(assignment: Assignment, courseName: String) {
        val wm = WorkManager.getInstance(getApplication())
        if (assignment.isCompleted) {
            wm.cancelUniqueWork("deadline_${assignment.assignmentId}")
            return
        }
        val notifyAt = assignment.deadline - TimeUnit.DAYS.toMillis(1)
        val delay = notifyAt - System.currentTimeMillis()
        if (delay <= 0) return
        val deadlineEnabled = getApplication<Application>()
            .getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
            .getBoolean("deadline_notifications_enabled", true)
        if (!deadlineEnabled) return
        val data = Data.Builder()
            .putString("title", assignment.title)
            .putString("course", courseName)
            .build()
        val request = OneTimeWorkRequestBuilder<DeadlineNotificationWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag("deadline_reminder")
            .build()
        wm.enqueueUniqueWork(
            "deadline_${assignment.assignmentId}",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun priorityScore(assignment: Assignment, course: Course?): Float {
        val daysUntil = ((assignment.deadline - System.currentTimeMillis()) /
                (1000 * 60 * 60 * 24.0)).toFloat()
        // Urgency decays linearly over 120 days (one semester) so long-range assignments
        // still rank above completed ones. Overdue items get max urgency. Minimum of 5
        // ensures no pending assignment ever sorts the same as a completed one.
        val urgency = when {
            assignment.isCompleted -> -1f
            daysUntil <= 0f -> 55f
            else -> (50f * (1f - (daysUntil / 120f).coerceAtMost(1f))).coerceAtLeast(5f)
        }
        return urgency
    }

    private fun sortByPriority(list: List<Assignment>, courses: List<Course>): List<Assignment> {
        val courseMap = courses.associateBy { it.courseId }
        return list.sortedByDescending { priorityScore(it, courseMap[it.courseId]) }
    }
}
