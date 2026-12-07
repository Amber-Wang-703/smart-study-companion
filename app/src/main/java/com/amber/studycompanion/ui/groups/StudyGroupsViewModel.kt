package com.amber.studycompanion.ui.groups

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.amber.studycompanion.firebase.StudyGroup
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlin.random.Random

sealed class GroupsUiState {
    object Loading : GroupsUiState()
    data class Success(val groups: List<StudyGroup>) : GroupsUiState()
    data class Error(val message: String) : GroupsUiState()
}

class StudyGroupsViewModel(app: Application) : AndroidViewModel(app) {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val _uiState = MutableLiveData<GroupsUiState>(GroupsUiState.Loading)
    val uiState: LiveData<GroupsUiState> = _uiState

    private var listener: ListenerRegistration? = null

    fun startListening() {
        val uid = auth.currentUser?.uid ?: return
        _uiState.value = GroupsUiState.Loading

        // Listen to all groups where this uid is a member
        listener = db.collectionGroup("members")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    _uiState.value = GroupsUiState.Error(error.localizedMessage ?: "Load failed")
                    return@addSnapshotListener
                }
                if (snapshots == null || snapshots.isEmpty) {
                    _uiState.value = GroupsUiState.Success(emptyList())
                    return@addSnapshotListener
                }
                // Fetch each parent group document
                val groupIds = snapshots.documents.mapNotNull { it.reference.parent.parent?.id }.distinct()
                if (groupIds.isEmpty()) {
                    _uiState.value = GroupsUiState.Success(emptyList())
                    return@addSnapshotListener
                }
                db.collection("groups")
                    .whereIn("groupId", groupIds.take(10)) // Firestore limit
                    .get()
                    .addOnSuccessListener { groupSnap ->
                        val groups = groupSnap.documents.mapNotNull { it.toObject(StudyGroup::class.java) }
                        _uiState.value = GroupsUiState.Success(groups)
                    }
                    .addOnFailureListener { e ->
                        _uiState.value = GroupsUiState.Error(e.localizedMessage ?: "Load failed")
                    }
            }
    }

    fun stopListening() {
        listener?.remove()
        listener = null
    }

    fun createGroup(name: String, courseTag: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        val uid = auth.currentUser?.uid ?: return
        val displayName = auth.currentUser?.displayName ?: auth.currentUser?.email?.substringBefore('@') ?: "Student"
        val email = auth.currentUser?.email ?: ""
        val inviteCode = generateInviteCode()

        val groupRef = db.collection("groups").document()
        val group = mapOf(
            "groupId" to groupRef.id,
            "name" to name.trim(),
            "courseTag" to courseTag.trim().uppercase(),
            "createdBy" to uid,
            "inviteCode" to inviteCode,
            "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        val memberData = mapOf(
            "uid" to uid,
            "displayName" to displayName,
            "email" to email,
            "weeklyStudyMinutes" to 0,
            "currentStreak" to 0,
            "assignmentCompletionRate" to 0f,
            "avgFocusScore" to 0f,
            "lastSynced" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )

        db.runBatch { batch ->
            batch.set(groupRef, group)
            batch.set(groupRef.collection("members").document(uid), memberData)
        }.addOnSuccessListener {
            onSuccess(groupRef.id)
        }.addOnFailureListener { e ->
            onError(e.localizedMessage ?: "Create failed")
        }
    }

    fun joinGroupByCode(code: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        val uid = auth.currentUser?.uid ?: return
        val displayName = auth.currentUser?.displayName ?: auth.currentUser?.email?.substringBefore('@') ?: "Student"
        val email = auth.currentUser?.email ?: ""

        db.collection("groups")
            .whereEqualTo("inviteCode", code.trim().uppercase())
            .limit(1)
            .get()
            .addOnSuccessListener { snap ->
                if (snap.isEmpty) {
                    onError("No group found with that code")
                    return@addOnSuccessListener
                }
                val groupDoc = snap.documents.first()
                val memberData = mapOf(
                    "uid" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "weeklyStudyMinutes" to 0,
                    "currentStreak" to 0,
                    "assignmentCompletionRate" to 0f,
                    "avgFocusScore" to 0f,
                    "lastSynced" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                )
                groupDoc.reference.collection("members").document(uid)
                    .set(memberData)
                    .addOnSuccessListener { onSuccess(groupDoc.id) }
                    .addOnFailureListener { e -> onError(e.localizedMessage ?: "Join failed") }
            }
            .addOnFailureListener { e -> onError(e.localizedMessage ?: "Join failed") }
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    override fun onCleared() {
        super.onCleared()
        stopListening()
    }
}
