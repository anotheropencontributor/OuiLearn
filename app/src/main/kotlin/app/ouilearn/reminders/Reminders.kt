/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.reminders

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
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.ouilearn.MainActivity
import app.ouilearn.OuiLearnApp
import app.ouilearn.R
import app.ouilearn.data.Settings
import app.ouilearn.ui.AppLanguage
import app.ouilearn.widget.TodayWidget
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

object Reminders {
    private const val WORK_NAME = "daily-reminder"
    const val CHANNEL_ID = "reminders"
    private const val NOTIFICATION_ID = 1
    private const val DAY_MS = 24 * 60 * 60 * 1000L
    private const val DRIFT_MS = 15 * 60 * 1000L

    fun apply(context: Context, settings: Settings) {
        val work = WorkManager.getInstance(context)
        if (!settings.remindersEnabled) {
            work.cancelUniqueWork(WORK_NAME)
            return
        }
        val now = LocalDateTime.now()
        var next = now.with(LocalTime.of(settings.reminderMinutes / 60, settings.reminderMinutes % 60))
        if (!next.isAfter(now)) next = next.plusDays(1)
        val tag = settings.reminderMinutes.toString()
        if (alreadyScheduled(work, tag, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())) return
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
            .addTag(tag)
            .build()
        work.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
    }

    /**
     * Whether the reminder is already set for this time of day. The app applies the settings on every
     * start, and scheduling again then would drop a reminder that Android is running a little late.
     * One that has drifted, after a change to or from summer time or of time zone, is scheduled again.
     */
    private fun alreadyScheduled(work: WorkManager, tag: String, nextAt: Long): Boolean {
        val current = runCatching { work.getWorkInfosForUniqueWork(WORK_NAME).get() }.getOrNull()
            ?.firstOrNull { !it.state.isFinished && tag in it.tags } ?: return false
        if (current.state == WorkInfo.State.RUNNING) return true
        val offset = Math.floorMod(current.nextScheduleTimeMillis - nextAt, DAY_MS)
        return offset <= DRIFT_MS || offset >= DAY_MS - DRIFT_MS
    }

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun show(appContext: Context, due: Int, remainingGoal: Int) {
        // The application context keeps the language it started with; read the current choice.
        val context = AppLanguage.wrap(appContext)
        if (!canNotify(context)) return
        val intent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = if (due > 0) {
            context.resources.getQuantityString(R.plurals.reminder_due, due, due)
        } else {
            context.resources.getQuantityString(R.plurals.reminder_goal, remainingGoal, remainingGoal)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.reminder_title))
            .setContentText(text)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as OuiLearnApp).container
        container.deckReady.first { it }
        // The reminder time is when the learner is meant to look: bring the widget up to date too.
        TodayWidget.refreshNow(applicationContext)
        val settings = container.settings.current()
        if (!settings.remindersEnabled) return Result.success()
        val progress = container.stats.today().first()
        val remaining = settings.dailyGoal - progress.reviewedToday
        if (remaining > 0 && (progress.dueNow > 0 || progress.newAvailable > 0)) {
            Reminders.show(applicationContext, progress.dueNow, remaining)
        }
        return Result.success()
    }
}
