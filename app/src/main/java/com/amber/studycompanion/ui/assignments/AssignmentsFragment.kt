package com.amber.studycompanion.ui.assignments

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.amber.studycompanion.R
import com.amber.studycompanion.adapter.AssignmentAdapter
import com.amber.studycompanion.data.entity.Assignment
import com.amber.studycompanion.data.entity.AssignmentType
import com.amber.studycompanion.data.entity.Course
import com.amber.studycompanion.data.entity.SubTask
import com.amber.studycompanion.databinding.FragmentAssignmentsBinding
import com.amber.studycompanion.ui.RewardDelegate
import com.google.android.material.snackbar.Snackbar
import java.text.SimpleDateFormat
import java.util.*

class AssignmentsFragment : Fragment() {
    private var _binding: FragmentAssignmentsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AssignmentsViewModel by activityViewModels()
    private lateinit var adapter: AssignmentAdapter
    private var courseList: List<Course> = emptyList()
    private val rewardDelegate by lazy { RewardDelegate(this) }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAssignmentsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = AssignmentAdapter(
            onToggleComplete = { assignment ->
                if (!assignment.isCompleted) {
                    Snackbar.make(binding.root, "Assignment completed ✓", Snackbar.LENGTH_SHORT).show()
                }
                viewModel.toggleComplete(assignment)
            },
            onEdit = { showAssignmentDialog(it) },
            onDelete = { deleteWithUndo(it) }
        )
        binding.rvAssignments.layoutManager = LinearLayoutManager(requireContext())
        binding.rvAssignments.adapter = adapter

        viewModel.allCourses.observe(viewLifecycleOwner) { courses ->
            courseList = courses
            adapter.setCourses(courses)
        }

        viewModel.filteredAssignments.observe(viewLifecycleOwner) { assignments ->
            adapter.submitList(assignments)
            binding.tvEmpty.visibility = if (assignments.isEmpty()) View.VISIBLE else View.GONE
            viewModel.loadSubTaskCounts()
        }

        viewModel.subTaskCounts.observe(viewLifecycleOwner) { counts ->
            adapter.setSubTaskCounts(counts)
        }

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            val filter = when (checkedIds.firstOrNull()) {
                R.id.chipPending -> AssignmentFilter.PENDING
                R.id.chipCompleted -> AssignmentFilter.COMPLETED
                else -> AssignmentFilter.ALL
            }
            viewModel.setFilter(filter)
        }

        binding.chipSortPriority.setOnCheckedChangeListener { _, checked ->
            viewModel.setSort(if (checked) AssignmentSort.PRIORITY else AssignmentSort.DEADLINE)
        }

        binding.fabAddAssignment.setOnClickListener { showAssignmentDialog(null) }

        viewModel.loadSubTaskCounts()

        viewModel.rewardEvent.observe(viewLifecycleOwner) { result ->
            if (result == null) return@observe
            viewModel.consumeReward()
            rewardDelegate.handle(result)
        }
    }

    private fun showAssignmentDialog(assignment: Assignment?) {
        if (courseList.isEmpty()) {
            Toast.makeText(requireContext(), "Please add a course first", Toast.LENGTH_SHORT).show()
            return
        }

        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_add_edit_assignment, null)

        val etTitle = dialogView.findViewById<EditText>(R.id.etTitle)
        val etDesc = dialogView.findViewById<EditText>(R.id.etDescription)
        val etGrade = dialogView.findViewById<EditText>(R.id.etGrade)
        val etEst = dialogView.findViewById<EditText>(R.id.etEstimatedMinutes)
        val etActual = dialogView.findViewById<EditText>(R.id.etActualMinutes)
        val spinnerCourse = dialogView.findViewById<Spinner>(R.id.spinnerCourse)
        val spinnerType = dialogView.findViewById<Spinner>(R.id.spinnerType)
        val btnDate = dialogView.findViewById<Button>(R.id.btnPickDate)
        val layoutSubTasks = dialogView.findViewById<LinearLayout>(R.id.layoutSubTasks)
        val etNewSubTask = dialogView.findViewById<EditText>(R.id.etNewSubTask)
        val btnAddSubTask = dialogView.findViewById<Button>(R.id.btnAddSubTask)

        val courseNames = courseList.map { it.courseName }
        spinnerCourse.adapter =
            ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, courseNames)

        spinnerType.adapter =
            ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, AssignmentType.displayNames())

        val cal = Calendar.getInstance()
        var selectedDeadline = System.currentTimeMillis() + 86400000L
        val fmt = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

        // Track sub-tasks added in this dialog session
        val pendingSubTasks = mutableListOf<SubTask>()
        val deletedSubTaskIds = mutableListOf<Long>()

        assignment?.let {
            etTitle.setText(it.title)
            etDesc.setText(it.description)
            it.grade?.let { g -> etGrade.setText(g.toInt().toString()) }
            if (it.estimatedMinutes > 0) etEst.setText(it.estimatedMinutes.toString())
            if (it.actualMinutes > 0) etActual.setText(it.actualMinutes.toString())
            selectedDeadline = it.deadline
            cal.timeInMillis = it.deadline
            btnDate.text = fmt.format(Date(it.deadline))
            val idx = courseList.indexOfFirst { c -> c.courseId == it.courseId }
            if (idx >= 0) spinnerCourse.setSelection(idx)
            val typeIdx = AssignmentType.entries.indexOfFirst { t -> t.name == it.assignmentType }
            if (typeIdx >= 0) spinnerType.setSelection(typeIdx)

            // Load existing sub-tasks
            viewModel.getSubTasksForAssignment(it.assignmentId)
                .observe(viewLifecycleOwner) { subTasks ->
                    // Only repopulate if the dialog is still showing
                    if (layoutSubTasks.parent != null) {
                        layoutSubTasks.removeAllViews()
                        subTasks.forEach { st ->
                            addSubTaskRow(layoutSubTasks, st, deletedSubTaskIds, isExisting = true)
                        }
                    }
                }
        } ?: run {
            btnDate.text = fmt.format(Date(selectedDeadline))
        }

        btnDate.setOnClickListener {
            DatePickerDialog(requireContext(), { _, y, m, d ->
                cal.set(y, m, d, 23, 59)
                selectedDeadline = cal.timeInMillis
                btnDate.text = fmt.format(Date(selectedDeadline))
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }

        btnAddSubTask.setOnClickListener {
            val text = etNewSubTask.text.toString().trim()
            if (text.isEmpty()) return@setOnClickListener
            val st = SubTask(
                assignmentId = assignment?.assignmentId ?: 0L,
                title = text
            )
            pendingSubTasks.add(st)
            addSubTaskRow(layoutSubTasks, st, deletedSubTaskIds, isExisting = false)
            etNewSubTask.setText("")
        }

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(if (assignment == null) "Add Assignment" else "Edit Assignment")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val title = etTitle.text.toString().trim()
                if (title.isEmpty()) {
                    Toast.makeText(requireContext(), "Title is required", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val course = courseList[spinnerCourse.selectedItemPosition]
                val selectedType = AssignmentType.entries[spinnerType.selectedItemPosition].name
                val desc = etDesc.text.toString().trim()
                val grade = etGrade.text.toString().trim().toFloatOrNull()?.coerceIn(0f, 100f)
                val estMin = etEst.text.toString().trim().toIntOrNull() ?: 0
                val actualMin = etActual.text.toString().trim().toIntOrNull() ?: 0

                if (assignment == null) {
                    viewModel.insert(
                        Assignment(
                            courseId = course.courseId,
                            title = title,
                            description = desc,
                            deadline = selectedDeadline,
                            grade = grade,
                            estimatedMinutes = estMin,
                            actualMinutes = actualMin,
                            assignmentType = selectedType
                        )
                    )
                    // Sub-tasks for new assignment saved after insert gives us the ID
                    // We store them in pendingSubTasks; the observer pattern handles new IDs
                    // For simplicity, we save them after a short delay via the observer approach:
                    // Instead, observe allAssignments for the newest and save there.
                    // Simpler: just save them immediately; assignmentId=0 will be updated by Room if needed.
                    // Actually for new assignments we rely on cascade, so we must get the new ID.
                    // We handle this by observing allAssignments once and grabbing the last inserted.
                    saveNewAssignmentSubTasks(pendingSubTasks, title)
                    Snackbar.make(binding.root, "Assignment added", Snackbar.LENGTH_SHORT).show()
                } else {
                    viewModel.update(
                        assignment.copy(
                            courseId = course.courseId,
                            title = title,
                            description = desc,
                            deadline = selectedDeadline,
                            grade = grade,
                            estimatedMinutes = estMin,
                            actualMinutes = actualMin,
                            assignmentType = selectedType
                        )
                    )
                    // Save new sub-tasks for existing assignment
                    pendingSubTasks.forEach { st ->
                        viewModel.insertSubTask(st.copy(assignmentId = assignment.assignmentId))
                    }
                    // Delete removed ones
                    deletedSubTaskIds.forEach { id ->
                        if (id != 0L) {
                            viewModel.deleteSubTask(SubTask(subTaskId = id, assignmentId = assignment.assignmentId, title = ""))
                        }
                    }
                    Snackbar.make(binding.root, "Assignment saved", Snackbar.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()

        dialog.setOnKeyListener { dlg, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                val isDirty = assignment != null || etTitle.text.isNotBlank() || pendingSubTasks.isNotEmpty()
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

    /** After inserting a new assignment, observe allAssignments to find the new ID and save sub-tasks. */
    private fun saveNewAssignmentSubTasks(subTasks: List<SubTask>, title: String) {
        if (subTasks.isEmpty()) return
        val observer = object : androidx.lifecycle.Observer<List<Assignment>> {
            override fun onChanged(value: List<Assignment>) {
                val match = value.firstOrNull { it.title == title }
                if (match != null) {
                    viewModel.allAssignments.removeObserver(this)
                    subTasks.forEach { st ->
                        viewModel.insertSubTask(st.copy(assignmentId = match.assignmentId))
                    }
                }
            }
        }
        viewModel.allAssignments.observe(viewLifecycleOwner, observer)
    }

    private fun addSubTaskRow(
        container: LinearLayout,
        subTask: SubTask,
        deletedIds: MutableList<Long>,
        isExisting: Boolean
    ) {
        val ctx = requireContext()
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, 4, 0, 4)
        }
        val cb = CheckBox(ctx).apply {
            text = subTask.title
            isChecked = subTask.isCompleted
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            if (isExisting) {
                setOnCheckedChangeListener { _, checked ->
                    viewModel.updateSubTask(subTask.copy(isCompleted = checked))
                }
            }
        }
        val btnDel = ImageButton(ctx).apply {
            setImageDrawable(resources.getDrawable(android.R.drawable.ic_menu_delete, null))
            background = null
            contentDescription = "Delete subtask"
            minimumWidth = (48 * resources.displayMetrics.density).toInt()
            minimumHeight = (48 * resources.displayMetrics.density).toInt()
            setPadding(
                (12 * resources.displayMetrics.density).toInt(),
                (12 * resources.displayMetrics.density).toInt(),
                (12 * resources.displayMetrics.density).toInt(),
                (12 * resources.displayMetrics.density).toInt()
            )
            setOnClickListener {
                container.removeView(row)
                if (isExisting && subTask.subTaskId != 0L) {
                    deletedIds.add(subTask.subTaskId)
                }
            }
        }
        row.addView(cb)
        row.addView(btnDel)
        container.addView(row)
    }

    private fun deleteWithUndo(assignment: Assignment) {
        viewModel.delete(assignment)
        Snackbar.make(binding.root, "\"${assignment.title}\" deleted", Snackbar.LENGTH_LONG)
            .setDuration(5000)
            .setAction("Undo") {
                viewModel.insert(assignment.copy(assignmentId = 0L))
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
