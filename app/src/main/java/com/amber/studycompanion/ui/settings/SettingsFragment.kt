package com.amber.studycompanion.ui.settings

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.NumberPicker
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.amber.studycompanion.MainActivity
import com.amber.studycompanion.R
import com.amber.studycompanion.data.database.AppDatabase
import com.amber.studycompanion.ui.habits.HabitsViewModel
import com.amber.studycompanion.databinding.FragmentSettingsBinding
import com.amber.studycompanion.reward.BadgeInfo
import com.amber.studycompanion.reward.RewardManager
import com.amber.studycompanion.workers.HabitReminderWorker
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar
import java.util.concurrent.TimeUnit

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { copyAndSaveProfileImage(it) }
    }

    private val prefs by lazy {
        requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // Timer SharedPreferences — same file used by StudyTimerViewModel
    private val timerPrefs by lazy {
        requireContext().getSharedPreferences(TIMER_PREFS_NAME, Context.MODE_PRIVATE)
    }

    // Water goal lives in the same prefs as HabitsViewModel uses
    private val waterPrefs by lazy {
        requireContext().getSharedPreferences(WATER_PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupProfile()
        setupStudy()
        setupDisplay()
        setupLanguage()
        setupHabits()
        setupData()
        setupNotifications()
        setupAbout()
        setupRewards()
    }

    // ── Rewards ──────────────────────────────────────────────────────────────

    private fun setupRewards() {
        updateRewardsLabels()
        binding.rowAchievements.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_achievements)
        }
    }

    private fun updateRewardsLabels() {
        val ctx = requireContext()
        val pts = RewardManager.getTotalPoints(ctx)
        val level = RewardManager.getLevel(ctx)
        val unlocked = RewardManager.getUnlockedBadgeIds(ctx).size
        val total = BadgeInfo.ALL.size
        binding.tvLevelLabel.text = level
        binding.tvPointsValue.text = "$pts pts total"
        binding.tvLevelBadge.text = "⭐"
        binding.tvAchievementsValue.text = "$unlocked / $total badges"
    }

    // ── Profile ──────────────────────────────────────────────────────────────

    private fun setupProfile() {
        updateDisplayNameLabel()
        updateAgeLabel()
        loadAvatarImage()
        binding.layoutAvatarContainer.setOnClickListener { pickImageLauncher.launch("image/*") }
        binding.rowDisplayName.setOnClickListener { showEditDisplayNameDialog() }
        binding.rowAge.setOnClickListener { showEditAgeDialog() }
    }

    private fun updateDisplayNameLabel() {
        val name = prefs.getString(KEY_DISPLAY_NAME, "")
        if (name.isNullOrBlank()) {
            binding.tvDisplayNameLabel.text = "Name"
            binding.tvDisplayNameValue.text = "Not set"
        } else {
            binding.tvDisplayNameLabel.text = name
            binding.tvDisplayNameValue.text = "Name"
        }
        loadAvatarImage()
    }

    private fun updateAgeLabel() {
        val age = prefs.getInt(KEY_AGE, 0)
        binding.tvAgeValue.text = if (age == 0) "Not set" else age.toString()
    }

    private fun loadAvatarImage() {
        val path = prefs.getString(KEY_PROFILE_PIC_PATH, null)
        if (!path.isNullOrBlank()) {
            val file = File(path)
            if (file.exists()) {
                val bitmap = BitmapFactory.decodeFile(path)
                if (bitmap != null) {
                    binding.imgAvatar.setImageBitmap(bitmap)
                    binding.imgAvatar.visibility = View.VISIBLE
                    binding.tvAvatarInitials.visibility = View.GONE
                    return
                }
            }
        }
        binding.imgAvatar.visibility = View.GONE
        binding.tvAvatarInitials.visibility = View.VISIBLE
        val name = prefs.getString(KEY_DISPLAY_NAME, "")
        binding.tvAvatarInitials.text =
            if (!name.isNullOrBlank()) name[0].uppercaseChar().toString() else "?"
    }

    private fun showEditDisplayNameDialog() {
        val editText = EditText(requireContext()).apply {
            setText(prefs.getString(KEY_DISPLAY_NAME, ""))
            hint = "Enter your name"
            setPadding(48, 32, 48, 32)
            setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Display name")
            .setView(editText)
            .setPositiveButton("Save") { _, _ ->
                val name = editText.text.toString().trim()
                prefs.edit().putString(KEY_DISPLAY_NAME, name).apply()
                updateDisplayNameLabel()
                Toast.makeText(requireContext(), "Settings saved", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showEditAgeDialog() {
        val current = prefs.getInt(KEY_AGE, 18).coerceIn(1, 100)
        val picker = NumberPicker(requireContext()).apply {
            minValue = 1
            maxValue = 100
            value = current
            wrapSelectorWheel = false
        }
        val container = FrameLayout(requireContext()).apply {
            setPadding(48, 24, 48, 8)
            addView(picker)
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Age")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                prefs.edit().putInt(KEY_AGE, picker.value).apply()
                updateAgeLabel()
                Toast.makeText(requireContext(), "Settings saved", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun copyAndSaveProfileImage(uri: Uri) {
        try {
            val input = requireContext().contentResolver.openInputStream(uri) ?: return
            val file = File(requireContext().filesDir, PROFILE_PIC_FILENAME)
            file.outputStream().use { out -> input.use { it.copyTo(out) } }
            prefs.edit().putString(KEY_PROFILE_PIC_PATH, file.absolutePath).apply()
            loadAvatarImage()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Couldn't save image", Toast.LENGTH_SHORT).show()
        }
    }

    // ── Study ────────────────────────────────────────────────────────────────

    private fun setupStudy() {
        updatePomodoroDurationsLabel()
        binding.rowPomodoroDurations.setOnClickListener { showPomodoroDurationsDialog() }

        updateStudyReminderLabel()
        binding.rowStudyReminder.setOnClickListener {
            val h = prefs.getInt(KEY_NOTIFY_HOUR, DEFAULT_HOUR)
            val m = prefs.getInt(KEY_NOTIFY_MINUTE, DEFAULT_MINUTE)
            TimePickerDialog(requireContext(), { _, hour, minute ->
                prefs.edit()
                    .putInt(KEY_NOTIFY_HOUR, hour)
                    .putInt(KEY_NOTIFY_MINUTE, minute)
                    .apply()
                updateStudyReminderLabel()
                if (binding.switchHabitReminder.isChecked) scheduleHabitReminder(hour, minute)
                Toast.makeText(requireContext(), "Settings saved", Toast.LENGTH_SHORT).show()
            }, h, m, true).show()
        }
    }

    private fun updatePomodoroDurationsLabel() {
        val work  = timerPrefs.getInt(TIMER_KEY_WORK,  25)
        val short = timerPrefs.getInt(TIMER_KEY_SHORT,  5)
        val long  = timerPrefs.getInt(TIMER_KEY_LONG,  15)
        binding.tvPomodoroDurations.text = "${work}m work · ${short}m short · ${long}m long"
    }

    private fun showPomodoroDurationsDialog() {
        val ctx = requireContext()
        val row = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            setPadding(32, 24, 32, 8)
        }

        fun addPickerColumn(label: String, current: Int, max: Int): NumberPicker {
            val col = android.widget.LinearLayout(ctx).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER_HORIZONTAL
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                )
            }
            col.addView(android.widget.TextView(ctx).apply {
                text = label
                textSize = 12f
                gravity = android.view.Gravity.CENTER
                setPadding(0, 0, 0, 8)
            })
            val picker = NumberPicker(ctx).apply {
                minValue = 1
                maxValue = max
                value = current
                wrapSelectorWheel = false
            }
            col.addView(picker)
            row.addView(col)
            return picker
        }

        val npWork  = addPickerColumn("Work",        timerPrefs.getInt(TIMER_KEY_WORK,  25), 120)
        val npShort = addPickerColumn("Short break", timerPrefs.getInt(TIMER_KEY_SHORT,  5),  60)
        val npLong  = addPickerColumn("Long break",  timerPrefs.getInt(TIMER_KEY_LONG,  15),  60)

        AlertDialog.Builder(ctx)
            .setTitle("Set durations (minutes)")
            .setView(row)
            .setPositiveButton("Save") { _, _ ->
                timerPrefs.edit()
                    .putInt(TIMER_KEY_WORK,  npWork.value.coerceIn(1, 120))
                    .putInt(TIMER_KEY_SHORT, npShort.value.coerceIn(1, 60))
                    .putInt(TIMER_KEY_LONG,  npLong.value.coerceIn(1, 60))
                    .apply()
                updatePomodoroDurationsLabel()
                Toast.makeText(requireContext(), "Settings saved", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateStudyReminderLabel() {
        val h = prefs.getInt(KEY_NOTIFY_HOUR, DEFAULT_HOUR)
        val m = prefs.getInt(KEY_NOTIFY_MINUTE, DEFAULT_MINUTE)
        binding.tvNotificationTime.text = "%02d:%02d".format(h, m)
    }

    // ── Display ──────────────────────────────────────────────────────────────

    private fun setupDisplay() {
        updateFontSizeLabel()
        binding.rowFontSize.setOnClickListener { showFontSizeDialog() }

        updateColorThemeLabel()
        binding.rowColorTheme.setOnClickListener { showColorThemeDialog() }

        binding.switchDarkMode.isChecked = prefs.getBoolean(KEY_DARK_MODE, false)
        binding.switchDarkMode.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(KEY_DARK_MODE, checked).apply()
            AppCompatDelegate.setDefaultNightMode(
                if (checked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
            activity?.recreate()
        }
    }

    private fun updateColorThemeLabel() {
        binding.tvColorThemeValue.text = when (prefs.getString(KEY_COLOR_THEME, "terracotta")) {
            "ocean"    -> "Ocean"
            "forest"   -> "Forest"
            "lavender" -> "Lavender"
            "sunset"   -> "Sunset"
            "rose"     -> "Rose"
            "midnight" -> "Midnight"
            "mint"     -> "Mint"
            else       -> "Terracotta"
        }
    }

    private fun showColorThemeDialog() {
        val options = arrayOf("Terracotta", "Ocean", "Forest", "Lavender", "Sunset", "Rose", "Midnight", "Mint")
        val keys    = arrayOf("terracotta", "ocean", "forest", "lavender", "sunset", "rose", "midnight", "mint")
        val currentKey = prefs.getString(KEY_COLOR_THEME, "terracotta")
        val currentIndex = keys.indexOf(currentKey).takeIf { it >= 0 } ?: 0
        AlertDialog.Builder(requireContext())
            .setTitle("Color theme")
            .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                prefs.edit().putString(KEY_COLOR_THEME, keys[which]).apply()
                updateColorThemeLabel()
                dialog.dismiss()
                activity?.recreate()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateFontSizeLabel() {
        binding.tvFontSizeValue.text = when (prefs.getString(KEY_FONT_SIZE, "medium")) {
            "small" -> "Small"
            "large" -> "Large"
            else -> "Medium"
        }
    }

    private fun showFontSizeDialog() {
        val options = arrayOf("Small", "Medium", "Large")
        val currentIndex = when (prefs.getString(KEY_FONT_SIZE, "medium")) {
            "small" -> 0
            "large" -> 2
            else -> 1
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Font size")
            .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                val key = when (which) { 0 -> "small"; 2 -> "large"; else -> "medium" }
                prefs.edit().putString(KEY_FONT_SIZE, key).commit()
                updateFontSizeLabel()
                dialog.dismiss()
                requireActivity().recreate()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ── Language ─────────────────────────────────────────────────────────────

    private fun setupLanguage() {
        binding.rowLanguage.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val intent = Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                    data = Uri.fromParts("package", requireContext().packageName, null)
                }
                try { startActivity(intent) } catch (e: ActivityNotFoundException) {
                    startActivity(Intent(Settings.ACTION_LOCALE_SETTINGS))
                }
            } else {
                startActivity(Intent(Settings.ACTION_LOCALE_SETTINGS))
            }
        }
    }

    // ── Habits ───────────────────────────────────────────────────────────────

    private fun setupHabits() {
        updateWaterGoalLabel()
        binding.rowWaterGoal.setOnClickListener { showWaterGoalDialog() }
    }

    private fun updateWaterGoalLabel() {
        val goal = waterPrefs.getInt(HabitsViewModel.KEY_WATER_GOAL, HabitsViewModel.DEFAULT_WATER_GOAL)
        binding.tvWaterGoalValue.text = "$goal glasses · ${goal * 250} ml / day"
    }

    private fun showWaterGoalDialog() {
        val current = waterPrefs.getInt(HabitsViewModel.KEY_WATER_GOAL, HabitsViewModel.DEFAULT_WATER_GOAL)
        val options = (HabitsViewModel.MIN_WATER_GOAL..HabitsViewModel.MAX_WATER_GOAL)
            .map { "$it glasses (${it * 250} ml)" }.toTypedArray()
        val currentIndex = (current - HabitsViewModel.MIN_WATER_GOAL).coerceAtLeast(0)
        AlertDialog.Builder(requireContext())
            .setTitle("Daily water goal")
            .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                val newGoal = which + HabitsViewModel.MIN_WATER_GOAL
                waterPrefs.edit().putInt(HabitsViewModel.KEY_WATER_GOAL, newGoal).apply()
                updateWaterGoalLabel()
                dialog.dismiss()
                Toast.makeText(requireContext(), "Settings saved", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ── Data ─────────────────────────────────────────────────────────────────

    private fun setupData() {
        binding.rowClearData.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Clear study records?")
                .setMessage("This will permanently delete all recorded study sessions. This cannot be undone.")
                .setPositiveButton("Continue") { _, _ ->
                    AlertDialog.Builder(requireContext())
                        .setTitle("Are you sure?")
                        .setMessage("All study records will be deleted forever.")
                        .setPositiveButton("Delete") { _, _ ->
                            lifecycleScope.launch {
                                AppDatabase.getDatabase(requireContext()).studySessionDao().deleteAll()
                                Toast.makeText(requireContext(), "Study records cleared", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        binding.rowExportData.setOnClickListener {
            Toast.makeText(requireContext(), "CSV export coming soon", Toast.LENGTH_SHORT).show()
        }
    }

    // ── Notifications ────────────────────────────────────────────────────────

    private fun setupNotifications() {
        binding.switchPomodoroNotif.isChecked = prefs.getBoolean(KEY_POMODORO_NOTIF, true)
        binding.switchPomodoroNotif.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(KEY_POMODORO_NOTIF, checked).apply()
        }

        binding.switchNotifications.isChecked = prefs.getBoolean(KEY_DEADLINE_ENABLED, true)
        binding.switchNotifications.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(KEY_DEADLINE_ENABLED, checked).apply()
            if (!checked) WorkManager.getInstance(requireContext()).cancelAllWorkByTag(TAG_DEADLINE)
        }

        binding.switchHabitReminder.isChecked = prefs.getBoolean(KEY_HABIT_ENABLED, false)
        binding.switchHabitReminder.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(KEY_HABIT_ENABLED, checked).apply()
            if (checked) {
                scheduleHabitReminder(
                    prefs.getInt(KEY_NOTIFY_HOUR, DEFAULT_HOUR),
                    prefs.getInt(KEY_NOTIFY_MINUTE, DEFAULT_MINUTE)
                )
            } else {
                WorkManager.getInstance(requireContext())
                    .cancelAllWorkByTag(HabitReminderWorker.WORK_TAG)
            }
        }
    }

    private fun scheduleHabitReminder(hour: Int, minute: Int) {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val request = PeriodicWorkRequestBuilder<HabitReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(target.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
            .addTag(HabitReminderWorker.WORK_TAG)
            .build()
        WorkManager.getInstance(requireContext()).enqueueUniquePeriodicWork(
            HabitReminderWorker.UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    // ── About ─────────────────────────────────────────────────────────────────

    private fun setupAbout() {
        val versionName = try {
            requireContext().packageManager
                .getPackageInfo(requireContext().packageName, 0).versionName
        } catch (e: Exception) { "1.0" }
        binding.tvAppVersion.text = versionName

        binding.rowRateApp.setOnClickListener {
            val packageName = requireContext().packageName
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))
            } catch (e: ActivityNotFoundException) {
                startActivity(Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=$packageName")))
            }
        }

        binding.rowSendFeedback.setOnClickListener {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:")
                putExtra(Intent.EXTRA_EMAIL, arrayOf(FEEDBACK_EMAIL))
                putExtra(Intent.EXTRA_SUBJECT, "Study Companion Feedback")
            }
            try { startActivity(intent) } catch (e: ActivityNotFoundException) {
                Toast.makeText(requireContext(), "No email app found", Toast.LENGTH_SHORT).show()
            }
        }

        binding.rowGuidebook.setOnClickListener {
            (requireActivity() as MainActivity).showOnboardingGuide()
        }

        binding.rowPrivacyPolicy.setOnClickListener {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(URL_PRIVACY_POLICY)))
        }

        binding.rowTerms.setOnClickListener {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(URL_TERMS)))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val PREFS_NAME = "settings_prefs"
        const val KEY_DISPLAY_NAME = "display_name"
        const val KEY_AGE = "user_age"
        const val KEY_PROFILE_PIC_PATH = "profile_pic_path"
        private const val PROFILE_PIC_FILENAME = "profile_picture.jpg"
        const val KEY_DARK_MODE = "dark_mode"
        const val KEY_FONT_SIZE = "font_size"
        const val KEY_COLOR_THEME = "color_theme"
        const val KEY_POMODORO_NOTIF = "pomodoro_notification"
        const val KEY_DEADLINE_ENABLED = "deadline_notifications_enabled"
        const val KEY_HABIT_ENABLED = "habit_reminder_enabled"
        const val KEY_NOTIFY_HOUR = "notification_hour"
        const val KEY_NOTIFY_MINUTE = "notification_minute"
        private const val DEFAULT_HOUR = 9
        private const val DEFAULT_MINUTE = 0
        const val TAG_DEADLINE = "deadline_reminder"

        // Timer prefs — must match keys used in StudyTimerViewModel
        private const val TIMER_PREFS_NAME = "timer_prefs"

        // Water prefs — must match keys used in HabitsViewModel
        private const val WATER_PREFS_NAME = "water_prefs"
        private const val TIMER_KEY_WORK = "work_minutes"
        private const val TIMER_KEY_SHORT = "short_break_minutes"
        private const val TIMER_KEY_LONG = "long_break_minutes"

        // About
        private const val FEEDBACK_EMAIL = "amberw4@illinois.edu"
        private const val URL_PRIVACY_POLICY = "https://studycompanion.app/privacy"
        private const val URL_TERMS = "https://studycompanion.app/terms"
    }
}
