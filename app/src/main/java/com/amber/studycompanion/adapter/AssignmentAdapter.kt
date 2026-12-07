package com.amber.studycompanion.adapter

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.amber.studycompanion.data.entity.Assignment
import com.amber.studycompanion.data.entity.AssignmentType
import com.amber.studycompanion.data.entity.Course
import com.amber.studycompanion.databinding.ItemAssignmentBinding
import java.util.concurrent.TimeUnit

class AssignmentAdapter(
    private val onToggleComplete: (Assignment) -> Unit,
    private val onEdit: (Assignment) -> Unit,
    private val onDelete: (Assignment) -> Unit
) : ListAdapter<Assignment, AssignmentAdapter.ViewHolder>(DiffCallback()) {

    private var courses: List<Course> = emptyList()
    // assignment_id -> Pair(completed, total)
    private var subTaskCounts: Map<Long, Pair<Int, Int>> = emptyMap()

    fun setCourses(courses: List<Course>) {
        this.courses = courses
        notifyDataSetChanged()
    }

    fun setSubTaskCounts(counts: Map<Long, Pair<Int, Int>>) {
        subTaskCounts = counts
        notifyDataSetChanged()
    }

    inner class ViewHolder(private val binding: ItemAssignmentBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(assignment: Assignment) {
            binding.tvTitle.text = assignment.title
            val course = courses.find { it.courseId == assignment.courseId }
            binding.tvCourse.text = course?.courseName ?: "Unknown Course"

            // Course color — same course always gets the same color
            val courseColor = try {
                Color.parseColor(course?.color ?: "#9E9E9E")
            } catch (e: Exception) {
                Color.GRAY
            }
            binding.viewUrgency.setBackgroundColor(courseColor)
            binding.tvCourse.setTextColor(courseColor)
            binding.tvType.backgroundTintList = ColorStateList.valueOf(courseColor)

            val type = AssignmentType.entries.firstOrNull { it.name == assignment.assignmentType }
            if (type != null && type != AssignmentType.OTHER) {
                binding.tvType.visibility = View.VISIBLE
                binding.tvType.text = type.displayName
            } else {
                binding.tvType.visibility = View.GONE
            }

            val now = System.currentTimeMillis()
            val daysUntil = TimeUnit.MILLISECONDS.toDays(assignment.deadline - now)

            if (assignment.isCompleted) {
                binding.tvDeadline.text = "Completed"
                binding.tvTitle.paintFlags = binding.tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                binding.tvTitle.paintFlags = binding.tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                binding.tvDeadline.text = when {
                    daysUntil < -1 -> "Overdue by ${-daysUntil} days"
                    daysUntil == -1L -> "Due yesterday"
                    daysUntil == 0L -> "Due today"
                    daysUntil == 1L -> "Due tomorrow"
                    else -> "Due in $daysUntil days"
                }
            }

            if (assignment.description.isNotEmpty()) {
                binding.tvDescription.visibility = View.VISIBLE
                binding.tvDescription.text = assignment.description
            } else {
                binding.tvDescription.visibility = View.GONE
            }

            val grade = assignment.grade
            if (grade != null) {
                binding.tvGrade.visibility = View.VISIBLE
                val gradeColor = when {
                    grade >= 90 -> Color.parseColor("#4CAF50")
                    grade >= 80 -> Color.parseColor("#2196F3")
                    grade >= 70 -> Color.parseColor("#FF9800")
                    else -> Color.parseColor("#F44336")
                }
                binding.tvGrade.setTextColor(gradeColor)
                binding.tvGrade.text = "Grade: ${grade.toInt()}%"
            } else {
                binding.tvGrade.visibility = View.GONE
            }

            // Sub-task progress
            val subCount = subTaskCounts[assignment.assignmentId]
            if (subCount != null && subCount.second > 0) {
                binding.tvSubtaskProgress.visibility = View.VISIBLE
                binding.tvSubtaskProgress.text = "${subCount.first}/${subCount.second} subtasks"
            } else {
                binding.tvSubtaskProgress.visibility = View.GONE
            }

            // Estimated / actual time
            val estLine = buildTimeEstLine(assignment)
            if (estLine != null) {
                binding.tvTimeEst.visibility = View.VISIBLE
                binding.tvTimeEst.text = estLine
            } else {
                binding.tvTimeEst.visibility = View.GONE
            }

            binding.cbComplete.setOnCheckedChangeListener(null)
            binding.cbComplete.isChecked = assignment.isCompleted
            binding.cbComplete.setOnCheckedChangeListener { _, _ -> onToggleComplete(assignment) }
            binding.btnEdit.setOnClickListener { onEdit(assignment) }
            binding.btnDelete.setOnClickListener { onDelete(assignment) }
        }

        private fun buildTimeEstLine(a: Assignment): String? {
            val hasEst = a.estimatedMinutes > 0
            val hasActual = a.actualMinutes > 0
            if (!hasEst && !hasActual) return null
            fun fmt(mins: Int) = if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "${mins}m"
            return when {
                hasEst && hasActual -> "Est: ${fmt(a.estimatedMinutes)}  ·  Actual: ${fmt(a.actualMinutes)}"
                hasEst -> "Est: ${fmt(a.estimatedMinutes)}"
                else -> "Actual: ${fmt(a.actualMinutes)}"
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAssignmentBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    class DiffCallback : DiffUtil.ItemCallback<Assignment>() {
        override fun areItemsTheSame(old: Assignment, new: Assignment) = old.assignmentId == new.assignmentId
        override fun areContentsTheSame(old: Assignment, new: Assignment) = old == new
    }
}
