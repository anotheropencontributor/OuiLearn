/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
 *
 * Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
 * the GPL allows.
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
import app.ouilearn.OuiLearnActivity
import app.ouilearn.OuiLearnApp
import app.ouilearn.R
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.Settings
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.wrap
import app.ouilearn.widget.TodayWidget
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

object Reminders {
    private const val LEGACY_WORK_NAME = "daily-reminder"
    private const val SLOT_PREFIX = "daily-reminder-"
    private const val SLOT_TAG = "daily-reminder-slot"
    const val CHANNEL_ID = "reminders"
    private const val NOTIFICATION_ID = 1
    private const val DAY_MS = 24 * 60 * 60 * 1000L
    private const val DRIFT_MS = 15 * 60 * 1000L

    fun apply(context: Context, settings: Settings) {
        val work = WorkManager.getInstance(context)
        // Always clear the pre-multi-reminder single job so it never double-fires.
        work.cancelUniqueWork(LEGACY_WORK_NAME)
        if (!settings.remindersEnabled) {
            work.cancelAllWorkByTag(SLOT_TAG)
            return
        }
        val desired = settings.reminderTimes
            .map { it.coerceIn(0, 24 * 60 - 1) }
            .distinct()
            .sorted()
            .take(5)
            .ifEmpty { listOf(settings.reminderMinutes.coerceIn(0, 24 * 60 - 1)) }
        val desiredTags = desired.map { "time-$it" }.toSet()
        val existing = runCatching { work.getWorkInfosByTag(SLOT_TAG).get() }.getOrNull().orEmpty()
        existing.filter { !it.state.isFinished && it.tags.none { tag -> tag in desiredTags } }
            .forEach { work.cancelWorkById(it.id) }

        val zone = ZoneId.systemDefault()
        val nowZoned = java.time.ZonedDateTime.now(zone)
        val now = nowZoned.toLocalDateTime()
        val nowMs = nowZoned.toInstant().toEpochMilli()
        desired.forEach { minutes ->
            val workName = "$SLOT_PREFIX$minutes"
            val tag = "time-$minutes"
            var next = now.with(LocalTime.of(minutes / 60, minutes % 60))
            if (!next.isAfter(now)) next = next.plusDays(1)
            val nextAt = next.atZone(zone).toInstant().toEpochMilli()
            if (alreadyScheduled(work, workName, tag, nextAt)) return@forEach
            val delayMs = (nextAt - nowMs).coerceAtLeast(0L)
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .addTag(SLOT_TAG)
                .addTag(tag)
                .build()
            work.enqueueUniquePeriodicWork(workName, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
        }
    }

    /**
     * Whether the reminder is already set for this time of day. The app applies the settings on every
     * start, and scheduling again then would drop a reminder that Android is running a little late.
     * One that has drifted, after a change to or from summer time or of time zone, is scheduled again.
     */
    private fun alreadyScheduled(work: WorkManager, workName: String, tag: String, nextAt: Long): Boolean {
        val current = runCatching { work.getWorkInfosForUniqueWork(workName).get() }.getOrNull()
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
        val context = AppLanguage.wrap(appContext)
        val text = if (due > 0) {
            context.resources.getQuantityString(R.plurals.reminder_due, due, due)
        } else {
            context.resources.getQuantityString(R.plurals.reminder_goal, remainingGoal, remainingGoal)
        }
        showText(appContext, text)
    }

    /** A reminder that lists what is left of today's routine, such as "Le or la: 15, Conjugation: 20". */
    fun showRoutine(appContext: Context, left: List<Pair<RoutineKind, Int>>) {
        if (left.isEmpty()) return
        val context = AppLanguage.wrap(appContext)
        val items = left.joinToString(", ") { (kind, n) ->
            context.getString(R.string.routine_reminder_item, context.getString(kindName(kind)), n)
        }
        showText(appContext, context.getString(R.string.routine_reminder_left, items))
    }

    private fun showText(appContext: Context, text: String) {
        // The application context keeps the language it started with; read the current choice.
        val context = AppLanguage.wrap(appContext)
        if (!canNotify(context)) return
        val intent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, OuiLearnActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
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
        val routine = settings.routine
        if (routine.enabled) {
            // With a routine, the reminder says what is left of it, and stays quiet on rest days if asked.
            val today = withTimeoutOrNull(15_000) { container.routine.today.filterNotNull().first() }
                ?: return Result.success()
            if (!today.status.routineDay && routine.remindOnRoutineDaysOnly) return Result.success()
            if (today.status.routineDay) {
                Reminders.showRoutine(applicationContext, today.status.remaining.map { it.item.kind to it.left })
                return Result.success()
            }
        }
        val progress = container.stats.today().first()
        val remaining = settings.dailyGoal - progress.reviewedToday
        if (remaining > 0 && (progress.dueNow > 0 || progress.newAvailable > 0)) {
            Reminders.show(applicationContext, progress.dueNow, remaining)
        }
        return Result.success()
    }
}

/** The name of a routine item in the reminder (the same words as on the routine card). */
private fun kindName(kind: RoutineKind): Int = when (kind) {
    RoutineKind.Reviews -> R.string.routine_kind_reviews
    RoutineKind.NewWords -> R.string.routine_kind_new_words
    RoutineKind.LeOuLa -> R.string.routine_kind_gender
    RoutineKind.Conjugation -> R.string.routine_kind_conjugation
    RoutineKind.Expressions -> R.string.routine_kind_expressions
    RoutineKind.Constructions -> R.string.routine_kind_constructions
    RoutineKind.LinkingWords -> R.string.routine_kind_linking
    RoutineKind.Lessons -> R.string.routine_kind_lessons
    RoutineKind.Readings -> R.string.routine_kind_readings
    RoutineKind.Mistakes -> R.string.routine_kind_mistakes
    RoutineKind.Situations -> R.string.routine_kind_situations
}
