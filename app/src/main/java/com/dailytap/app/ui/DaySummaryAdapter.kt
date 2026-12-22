package com.dailytap.app.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.dailytap.app.data.DaySummary
import com.dailytap.app.data.Formatters
import com.dailytap.app.databinding.ItemDaySummaryBinding

class DaySummaryAdapter(
    private val currencyProvider: () -> String,
    private val onClick: (DaySummary) -> Unit
) : RecyclerView.Adapter<DaySummaryAdapter.VH>() {

    private val items = mutableListOf<DaySummary>()

    fun submitList(newItems: List<DaySummary>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemDaySummaryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val currency = currencyProvider()
        holder.binding.tvDayDate.text = Formatters.formatDayLabel(item.dateKey)
        holder.binding.tvDayCount.text =
            if (item.count == 1) "1 payment" else "${item.count} payments"
        holder.binding.tvDayTotal.text = Formatters.formatAmount(currency, item.totalPaise)
        holder.binding.root.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = items.size

    class VH(val binding: ItemDaySummaryBinding) : RecyclerView.ViewHolder(binding.root)
}
