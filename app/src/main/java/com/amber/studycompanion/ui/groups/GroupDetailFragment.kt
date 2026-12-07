package com.amber.studycompanion.ui.groups

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import com.amber.studycompanion.adapter.LeaderboardAdapter
import com.amber.studycompanion.databinding.FragmentGroupDetailBinding
import com.google.firebase.auth.FirebaseAuth

class GroupDetailFragment : Fragment() {

    private var _binding: FragmentGroupDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: GroupDetailViewModel by viewModels()
    private val args: GroupDetailFragmentArgs by navArgs()

    private val leaderboardAdapter = LeaderboardAdapter()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentGroupDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val currentUid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        leaderboardAdapter.setCurrentUid(currentUid)

        binding.rvLeaderboard.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLeaderboard.adapter = leaderboardAdapter

        viewModel.group.observe(viewLifecycleOwner) { group ->
            if (group == null) return@observe
            binding.tvGroupName.text = group.name
            binding.tvCourseTag.text = group.courseTag
            binding.tvInviteCode.text = group.inviteCode
        }

        viewModel.leaderboard.observe(viewLifecycleOwner) { entries ->
            leaderboardAdapter.submitList(entries)
        }

        viewModel.syncState.observe(viewLifecycleOwner) { msg ->
            binding.tvSyncState.visibility = View.VISIBLE
            binding.tvSyncState.text = msg
        }

        binding.btnSyncStats.setOnClickListener {
            viewModel.syncMyStats(args.groupId)
        }

        viewModel.load(args.groupId)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
