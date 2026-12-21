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
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.ouilearn.OuiLearnActivity
import app.ouilearn.OuiLearnApp
import app.ouilearn.R
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.AutoBackup
import app.ouilearn.data.AutoBackupSchedule
import app.ouilearn.data.Settings
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.wrap
import app.ouilearn.widget.TodayWidget
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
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
    private const val REALIGN_DELAY_MS = 60 * 1000L
    const val REALIGN_WORK_NAME = "daily-reminder-realign"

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

        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val nowMs = now.toInstant().toEpochMilli()
        desired.forEach { minutes ->
            val workName = "$SLOT_PREFIX$minutes"
            val tag = "time-$minutes"
            val nextAt = nextAt(now, minutes)
            if (alreadyScheduled(work, workName, tag, nextAt, nowMs)) return@forEach
            val delayMs = (nextAt - nowMs).coerceAtLeast(0L)
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .addTag(SLOT_TAG)
                .addTag(tag)
                .build()
            work.enqueueUniquePeriodicWork(workName, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
        }
    }

    /** The next time the clock reads [minutes] after midnight, in [now]'s time zone. A time the clocks skip comes an hour later. */
    internal fun nextAt(now: ZonedDateTime, minutes: Int): Long {
        val today = now.toLocalDate().atTime(LocalTime.of(minutes / 60, minutes % 60)).atZone(now.zone)
        return (if (today.isAfter(now)) today else today.toLocalDateTime().plusDays(1).atZone(now.zone)).toInstant().toEpochMilli()
    }

    /**
     * Whether the reminder is already set for this time of day. The app applies the settings on every
     * start, and scheduling again then would drop a reminder that Android is running a little late.
     * One that has drifted, after a change to or from summer time or of time zone, is scheduled again.
     */
    private fun alreadyScheduled(work: WorkManager, workName: String, tag: String, nextAt: Long, now: Long): Boolean {
        val current = runCatching { work.getWorkInfosForUniqueWork(workName).get() }.getOrNull()
            ?.firstOrNull { !it.state.isFinished && tag in it.tags } ?: return false
        return keep(current.state, current.nextScheduleTimeMillis, nextAt, now)
    }

    /**
     * Whether a job in [state], due at [scheduled], can stay for the reminder time [nextAt]. One that
     * is running, or already due and held back by Android to save battery, stays: scheduling it again
     * would move today's reminder to tomorrow. The realign after it runs sets its time right. One
     * left days ahead by a clock that was set ahead and back goes, though its hour is right.
     */
    internal fun keep(state: WorkInfo.State, scheduled: Long, nextAt: Long, now: Long): Boolean = when {
        state == WorkInfo.State.RUNNING -> true
        state == WorkInfo.State.ENQUEUED && scheduled <= now -> true
        AutoBackupSchedule.isStranded(scheduled, now) -> false
        else -> onTime(scheduled, nextAt)
    }

    /** Whether a daily job due at [scheduled] comes within a quarter of an hour of the reminder time [nextAt], on whatever day. */
    internal fun onTime(scheduled: Long, nextAt: Long): Boolean {
        val offset = Math.floorMod(scheduled - nextAt, DAY_MS)
        return offset <= DRIFT_MS || offset >= DAY_MS - DRIFT_MS
    }

    /**
     * Checks the reminders against the clock again in a minute. A daily job repeats every 24 hours
     * from when it last ran, so it would keep a change to or from summer time, or a run Android held
     * back, until the app next started. The reminder runs this after each time it comes, and so does
     * a change of the time or the time zone ([ClockChangeReceiver]).
     */
    fun realignSoon(context: Context, delayMs: Long = REALIGN_DELAY_MS) {
        val request = OneTimeWorkRequestBuilder<RealignWorker>().setInitialDelay(delayMs, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork(REALIGN_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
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
    override suspend fun doWork(): Result = try {
        remind()
    } finally {
        // The next run is 24 hours from this one, which a change of the clocks puts off the hour.
        Reminders.realignSoon(applicationContext)
    }

    private suspend fun remind(): Result {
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

/** Schedules the reminders, and the daily backup, again for the clock as it is now. */
class RealignWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as OuiLearnApp).container
        val settings = container.settings.current()
        Reminders.apply(applicationContext, settings)
        AutoBackup.apply(applicationContext, settings)
        return Result.success()
    }
}

/**
 * Hears that the time or the time zone was changed, by hand or by the network on arrival somewhere
 * else, and has the reminders follow the clock. Android sends these to apps that list them even
 * when they aren't running.
 */
class ClockChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_TIMEZONE_CHANGED || intent.action == Intent.ACTION_TIME_CHANGED) {
            Reminders.realignSoon(context, delayMs = 0)
        }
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
