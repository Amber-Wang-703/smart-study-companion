package com.amber.studycompanion.ui.stats

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.amber.studycompanion.data.dao.DailyFocusScore
import com.amber.studycompanion.data.database.AppDatabase
import com.amber.studycompanion.data.repository.AssignmentRepository
import com.amber.studycompanion.data.repository.CourseRepository
import com.amber.studycompanion.data.repository.HabitRepository
import com.amber.studycompanion.data.repository.StudySessionRepository
import kotlinx.coroutines.launch
import java.time.LocalDate

data class StudyDebt(
    val courseName: String,
    val goalMinutes: Int,
    val actualMinutes: Int
) {
    val debtMinutes get() = (goalMinutes - actualMinutes).coerceAtLeast(0)
    val onTrack get() = actualMinutes >= goalMinutes
}

data class WeeklyReport(
    val weekLabel: String,
    val totalHours: Float,
    val completedAssignments: Int,
    val habitRate: Float,
    val avgFocusScore: Float?,
    val topCourseName: String?
)

data class StatsData(
    val totalCourses: Int,
    val totalAssignments: Int,
    val completedAssignments: Int,
    val pendingAssignments: Int,
    val completionPercentage: Float,
    val weeklyHabitRate: Float,
    val averageFocusScore: Float?,
    val totalStudyHoursThisWeek: Float,
    val studyDebts: List<StudyDebt>,
    // New
    val focusTrend: List<DailyFocusScore>,
    val habitHeatmap: Map<String, Int>,   // date -> completions count
    val activeHabitCount: Int,
    val weeklyReport: WeeklyReport
)

class StatsViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val assignmentRepo = AssignmentRepository(db.assignmentDao())
    private val courseRepo = CourseRepository(db.courseDao())
    private val habitRepo = HabitRepository(db.habitDao())
    private val sessionRepo = StudySessionRepository(db.studySessionDao())

    val statsData = MutableLiveData<StatsData>()

    fun loadStats() = viewModelScope.launch {
        val today = LocalDate.now()
        val weekStart = today.minusDays(6).toString()

        val totalCourses = courseRepo.getCourseCount()
        val total = assignmentRepo.getTotalCount()
        val completed = assignmentRepo.getCompletedCount()
        val pending = assignmentRepo.getPendingCount()
        val completionPct = if (total == 0) 0f else (completed.toFloat() / total) * 100f

        val activeHabitCount = db.habitDao().getActiveHabitCount()
        val weeklyRate = habitRepo.getWeeklyCompletionRate(weekStart, today.toString(), activeHabitCount)
        val avgFocus = sessionRepo.getAverageFocusScore()
        val totalMins = sessionRepo.getTotalMinutesSince(weekStart)
        val totalHours = totalMins / 60f

        val allCourses = db.courseDao().getAllCoursesSync()
        val debts = allCourses
            .filter { it.weeklyGoalMinutes > 0 }
            .map { course ->
                val actual = sessionRepo.getWeeklyMinutesForCourse(course.courseId, weekStart)
                StudyDebt(course.courseName, course.weeklyGoalMinutes, actual)
            }

        // Focus trend: last 30 days
        val trendStart = today.minusDays(29).toString()
        val focusTrend = sessionRepo.getFocusTrend(trendStart)

        // Heatmap: last 16 weeks (112 days)
        val heatmapStart = today.minusDays(111).toString()
        val heatmapCounts = db.habitDao().getCompletionCountsPerDay(heatmapStart)
        val habitHeatmap = heatmapCounts.associate { it.date to it.count }

        // Weekly report: top course by study time this week
        val minutesPerCourse = sessionRepo.getMinutesPerCourse()
        val topCourseId = minutesPerCourse
            .filter { row -> db.studySessionDao().getWeeklyMinutesForCourse(row.course_id, weekStart) ?: 0 > 0 }
            .maxByOrNull { row -> db.studySessionDao().getWeeklyMinutesForCourse(row.course_id, weekStart) ?: 0 }
            ?.course_id
        val topCourseName = topCourseId?.let { allCourses.find { c -> c.courseId == it }?.courseName }

        val weeklyReport = WeeklyReport(
            weekLabel = "${weekStart} – ${today}",
            totalHours = totalHours,
            completedAssignments = completed,
            habitRate = weeklyRate,
            avgFocusScore = avgFocus,
            topCourseName = topCourseName
        )

        statsData.postValue(
            StatsData(
                totalCourses, total, completed, pending, completionPct,
                weeklyRate, avgFocus, totalHours, debts,
                focusTrend, habitHeatmap, activeHabitCount, weeklyReport
            )
        )
    }
}
