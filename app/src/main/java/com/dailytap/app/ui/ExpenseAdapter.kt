package com.dailytap.app.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.dailytap.app.data.Expense
import com.dailytap.app.data.Formatters
import com.dailytap.app.databinding.ItemExpenseBinding

class ExpenseAdapter(
    private val currencyProvider: () -> String,
    private val onClick: (Expense) -> Unit
) : RecyclerView.Adapter<ExpenseAdapter.VH>() {

    private val items = mutableListOf<Expense>()

    fun submitList(newItems: List<Expense>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemExpenseBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val currency = currencyProvider()
        holder.binding.tvExpenseIcon.text = Formatters.categoryIcon(item.category)
        holder.binding.tvExpenseNote.text = item.note.ifBlank { item.category }
        holder.binding.tvExpenseMeta.text = "${item.category} · ${Formatters.formatTime(item.timestamp)}"
        holder.binding.tvExpenseAmount.text = Formatters.formatAmount(currency, item.amountPaise)
        holder.binding.root.setOnClickListener { onClick(item) }
    }

    override fun getItemCount(): Int = items.size

    class VH(val binding: ItemExpenseBinding) : RecyclerView.ViewHolder(binding.root)
}
