package com.akheeyy.spendwise.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.akheeyy.spendwise.data.AppDatabase
import com.akheeyy.spendwise.domain.DailyLimit
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val CHANNEL_ID = "spendwise_reminders"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "daily_reminders", ExistingPeriodicWorkPolicy.KEEP, request
        )
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.get(applicationContext)
        val repo = com.akheeyy.spendwise.data.Repository(db)
        repo.ensureSeeded()
        val settings = db.settingsDao().get() ?: return Result.success()
        if (!settings.setupDone) return Result.success()
        val today = LocalDate.now()
        val bills = db.billDao().observeAll().first().filter { it.active }

        ensureChannel()
        val messages = mutableListOf<String>()

        repo.pendingPayday(settings, today)?.let {
            messages += "Salary not confirmed — payday was $it. Open Spend Wise to confirm."
        }
        for (b in bills) {
            val due = b.nextDue
            val daysUntil = java.time.temporal.ChronoUnit.DAYS.between(today, due)
            when {
                daysUntil < 0 -> messages += "Overdue: ${b.name} ${DailyLimit.formatPaise(b.amountPaise)} was due ${due}."
                daysUntil == 0L -> messages += "${b.name} ${DailyLimit.formatPaise(b.amountPaise)} is due today."
                daysUntil <= b.reminderDaysBefore -> messages += "${b.name} ${DailyLimit.formatPaise(b.amountPaise)} due in $daysUntil day(s) on $due."
            }
        }
        if (messages.isNotEmpty()) {
            val notif = NotificationCompat.Builder(applicationContext, ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Spend Wise")
                .setContentText(messages.first())
                .setStyle(NotificationCompat.BigTextStyle().bigText(messages.joinToString("\n")))
                .setAutoCancel(true)
                .build()
            try {
                androidx.core.app.NotificationManagerCompat.from(applicationContext)
                    .notify(1001, notif)
            } catch (e: SecurityException) {
                // POST_NOTIFICATIONS not granted (API 33+) — skip silently.
            }
        }
        return Result.success()
    }

    private fun ensureChannel() {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(ReminderScheduler.CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    ReminderScheduler.CHANNEL_ID, "Bills & payday", NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }
}
