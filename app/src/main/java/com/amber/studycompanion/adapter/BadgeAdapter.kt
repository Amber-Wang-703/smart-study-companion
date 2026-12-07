package com.amber.studycompanion.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.amber.studycompanion.databinding.ItemBadgeBinding
import com.amber.studycompanion.reward.BadgeInfo

data class BadgeUiItem(val badge: BadgeInfo, val isUnlocked: Boolean)

class BadgeAdapter : ListAdapter<BadgeUiItem, BadgeAdapter.VH>(DIFF) {

    inner class VH(private val binding: ItemBadgeBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: BadgeUiItem) {
            binding.tvBadgeIcon.text = item.badge.icon
            binding.tvBadgeName.text = item.badge.name
            binding.tvBadgeDesc.text = item.badge.description
            val alpha = if (item.isUnlocked) 1f else 0.3f
            binding.tvBadgeIcon.alpha = alpha
            binding.tvBadgeName.alpha = alpha
            binding.tvBadgeDesc.alpha = alpha
            binding.root.alpha = if (item.isUnlocked) 1f else 0.6f
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemBadgeBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<BadgeUiItem>() {
            override fun areItemsTheSame(a: BadgeUiItem, b: BadgeUiItem) = a.badge.id == b.badge.id
            override fun areContentsTheSame(a: BadgeUiItem, b: BadgeUiItem) = a == b
        }
    }
}
