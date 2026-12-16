package com.compsavvy.comprioz.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.compsavvy.comprioz.ComPrioZApp
import com.compsavvy.comprioz.MainActivity
import com.compsavvy.comprioz.R
import com.compsavvy.comprioz.data.AppDatabase
import com.compsavvy.comprioz.data.Task
import com.compsavvy.comprioz.data.TaskOps
import com.compsavvy.comprioz.data.isDone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val EXTRA_ID = "task_id"
private const val EXTRA_TITLE = "task_title"
private const val EXTRA_MINUTES = "minutes_before"
private const val ACTION_COMPLETE = "com.compsavvy.comprioz.COMPLETE"
private const val ACTION_SNOOZE = "com.compsavvy.comprioz.SNOOZE"
private const val SNOOZE_SLOT = 9

object ReminderScheduler {

    /** Minutes before the deadline, per priority (P1..P5). */
    private val offsets = mapOf(
        1 to listOf(24 * 60L, 60L, 15L, 0L),
        2 to listOf(60L, 0L),
        3 to listOf(30L, 0L),
        4 to listOf(0L),
        5 to emptyList(),
    )

    fun canExact(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        } else true

    fun schedule(context: Context, task: Task) {
        cancel(context, task.id)
        val due = task.dueAt ?: return
        if (task.isDone() || task.deleted || task.id == 0L) return
        val now = System.currentTimeMillis()
        (offsets[task.priority] ?: listOf(0L)).forEachIndexed { index, minutes ->
            val at = due - minutes * 60_000L
            if (at > now) setAlarm(context, at, reminderIntent(context, task.id, index, task.title, minutes))
        }
    }

    fun snooze(context: Context, id: Long, title: String, minutes: Int) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        setAlarm(context, at, reminderIntent(context, id, SNOOZE_SLOT, title, 0L))
    }

    fun cancel(context: Context, id: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        for (slot in 0..SNOOZE_SLOT) {
            val pi = PendingIntent.getBroadcast(
                context, requestCode(id, slot), Intent(context, ReminderReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun setAlarm(context: Context, at: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        try {
            if (canExact(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun reminderIntent(context: Context, id: Long, slot: Int, title: String, minutes: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_MINUTES, minutes)
        return PendingIntent.getBroadcast(
            context, requestCode(id, slot), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun requestCode(id: Long, slot: Int): Int = (id * 10 + slot).toInt()
}

object Notifier {
    fun show(context: Context, id: Long, title: String, minutesBefore: Long) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val text = when {
            minutesBefore <= 0L -> "Due now"
            minutesBefore < 60L -> "Due in $minutesBefore minutes"
            minutesBefore < 1440L -> "Due in ${minutesBefore / 60} hour(s)"
            else -> "Due in ${minutesBefore / 1440} day(s)"
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            context, id.toInt(),
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            flags
        )
        fun action(name: String, code: Int) = PendingIntent.getBroadcast(
            context, (id * 10 + code).toInt(),
            Intent(context, ActionReceiver::class.java).setAction(name)
                .putExtra(EXTRA_ID, id).putExtra(EXTRA_TITLE, title),
            flags
        )
        val notification = NotificationCompat.Builder(context, ComPrioZApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF084BFF.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "Complete", action(ACTION_COMPLETE, 7))
            .addAction(0, "Snooze 10 min", action(ACTION_SNOOZE, 8))
            .build()
        NotificationManagerCompat.from(context).notify(id.toInt(), notification)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1L)
        if (id < 0) return
        Notifier.show(
            context, id,
            intent.getStringExtra(EXTRA_TITLE) ?: "Task reminder",
            intent.getLongExtra(EXTRA_MINUTES, 0L)
        )
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1L)
        if (id < 0) return
        NotificationManagerCompat.from(context).cancel(id.toInt())
        when (intent.action) {
            ACTION_SNOOZE -> ReminderScheduler.snooze(context, id, intent.getStringExtra(EXTRA_TITLE) ?: "Task reminder", 10)
            ACTION_COMPLETE -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        AppDatabase.get(context).tasks().get(id)?.let { TaskOps.complete(context, it) }
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}

/** Restores reminders after a reboot or an app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AppDatabase.get(context).tasks().pendingWithDue().forEach { ReminderScheduler.schedule(context, it) }
            } finally {
                pending.finish()
            }
        }
    }
}
