package com.amber.studycompanion.firebase

import com.amber.studycompanion.data.repository.AssignmentRepository
import com.amber.studycompanion.data.repository.HabitRepository
import com.amber.studycompanion.data.repository.StudySessionRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Reads local Room stats for the past 7 days and writes them to the caller's
 * GroupMember sub-document. Call from a coroutine (IO dispatcher).
 *
 * Shared stats: weeklyStudyMinutes, assignmentCompletionRate, currentStreak,
 * avgFocusScore — NO grades or assignment content.
 */
object FirebaseStatsSync {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /**
     * @param groupId  Firestore group document ID
     * @param habitRepo for streak calculation
     * @param sessionRepo for weekly minutes + focus score
     * @param assignmentRepo for completion rate
     */
    suspend fun syncToGroup(
        groupId: String,
        habitRepo: HabitRepository,
        sessionRepo: StudySessionRepository,
        assignmentRepo: AssignmentRepository
    ) {
        val user = auth.currentUser ?: return
        val weekAgo = LocalDate.now().minusDays(7).format(fmt)

        // Weekly study minutes
        val weeklyMinutes = sessionRepo.getTotalMinutesSince(weekAgo).toInt()

        // Average focus score
        val avgFocus = sessionRepo.getAverageFocusScore()?.toFloat() ?: 0f

        // Assignment completion rate
        val total = assignmentRepo.getTotalCount()
        val completed = assignmentRepo.getCompletedCount()
        val completionRate = if (total > 0) completed.toFloat() / total.toFloat() else 0f

        // Current streak — count consecutive days with ≥1 completed habit
        val streak = calculateStreak(habitRepo)

        val memberData = mapOf(
            "uid" to user.uid,
            "displayName" to (user.displayName ?: user.email?.substringBefore('@') ?: "Student"),
            "email" to (user.email ?: ""),
            "weeklyStudyMinutes" to weeklyMinutes,
            "currentStreak" to streak,
            "assignmentCompletionRate" to completionRate,
            "avgFocusScore" to avgFocus,
            "lastSynced" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )

        db.collection("groups")
            .document(groupId)
            .collection("members")
            .document(user.uid)
            .set(memberData, SetOptions.merge())
            .await()
    }

    private suspend fun calculateStreak(habitRepo: HabitRepository): Int {
        val today = LocalDate.now()
        var streak = 0
        for (i in 0..364) {
            val date = today.minusDays(i.toLong()).format(fmt)
            val count = habitRepo.getCompletionCountForDate(date)
            if (count > 0) streak++ else break
        }
        return streak
    }
}
