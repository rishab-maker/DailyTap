package com.dailytap.app.ui

import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.dailytap.app.R
import com.dailytap.app.data.DaySummary
import com.dailytap.app.data.Expense
import com.dailytap.app.data.ExpenseDbHelper
import com.dailytap.app.data.Formatters
import com.dailytap.app.data.Prefs
import com.dailytap.app.data.UpdateCheckResult
import com.dailytap.app.data.UpdateChecker
import com.dailytap.app.data.UpdateInfo
import com.dailytap.app.databinding.ActivityMainBinding
import com.dailytap.app.databinding.ActivityQuickAddBinding
import com.dailytap.app.databinding.DialogDonateBinding
import com.dailytap.app.receiver.MidnightScheduler
import com.dailytap.app.widget.DailyTapWidgetProvider
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var db: ExpenseDbHelper
    private lateinit var todayAdapter: ExpenseAdapter
    private lateinit var historyAdapter: DaySummaryAdapter

    private var selectedMonthKey = Formatters.currentMonthKey()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        db = ExpenseDbHelper.getInstance(this)

        setupLists()
        setupNavigation()
        setupActions()
        loadSettingsIntoInputs()
        refreshAll()
        MidnightScheduler.scheduleNextMidnight(this)
        maybeAutoCheckForUpdates()
    }

    override fun onResume() {
        super.onResume()
        refreshAll()
    }

    private fun setupLists() {
        todayAdapter = ExpenseAdapter(
            currencyProvider = { Prefs.getCurrency(this) },
            onClick = { expense -> showExpenseDialog(expense) }
        )
        binding.rvTodayExpenses.layoutManager = LinearLayoutManager(this)
        binding.rvTodayExpenses.adapter = todayAdapter

        historyAdapter = DaySummaryAdapter(
            currencyProvider = { Prefs.getCurrency(this) },
            onClick = { day -> showDayDetailsDialog(day) }
        )
        binding.rvHistoryDays.layoutManager = LinearLayoutManager(this)
        binding.rvHistoryDays.adapter = historyAdapter
    }

    private fun setupNavigation() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            binding.sectionToday.visibility = View.GONE
            binding.sectionHistory.visibility = View.GONE
            binding.sectionSettings.visibility = View.GONE
            binding.fabAdd.visibility = View.GONE

            when (item.itemId) {
                R.id.nav_today -> {
                    binding.sectionToday.visibility = View.VISIBLE
                    binding.fabAdd.visibility = View.VISIBLE
                    refreshToday()
                }

                R.id.nav_history -> {
                    binding.sectionHistory.visibility = View.VISIBLE
                    refreshHistory()
                }

                R.id.nav_settings -> {
                    binding.sectionSettings.visibility = View.VISIBLE
                    loadSettingsIntoInputs()
                }
            }
            true
        }
    }

    private fun setupActions() {
        binding.fabAdd.setOnClickListener { showExpenseDialog(null) }
        binding.btnPinWidget.setOnClickListener { requestPinWidget() }

        binding.btnPrevMonth.setOnClickListener {
            selectedMonthKey = Formatters.shiftMonthKey(selectedMonthKey, -1)
            refreshHistory()
        }
        binding.btnNextMonth.setOnClickListener {
            selectedMonthKey = Formatters.shiftMonthKey(selectedMonthKey, 1)
            refreshHistory()
        }

        binding.btnExportCsv.setOnClickListener { exportMonthCsv() }
        binding.btnShareSummary.setOnClickListener { shareMonthSummary() }
        binding.btnSaveSettings.setOnClickListener { saveSettings() }
        binding.btnCheckUpdate.setOnClickListener { checkForUpdates(userTriggered = true) }
        binding.btnShareApp.setOnClickListener { shareAppLink() }
        binding.btnOpenInstagram.setOnClickListener { openTeamInstagram() }
        binding.btnDonate.setOnClickListener { showDonateDialog() }
    }

    private fun refreshAll() {
        refreshToday()
        refreshHistory()
        DailyTapWidgetProvider.updateAllWidgets(this)
    }

    private fun refreshToday() {
        val currency = Prefs.getCurrency(this)
        val todayKey = Formatters.todayDateKey()
        val monthKey = Formatters.monthKeyFromDateKey(todayKey)
        val todayTotal = db.getTotalForDate(todayKey)
        val monthTotal = db.getTotalForMonth(monthKey)
        val budget = Prefs.getDailyBudgetPaise(this)
        val items = db.getExpensesForDate(todayKey)

        binding.tvSubtitleDate.text = Formatters.formatWidgetDate(todayKey)
        binding.tvTodayTotal.text = Formatters.formatAmount(currency, todayTotal)
        binding.tvMonthBadge.text = "MONTH ${Formatters.formatAmount(currency, monthTotal)}"

        val weeklySeries = db.getLastNDaysSeries(7)
        val activeWeekDays = weeklySeries.count { it.second > 0L }
        val weeklyAvg = if (activeWeekDays > 0) {
            weeklySeries.sumOf { it.second } / activeWeekDays
        } else {
            0L
        }
        binding.tvWeeklyAvg.text = "AVG ${Formatters.formatAmount(currency, weeklyAvg)}"
        binding.chartTodayWeek.setData(
            data = weeklySeries,
            highlightDateKey = todayKey,
            dailyBudgetPaise = budget,
            isMonthlyCompact = false
        )

        if (budget > 0L) {
            val pct = ((todayTotal * 100L) / budget).toInt().coerceIn(0, 100)
            binding.progressBudget.visibility = View.VISIBLE
            binding.tvBudgetHint.visibility = View.VISIBLE
            binding.progressBudget.progress = pct
            val colorRes = when {
                todayTotal > budget -> R.color.accent_white
                todayTotal >= (budget * 8) / 10 -> R.color.accent_warn
                else -> R.color.accent_white
            }
            binding.progressBudget.progressTintList =
                ColorStateList.valueOf(ContextCompat.getColor(this, colorRes))
            val remaining = budget - todayTotal
            binding.tvBudgetHint.text = if (remaining >= 0L) {
                "${Formatters.formatAmount(currency, remaining)} left of ${Formatters.formatAmount(currency, budget)} daily budget"
            } else {
                "OVER LIMIT by ${Formatters.formatAmount(currency, -remaining)}"
            }
        } else {
            binding.progressBudget.visibility = View.GONE
            binding.tvBudgetHint.visibility = View.GONE
        }

        // Quick-add buttons
        val presets = Prefs.getQuickPresets(this)
        val buttons = listOf(
            binding.btnAppQuick1,
            binding.btnAppQuick2,
            binding.btnAppQuick3,
            binding.btnAppQuick4
        )
        presets.forEachIndexed { i, amount ->
            buttons[i].text = Formatters.formatCompactPreset(currency, amount)
            buttons[i].setOnClickListener {
                showExpenseDialog(existing = null, prefillAmount = amount)
            }
        }

        todayAdapter.submitList(items)
        binding.tvEmptyToday.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        binding.rvTodayExpenses.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun refreshHistory() {
        val currency = Prefs.getCurrency(this)
        binding.tvSelectedMonth.text = Formatters.formatMonthLabel(selectedMonthKey)
        val summary = db.getMonthSummary(selectedMonthKey)
        val days = db.getDaySummariesForMonth(selectedMonthKey)

        binding.tvHistoryMonthTotal.text = Formatters.formatAmount(currency, summary.totalPaise)
        binding.tvHistoryAvg.text = Formatters.formatAmount(currency, summary.averagePerActiveDayPaise)
        binding.tvHistoryDays.text = summary.activeDays.toString()
        binding.tvHistoryHigh.text = summary.highestDay?.let {
            Formatters.formatAmount(currency, it.totalPaise)
        } ?: "—"

        val monthSeries = db.getMonthChartSeries(selectedMonthKey)
        binding.chartMonthTrend.setData(
            data = monthSeries,
            highlightDateKey = Formatters.todayDateKey(),
            dailyBudgetPaise = Prefs.getDailyBudgetPaise(this),
            isMonthlyCompact = true
        )

        historyAdapter.submitList(days)
        binding.tvEmptyHistory.visibility = if (days.isEmpty()) View.VISIBLE else View.GONE
        binding.rvHistoryDays.visibility = if (days.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun showExpenseDialog(existing: Expense?, prefillAmount: Int? = null) {
        val currency = Prefs.getCurrency(this)
        val dialogBinding = ActivityQuickAddBinding.inflate(LayoutInflater.from(this))
        dialogBinding.tilAmount.prefixText = "$currency "

        var selectedCategory = existing?.category ?: "General"
        if (existing != null) {
            dialogBinding.tvDialogTitle.text = "Edit Payment"
            dialogBinding.tvDialogSubtitle.text = "Update amount, category, or note."
            val whole = existing.amountPaise % 100L == 0L
            dialogBinding.etAmount.setText(
                if (whole) (existing.amountPaise / 100L).toString()
                else String.format("%.2f", existing.amountPaise / 100.0)
            )
            dialogBinding.etNote.setText(existing.note)
            dialogBinding.btnSave.text = "Update"
        } else if (prefillAmount != null && prefillAmount > 0) {
            dialogBinding.etAmount.setText(prefillAmount.toString())
            dialogBinding.etAmount.setSelection(dialogBinding.etAmount.text?.length ?: 0)
            dialogBinding.tvDialogSubtitle.text = "Adding $currency$prefillAmount — pick a category or saved note."
        }

        Formatters.CATEGORIES.forEach { cat ->
            val chip = Chip(this).apply {
                text = "${Formatters.categoryIcon(cat)} $cat"
                isCheckable = true
                isChecked = cat == selectedCategory
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selectedCategory = cat
                }
            }
            dialogBinding.chipGroupCategory.addView(chip)
        }

        fun bindRecentChips() {
            val recents = Prefs.getRecentNotes(this)
            dialogBinding.chipGroupRecent.removeAllViews()
            if (recents.isEmpty()) {
                dialogBinding.recentNotesContainer.visibility = View.GONE
                return
            }
            dialogBinding.recentNotesContainer.visibility = View.VISIBLE
            recents.forEach { savedNote ->
                val chip = Chip(this).apply {
                    text = savedNote
                    isCheckable = false
                    setOnClickListener {
                        dialogBinding.etNote.setText(savedNote)
                        dialogBinding.etNote.setSelection(savedNote.length)
                    }
                    setOnLongClickListener {
                        Prefs.removeRecentNote(this@MainActivity, savedNote)
                        bindRecentChips()
                        Toast.makeText(this@MainActivity, "Removed \"$savedNote\"", Toast.LENGTH_SHORT).show()
                        true
                    }
                }
                dialogBinding.chipGroupRecent.addView(chip)
            }
        }
        bindRecentChips()

        val dialog = MaterialAlertDialogBuilder(this)
            .setView(dialogBinding.root)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        dialogBinding.btnCancel.text = if (existing != null) "Delete" else "Cancel"
        dialogBinding.btnCancel.setOnClickListener {
            if (existing != null) {
                db.deleteExpense(existing.id)
                Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show()
                refreshAll()
            }
            dialog.dismiss()
        }

        dialogBinding.btnSave.setOnClickListener {
            val paise = Formatters.parseAmountToPaise(dialogBinding.etAmount.text?.toString().orEmpty())
            if (paise == null) {
                dialogBinding.tilAmount.error = "Enter a valid amount"
                return@setOnClickListener
            }
            val note = dialogBinding.etNote.text?.toString().orEmpty().trim()
            if (note.isNotEmpty()) {
                Prefs.addRecentNote(this, note)
            }
            if (existing == null) {
                db.addExpense(amountPaise = paise, note = note, category = selectedCategory)
            } else {
                db.updateExpense(existing.id, paise, note, selectedCategory)
            }
            refreshAll()
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun showDayDetailsDialog(day: DaySummary) {
        val currency = Prefs.getCurrency(this)
        val expenses = db.getExpensesForDate(day.dateKey)
        if (expenses.isEmpty()) return

        val labels = expenses.map { e ->
            val note = e.note.ifBlank { e.category }
            "${Formatters.formatAmount(currency, e.amountPaise)}  ·  $note (${Formatters.formatTime(e.timestamp)})"
        }.toTypedArray()

        MaterialAlertDialogBuilder(this)
            .setTitle("${Formatters.formatDayLabel(day.dateKey)} — ${Formatters.formatAmount(currency, day.totalPaise)}")
            .setItems(labels) { _, which ->
                showExpenseDialog(expenses[which])
            }
            .setPositiveButton("Close", null)
            .show()
    }

    private fun loadSettingsIntoInputs() {
        binding.etCurrency.setText(Prefs.getCurrency(this))
        val budget = Prefs.getDailyBudgetPaise(this)
        binding.etDailyBudget.setText(if (budget > 0L) (budget / 100L).toString() else "0")
        binding.etPresets.setText(Prefs.getQuickPresets(this).joinToString(","))
        binding.tvAppVersion.text = "v${UpdateChecker.getCurrentVersionName(this)}"
    }

    private fun saveSettings() {
        val currency = binding.etCurrency.text?.toString().orEmpty().trim().ifEmpty { "₹" }
        val budgetStr = binding.etDailyBudget.text?.toString().orEmpty().trim()
        val budgetPaise = if (budgetStr.isEmpty() || budgetStr == "0") {
            0L
        } else {
            Formatters.parseAmountToPaise(budgetStr) ?: run {
                Toast.makeText(this, "Invalid budget amount", Toast.LENGTH_SHORT).show()
                return
            }
        }

        val presets = binding.etPresets.text?.toString().orEmpty()
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..100000 }
        if (presets.size != 4) {
            Toast.makeText(this, "Enter exactly 4 numbers separated by commas", Toast.LENGTH_SHORT).show()
            return
        }

        Prefs.setCurrency(this, currency)
        Prefs.setDailyBudgetPaise(this, budgetPaise)
        Prefs.setQuickPresets(this, presets)
        refreshAll()
        Toast.makeText(this, "Settings saved & widget updated", Toast.LENGTH_SHORT).show()
    }

    private fun requestPinWidget() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(AppWidgetManager::class.java)
            val provider = ComponentName(this, DailyTapWidgetProvider::class.java)
            if (manager != null && manager.isRequestPinAppWidgetSupported) {
                manager.requestPinAppWidget(provider, null, null)
                return
            }
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Add Home Screen Widget")
            .setMessage("Long-press any empty space on your phone's home screen → Widgets → DailyTap → drag it onto your home screen.")
            .setPositiveButton("Got it", null)
            .show()
    }

    private fun shareMonthSummary() {
        val currency = Prefs.getCurrency(this)
        val summary = db.getMonthSummary(selectedMonthKey)
        val label = Formatters.formatMonthLabel(selectedMonthKey)
        val text = buildString {
            appendLine("DailyTap Summary — $label")
            appendLine("Total Spent: ${Formatters.formatAmount(currency, summary.totalPaise)}")
            appendLine("Days Logged: ${summary.activeDays}")
            appendLine("Daily Avg: ${Formatters.formatAmount(currency, summary.averagePerActiveDayPaise)}")
            summary.highestDay?.let {
                appendLine("Highest Day: ${Formatters.formatDayLabel(it.dateKey)} (${Formatters.formatAmount(currency, it.totalPaise)})")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "Share Monthly Summary"))
    }

    private fun exportMonthCsv() {
        val expenses = db.getExpensesForMonth(selectedMonthKey)
        if (expenses.isEmpty()) {
            Toast.makeText(this, "No entries to export for this month", Toast.LENGTH_SHORT).show()
            return
        }
        val currency = Prefs.getCurrency(this)
        val csv = buildString {
            appendLine("Date,Time,Amount ($currency),Category,Note")
            expenses.forEach { e ->
                val amount = String.format("%.2f", e.amountPaise / 100.0)
                val safeNote = "\"" + e.note.replace("\"", "\"\"") + "\""
                appendLine("${e.dateKey},${Formatters.formatTime(e.timestamp)},$amount,${e.category},$safeNote")
            }
        }
        val exportDir = File(cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "DailyTap-$selectedMonthKey.csv")
        file.writeText(csv)

        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Export $selectedMonthKey CSV"))
    }

    private fun maybeAutoCheckForUpdates() {
        val now = System.currentTimeMillis()
        val lastCheck = Prefs.getLastUpdateCheckMs(this)
        val oneDayMs = 24L * 60L * 60L * 1000L
        if (now - lastCheck >= oneDayMs) {
            checkForUpdates(userTriggered = false)
        }
    }

    private fun checkForUpdates(userTriggered: Boolean) {
        if (userTriggered) {
            binding.btnCheckUpdate.isEnabled = false
            binding.btnCheckUpdate.text = "Checking..."
        }
        UpdateChecker.checkForUpdates(this) { result ->
            if (isFinishing || isDestroyed) return@checkForUpdates
            if (userTriggered) {
                binding.btnCheckUpdate.isEnabled = true
                binding.btnCheckUpdate.text = "Check Updates"
            }
            when (result) {
                is UpdateCheckResult.Available -> {
                    Prefs.setLastUpdateCheckMs(this, System.currentTimeMillis())
                    showUpdateAvailableDialog(result.info)
                }

                is UpdateCheckResult.UpToDate -> {
                    Prefs.setLastUpdateCheckMs(this, System.currentTimeMillis())
                    if (userTriggered) {
                        Toast.makeText(
                            this,
                            "You're on the latest version (v${result.currentVersion})",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                is UpdateCheckResult.Error -> {
                    if (userTriggered) {
                        Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun showUpdateAvailableDialog(info: UpdateInfo) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Update Available: v${info.latestVersion}")
            .setMessage(info.notes)
            .setNegativeButton("Later", null)
            .setPositiveButton("Download") { _, _ ->
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl))
                    startActivity(intent)
                }.onFailure {
                    Toast.makeText(this, "Could not open download link", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun shareAppLink() {
        val text = "Track daily expenses in one tap with DailyTap (by Rishab · Team elavanX):\n${UpdateChecker.RELEASES_PAGE_URL}"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "Share DailyTap"))
    }

    private fun openTeamInstagram() {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.instagram.com/_elavanx_/"))
            startActivity(intent)
        }.onFailure {
            Toast.makeText(this, "Could not open Instagram", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showDonateDialog() {
        val upiId = "7012548282@fam"
        val donateBinding = DialogDonateBinding.inflate(LayoutInflater.from(this))
        val dialog = MaterialAlertDialogBuilder(this)
            .setView(donateBinding.root)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        donateBinding.tvUpiId.text = upiId
        donateBinding.btnCopyUpi.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("UPI ID", upiId))
            Toast.makeText(this, "UPI ID copied: $upiId", Toast.LENGTH_SHORT).show()
        }
        donateBinding.btnOpenUpi.setOnClickListener {
            val uri = Uri.parse("upi://pay?pa=$upiId&pn=Rishab&cu=INR")
            runCatching {
                startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), "Donate via UPI"))
            }.onFailure {
                Toast.makeText(this, "No UPI app found — scan the QR or copy UPI ID", Toast.LENGTH_SHORT).show()
            }
        }
        donateBinding.btnCloseDonate.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }
}
