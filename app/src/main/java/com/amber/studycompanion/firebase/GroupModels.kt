package com.amber.studycompanion.firebase

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/** Top-level group document: /groups/{groupId} */
data class StudyGroup(
    @DocumentId val groupId: String = "",
    val name: String = "",
    val courseTag: String = "",        // e.g. "CS703"
    val createdBy: String = "",        // uid
    val inviteCode: String = "",       // 6-char alphanumeric
    @ServerTimestamp val createdAt: Date? = null
)

/** Member sub-document: /groups/{groupId}/members/{uid} */
data class GroupMember(
    @DocumentId val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val weeklyStudyMinutes: Int = 0,
    val currentStreak: Int = 0,
    val assignmentCompletionRate: Float = 0f,   // 0.0–1.0
    val avgFocusScore: Float = 0f,              // 0.0–5.0
    @ServerTimestamp val lastSynced: Date? = null
)

/** Leaderboard entry derived from GroupMember */
data class LeaderboardEntry(
    val uid: String,
    val displayName: String,
    val weeklyStudyMinutes: Int,
    val currentStreak: Int,
    val rank: Int
)
