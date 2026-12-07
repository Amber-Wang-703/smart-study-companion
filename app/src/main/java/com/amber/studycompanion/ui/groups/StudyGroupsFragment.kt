package com.amber.studycompanion.ui.groups

import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.amber.studycompanion.R
import com.amber.studycompanion.adapter.StudyGroupAdapter
import com.amber.studycompanion.databinding.FragmentStudyGroupsBinding
import com.amber.studycompanion.ui.auth.AuthViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth

class StudyGroupsFragment : Fragment() {

    private var _binding: FragmentStudyGroupsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: StudyGroupsViewModel by viewModels()
    private val authViewModel: AuthViewModel by activityViewModels()

    private val adapter = StudyGroupAdapter { group ->
        val action = StudyGroupsFragmentDirections.actionGroupsToDetail(group.groupId)
        findNavController().navigate(action)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentStudyGroupsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Gate: require auth
        if (FirebaseAuth.getInstance().currentUser == null) {
            findNavController().navigate(R.id.navigation_auth)
            return
        }

        binding.rvGroups.layoutManager = LinearLayoutManager(requireContext())
        binding.rvGroups.adapter = adapter

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is GroupsUiState.Loading -> {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.tvEmpty.visibility = View.GONE
                }
                is GroupsUiState.Success -> {
                    binding.progressBar.visibility = View.GONE
                    adapter.submitList(state.groups)
                    binding.tvEmpty.visibility = if (state.groups.isEmpty()) View.VISIBLE else View.GONE
                }
                is GroupsUiState.Error -> {
                    binding.progressBar.visibility = View.GONE
                    Snackbar.make(binding.root, state.message, Snackbar.LENGTH_LONG).show()
                }
            }
        }

        binding.btnCreateGroup.setOnClickListener { showCreateGroupDialog() }
        binding.btnJoinGroup.setOnClickListener { showJoinGroupDialog() }
        binding.btnSignOut.setOnClickListener {
            authViewModel.signOut()
            findNavController().navigate(R.id.navigation_auth)
        }

        viewModel.startListening()
    }

    private fun showCreateGroupDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 32, 64, 0)
        }
        val etName = EditText(requireContext()).apply { hint = "Group name (e.g. Study Squad)" }
        val etCourse = EditText(requireContext()).apply { hint = "Course tag (e.g. CS703)" }
        layout.addView(etName)
        layout.addView(etCourse)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Create Study Group")
            .setView(layout)
            .setPositiveButton("Create") { _, _ ->
                val name = etName.text.toString().trim()
                val course = etCourse.text.toString().trim()
                if (name.isEmpty()) {
                    Snackbar.make(binding.root, "Enter a group name", Snackbar.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                viewModel.createGroup(name, course,
                    onSuccess = { groupId ->
                        val action = StudyGroupsFragmentDirections.actionGroupsToDetail(groupId)
                        findNavController().navigate(action)
                    },
                    onError = { msg ->
                        Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
                    }
                )
            }
            .setNegativeButton("Cancel", null)
            .show()

        dialog.setOnKeyListener { dlg, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                if (etName.text.isNotBlank() || etCourse.text.isNotBlank()) {
                    MaterialAlertDialogBuilder(requireContext())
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

    private fun showJoinGroupDialog() {
        val etCode = EditText(requireContext()).apply {
            hint = "6-character invite code"
            inputType = android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 32, 64, 0)
            addView(etCode)
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Join Study Group")
            .setView(layout)
            .setPositiveButton("Join") { _, _ ->
                val code = etCode.text.toString().trim()
                if (code.isEmpty()) return@setPositiveButton
                viewModel.joinGroupByCode(code,
                    onSuccess = { groupId ->
                        val action = StudyGroupsFragmentDirections.actionGroupsToDetail(groupId)
                        findNavController().navigate(action)
                    },
                    onError = { msg ->
                        Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
                    }
                )
            }
            .setNegativeButton("Cancel", null)
            .show()

        dialog.setOnKeyListener { dlg, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                if (etCode.text.isNotBlank()) {
                    MaterialAlertDialogBuilder(requireContext())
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

    override fun onStop() {
        super.onStop()
        viewModel.stopListening()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
