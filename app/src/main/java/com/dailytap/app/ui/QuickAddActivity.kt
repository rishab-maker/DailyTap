package com.dailytap.app.ui

import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.dailytap.app.data.ExpenseDbHelper
import com.dailytap.app.data.Formatters
import com.dailytap.app.data.Prefs
import com.dailytap.app.databinding.ActivityQuickAddBinding
import com.dailytap.app.receiver.MidnightScheduler
import com.dailytap.app.widget.DailyTapWidgetProvider
import com.google.android.material.chip.Chip

class QuickAddActivity : AppCompatActivity() {

    private lateinit var binding: ActivityQuickAddBinding
    private var selectedCategory = "General"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQuickAddBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val currency = Prefs.getCurrency(this)
        binding.tilAmount.prefixText = "$currency "

        setupCategoryChips()

        binding.btnCancel.setOnClickListener { finish() }
        binding.btnSave.setOnClickListener { saveExpense() }

        binding.etAmount.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                saveExpense()
                true
            } else {
                false
            }
        }

        binding.etAmount.requestFocus()
    }

    private fun setupCategoryChips() {
        binding.chipGroupCategory.removeAllViews()
        Formatters.CATEGORIES.forEachIndexed { index, category ->
            val chip = Chip(this).apply {
                text = "${Formatters.categoryIcon(category)} $category"
                isCheckable = true
                isChecked = index == 0
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selectedCategory = category
                }
            }
            binding.chipGroupCategory.addView(chip)
        }
    }

    private fun saveExpense() {
        val paise = Formatters.parseAmountToPaise(binding.etAmount.text?.toString().orEmpty())
        if (paise == null) {
            binding.tilAmount.error = "Enter a valid amount"
            return
        }
        binding.tilAmount.error = null
        val note = binding.etNote.text?.toString().orEmpty().trim()
        ExpenseDbHelper.getInstance(this).addExpense(
            amountPaise = paise,
            note = note,
            category = selectedCategory
        )
        DailyTapWidgetProvider.updateAllWidgets(this)
        MidnightScheduler.scheduleNextMidnight(this)
        Toast.makeText(
            this,
            "Added ${Formatters.formatAmount(this, paise)}",
            Toast.LENGTH_SHORT
        ).show()
        finish()
    }
}
