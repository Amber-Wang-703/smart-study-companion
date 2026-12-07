package com.amber.studycompanion

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class StudyCompanionApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel("deadlines", "Deadline Reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Reminds you the day before an assignment is due"
                }
            )
            manager.createNotificationChannel(
                NotificationChannel("reviews", "Spaced Review Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Reminds you to review material at optimal spaced intervals"
                }
            )
            manager.createNotificationChannel(
                NotificationChannel("habits", "Daily Habit Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Daily reminder to check off your habits"
                }
            )
        }
    }
}
