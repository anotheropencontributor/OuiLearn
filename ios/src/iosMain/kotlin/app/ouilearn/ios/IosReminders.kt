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

@file:OptIn(kotlinx.coroutines.FlowPreview::class)

package app.ouilearn.ios

import androidx.compose.runtime.snapshotFlow
import app.ouilearn.data.AfterBreak
import app.ouilearn.data.Due
import app.ouilearn.data.ReminderSchedule
import app.ouilearn.data.ReminderSchedule.Says
import app.ouilearn.data.Settings
import app.ouilearn.ui.IosLanguage
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.reminder_due
import app.ouilearn.ui.res.reminder_goal
import app.ouilearn.ui.res.reminder_title
import app.ouilearn.ui.res.routine_reminder_left
import app.ouilearn.ui.routine.reminderItem
import kotlin.coroutines.resume
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSCalendarUnitMinute
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter

/**
 * Study reminders on iOS. Android looks at the day when a reminder is due and stays quiet once the
 * day's study is done; iOS never runs the app at a chosen time. So the app hands iOS the coming
 * days' reminders ([ReminderSchedule]) whenever it starts, comes back, is left, or its settings or
 * language change, and takes back the ones that no longer hold: today's, once today's study is done.
 * Leaving the app is the moment that matters, since what was done in it is known then.
 */
class IosReminders(private val container: IosContainer) {
    private val lock = Mutex()

    fun start() {
        container.scope.launch {
            container.deckReady.first { it }
            combine(container.settings.settings, snapshotFlow { IosLanguage.shown }) { settings, _ -> settings }
                .debounce(SETTLE_MS)
                .collect { write() }
        }
        container.whenBackOrLeft("reminders") { write() }
    }

    private suspend fun write() {
        lock.withLock {
            try {
                hand(UNUserNotificationCenter.currentNotificationCenter())
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                println("OuiLearn: reminders: $e")
            }
        }
    }

    private suspend fun hand(center: UNUserNotificationCenter) {
        // Those of the days before say what no longer holds once the app is open.
        clearShown(center)
        val wanted = plan(container.settings.current())
        // A reminder with the name of one already waiting takes its place.
        wanted.forEach { center.addNotificationRequest(it, withCompletionHandler = null) }
        val names = wanted.map { it.identifier }.toSet()
        val stale = waiting(center).filter { it.startsWith(PREFIX) && it !in names }
        if (stale.isNotEmpty()) center.removePendingNotificationRequestsWithIdentifiers(stale)
    }

    internal suspend fun plan(settings: Settings): List<UNNotificationRequest> {
        if (!settings.onboarded || !settings.remindersEnabled || !container.deckReady.value) return emptyList()
        val today = if (settings.routine.enabled) container.routine.now() else null
        val progress = container.stats.today().first()
        val title = getString(Res.string.reminder_title)
        val dueByDay = mutableMapOf<Long, Due>()
        val now = Clock.System.now().toEpochMilliseconds()
        return ReminderSchedule.slots(now, ReminderSchedule.times(settings), settings.dayStartHour).mapNotNull { slot ->
            val says = if (slot.today) ReminderSchedule.saysNow(settings, today, progress) else {
                val due = dueByDay.getOrPut(slot.day) { container.study.observeDue(settings, slot.at).first() }
                val fresh = AfterBreak.newPerDay(settings, due.onBreak, due.away, spread = due.spread != null)
                ReminderSchedule.says(slot, settings, today, progress, ReminderSchedule.cardsLater(settings, progress, due), fresh)
            }
            if (says == null) return@mapNotNull null
            request(slot, title, words(says))
        }
    }

    private suspend fun words(says: Says): String = when (says) {
        is Says.RoutineLeft -> {
            val items = says.items.map { container.reminderItem(it, french = IosLanguage.shown.startsWith("fr")) }
            getString(Res.string.routine_reminder_left, items.joinToString(", "))
        }
        is Says.Due -> getPluralString(Res.plurals.reminder_due, says.cards, says.cards)
        is Says.Goal -> getPluralString(Res.plurals.reminder_goal, says.left, says.left)
    }

    private fun request(slot: ReminderSchedule.Slot, title: String, text: String): UNNotificationRequest {
        val content = UNMutableNotificationContent()
        content.setTitle(title)
        content.setBody(text)
        content.setSound(UNNotificationSound.defaultSound)
        // By the clock rather than after so many seconds, so a reminder keeps its hour in another time zone.
        val units = NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or NSCalendarUnitHour or NSCalendarUnitMinute
        val date = NSCalendar.currentCalendar.components(units, fromDate = NSDate.dateWithTimeIntervalSince1970(slot.at / 1000.0))
        val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(date, repeats = false)
        return UNNotificationRequest.requestWithIdentifier(PREFIX + slot.at, content, trigger)
    }

    private suspend fun waiting(center: UNUserNotificationCenter): List<String> = suspendCancellableCoroutine { continuation ->
        center.getPendingNotificationRequestsWithCompletionHandler { requests ->
            continuation.resume(requests.orEmpty().filterIsInstance<UNNotificationRequest>().map { it.identifier })
        }
    }

    private fun clearShown(center: UNUserNotificationCenter) {
        center.getDeliveredNotificationsWithCompletionHandler { shown ->
            val ours = shown.orEmpty().filterIsInstance<UNNotification>().map { it.request.identifier }.filter { it.startsWith(PREFIX) }
            if (ours.isNotEmpty()) center.removeDeliveredNotificationsWithIdentifiers(ours)
        }
    }

    private companion object {
        const val PREFIX = "reminder-"

        /** A setting dragged or typed changes many times in a row; the reminders are written once it rests. */
        const val SETTLE_MS = 1_000L
    }
}

/**
 * The reminders the app would hand iOS with reminders on at [minutes] after midnight, for the app's
 * tests: none is set and no setting changes.
 */
object ReminderCheck {
    fun planned(minutes: Int, done: (List<UNNotificationRequest>) -> Unit) {
        val container = OuiLearnApp.started
        container.scope.launch {
            container.deckReady.first { it }
            val settings = container.settings.current().copy(onboarded = true, remindersEnabled = true).withReminderTimes(listOf(minutes))
            done(container.reminders.plan(settings))
        }
    }
}
