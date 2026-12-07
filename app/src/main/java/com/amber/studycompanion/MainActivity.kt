package com.amber.studycompanion

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import com.amber.studycompanion.databinding.ActivityMainBinding
import com.amber.studycompanion.reward.RewardManager
import com.amber.studycompanion.ui.onboarding.OnboardingOverlayView
import com.amber.studycompanion.ui.settings.SettingsFragment

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController

    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences(SettingsFragment.PREFS_NAME, Context.MODE_PRIVATE)
        val scale = when (prefs.getString(SettingsFragment.KEY_FONT_SIZE, "medium")) {
            "small" -> 0.85f
            "large" -> 1.15f
            else -> 1.0f
        }
        val config = Configuration(newBase.resources.configuration)
        config.fontScale = scale
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun applyOverrideConfiguration(overrideConfig: Configuration?) {
        val prefs = getSharedPreferences(SettingsFragment.PREFS_NAME, MODE_PRIVATE)
        val scale = when (prefs.getString(SettingsFragment.KEY_FONT_SIZE, "medium")) {
            "small" -> 0.85f
            "large" -> 1.15f
            else -> 1.0f
        }
        val config = overrideConfig ?: Configuration()
        config.fontScale = scale
        super.applyOverrideConfiguration(config)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = getSharedPreferences(SettingsFragment.PREFS_NAME, MODE_PRIVATE)

        // Apply color theme before super.onCreate so the theme is set before any view inflation
        when (prefs.getString(SettingsFragment.KEY_COLOR_THEME, "terracotta")) {
            "ocean"    -> setTheme(R.style.Theme_SmartStudyCompanion_Ocean)
            "forest"   -> setTheme(R.style.Theme_SmartStudyCompanion_Forest)
            "lavender" -> setTheme(R.style.Theme_SmartStudyCompanion_Lavender)
            "sunset"   -> setTheme(R.style.Theme_SmartStudyCompanion_Sunset)
            "rose"     -> setTheme(R.style.Theme_SmartStudyCompanion_Rose)
            "midnight" -> setTheme(R.style.Theme_SmartStudyCompanion_Midnight)
            "mint"     -> setTheme(R.style.Theme_SmartStudyCompanion_Mint)
        }

        AppCompatDelegate.setDefaultNightMode(
            if (prefs.getBoolean(SettingsFragment.KEY_DARK_MODE, false))
                AppCompatDelegate.MODE_NIGHT_YES
            else
                AppCompatDelegate.MODE_NIGHT_NO
        )

        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        createNotificationChannels()
        checkEarlyBird()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController

        binding.bottomNavView.setOnItemSelectedListener { item ->
            if (item.itemId == navController.currentDestination?.id) return@setOnItemSelectedListener true
            navController.popBackStack(R.id.navigation_home, false)
            if (item.itemId != R.id.navigation_home) {
                navController.navigate(item.itemId)
            }
            true
        }

        binding.bottomNavView.setOnItemReselectedListener { item ->
            // On a sub-screen (e.g. Spaced Reviews) the Home tab stays checked, so tapping it
            // triggers reselection instead of selection. Navigate back if destinations don't match.
            if (navController.currentDestination?.id != item.itemId) {
                navController.popBackStack(R.id.navigation_home, false)
                if (item.itemId != R.id.navigation_home) {
                    navController.navigate(item.itemId)
                }
            }
        }

        var onboardingTriggered = false
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val item = binding.bottomNavView.menu.findItem(destination.id)
            if (item != null) {
                item.isChecked = true
            } else {
                binding.bottomNavView.menu.findItem(R.id.navigation_home)?.isChecked = true
            }

            if (destination.id == R.id.navigation_home && !onboardingTriggered) {
                onboardingTriggered = true
                // Two posts: first waits for fragment to inflate, second for layout pass to finish
                binding.root.post { binding.root.post { maybeStartOnboarding() } }
            }
        }
    }

    private fun maybeStartOnboarding() {
        val prefs = getSharedPreferences(ONBOARDING_PREFS, MODE_PRIVATE)
        if (prefs.getBoolean(ONBOARDING_KEY, false)) return
        showOnboardingOverlay(markCompleted = true)
    }

    fun showOnboardingGuide() {
        navController.popBackStack(R.id.navigation_home, false)
        binding.root.post { binding.root.post { showOnboardingOverlay(markCompleted = false) } }
    }

    private fun showOnboardingOverlay(markCompleted: Boolean) {
        val navMenuView = binding.bottomNavView.getChildAt(0) as? ViewGroup

        // Bottom nav menu order: Courses(0), Assignments(1), Home(2), Habits(3), Settings(4)
        val steps = listOf(
            OnboardingOverlayView.Step(
                title = "Upcoming Deadlines",
                description = "See your assignments due soon — sorted by due date so you never miss one.",
                targetViewFinder = { window.decorView.findViewById(R.id.tvUpcomingDeadlinesHeader) }
            ),
            OnboardingOverlayView.Step(
                title = "Study Timer",
                description = "Start a Pomodoro session to stay focused. Tap the timer to adjust work and break lengths.",
                targetViewFinder = { window.decorView.findViewById(R.id.cardStudyTimer) }
            ),
            OnboardingOverlayView.Step(
                title = "Assignments",
                description = "Add and manage your assignments here. Set due dates, priorities, and sub-tasks.",
                targetViewFinder = { navMenuView?.getChildAt(1) }
            ),
            OnboardingOverlayView.Step(
                title = "Courses",
                description = "Organize your subjects and courses. Each gets a unique color for easy identification.",
                targetViewFinder = { navMenuView?.getChildAt(0) }
            ),
            OnboardingOverlayView.Step(
                title = "Habits",
                description = "Track daily habits like water intake and routines. Build streaks and stay consistent.",
                targetViewFinder = { navMenuView?.getChildAt(3) }
            ),
            OnboardingOverlayView.Step(
                title = "Settings",
                description = "Customize themes, font size, language, and notifications to suit your style.",
                targetViewFinder = { navMenuView?.getChildAt(4) }
            ),
            OnboardingOverlayView.Step(
                title = "You're all set! Let's start studying 🎉",
                description = "Everything is ready. Explore the app and make the most of your study sessions.",
                targetViewFinder = { null }
            )
        )

        val overlay = OnboardingOverlayView(this)
        binding.root.addView(
            overlay,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        overlay.onComplete = {
            if (markCompleted) {
                getSharedPreferences(ONBOARDING_PREFS, MODE_PRIVATE)
                    .edit().putBoolean(ONBOARDING_KEY, true).apply()
            }
        }
        overlay.show(steps)
    }

    private fun checkEarlyBird() {
        val result = RewardManager.checkEarlyBird(this)
        if (result.newBadgeIds.isEmpty()) return
        // Show badge popup after the first layout pass
        binding.root.post {
            val badgeId = result.newBadgeIds.firstOrNull() ?: return@post
            val badge = com.amber.studycompanion.reward.BadgeInfo.fromId(badgeId) ?: return@post
            val dp = resources.displayMetrics.density
            val layout = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER
                setPadding((24 * dp).toInt(), (24 * dp).toInt(), (24 * dp).toInt(), (16 * dp).toInt())
            }
            layout.addView(android.widget.TextView(this).apply {
                text = "🏆 Achievement Unlocked!"; textSize = 14f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                gravity = android.view.Gravity.CENTER
                setPadding(0, 0, 0, (12 * dp).toInt())
            })
            layout.addView(android.widget.TextView(this).apply {
                text = badge.icon; textSize = 64f; gravity = android.view.Gravity.CENTER
                setPadding(0, 0, 0, (8 * dp).toInt())
            })
            layout.addView(android.widget.TextView(this).apply {
                text = badge.name; textSize = 20f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                gravity = android.view.Gravity.CENTER; setPadding(0, 0, 0, (6 * dp).toInt())
            })
            layout.addView(android.widget.TextView(this).apply {
                text = badge.description; textSize = 13f; gravity = android.view.Gravity.CENTER
                setTextColor(android.graphics.Color.parseColor("#888888"))
            })
            android.app.AlertDialog.Builder(this)
                .setView(layout)
                .setPositiveButton("Awesome!", null)
                .show()
        }
    }

    companion object {
        private const val ONBOARDING_PREFS = "onboarding_prefs"
        private const val ONBOARDING_KEY   = "onboarding_completed"
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            listOf(
                NotificationChannel("deadlines", "Deadline Reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Alerts for assignments due the next day"
                },
                NotificationChannel("habits", "Habit Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Daily reminders to check off your habits"
                },
                NotificationChannel("reviews", "Review Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Spaced repetition review notifications"
                },
                NotificationChannel("pomodoro", "Pomodoro Timer", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Alerts when a work or break phase ends"
                }
            ).forEach { manager.createNotificationChannel(it) }
        }
    }
}
