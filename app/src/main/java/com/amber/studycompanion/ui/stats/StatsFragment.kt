package com.amber.studycompanion.ui.stats

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.amber.studycompanion.databinding.FragmentStatsBinding
import com.amber.studycompanion.ui.views.ChartPoint
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class StatsFragment : Fragment() {
    private var _binding: FragmentStatsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: StatsViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentStatsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        viewModel.statsData.observe(viewLifecycleOwner) { stats ->
            // --- Existing cards ---
            binding.tvTotalCourses.text = stats.totalCourses.toString()
            binding.tvTotalAssignments.text = "${stats.totalAssignments} total"
            binding.tvCompleted.text = stats.completedAssignments.toString()
            binding.tvPending.text = stats.pendingAssignments.toString()
            binding.progressAssignments.progress = stats.completionPercentage.toInt()
            binding.tvCompletionPct.text = "${stats.completionPercentage.toInt()}%"
            binding.progressHabits.progress = stats.weeklyHabitRate.toInt()
            binding.tvHabitRate.text = "${stats.weeklyHabitRate.toInt()}%"
            binding.tvFocusScore.text =
                if (stats.averageFocusScore != null) "${stats.averageFocusScore.toInt()}" else "—"
            val h = stats.totalStudyHoursThisWeek
            binding.tvStudyHours.text = if (h < 1f) "${(h * 60).toInt()}m" else "%.1fh".format(h)

            // Study debt
            binding.layoutDebt.removeAllViews()
            if (stats.studyDebts.isEmpty()) {
                binding.tvDebtEmpty.visibility = View.VISIBLE
                binding.layoutDebt.addView(binding.tvDebtEmpty)
            } else {
                binding.tvDebtEmpty.visibility = View.GONE
                stats.studyDebts.forEach { binding.layoutDebt.addView(buildDebtRow(it)) }
            }

            // --- NEW: Focus Score Line Chart ---
            if (stats.focusTrend.isNotEmpty()) {
                val fmt = DateTimeFormatter.ofPattern("MM/dd")
                val points = stats.focusTrend.map { day ->
                    val label = try {
                        LocalDate.parse(day.date).format(fmt)
                    } catch (e: Exception) { day.date.takeLast(5) }
                    ChartPoint(label, day.avgFocus)
                }
                binding.lineChart.setData(points)
                binding.cardFocusTrend.visibility = View.VISIBLE
            } else {
                binding.cardFocusTrend.visibility = View.VISIBLE  // show with empty state
                binding.lineChart.setData(emptyList())
            }

            // --- NEW: Habit Heatmap ---
            binding.heatmapView.setData(stats.habitHeatmap, stats.activeHabitCount)

            // --- NEW: Weekly Report card ---
            populateWeeklyReport(stats.weeklyReport)
        }

        binding.btnShareReport.setOnClickListener {
            shareWeeklyReport()
        }
    }

    private fun populateWeeklyReport(report: WeeklyReport) {
        binding.tvReportWeek.text = "Week of ${report.weekLabel}"
        binding.tvReportHours.text = "%.1fh studied".format(report.totalHours)
        binding.tvReportAssignments.text = "${report.completedAssignments} assignments completed"
        binding.tvReportHabits.text = "${report.habitRate.toInt()}% habit completion"
        binding.tvReportFocus.text = if (report.avgFocusScore != null)
            "Avg focus: ${report.avgFocusScore.toInt()}/100" else "No focus data yet"
        binding.tvReportTopCourse.text = if (report.topCourseName != null)
            "Top course: ${report.topCourseName}" else "No sessions this week"
    }

    private fun shareWeeklyReport() {
        val cardView = binding.cardWeeklyReport
        // Measure & layout if not already done
        cardView.measure(
            View.MeasureSpec.makeMeasureSpec(cardView.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val bitmap = Bitmap.createBitmap(cardView.width.coerceAtLeast(800), cardView.measuredHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        cardView.draw(canvas)

        try {
            val cacheDir = File(requireContext().cacheDir, "shared")
            cacheDir.mkdirs()
            val file = File(cacheDir, "weekly_report.png")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
            val uri = FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().packageName}.provider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "My weekly study report from Study Companion!")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Share Weekly Report"))
        } catch (e: Exception) {
            android.widget.Toast.makeText(requireContext(), "Could not share: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun buildDebtRow(debt: StudyDebt): View {
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, 12)
        }
        val header = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val nameView = TextView(ctx).apply {
            text = debt.courseName
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val statusView = TextView(ctx).apply {
            text = if (debt.onTrack) "✓ On track" else "-${debt.debtMinutes}m behind"
            textSize = 13f
            setTextColor(
                if (debt.onTrack) android.graphics.Color.parseColor("#4CAF50")
                else android.graphics.Color.parseColor("#F44336")
            )
            gravity = Gravity.END
        }
        header.addView(nameView)
        header.addView(statusView)
        val progress = android.widget.ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = debt.goalMinutes
            progress = debt.actualMinutes.coerceAtMost(debt.goalMinutes)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 12).also { it.topMargin = 4 }
        }
        val subText = TextView(ctx).apply {
            text = "${debt.actualMinutes}m / ${debt.goalMinutes}m this week"
            textSize = 11f
            setTextColor(android.graphics.Color.GRAY)
        }
        container.addView(header)
        container.addView(progress)
        container.addView(subText)
        return container
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadStats()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
