package com.amber.studycompanion.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.amber.studycompanion.data.entity.Habit
import com.amber.studycompanion.databinding.ItemHabitBinding

class HabitAdapter(
    private val onToggle: (Habit, Boolean) -> Unit,
    private val onEdit: (Habit) -> Unit,
    private val onDelete: (Habit) -> Unit
) : ListAdapter<Habit, HabitAdapter.ViewHolder>(DiffCallback()) {

    private var completedIds: Set<Long> = emptySet()
    private var streaks: Map<Long, Int> = emptyMap()

    fun setCompletedIds(ids: Set<Long>) {
        completedIds = ids
        notifyDataSetChanged()
    }

    fun setStreaks(s: Map<Long, Int>) {
        streaks = s
        notifyDataSetChanged()
    }

    inner class ViewHolder(private val binding: ItemHabitBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(habit: Habit) {
            binding.tvHabitName.text = habit.habitName
            val streak = streaks[habit.habitId] ?: 0
            binding.tvStreak.text = "🔥 $streak day streak"
            val isDone = habit.habitId in completedIds
            binding.cbHabit.setOnCheckedChangeListener(null)
            binding.cbHabit.isChecked = isDone
            binding.cbHabit.setOnCheckedChangeListener { _, _ -> onToggle(habit, isDone) }
            binding.btnEdit.setOnClickListener { onEdit(habit) }
            binding.btnDelete.setOnClickListener { onDelete(habit) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemHabitBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    class DiffCallback : DiffUtil.ItemCallback<Habit>() {
        override fun areItemsTheSame(old: Habit, new: Habit) = old.habitId == new.habitId
        override fun areContentsTheSame(old: Habit, new: Habit) = old == new
    }
}
