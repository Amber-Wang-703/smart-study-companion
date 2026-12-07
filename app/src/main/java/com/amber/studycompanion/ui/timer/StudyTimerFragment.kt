package com.amber.studycompanion.ui.timer

import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.amber.studycompanion.databinding.FragmentStudyTimerBinding
import com.amber.studycompanion.ui.RewardDelegate
import com.amber.studycompanion.ui.views.PieSlice
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class StudyTimerFragment : Fragment() {
    private var _binding: FragmentStudyTimerBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StudyTimerViewModel by viewModels()
    private val rewardDelegate by lazy { RewardDelegate(this) }

    // Palette for pie chart slices
    private val sliceColors = listOf(
        Color.parseColor("#6200EE"), Color.parseColor("#03DAC6"),
        Color.parseColor("#FF6200"), Color.parseColor("#2196F3"),
        Color.parseColor("#4CAF50"), Color.parseColor("#E91E63"),
        Color.parseColor("#FF9800"), Color.parseColor("#9C27B0")
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentStudyTimerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.allCourses.observe(viewLifecycleOwner) { courses ->
            val names = if (courses.isEmpty()) listOf("No courses yet") else courses.map { it.courseName }
            binding.spinnerCourse.adapter =
                ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, names)
            binding.spinnerCourse.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    viewModel.selectedCourseIndex = pos
                }
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            }
            refreshPieChart()
        }

        viewModel.timeRemaining.observe(viewLifecycleOwner) { seconds ->
            val mins = seconds / 60
            val secs = seconds % 60
            binding.tvTimeRemaining.text = "%02d:%02d".format(mins, secs)
            val total = when (viewModel.phase.value) {
                TimerPhase.SHORT_BREAK -> viewModel.getShortBreakMinutes() * 60
                TimerPhase.LONG_BREAK -> viewModel.getLongBreakMinutes() * 60
                else -> viewModel.getWorkMinutes() * 60
            }
            binding.circularProgress.progress = if (total > 0) (seconds * 100 / total) else 0
        }

        viewModel.phase.observe(viewLifecycleOwner) { phase ->
            binding.tvPhaseLabel.text = when (phase) {
                TimerPhase.WORK -> "Focus Time"
                TimerPhase.SHORT_BREAK -> "Short Break"
                TimerPhase.LONG_BREAK -> "Long Break — You earned it!"
            }
        }

        viewModel.state.observe(viewLifecycleOwner) { state ->
            binding.btnStartPause.text = when (state) {
                TimerState.RUNNING -> "Pause"
                TimerState.DISTRACTED -> "Back to studying"
                else -> "Start"
            }
            binding.btnDistraction.visibility =
                if (state == TimerState.RUNNING) View.VISIBLE else View.GONE
        }

        viewModel.cyclesCompleted.observe(viewLifecycleOwner) { cycles ->
            binding.tvCyclesCompleted.text =
                if (cycles == 1) "1 cycle completed" else "$cycles cycles completed"
        }

        viewModel.workPhaseCompleted.observe(viewLifecycleOwner) { completed ->
            if (completed == true) showBrainDumpDialog()
        }

        viewModel.showDistractionDialog.observe(viewLifecycleOwner) { event ->
            event ?: return@observe
            viewModel.consumeDistractionDialogEvent()
            showDistractionReasonDialog()
        }

        viewModel.settingsChanged.observe(viewLifecycleOwner) {
            updateHowItWorksText()
        }

        binding.btnStartPause.setOnClickListener {
            when (viewModel.state.value) {
                TimerState.RUNNING -> viewModel.pause()
                TimerState.DISTRACTED -> viewModel.resumeFromDistraction()
                else -> viewModel.start()
            }
        }
        binding.btnReset.setOnClickListener { viewModel.reset() }
        binding.btnSkip.setOnClickListener { viewModel.skipPhase() }
        binding.tvTimeRemaining.setOnClickListener { showSettingsDialog() }
        binding.btnDistraction.setOnClickListener { viewModel.onDistractionTapped() }

        updateHowItWorksText()
        refreshPieChart()

        viewModel.rewardEvent.observe(viewLifecycleOwner) { result ->
            if (result == null) return@observe
            viewModel.consumeReward()
            rewardDelegate.handle(result)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPieChart()
    }

    private fun updateHowItWorksText() {
        val w = viewModel.getWorkMinutes()
        val s = viewModel.getShortBreakMinutes()
        val l = viewModel.getLongBreakMinutes()
        binding.tvHowItWorks.text =
            "• ${w}m focus → ${s}m break\n• Every 4 cycles → ${l}m long break\n• Stay focused, avoid distractions!"
    }

    private fun showSettingsDialog() {
        val ctx = requireContext()

        // Three columns, each with a label + NumberPicker wheel
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(32, 24, 32, 8)
        }

        fun addPickerColumn(label: String, current: Int, max: Int): NumberPicker {
            val col = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(ctx).apply {
                text = label
                textSize = 12f
                gravity = android.view.Gravity.CENTER
                setPadding(0, 0, 0, 8)
            })
            val picker = NumberPicker(ctx).apply {
                minValue = 1
                maxValue = max
                value = current
                wrapSelectorWheel = false
            }
            col.addView(picker)
            row.addView(col)
            return picker
        }

        val npWork  = addPickerColumn("Work",        viewModel.getWorkMinutes(),       120)
        val npShort = addPickerColumn("Short break", viewModel.getShortBreakMinutes(),  60)
        val npLong  = addPickerColumn("Long break",  viewModel.getLongBreakMinutes(),   60)

        AlertDialog.Builder(ctx)
            .setTitle("Set durations (minutes)")
            .setView(row)
            .setPositiveButton("Save") { _, _ ->
                viewModel.saveDurations(npWork.value, npShort.value, npLong.value)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showBrainDumpDialog() {
        val ctx = requireContext()
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 16, 48, 0)
        }

        layout.addView(TextView(ctx).apply {
            text = "What did you work on?"
            textSize = 14f
            setPadding(0, 0, 0, 8)
        })

        val etBrainDump = EditText(ctx).apply {
            hint = "Key ideas, questions, insights…"
            inputType = android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            maxLines = 6
        }
        layout.addView(etBrainDump)

        layout.addView(TextView(ctx).apply {
            text = "Session tags"
            textSize = 14f
            setPadding(0, 20, 0, 8)
        })

        val chipGroup = ChipGroup(ctx).apply {
            isSingleSelection = false
        }
        val selectedTags = mutableSetOf<String>()

        StudyTimerViewModel.BRAIN_DUMP_TAGS.forEach { tag ->
            val chip = Chip(ctx).apply {
                text = tag
                isCheckable = true
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selectedTags.add(tag) else selectedTags.remove(tag)
                }
            }
            chipGroup.addView(chip)
        }
        layout.addView(chipGroup)

        // Energy rating
        layout.addView(TextView(ctx).apply {
            text = "Energy level (1–5)"
            textSize = 14f
            setPadding(0, 20, 0, 4)
        })
        val ratingBar = RatingBar(ctx, null, android.R.attr.ratingBarStyleSmall).apply {
            numStars = 5
            rating = (viewModel.energyRating.value ?: 3).toFloat()
            stepSize = 1f
            setOnRatingBarChangeListener { _, r, _ -> viewModel.setEnergyRating(r.toInt().coerceAtLeast(1)) }
        }
        layout.addView(ratingBar)

        AlertDialog.Builder(ctx)
            .setTitle("Work Session Complete!")
            .setView(layout)
            .setCancelable(false)
            .setPositiveButton("Save & Continue") { _, _ ->
                viewModel.saveSession(
                    brainDump = etBrainDump.text.toString().trim(),
                    tags = selectedTags.joinToString(",")
                )
                refreshPieChart()
            }
            .setNegativeButton("Skip") { _, _ ->
                viewModel.saveSession(brainDump = "", tags = "")
                refreshPieChart()
            }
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
                    viewModel.logDistractionReason(selected)
                }
            }
            // Dismissing without a selection keeps the timer paused (state = DISTRACTED).
            // The user can tap "Back to studying" to resume without logging a reason.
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
                viewModel.logDistractionReason(reason)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun refreshPieChart() {
        val courses = viewModel.allCourses.value ?: return
        if (courses.isEmpty()) {
            _binding?.pieChart?.setData(emptyList())
            return
        }
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val db = com.amber.studycompanion.data.database.AppDatabase.getDatabase(requireContext())
            val minutesPerCourse = db.studySessionDao().getMinutesPerCourse()
            if (minutesPerCourse.isEmpty()) {
                withContext(Dispatchers.Main) { _binding?.pieChart?.setData(emptyList()) }
                return@launch
            }
            val slices = minutesPerCourse.mapIndexedNotNull { i, row ->
                val course = courses.find { it.courseId == row.course_id } ?: return@mapIndexedNotNull null
                if (row.totalMinutes == 0) return@mapIndexedNotNull null
                PieSlice(
                    label = course.courseName,
                    value = row.totalMinutes.toFloat(),
                    color = sliceColors[i % sliceColors.size]
                )
            }
            withContext(Dispatchers.Main) {
                _binding?.pieChart?.setData(slices)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
