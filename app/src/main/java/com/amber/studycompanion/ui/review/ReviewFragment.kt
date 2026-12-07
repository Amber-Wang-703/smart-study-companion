package com.amber.studycompanion.ui.review

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.amber.studycompanion.adapter.ReviewAdapter
import com.amber.studycompanion.data.database.AppDatabase
import com.amber.studycompanion.databinding.FragmentReviewBinding
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReviewFragment : Fragment() {
    private var _binding: FragmentReviewBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ReviewViewModel by viewModels()

    private lateinit var dueAdapter: ReviewAdapter
    private lateinit var upcomingAdapter: ReviewAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentReviewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        dueAdapter = ReviewAdapter { viewModel.markDone(it) }
        upcomingAdapter = ReviewAdapter { viewModel.markDone(it) }

        binding.rvDueReviews.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDueReviews.adapter = dueAdapter

        binding.rvUpcomingReviews.layoutManager = LinearLayoutManager(requireContext())
        binding.rvUpcomingReviews.adapter = upcomingAdapter

        // Load assignment + course maps once for the adapters
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val db = AppDatabase.getDatabase(requireContext())
            val assignments = db.assignmentDao().getAllAssignmentsSync()
            val courses = db.courseDao().getAllCoursesSync()
            val assignmentMap = assignments.associateBy { it.assignmentId }
            val courseMap = courses.associateBy { it.courseId }
            withContext(Dispatchers.Main) {
                dueAdapter.setAssignments(assignmentMap)
                dueAdapter.setCourses(courseMap)
                upcomingAdapter.setAssignments(assignmentMap)
                upcomingAdapter.setCourses(courseMap)
            }
        }

        viewModel.dueReviews.observe(viewLifecycleOwner) { list ->
            dueAdapter.submitList(list)
            binding.tvNoDue.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            binding.tvDueHeader.text = if (list.isEmpty()) "Due for Review"
            else "Due for Review (${list.size})"
        }

        viewModel.upcomingReviews.observe(viewLifecycleOwner) { list ->
            upcomingAdapter.submitList(list)
            binding.tvNoUpcoming.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
