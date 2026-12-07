package com.amber.studycompanion.ui.habits

import android.app.AlertDialog
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.amber.studycompanion.R
import com.amber.studycompanion.adapter.HabitAdapter
import com.amber.studycompanion.data.entity.Habit
import com.amber.studycompanion.databinding.FragmentHabitsBinding
import com.amber.studycompanion.ui.RewardDelegate
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar

class HabitsFragment : Fragment() {
    private var _binding: FragmentHabitsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HabitsViewModel by activityViewModels()
    private lateinit var adapter: HabitAdapter
    private val rewardDelegate by lazy { RewardDelegate(this) }

    private var bottles: List<WaterBottleView> = emptyList()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHabitsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = HabitAdapter(
            onToggle = { habit, isDone ->
                viewModel.toggleCompletion(habit.habitId, isDone)
                if (!isDone) {
                    Toast.makeText(requireContext(), "Habit logged! 🔥", Toast.LENGTH_SHORT).show()
                }
            },
            onEdit = { showHabitDialog(it) },
            onDelete = { deleteWithUndo(it) }
        )
        binding.rvHabits.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHabits.adapter = adapter

        viewModel.activeHabits.observe(viewLifecycleOwner) { habits ->
            adapter.submitList(habits)
            binding.tvEmpty.visibility = if (habits.isEmpty()) View.VISIBLE else View.GONE
            viewModel.loadStreaks(habits.map { it.habitId })
        }

        viewModel.todayCompletions.observe(viewLifecycleOwner) { completions ->
            adapter.setCompletedIds(completions.map { it.habitId }.toSet())
        }

        viewModel.streaks.observe(viewLifecycleOwner) { streaks ->
            adapter.setStreaks(streaks)
        }

        binding.fabAddHabit.setOnClickListener { showHabitDialog(null) }

        // Build bottles whenever the goal changes (also fires on first load)
        viewModel.waterGoal.observe(viewLifecycleOwner) { goal ->
            buildBottleViews(goal)
        }

        viewModel.waterCount.observe(viewLifecycleOwner) { count ->
            val goal = viewModel.waterGoal.value ?: HabitsViewModel.DEFAULT_WATER_GOAL
            bottles.forEachIndexed { i, bottle -> bottle.isFilled = i < count }
            binding.tvWaterAmount.text = "${count * 250} / ${goal * 250} ml"
        }

        binding.tvEditGoal.setOnClickListener { showWaterGoalDialog() }

        viewModel.rewardEvent.observe(viewLifecycleOwner) { result ->
            if (result == null) return@observe
            viewModel.consumeReward()
            rewardDelegate.handle(result)
        }
    }

    private fun buildBottleViews(goal: Int) {
        val container = binding.containerBottles
        container.removeAllViews()
        val newBottles = mutableListOf<WaterBottleView>()
        val density = resources.displayMetrics.density
        val bottleHeightPx = (80 * density).toInt()
        val marginPx = (4 * density).toInt()

        var i = 0
        while (i < goal) {
            val rowCount = minOf(4, goal - i)
            val row = android.widget.LinearLayout(requireContext()).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
                ).also { it.bottomMargin = marginPx * 2 }
            }
            repeat(rowCount) { j ->
                val bottleIndex = i + j
                val bottle = WaterBottleView(requireContext()).apply {
                    layoutParams = android.widget.LinearLayout.LayoutParams(0, bottleHeightPx, 1f).also { lp ->
                        lp.marginStart = marginPx
                        lp.marginEnd = marginPx
                    }
                    isClickable = true
                    isFocusable = true
                    contentDescription = "Glass ${bottleIndex + 1} of $goal"
                }
                row.addView(bottle)
                newBottles.add(bottle)
            }
            // Fill remaining slots with invisible spacers so all bottles share the same width
            repeat(4 - rowCount) {
                val spacer = android.view.View(requireContext()).apply {
                    layoutParams = android.widget.LinearLayout.LayoutParams(0, bottleHeightPx, 1f).also { lp ->
                        lp.marginStart = marginPx
                        lp.marginEnd = marginPx
                    }
                    visibility = android.view.View.INVISIBLE
                }
                row.addView(spacer)
            }
            container.addView(row)
            i += rowCount
        }

        bottles = newBottles

        // Wire click listeners
        bottles.forEachIndexed { index, bottle ->
            bottle.setOnClickListener {
                val currentCount = viewModel.waterCount.value ?: 0
                val willBeFilled = index >= currentCount
                viewModel.setWaterBottle(index, willBeFilled)
            }
        }

        // Apply current fill state
        val count = viewModel.waterCount.value ?: 0
        bottles.forEachIndexed { idx, bottle -> bottle.isFilled = idx < count }
        binding.tvWaterAmount.text = "${count * 250} / ${goal * 250} ml"
    }

    private fun showWaterGoalDialog() {
        val goal = viewModel.waterGoal.value ?: HabitsViewModel.DEFAULT_WATER_GOAL
        val options = (HabitsViewModel.MIN_WATER_GOAL..HabitsViewModel.MAX_WATER_GOAL)
            .map { "$it glasses (${it * 250} ml)" }.toTypedArray()
        val currentIndex = (goal - HabitsViewModel.MIN_WATER_GOAL).coerceAtLeast(0)
        android.app.AlertDialog.Builder(requireContext())
            .setTitle("Daily water goal")
            .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                viewModel.setWaterGoal(which + HabitsViewModel.MIN_WATER_GOAL)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showHabitDialog(habit: Habit?) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_edit_habit, null)
        val etName = dialogView.findViewById<EditText>(R.id.etHabitName)
        val layoutPresets = dialogView.findViewById<LinearLayout>(R.id.layoutPresets)

        if (habit != null) {
            // Editing existing habit: hide preset chips, prefill name
            layoutPresets.visibility = View.GONE
            etName.setText(habit.habitName)
        } else {
            // Adding new habit: wire up preset chips
            val presetChipIds = listOf(
                R.id.chipWakeEarly to "Wake Up Early (6am)",
                R.id.chipWorkout to "Workout",
                R.id.chipDeepFocus to "Deep Focus (2 hours)",
                R.id.chipMorningRun to "Morning Run",
                R.id.chipMeditate to "Meditate (10 min)",
                R.id.chipRead to "Read (30 min)",
                R.id.chipNoPhone to "No Phone Before Bed",
                R.id.chipSleep to "Sleep by 11pm",
                R.id.chipWalk to "Walk 10,000 Steps",
                R.id.chipJournal to "Journal",
                R.id.chipEatHealthy to "Eat Healthy",
                R.id.chipStretch to "Stretch"
            )
            presetChipIds.forEach { (chipId, presetName) ->
                dialogView.findViewById<Chip>(chipId).setOnClickListener {
                    etName.setText(presetName)
                    etName.setSelection(presetName.length)
                }
            }
        }

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(if (habit == null) "Add Habit" else "Edit Habit")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(requireContext(), "Habit name is required", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (habit == null) {
                    viewModel.insert(Habit(habitName = name))
                    Snackbar.make(binding.root, "Habit added", Snackbar.LENGTH_SHORT).show()
                } else {
                    viewModel.update(habit.copy(habitName = name))
                    Snackbar.make(binding.root, "Habit saved", Snackbar.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()

        dialog.setOnKeyListener { dlg, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                val isDirty = habit != null || etName.text.isNotBlank()
                if (isDirty) {
                    AlertDialog.Builder(requireContext())
                        .setMessage("Discard changes?")
                        .setPositiveButton("Discard") { _, _ -> dlg.dismiss() }
                        .setNegativeButton("Keep editing", null)
                        .show()
                } else {
                    dlg.dismiss()
                }
                true
            } else {
                false
            }
        }
    }

    private fun deleteWithUndo(habit: Habit) {
        viewModel.delete(habit)
        Snackbar.make(binding.root, "\"${habit.habitName}\" deleted", Snackbar.LENGTH_LONG)
            .setDuration(5000)
            .setAction("Undo") {
                viewModel.insert(habit.copy(habitId = 0L))
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
