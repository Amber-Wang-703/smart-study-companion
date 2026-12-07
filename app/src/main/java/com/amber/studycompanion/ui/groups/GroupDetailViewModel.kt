package com.amber.studycompanion.ui.groups

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.amber.studycompanion.data.database.AppDatabase
import com.amber.studycompanion.data.repository.AssignmentRepository
import com.amber.studycompanion.data.repository.HabitRepository
import com.amber.studycompanion.data.repository.StudySessionRepository
import com.amber.studycompanion.firebase.FirebaseStatsSync
import com.amber.studycompanion.firebase.GroupMember
import com.amber.studycompanion.firebase.LeaderboardEntry
import com.amber.studycompanion.firebase.StudyGroup
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class GroupDetailViewModel(app: Application) : AndroidViewModel(app) {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val database = AppDatabase.getDatabase(app)
    private val sessionRepo = StudySessionRepository(database.studySessionDao())
    private val habitRepo = HabitRepository(database.habitDao())
    private val assignmentRepo = AssignmentRepository(database.assignmentDao())

    private val _group = MutableLiveData<StudyGroup?>()
    val group: LiveData<StudyGroup?> = _group

    private val _leaderboard = MutableLiveData<List<LeaderboardEntry>>(emptyList())
    val leaderboard: LiveData<List<LeaderboardEntry>> = _leaderboard

    private val _syncState = MutableLiveData<String>()
    val syncState: LiveData<String> = _syncState

    private var membersListener: ListenerRegistration? = null

    fun load(groupId: String) {
        db.collection("groups").document(groupId).get()
            .addOnSuccessListener { doc ->
                _group.value = doc.toObject(StudyGroup::class.java)
            }

        membersListener = db.collection("groups")
            .document(groupId)
            .collection("members")
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                val members = snap.documents.mapNotNull { it.toObject(GroupMember::class.java) }
                val sorted = members.sortedByDescending { it.weeklyStudyMinutes }
                _leaderboard.value = sorted.mapIndexed { index, m ->
                    LeaderboardEntry(
                        uid = m.uid,
                        displayName = m.displayName,
                        weeklyStudyMinutes = m.weeklyStudyMinutes,
                        currentStreak = m.currentStreak,
                        rank = index + 1
                    )
                }
            }
    }

    fun syncMyStats(groupId: String) {
        _syncState.value = "Syncing..."
        viewModelScope.launch(Dispatchers.IO) {
            try {
                FirebaseStatsSync.syncToGroup(groupId, habitRepo, sessionRepo, assignmentRepo)
                _syncState.postValue("Synced!")
            } catch (e: Exception) {
                _syncState.postValue("Sync failed: ${e.localizedMessage}")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        membersListener?.remove()
    }
}
