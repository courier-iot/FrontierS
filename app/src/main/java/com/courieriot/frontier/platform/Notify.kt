package com.courieriot.frontier.platform

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.courieriot.frontier.MainActivity
import com.courieriot.frontier.R
import java.util.concurrent.TimeUnit

/**
 * Opt-in reminders, using Android's own notifications (no Google services). When the app goes into the
 * background we schedule one-off reminders (bag full, idle gains capped, furnaces finished); coming back
 * cancels them.
 */
object Notify {
    private const val CHANNEL = "frontier_idle"
    private const val TAG = "frontier_reminder"

    data class Reminder(val key: String, val delayMs: Long, val title: String, val text: String)

    fun canPost(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun schedule(ctx: Context, reminders: List<Reminder>) {
        val wm = WorkManager.getInstance(ctx)
        for (r in reminders) {
            if (r.delayMs <= 0) continue
            val req = OneTimeWorkRequestBuilder<NotifyWorker>()
                .setInitialDelay(r.delayMs, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf("title" to r.title, "text" to r.text, "id" to r.key.hashCode()))
                .addTag(TAG)
                .build()
            wm.enqueueUniqueWork("reminder_${r.key}", ExistingWorkPolicy.REPLACE, req)
        }
    }

    fun cancelAll(ctx: Context) {
        runCatching { WorkManager.getInstance(ctx).cancelAllWorkByTag(TAG) }
    }

    internal fun show(ctx: Context, id: Int, title: String, text: String) {
        if (!canPost(ctx) || !Settings.notifyOn(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Idle reminders", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_frontier)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }
}

class NotifyWorker(ctx: android.content.Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        Notify.show(
            applicationContext,
            inputData.getInt("id", 1),
            inputData.getString("title") ?: "Frontier S",
            inputData.getString("text") ?: "",
        )
        return Result.success()
    }
}
