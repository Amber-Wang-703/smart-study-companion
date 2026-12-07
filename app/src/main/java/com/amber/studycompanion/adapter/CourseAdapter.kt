package com.amber.studycompanion.adapter

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.amber.studycompanion.data.entity.Course
import com.amber.studycompanion.databinding.ItemCourseBinding

class CourseAdapter(
    private val onTap: (Course) -> Unit
) : ListAdapter<Course, CourseAdapter.ViewHolder>(DiffCallback()) {

    inner class ViewHolder(private val binding: ItemCourseBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(course: Course) {
            binding.tvCourseName.text = course.courseName
            binding.tvCourseCode.text = course.courseCode.ifEmpty { "No code" }
            try {
                binding.viewColorIndicator.setBackgroundColor(Color.parseColor(course.color))
            } catch (e: Exception) {
                binding.viewColorIndicator.setBackgroundColor(Color.parseColor("#4CAF50"))
            }
            binding.root.setOnClickListener { onTap(course) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCourseBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    class DiffCallback : DiffUtil.ItemCallback<Course>() {
        override fun areItemsTheSame(old: Course, new: Course) = old.courseId == new.courseId
        override fun areContentsTheSame(old: Course, new: Course) = old == new
    }
}
