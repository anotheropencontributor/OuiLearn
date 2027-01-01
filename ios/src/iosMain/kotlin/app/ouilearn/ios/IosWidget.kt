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
import app.ouilearn.data.Settings
import app.ouilearn.data.WidgetDays
import app.ouilearn.ui.IosLanguage
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.shortcut_study
import app.ouilearn.ui.res.streak_days
import app.ouilearn.ui.res.today_goal_met
import app.ouilearn.ui.res.today_nothing_title
import app.ouilearn.ui.res.today_tomorrow
import app.ouilearn.ui.res.widget_done
import app.ouilearn.ui.res.widget_goal
import app.ouilearn.ui.res.widget_new
import app.ouilearn.ui.res.widget_setup
import app.ouilearn.ui.res.widget_to_review
import app.ouilearn.ui.res.widget_to_study
import app.ouilearn.ui.res.widget_to_study_short
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSJSONSerialization
import platform.Foundation.isEqualToData
import platform.Foundation.writeToURL

/**
 * What the Today widget shows. A widget on iOS is a separate small program that can't open the
 * learner's data, so the app leaves it a file in the folder the two share: the numbers for today
 * and the coming days ([WidgetDays]) with their words already in the app's language. The file is
 * written again when the numbers, the settings or the language change, and when the app is left.
 */
class IosWidget(private val container: IosContainer) {
    private val lock = Mutex()
    private var written: NSData? = null

    /** Has WidgetKit read the file again. Swift gives it: Kotlin can't call WidgetKit, a Swift-only framework. */
    var reload: (() -> Unit)? = null

    fun start() {
        container.scope.launch {
            container.deckReady.first { it }
            combine(container.settings.settings, snapshotFlow { IosLanguage.shown }, container.stats.today()) { _, _, _ -> }
                .debounce(SETTLE_MS)
                .collect { write() }
        }
        container.whenBackOrLeft("widget") { write() }
    }

    private suspend fun write() {
        lock.withLock {
            try {
                put()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                println("OuiLearn: widget: $e")
            }
        }
    }

    private suspend fun put() {
        // No folder when the app isn't signed with the group, as in a build made without signing.
        val folder = NSFileManager.defaultManager.containerURLForSecurityApplicationGroupIdentifier(GROUP) ?: return
        val file = folder.URLByAppendingPathComponent(FILE) ?: return
        val data = json(container.settings.current()) ?: return
        if (written?.isEqualToData(data) == true) return
        if (data.writeToURL(file, atomically = true)) {
            written = data
            reload?.invoke()
        }
    }

    internal suspend fun json(settings: Settings): NSData? =
        NSJSONSerialization.dataWithJSONObject(snapshot(settings), options = 0u, error = null)

    private suspend fun snapshot(settings: Settings): Map<String, Any> {
        val study = getString(Res.string.shortcut_study)
        if (!settings.onboarded || !container.deckReady.value) {
            return mapOf("setup" to getString(Res.string.widget_setup), "study" to study, "days" to emptyList<Any>())
        }
        val progress = container.stats.today().first()
        val starts = WidgetDays.starts(Clock.System.now().toEpochMilliseconds(), settings.dayStartHour)
        val days = starts.mapIndexed { ahead, from ->
            if (ahead == 0) {
                WidgetDays.today(from, settings, progress)
            } else {
                WidgetDays.later(ahead, from, settings, progress, container.study.observeDue(settings, from).first())
            }
        }
        return mapOf("study" to study, "days" to days.mapIndexed { i, day -> words(day, next = days.getOrNull(i + 1)) })
    }

    /** A day as the widget's file has it: seconds for the time, and every line ready to show. A day with nothing left says what the [next] one brings. */
    private suspend fun words(day: WidgetDays.Day, next: WidgetDays.Day?): Map<String, Any> {
        val left = day.left
        val toStudy = getString(Res.string.widget_to_study)
        val done = getString(if (day.reviewed > 0) Res.string.widget_done else Res.string.today_nothing_title)
        return mapOf(
            "from" to day.from / 1000.0,
            "left" to left,
            "label" to if (left > 0) toStudy else done,
            "shortLabel" to if (left > 0) getString(Res.string.widget_to_study_short) else done,
            "goal" to if (day.goalMet) getString(Res.string.today_goal_met) else getString(Res.string.widget_goal, day.reviewed, day.goal),
            "fraction" to day.fraction,
            "streak" to if (day.streak > 0) getPluralString(Res.plurals.streak_days, day.streak, day.streak) else "",
            "parts" to when {
                left > 0 -> getString(Res.string.widget_to_review, day.due.toString()) + " · " + getString(Res.string.widget_new, day.fresh.toString())
                next != null && next.left > 0 -> getPluralString(Res.plurals.today_tomorrow, next.left, next.left)
                else -> ""
            },
            "spoken" to if (left > 0) "$left $toStudy" else done,
        )
    }

    private companion object {
        // The same two names are in ios/Shared/TodaySnapshot.swift and the two .entitlements files.
        const val GROUP = "group.app.ouilearn"
        const val FILE = "widget.json"

        const val SETTLE_MS = 1_000L
    }
}

/**
 * The widget's file as the app would write it, for the app's tests and the page they photograph:
 * once set up ([setUp]) whether or not it is, or as before setup. Nothing is written.
 */
object WidgetCheck {
    fun snapshot(setUp: Boolean, done: (NSData?) -> Unit) {
        val container = OuiLearnApp.started
        container.scope.launch {
            container.deckReady.first { it }
            done(container.widget.json(container.settings.current().copy(onboarded = setUp)))
        }
    }
}
