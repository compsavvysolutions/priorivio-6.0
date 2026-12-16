package com.compsavvy.comprioz

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class ComPrioZApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL_ID, "Task reminders", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Reminders for your ComPrioZ tasks"
            enableVibration(true)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "comprioz_reminders"
    }
}
