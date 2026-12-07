package com.amber.studycompanion.ui.home

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.amber.studycompanion.R
import com.amber.studycompanion.adapter.AssignmentAdapter
import com.amber.studycompanion.databinding.FragmentHomeBinding
import com.amber.studycompanion.ui.assignments.AssignmentsViewModel
import com.amber.studycompanion.ui.habits.HabitsViewModel
import com.amber.studycompanion.ui.timer.StudyTimerViewModel
import com.amber.studycompanion.ui.timer.TimerPhase
import com.amber.studycompanion.ui.timer.TimerState
import java.text.SimpleDateFormat
import java.util.*

class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels()
    private val timerViewModel: StudyTimerViewModel by activityViewModels()
    private val habitsViewModel: HabitsViewModel by activityViewModels()
    private val assignmentsViewModel: AssignmentsViewModel by activityViewModels()
    private lateinit var adapter: AssignmentAdapter
    private var backPressedOnce = false

    private val energyViews: List<TextView> by lazy {
        listOf(binding.energy1, binding.energy2, binding.energy3, binding.energy4, binding.energy5)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (backPressedOnce) {
                    requireActivity().finish()
                } else {
                    backPressedOnce = true
                    Toast.makeText(requireContext(), "Press back again to exit", Toast.LENGTH_SHORT).show()
                    view.postDelayed({ backPressedOnce = false }, 2000)
                }
            }
        })

        binding.tvDate.text = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())

        adapter = AssignmentAdapter(
            onToggleComplete = { viewModel.toggleComplete(it) },
            onEdit = {},
            onDelete = {}
        )
        binding.rvUpcoming.layoutManager = LinearLayoutManager(requireContext())
        binding.rvUpcoming.adapter = adapter

        viewModel.upcomingAssignments.observe(viewLifecycleOwner) { assignments ->
            adapter.submitList(assignments)
            binding.tvNoUpcoming.visibility = if (assignments.isEmpty()) View.VISIBLE else View.GONE
        }

        viewModel.allCourses.observe(viewLifecycleOwner) { courses ->
            adapter.setCourses(courses)
            binding.tvCourseCount.text = "${courses.size} courses"
        }

        viewModel.pendingAssignments.observe(viewLifecycleOwner) { pending ->
            binding.tvPendingCount.text = "${pending.size} pending"
        }

        binding.btnGoToCourses.setOnClickListener {
            requireActivity().findViewById<com.google.android.material.bottomnavigation.BottomNavigationView>(R.id.bottom_nav_view)
                .selectedItemId = R.id.navigation_courses
        }
        binding.btnGoToAssignments.setOnClickListener {
            requireActivity().findViewById<com.google.android.material.bottomnavigation.BottomNavigationView>(R.id.bottom_nav_view)
                .selectedItemId = R.id.navigation_assignments
        }
        binding.btnGoToStats.setOnClickListener {
            findNavController().navigate(R.id.navigation_stats)
        }
        binding.btnGoToSettings.setOnClickListener {
            findNavController().navigate(R.id.navigation_settings)
        }

        // Review Today card
        viewModel.dueReviewCount.observe(viewLifecycleOwner) { count ->
            binding.tvReviewDueCount.text = when (count) {
                0 -> "No reviews due"
                1 -> "1 review due"
                else -> "$count reviews due"
            }
        }
        binding.btnGoToReview.setOnClickListener {
            findNavController().navigate(R.id.navigation_review)
        }

        setupTimer()
    }

    private fun setupTimer() {
        // Course spinner
        timerViewModel.allCourses.observe(viewLifecycleOwner) { courses ->
            val names = mutableListOf("No specific course") + courses.map { it.courseName }
            binding.spinnerTimerCourse.adapter = ArrayAdapter(
                requireContext(), android.R.layout.simple_spinner_dropdown_item, names
            )
        }
        binding.spinnerTimerCourse.setSelection(
            if (timerViewModel.selectedCourseIndex < 0) 0 else timerViewModel.selectedCourseIndex + 1
        )

        // Energy rating
        energyViews.forEachIndexed { i, tv ->
            tv.setOnClickListener { timerViewModel.setEnergyRating(i + 1) }
        }
        timerViewModel.energyRating.observe(viewLifecycleOwner) { rating ->
            energyViews.forEachIndexed { i, tv ->
                tv.alpha = if (i < rating) 1f else 0.3f
            }
        }

        // Countdown display + ring progress
        timerViewModel.timeRemaining.observe(viewLifecycleOwner) { seconds ->
            val m = seconds / 60
            val s = seconds % 60
            binding.tvTimerTime.text = String.format("%02d:%02d", m, s)
            val total = phaseTotalSeconds().toFloat()
            binding.timerCircleView.setProgress(seconds.toFloat(), total)
            if (seconds == 0) binding.timerCircleView.flashComplete()
        }

        timerViewModel.phase.observe(viewLifecycleOwner) { phase ->
            phase ?: return@observe
            binding.tvTimerPhase.text = when (phase) {
                TimerPhase.WORK -> "Work Session"
                TimerPhase.SHORT_BREAK -> "Short Break"
                TimerPhase.LONG_BREAK -> "Long Break"
            }
            binding.timerCircleView.setPhase(phase)
        }

        timerViewModel.cyclesCompleted.observe(viewLifecycleOwner) { cycles ->
            binding.tvTimerCycles.text = "Cycles: $cycles"
        }

        timerViewModel.state.observe(viewLifecycleOwner) { state ->
            binding.btnTimerStartPause.text = when (state) {
                TimerState.RUNNING -> "Pause"
                TimerState.DISTRACTED -> "Back to studying"
                else -> "Start"
            }
            binding.btnDistracted.visibility = if (state == TimerState.RUNNING) View.VISIBLE else View.GONE
            binding.timerCircleView.setTimerState(state)
        }

        timerViewModel.showDistractionDialog.observe(viewLifecycleOwner) { event ->
            event ?: return@observe
            timerViewModel.consumeDistractionDialogEvent()
            showDistractionReasonDialog()
        }

        timerViewModel.distractionCount.observe(viewLifecycleOwner) { count ->
            binding.btnDistracted.text = "😵 $count"
        }

        // Brain dump dialog when work phase ends
        timerViewModel.workPhaseCompleted.observe(viewLifecycleOwner) { completed ->
            if (completed) showBrainDumpDialog()
        }

        binding.btnTimerStartPause.setOnClickListener {
            timerViewModel.selectedCourseIndex = binding.spinnerTimerCourse.selectedItemPosition - 1
            when (timerViewModel.state.value) {
                TimerState.RUNNING -> timerViewModel.pause()
                TimerState.DISTRACTED -> timerViewModel.resumeFromDistraction()
                else -> timerViewModel.start()
            }
        }
        binding.btnTimerReset.setOnClickListener { timerViewModel.reset() }
        binding.btnDistracted.setOnClickListener { timerViewModel.onDistractionTapped() }
        binding.tvTimerTime.setOnClickListener { showTimerSettingsDialog() }
    }

    private fun showTimerSettingsDialog() {
        val ctx = requireContext()
        val row = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            setPadding(32, 24, 32, 8)
        }

        fun addPickerColumn(label: String, current: Int, max: Int): android.widget.NumberPicker {
            val col = android.widget.LinearLayout(ctx).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER_HORIZONTAL
                layoutParams = android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(ctx).apply {
                text = label
                textSize = 12f
                gravity = android.view.Gravity.CENTER
                setPadding(0, 0, 0, 8)
            })
            val picker = android.widget.NumberPicker(ctx).apply {
                minValue = 1
                maxValue = max
                value = current
                wrapSelectorWheel = false
            }
            col.addView(picker)
            row.addView(col)
            return picker
        }

        val npWork  = addPickerColumn("Work",        timerViewModel.getWorkMinutes(),       120)
        val npShort = addPickerColumn("Short break", timerViewModel.getShortBreakMinutes(),  60)
        val npLong  = addPickerColumn("Long break",  timerViewModel.getLongBreakMinutes(),   60)

        AlertDialog.Builder(ctx)
            .setTitle("Set durations (minutes)")
            .setView(row)
            .setPositiveButton("Save") { _, _ ->
                timerViewModel.saveDurations(npWork.value, npShort.value, npLong.value)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showDistractionReasonDialog() {
        val ctx = requireContext()
        val reasons = StudyTimerViewModel.DISTRACTION_REASONS.toTypedArray()
        AlertDialog.Builder(ctx)
            .setTitle("Why are you distracted?")
            .setItems(reasons) { _, which ->
                val selected = reasons[which]
                if (selected == "Other") {
                    showOtherReasonDialog()
                } else {
                    timerViewModel.logDistractionReason(selected)
                }
            }
            .show()
    }

    private fun showOtherReasonDialog() {
        val ctx = requireContext()
        val etReason = EditText(ctx).apply {
            hint = "What's distracting you?"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setPadding(64, 32, 64, 0)
        }
        AlertDialog.Builder(ctx)
            .setTitle("Other distraction")
            .setView(etReason)
            .setPositiveButton("Log") { _, _ ->
                val reason = etReason.text.toString().trim().ifBlank { "Other" }
                timerViewModel.logDistractionReason(reason)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showBrainDumpDialog() {
        val input = EditText(requireContext()).apply {
            hint = "What did you actually get done? (optional)"
            setPadding(48, 24, 48, 24)
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Session complete! 🎉")
            .setMessage("Quick note before your break:")
            .setView(input)
            .setPositiveButton("Save & break") { _, _ ->
                timerViewModel.saveSession(input.text.toString().trim(), tags = "")
            }
            .setNegativeButton("Skip") { _, _ ->
                timerViewModel.saveSession("", tags = "")
            }
            .setCancelable(false)
            .show()
    }

    /** Total seconds for the current phase (used to calculate ring sweep). */
    private fun phaseTotalSeconds(): Int = when (timerViewModel.phase.value) {
        TimerPhase.WORK        -> timerViewModel.getWorkMinutes() * 60
        TimerPhase.SHORT_BREAK -> timerViewModel.getShortBreakMinutes() * 60
        TimerPhase.LONG_BREAK  -> timerViewModel.getLongBreakMinutes() * 60
        null                   -> timerViewModel.getWorkMinutes() * 60
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
