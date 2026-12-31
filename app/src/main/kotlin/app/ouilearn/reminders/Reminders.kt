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
import android.app.AlarmManager
import android.app.Notification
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
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.ouilearn.OuiLearnActivity
import app.ouilearn.OuiLearnApp
import app.ouilearn.R
import app.ouilearn.AppContainer
import app.ouilearn.core.routine.ItemStatus
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.AutoBackup
import app.ouilearn.data.AutoBackupSchedule
import app.ouilearn.data.DataServices
import app.ouilearn.data.ReminderSchedule
import app.ouilearn.data.ReminderSchedule.Says
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDay
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.Launch
import app.ouilearn.ui.routine.REMINDER_STEPS
import app.ouilearn.ui.routine.nameOf
import app.ouilearn.ui.now
import app.ouilearn.widget.TodayWidget
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The daily reminders. A WorkManager job for each time of day brings them. Android holds jobs back
 * while a phone lies still, so an alarm for the next one comes beside them, and whichever is first
 * shows it ([remind]). From Android 12 the alarm can be up to an hour late: an exact one would need a permission.
 */
object Reminders {
    private const val LEGACY_WORK_NAME = "daily-reminder"
    private const val SLOT_PREFIX = "daily-reminder-"
    private const val SLOT_TAG = "daily-reminder-slot"
    const val CHANNEL_ID = "reminders"
    private const val NOTIFICATION_ID = 1
    private const val DAY_MS = 24 * 60 * 60 * 1000L
    private const val DRIFT_MS = 15 * 60 * 1000L
    private const val EXACT_MS = 60 * 1000L
    private const val REALIGN_DELAY_MS = 60 * 1000L
    const val REALIGN_WORK_NAME = "daily-reminder-realign"
    const val CLOCK_WORK_NAME = "daily-reminder-clock"
    internal const val CLOCK_CHANGED = "clock-changed"
    private const val MEMORY = "reminders"
    private const val LAST = "last"
    private val EARLY = Duration.ofMinutes(5)
    private val STRAY = Duration.ofHours(2)
    private val reminding = Mutex()

    /** Schedules the reminders [settings] ask for. With [clockChanged], also those that seem to be on time: see [keep]. */
    fun apply(context: Context, settings: Settings, clockChanged: Boolean = false) {
        val work = WorkManager.getInstance(context)
        // Always clear the pre-multi-reminder single job so it never double-fires.
        work.cancelUniqueWork(LEGACY_WORK_NAME)
        setAlarm(context, settings)
        if (!settings.remindersEnabled) {
            work.cancelAllWorkByTag(SLOT_TAG)
            context.getSharedPreferences(MEMORY, Context.MODE_PRIVATE).edit { clear() }
            return
        }
        val desired = ReminderSchedule.times(settings)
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
            if (alreadyScheduled(work, workName, tag, nextAt, nowMs, clockChanged)) return@forEach
            val delayMs = (nextAt - nowMs).coerceAtLeast(0L)
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .addTag(SLOT_TAG)
                .addTag(tag)
                .build()
            work.enqueueUniquePeriodicWork(workName, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, request)
        }
    }

    /** Sets the alarm for the next reminder, in place of the one before. */
    private fun setAlarm(context: Context, settings: Settings) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val alarm = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderAlarmReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (!settings.remindersEnabled) return alarms.cancel(alarm)
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val at = ReminderSchedule.times(settings).minOf { nextAt(now, it) }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            // These versions could put any other alarm off for hours, to go with one of another app.
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm)
        }
    }

    /** The next time the clock reads [minutes] after midnight, in [now]'s time zone. A time the clocks skip comes an hour later. */
    internal fun nextAt(now: ZonedDateTime, minutes: Int): Long {
        val today = at(now.toLocalDate(), minutes, now.zone)
        return (if (today.isAfter(now)) today else at(now.toLocalDate().plusDays(1), minutes, now.zone)).toInstant().toEpochMilli()
    }

    /** The reminder a job or an alarm at [now] is for: the last of the [times] to come round, or one due in a few minutes. */
    internal fun due(now: ZonedDateTime, times: List<Int>): ZonedDateTime {
        val soon = now.plus(EARLY)
        return times.maxOf { minutes ->
            at(soon.toLocalDate(), minutes, now.zone).takeUnless { it.isAfter(soon) } ?: at(soon.toLocalDate().minusDays(1), minutes, now.zone)
        }
    }

    private fun at(date: LocalDate, minutes: Int, zone: ZoneId): ZonedDateTime = date.atTime(LocalTime.of(minutes / 60, minutes % 60)).atZone(zone)

    /**
     * Whether the reminder is already set for this time of day. The app applies the settings on every
     * start, and scheduling again then would drop a reminder that Android is running a little late.
     * One that has drifted, after a change to or from summer time or of time zone, is scheduled again.
     */
    private fun alreadyScheduled(work: WorkManager, workName: String, tag: String, nextAt: Long, now: Long, clockChanged: Boolean): Boolean {
        val current = runCatching { work.getWorkInfosForUniqueWork(workName).get() }.getOrNull()
            ?.firstOrNull { !it.state.isFinished && tag in it.tags } ?: return false
        return keep(current.state, current.nextScheduleTimeMillis, nextAt, now, clockChanged)
    }

    /**
     * Whether a job in [state], due at [scheduled], can stay for the reminder time [nextAt]. One that
     * is running, or already due and held back by Android to save battery, stays: scheduling it again
     * would move today's reminder to tomorrow. The realign after it runs sets its time right. One
     * left days ahead by a clock that was set ahead and back goes, though its hour is right. So does
     * any other after the clock itself was set ([clockChanged]), and one that is hours overdue by the
     * new clock: Android waits for as long as it was told to, whatever the clock says in the meantime.
     */
    internal fun keep(state: WorkInfo.State, scheduled: Long, nextAt: Long, now: Long, clockChanged: Boolean = false): Boolean = when {
        state == WorkInfo.State.RUNNING -> true
        state == WorkInfo.State.ENQUEUED && scheduled <= now -> !clockChanged || now - scheduled <= STRAY.toMillis()
        clockChanged || AutoBackupSchedule.isStranded(scheduled, now) -> false
        else -> onTime(scheduled, nextAt, now)
    }

    /**
     * Whether a daily job due at [scheduled] comes at the reminder time [nextAt], on whatever day. One
     * about to run may be a quarter of an hour off, since a new one would wait until tomorrow. Any
     * other keeps to the minute, or each day would be as late as the one before.
     */
    internal fun onTime(scheduled: Long, nextAt: Long, now: Long): Boolean {
        val most = if (scheduled - now <= DRIFT_MS) DRIFT_MS else EXACT_MS
        val offset = Math.floorMod(scheduled - nextAt, DAY_MS)
        return offset <= most || offset >= DAY_MS - most
    }

    /**
     * Checks the reminders against the clock again in a minute. A daily job repeats every 24 hours
     * from when it last ran, so it would keep a change to or from summer time, or a run Android held
     * back, until the app next started. The reminder runs this after each time it comes, and so do
     * a change of the time ([clockChanged]) or the time zone, and a restart ([ClockChangeReceiver]).
     */
    fun realignSoon(context: Context, delayMs: Long = REALIGN_DELAY_MS, clockChanged: Boolean = false) {
        val request = OneTimeWorkRequestBuilder<RealignWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(CLOCK_CHANGED to clockChanged))
            .build()
        // Under a name of its own, so a check without the change can't take its place before it has run.
        WorkManager.getInstance(context).enqueueUniqueWork(if (clockChanged) CLOCK_WORK_NAME else REALIGN_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** As `reminderItem` words it for the other systems, from the strings Android has in the chosen language. */
    private suspend fun item(context: Context, left: ItemStatus, data: DataServices): String {
        val step = left.item.step
        val name = data.nameOf(step, french = context.resources.configuration.locales[0].language == "fr")
        return when {
            name != null && step.kind == RoutineKind.NamedLesson -> context.getString(R.string.routine_line_lesson, name)
            name != null && step.kind == RoutineKind.NamedText -> context.getString(R.string.routine_line_text, name)
            else -> context.getString(R.string.routine_reminder_item, name ?: context.getString(kindName(step.kind)), left.left)
        }
    }

    fun canNotify(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Takes away the reminder that was shown last. */
    fun clear(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)

    /**
     * Shows the reminder that is due, unless nothing is left to do or the app is open. The alarm and
     * the job both come here, and the second one finds it done.
     */
    suspend fun remind(app: OuiLearnApp, container: AppContainer, settings: Settings) = reminding.withLock {
        if (!settings.remindersEnabled) return@withLock
        val due = due(ZonedDateTime.now(ZoneId.systemDefault()), ReminderSchedule.times(settings)).toLocalDateTime().toString()
        val memory = app.getSharedPreferences(MEMORY, Context.MODE_PRIVATE)
        if (memory.getString(LAST, null) == due) return@withLock
        val today = if (settings.routine.enabled) container.routine.now() else null
        val says = ReminderSchedule.saysNow(settings, today, container.stats.today().first()).takeIf { app.shown == null }
        val notification = says?.let { notification(app, it, container, settings.dayStartHour) }
        // Nothing waits between the two, so a run that is cut short did both or neither.
        memory.edit(commit = true) { putString(LAST, due) }
        if (notification == null || !canNotify(app)) return@withLock
        try {
            NotificationManagerCompat.from(app).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    /** What the alarm does: sets the next one, and shows this one. */
    internal suspend fun onAlarm(app: OuiLearnApp) {
        val container = app.openAgain() ?: return
        val settings = container.settings.current()
        setAlarm(app, settings)
        if (!settings.remindersEnabled) return
        // Set for the time zone the phone was in before: the next one goes by the new clock.
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        if (due(now, ReminderSchedule.times(settings)).isBefore(now.minus(STRAY))) return
        container.deckReady.first { it }
        remind(app, container, settings)
    }

    private suspend fun notification(appContext: Context, says: Says, data: DataServices, dayStartHour: Int): Notification {
        // The application context keeps the language it started with; read the current choice.
        val context = AppLanguage.now(appContext)
        val text = when (says) {
            is Says.RoutineLeft -> {
                val items = says.items.take(REMINDER_STEPS).map { item(context, it, data) }
                val more = says.items.size - items.size
                if (more == 0) context.getString(R.string.routine_reminder_left, items.joinToString(", "))
                else context.resources.getQuantityString(R.plurals.routine_reminder_more, more, *items.toTypedArray(), more)
            }
            is Says.Due -> context.resources.getQuantityString(R.plurals.reminder_due, says.cards, says.cards)
            is Says.Goal -> context.resources.getQuantityString(R.plurals.reminder_goal, says.left, says.left)
        }
        val intent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, OuiLearnActivity::class.java).putExtra(Launch.EXTRA_TODAY, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val now = System.currentTimeMillis()
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.reminder_title))
            .setContentText(text)
            // The names of lessons and texts don't fit on one line. Opened out, the notification shows all of the text.
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(intent)
            .setAutoCancel(true)
            // Someone can let reminders through Do Not Disturb. What is left of today is wrong tomorrow.
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setTimeoutAfter(StudyDay(dayStartHour).end(now) - now)
            .build()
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
        val app = applicationContext as OuiLearnApp
        val container = app.openAgain() ?: return Result.success()
        container.deckReady.first { it }
        // The reminder time is when the learner is meant to look: bring the widget up to date too.
        TodayWidget.refreshNow(app)
        Reminders.remind(app, container, container.settings.current())
        return Result.success()
    }
}

/** Brings the reminder on a phone that is asleep, where the job has to wait. */
class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? OuiLearnApp ?: return
        val result = goAsync()
        app.scope.launch {
            try {
                // An alarm comes in the background, where Android gives a receiver a minute. A slow phone takes
                // long to start the app. New decks after an update can take longer still, and are left to the job.
                withTimeoutOrNull(45_000L) { Reminders.onAlarm(app) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The job tries again.
            } finally {
                result.finish()
            }
        }
    }
}

/** Schedules the reminders, the daily backup, and the widget's next refresh again for the clock as it is now. */
class RealignWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as OuiLearnApp).openAgain() ?: return Result.success()
        val settings = container.settings.current()
        Reminders.apply(applicationContext, settings, clockChanged = inputData.getBoolean(Reminders.CLOCK_CHANGED, false))
        AutoBackup.apply(applicationContext, settings)
        // After a clock that was ahead, the widget's own alarm is as far off as the clock was wrong.
        TodayWidget.refreshNow(applicationContext)
        return Result.success()
    }
}

/**
 * Hears that the time or the time zone was changed, by hand or by the network on arrival somewhere
 * else, and has the reminders and the widget follow the clock. Android sends these to apps that list
 * them even when they aren't running. It also forgets every alarm when the phone restarts.
 */
class ClockChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_TIME_CHANGED -> Reminders.realignSoon(context, delayMs = 0, clockChanged = true)
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_BOOT_COMPLETED -> Reminders.realignSoon(context, delayMs = 0)
        }
    }
}

/** The name of a routine item in the reminder (the same words as on the routine card). */
private fun kindName(kind: RoutineKind): Int = when (kind) {
    RoutineKind.Reviews -> R.string.routine_kind_reviews
    RoutineKind.NewWords -> R.string.routine_kind_new_words
    RoutineKind.LeOuLa -> R.string.routine_kind_gender
    RoutineKind.SmallWords -> R.string.routine_kind_small_words
    RoutineKind.WhichTense -> R.string.routine_kind_which_tense
    RoutineKind.Conjugation -> R.string.routine_kind_conjugation
    RoutineKind.Expressions -> R.string.routine_kind_expressions
    RoutineKind.Constructions -> R.string.routine_kind_constructions
    RoutineKind.LinkingWords -> R.string.routine_kind_linking
    RoutineKind.Lessons -> R.string.routine_kind_lessons
    RoutineKind.Readings -> R.string.routine_kind_readings
    RoutineKind.Culture -> R.string.routine_kind_culture
    RoutineKind.Mistakes -> R.string.routine_kind_mistakes
    RoutineKind.Situations -> R.string.routine_kind_situations
    RoutineKind.Topic -> R.string.routine_kind_topic
    RoutineKind.NamedLesson -> R.string.routine_kind_named_lesson
    RoutineKind.NamedText -> R.string.routine_kind_named_text
}
