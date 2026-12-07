package com.amber.studycompanion.adapter

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.amber.studycompanion.data.entity.Assignment
import com.amber.studycompanion.data.entity.Course
import com.amber.studycompanion.data.entity.ReviewSession
import com.amber.studycompanion.databinding.ItemReviewBinding
import com.amber.studycompanion.util.SpacedRepetitionScheduler
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class ReviewAdapter(
    private val onMarkDone: (ReviewSession) -> Unit
) : ListAdapter<ReviewSession, ReviewAdapter.ViewHolder>(DiffCallback()) {

    private var assignments: Map<Long, Assignment> = emptyMap()
    private var courses: Map<Long, Course> = emptyMap()
    private val dateFmt = SimpleDateFormat("MMM d", Locale.getDefault())

    fun setAssignments(map: Map<Long, Assignment>) { assignments = map; notifyDataSetChanged() }
    fun setCourses(map: Map<Long, Course>) { courses = map; notifyDataSetChanged() }

    inner class ViewHolder(private val b: ItemReviewBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(session: ReviewSession) {
            val assignment = assignments[session.assignmentId]
            val course = assignment?.let { courses[it.courseId] }

            b.tvIntervalLabel.text = SpacedRepetitionScheduler.intervalLabel(session.intervalDays)
            b.tvAssignmentTitle.text = assignment?.title ?: "Unknown assignment"
            b.tvCourseName.text = course?.courseName ?: ""

            val now = System.currentTimeMillis()
            val daysOverdue = TimeUnit.MILLISECONDS.toDays(now - session.scheduledAt)
            b.tvScheduledDate.text = when {
                daysOverdue < -1L -> "Due in ${-daysOverdue} days"
                daysOverdue == -1L -> "Due tomorrow"
                daysOverdue == 0L -> "Due today"
                daysOverdue == 1L -> "Overdue by 1 day"
                else -> "Overdue by $daysOverdue days"
            }
            b.tvScheduledDate.setTextColor(
                if (daysOverdue >= 0) Color.parseColor("#BA1A1A") else Color.parseColor("#725B52")
            )

            // Interval progress chips (show which step out of 5 this is)
            val stepIndex = SpacedRepetitionScheduler.INTERVALS_DAYS.indexOf(session.intervalDays)
            b.tvStep.text = if (stepIndex >= 0) "Step ${stepIndex + 1}/5" else ""

            // Course color bar
            try {
                b.viewCourseColor.setBackgroundColor(Color.parseColor(course?.color ?: "#C2714F"))
            } catch (_: Exception) {
                b.viewCourseColor.setBackgroundColor(Color.parseColor("#C2714F"))
            }

            b.btnMarkDone.setOnClickListener { onMarkDone(session) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val b = ItemReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(b)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    class DiffCallback : DiffUtil.ItemCallback<ReviewSession>() {
        override fun areItemsTheSame(old: ReviewSession, new: ReviewSession) = old.reviewId == new.reviewId
        override fun areContentsTheSame(old: ReviewSession, new: ReviewSession) = old == new
    }
}
