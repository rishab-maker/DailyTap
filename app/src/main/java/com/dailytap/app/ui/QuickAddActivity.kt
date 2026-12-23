package com.dailytap.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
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

        applyPrefill(intent, currency)
        setupCategoryChips()
        setupRecentNoteChips()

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
        binding.etNote.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                saveExpense()
                true
            } else {
                false
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyPrefill(intent, Prefs.getCurrency(this))
    }

    private fun applyPrefill(intent: Intent?, currency: String) {
        val prefill = intent?.getIntExtra(EXTRA_PREFILL_AMOUNT, 0) ?: 0
        if (prefill > 0) {
            binding.etAmount.setText(prefill.toString())
            binding.etAmount.setSelection(binding.etAmount.text?.length ?: 0)
            binding.tvDialogSubtitle.text = "Adding $currency$prefill — pick a category or saved note."
            binding.etNote.requestFocus()
        } else {
            binding.etAmount.requestFocus()
        }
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

    private fun setupRecentNoteChips() {
        val recents = Prefs.getRecentNotes(this)
        binding.chipGroupRecent.removeAllViews()
        if (recents.isEmpty()) {
            binding.recentNotesContainer.visibility = View.GONE
            return
        }
        binding.recentNotesContainer.visibility = View.VISIBLE
        recents.forEach { savedNote ->
            val chip = Chip(this).apply {
                text = savedNote
                isCheckable = false
                setOnClickListener {
                    binding.etNote.setText(savedNote)
                    binding.etNote.setSelection(savedNote.length)
                }
                setOnLongClickListener {
                    Prefs.removeRecentNote(this@QuickAddActivity, savedNote)
                    setupRecentNoteChips()
                    Toast.makeText(
                        this@QuickAddActivity,
                        "Removed \"$savedNote\"",
                        Toast.LENGTH_SHORT
                    ).show()
                    true
                }
            }
            binding.chipGroupRecent.addView(chip)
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
        if (note.isNotEmpty()) {
            Prefs.addRecentNote(this, note)
        }
        ExpenseDbHelper.getInstance(this).addExpense(
            amountPaise = paise,
            note = note,
            category = selectedCategory
        )
        DailyTapWidgetProvider.updateAllWidgets(this)
        MidnightScheduler.scheduleNextMidnight(this)
        val label = note.ifEmpty { selectedCategory }
        Toast.makeText(
            this,
            "Added ${Formatters.formatAmount(this, paise)} · $label",
            Toast.LENGTH_SHORT
        ).show()
        finish()
    }

    companion object {
        const val EXTRA_PREFILL_AMOUNT = "extra_prefill_amount"
    }
}
