package com.amber.studycompanion.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.amber.studycompanion.databinding.ItemStudyGroupBinding
import com.amber.studycompanion.databinding.ItemLeaderboardEntryBinding
import com.amber.studycompanion.firebase.LeaderboardEntry
import com.amber.studycompanion.firebase.StudyGroup

class StudyGroupAdapter(
    private val onClick: (StudyGroup) -> Unit
) : ListAdapter<StudyGroup, StudyGroupAdapter.VH>(
    object : DiffUtil.ItemCallback<StudyGroup>() {
        override fun areItemsTheSame(a: StudyGroup, b: StudyGroup) = a.groupId == b.groupId
        override fun areContentsTheSame(a: StudyGroup, b: StudyGroup) = a == b
    }
) {
    inner class VH(private val b: ItemStudyGroupBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(group: StudyGroup) {
            b.tvGroupName.text = group.name
            b.tvCourseTag.text = group.courseTag
            b.tvInviteCode.text = "Code: ${group.inviteCode}"
            b.root.setOnClickListener { onClick(group) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemStudyGroupBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))
}

class LeaderboardAdapter : ListAdapter<LeaderboardEntry, LeaderboardAdapter.VH>(
    object : DiffUtil.ItemCallback<LeaderboardEntry>() {
        override fun areItemsTheSame(a: LeaderboardEntry, b: LeaderboardEntry) = a.uid == b.uid
        override fun areContentsTheSame(a: LeaderboardEntry, b: LeaderboardEntry) = a == b
    }
) {
    private var currentUid: String = ""

    fun setCurrentUid(uid: String) {
        currentUid = uid
        notifyDataSetChanged()
    }

    inner class VH(private val b: ItemLeaderboardEntryBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(entry: LeaderboardEntry) {
            b.tvRank.text = when (entry.rank) {
                1 -> "🥇"
                2 -> "🥈"
                3 -> "🥉"
                else -> "#${entry.rank}"
            }
            b.tvName.text = entry.displayName
            b.tvMinutes.text = formatMinutes(entry.weeklyStudyMinutes)
            b.tvStreak.text = "🔥 ${entry.currentStreak}d"
            // Highlight current user
            b.root.alpha = if (entry.uid == currentUid) 1f else 0.85f
            b.root.strokeWidth = if (entry.uid == currentUid) 3 else 0
        }

        private fun formatMinutes(minutes: Int): String {
            return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemLeaderboardEntryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))
}
