package com.amber.studycompanion.ui.courses

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Filter
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.amber.studycompanion.R
import com.amber.studycompanion.adapter.CourseAdapter
import com.amber.studycompanion.data.entity.Course
import com.amber.studycompanion.databinding.FragmentCoursesBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView

class CoursesFragment : Fragment() {
    private var _binding: FragmentCoursesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CoursesViewModel by viewModels()
    private lateinit var adapter: CourseAdapter

    // Held so the single observer (registered in onViewCreated) can reach the open dialog's fields
    private var dialogEtName: EditText? = null
    private var dialogEtProfessor: EditText? = null

    // Populated once when the assets JSON is first loaded; reused for every dialog open
    private var courseEntriesCache: List<CourseEntry> = emptyList()

    companion object {
        val ALL_COURSE_COLORS = listOf(
            "#F44336", "#E91E63", "#9C27B0", "#673AB7",
            "#3F51B5", "#2196F3", "#00BCD4", "#009688",
            "#4CAF50", "#FF9800", "#FF5722", "#795548"
        )
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCoursesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = CourseAdapter(onTap = { showCourseDetailDialog(it) })
        binding.rvCourses.layoutManager = LinearLayoutManager(requireContext())
        binding.rvCourses.adapter = adapter

        viewModel.allCourses.observe(viewLifecycleOwner) { courses ->
            adapter.submitList(courses)
            binding.tvEmpty.visibility = if (courses.isEmpty()) View.VISIBLE else View.GONE
        }

        binding.fabAddCourse.setOnClickListener { showCourseDialog(null) }

        // Pre-warm the course directory so the adapter is ready before the dialog opens
        viewModel.loadCourseEntries()
        viewModel.courseEntries.observe(viewLifecycleOwner) { entries ->
            courseEntriesCache = entries
        }

        // Single observer for the lifetime of the fragment view — avoids accumulation bug.
        // Fires as a fallback when the user types a code manually without using the dropdown.
        viewModel.autofillResult.observe(viewLifecycleOwner) { info ->
            info ?: return@observe
            dialogEtName?.takeIf { it.text.isNullOrBlank() }?.setText(info.name)
            dialogEtProfessor?.takeIf { it.text.isNullOrBlank() }?.setText(info.professor)
            viewModel.autofillResult.value = null
        }
    }

    private fun showCourseDetailDialog(course: Course) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_course_detail, null)

        try {
            dialogView.findViewById<View>(R.id.viewDetailColorBar)
                .setBackgroundColor(Color.parseColor(course.color))
        } catch (e: Exception) {
            dialogView.findViewById<View>(R.id.viewDetailColorBar)
                .setBackgroundColor(Color.parseColor("#4CAF50"))
        }

        dialogView.findViewById<TextView>(R.id.tvDetailCourseName).text = course.courseName
        dialogView.findViewById<TextView>(R.id.tvDetailCourseCode).text =
            course.courseCode.ifEmpty { "No course code" }
        dialogView.findViewById<TextView>(R.id.tvDetailProfessor).text =
            course.professor.ifEmpty { "—" }
        dialogView.findViewById<TextView>(R.id.tvDetailWeeklyGoal).text =
            if (course.weeklyGoalMinutes > 0) {
                val hrs = course.weeklyGoalMinutes / 60
                val mins = course.weeklyGoalMinutes % 60
                val label = when {
                    hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
                    hrs > 0 -> "${hrs}h"
                    else -> "${mins}m"
                }
                "${course.weeklyGoalMinutes} min/week ($label)"
            } else {
                "No goal set"
            }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogView)
            .show()

        dialogView.findViewById<View>(R.id.btnDetailEdit).setOnClickListener {
            dialog.dismiss()
            showCourseDialog(course)
        }
        dialogView.findViewById<View>(R.id.btnDetailDelete).setOnClickListener {
            dialog.dismiss()
            confirmDelete(course)
        }
    }

    private fun showCourseDialog(course: Course?) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_edit_course, null)
        val etName           = dialogView.findViewById<EditText>(R.id.etCourseName)
        val actvCode         = dialogView.findViewById<MaterialAutoCompleteTextView>(R.id.etCourseCode)
        val etProfessor      = dialogView.findViewById<EditText>(R.id.etProfessor)
        val etWeeklyGoal     = dialogView.findViewById<EditText>(R.id.etWeeklyGoal)
        val layoutSwatches   = dialogView.findViewById<LinearLayout>(R.id.layoutColorSwatches)

        course?.let {
            etName.setText(it.courseName)
            actvCode.setText(it.courseCode)
            etProfessor.setText(it.professor)
            if (it.weeklyGoalMinutes > 0) etWeeklyGoal.setText(it.weeklyGoalMinutes.toString())
        }

        // Colors taken by other courses (not the one being edited)
        val usedColors = viewModel.allCourses.value
            .orEmpty()
            .filter { it.courseId != (course?.courseId ?: -1L) }
            .map { it.color }
            .toSet()

        // Pre-select: current color (edit) or first available color (add)
        val initialColor = course?.color
            ?: ALL_COURSE_COLORS.firstOrNull { it !in usedColors }
            ?: ALL_COURSE_COLORS.first()

        // Array wrapper so the lambda can mutate the selection
        val selectedColor = arrayOf(initialColor)
        buildColorSwatches(layoutSwatches, usedColors, initialColor) { picked ->
            selectedColor[0] = picked
        }

        // Point the fragment-level observer at this dialog's fields (fallback for manual entry)
        dialogEtName = etName
        dialogEtProfessor = etProfessor

        // Wire up the autocomplete adapter
        Log.d("CourseAC", "showCourseDialog: courseEntriesCache has ${courseEntriesCache.size} entries")
        val adapter = CourseAutocompleteAdapter(requireContext(), courseEntriesCache)
        actvCode.setAdapter(adapter)
        actvCode.threshold = 1
        Log.d("CourseAC", "showCourseDialog: adapter set, threshold=${actvCode.threshold}, adapterCount=${actvCode.adapter?.count}")

        // When the user taps a suggestion: code goes into the field via convertResultToString,
        // name and professor are filled here
        actvCode.setOnItemClickListener { _, _, position, _ ->
            val entry = adapter.getItem(position) ?: return@setOnItemClickListener
            etName.setText(entry.name)
            etProfessor.setText(entry.professor)
        }

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(if (course == null) "Add Course" else "Edit Course")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(requireContext(), "Course name is required", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val code = actvCode.text.toString().trim()
                val professor = etProfessor.text.toString().trim()
                val weeklyGoal = etWeeklyGoal.text.toString().toIntOrNull() ?: 0
                if (course == null) {
                    viewModel.insert(Course(courseName = name, courseCode = code,
                        color = selectedColor[0], professor = professor,
                        weeklyGoalMinutes = weeklyGoal))
                    Snackbar.make(binding.root, "\"$name\" added", Snackbar.LENGTH_SHORT).show()
                } else {
                    viewModel.update(course.copy(courseName = name, courseCode = code,
                        color = selectedColor[0], professor = professor,
                        weeklyGoalMinutes = weeklyGoal))
                    Snackbar.make(binding.root, "Course saved", Snackbar.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .setOnDismissListener {
                dialogEtName = null
                dialogEtProfessor = null
            }
            .show()

        dialog.setOnKeyListener { dlg, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                val isDirty = course != null || etName.text.isNotBlank()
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

    private fun buildColorSwatches(
        container: LinearLayout,
        usedColors: Set<String>,
        initialColor: String,
        onColorSelected: (String) -> Unit
    ) {
        val density  = resources.displayMetrics.density
        val sizePx   = (38 * density).toInt()
        val gapPx    = (8 * density).toInt()
        val strokePx = (3 * density).toInt()

        // Keep drawable refs so we can swap the selection ring without rebuilding
        val drawables = mutableMapOf<String, GradientDrawable>()

        fun applySelection(hex: String) {
            drawables.forEach { (h, d) -> d.setStroke(if (h == hex) strokePx else 0, Color.WHITE) }
            onColorSelected(hex)
        }

        // If every palette color is already taken, lift the restriction so the user isn't stuck
        val effective = if (usedColors.containsAll(ALL_COURSE_COLORS)) emptySet() else usedColors

        ALL_COURSE_COLORS.chunked(4).forEach { rowColors ->
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).also { it.bottomMargin = gapPx }
            }
            rowColors.forEach { hex ->
                val taken = hex in effective
                val drawable = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(hex))
                    if (hex == initialColor) setStroke(strokePx, Color.WHITE)
                }
                drawables[hex] = drawable
                val swatch = View(requireContext()).apply {
                    background = drawable
                    alpha = if (taken) 0.3f else 1f
                    isClickable = !taken
                    isFocusable = !taken
                    layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).also { lp ->
                        lp.marginEnd = gapPx
                    }
                    if (!taken) setOnClickListener { applySelection(hex) }
                }
                row.addView(swatch)
            }
            container.addView(row)
        }
    }

    private fun confirmDelete(course: Course) {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete Course")
            .setMessage("Delete \"${course.courseName}\"?\n\nAll associated assignments will also be deleted.")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.delete(course)
                Snackbar.make(binding.root, "\"${course.courseName}\" deleted", Snackbar.LENGTH_LONG)
                    .setDuration(5000)
                    .setAction("Undo") {
                        viewModel.insert(course.copy(courseId = 0L))
                    }
                    .show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

private class CourseAutocompleteAdapter(
    context: Context,
    entries: List<CourseEntry>,
) : ArrayAdapter<CourseEntry>(context, R.layout.item_course_suggestion) {

    private val allEntries: List<CourseEntry> = entries.toList()

    init { addAll(entries) }

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: LayoutInflater.from(context)
            .inflate(R.layout.item_course_suggestion, parent, false)
        val entry = getItem(position) ?: return view
        view.findViewById<TextView>(R.id.tvSuggestionCode).text = entry.code
        view.findViewById<TextView>(R.id.tvSuggestionName).text = buildString {
            append(entry.name)
            if (entry.professor.isNotBlank()) append("  ·  ${entry.professor}")
        }
        return view
    }

    override fun getFilter(): Filter = courseFilter

    private val courseFilter = object : Filter() {

        override fun performFiltering(constraint: CharSequence?): FilterResults {
            Log.d("CourseAC", "performFiltering: constraint='$constraint', allEntries=${allEntries.size}")
            val results = FilterResults()
            if (constraint.isNullOrBlank()) {
                results.values = allEntries
                results.count = allEntries.size
            } else {
                val normalized = constraint.toString().trim()
                    .replace(Regex("([A-Za-z]+)(\\d+)"), "$1 $2")
                    .uppercase()
                Log.d("CourseAC", "performFiltering: normalized='$normalized'")
                val filtered = allEntries.filter { entry ->
                    entry.code.startsWith(normalized) ||
                    entry.name.contains(constraint, ignoreCase = true)
                }.take(50)
                Log.d("CourseAC", "performFiltering: ${filtered.size} matches (first=${filtered.firstOrNull()?.code})")
                results.values = filtered
                results.count = filtered.size
            }
            return results
        }

        @Suppress("UNCHECKED_CAST")
        override fun publishResults(constraint: CharSequence?, results: FilterResults) {
            Log.d("CourseAC", "publishResults: count=${results.count}")
            clear()
            addAll(results.values as List<CourseEntry>)
            if (results.count > 0) notifyDataSetChanged() else notifyDataSetInvalidated()
        }

        // Controls what text goes into the AutoCompleteTextView after selection —
        // just the code, not the full display string
        override fun convertResultToString(resultValue: Any?) =
            (resultValue as? CourseEntry)?.code ?: ""
    }
}
