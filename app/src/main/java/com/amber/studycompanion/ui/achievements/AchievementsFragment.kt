package com.amber.studycompanion.ui.achievements

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import com.amber.studycompanion.adapter.BadgeAdapter
import com.amber.studycompanion.adapter.BadgeUiItem
import com.amber.studycompanion.databinding.FragmentAchievementsBinding
import com.amber.studycompanion.reward.BadgeInfo
import com.amber.studycompanion.reward.RewardManager

class AchievementsFragment : Fragment() {

    private var _binding: FragmentAchievementsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAchievementsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val adapter = BadgeAdapter()
        binding.rvBadges.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvBadges.adapter = adapter

        val unlocked = RewardManager.getUnlockedBadgeIds(requireContext())
        val items = BadgeInfo.ALL.map { BadgeUiItem(it, it.id in unlocked) }
        adapter.submitList(items)

        val pts = RewardManager.getTotalPoints(requireContext())
        val level = RewardManager.getLevel(requireContext())
        binding.tvPointsLevel.text = "$level  •  $pts pts"

        val earned = unlocked.size
        val total = BadgeInfo.ALL.size
        binding.tvBadgeCount.text = "$earned / $total badges earned"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
