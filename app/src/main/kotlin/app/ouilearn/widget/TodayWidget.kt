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

package app.ouilearn.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import app.ouilearn.OuiLearnActivity
import app.ouilearn.OuiLearnApp
import app.ouilearn.R
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDay
import app.ouilearn.data.TodayProgress
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.Launch
import app.ouilearn.ui.wrap
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The home-screen widget: how many cards are left today, progress towards the daily goal, the streak
 * on the tall layout, and a button that goes straight into a study session. It is refreshed when the learner
 * leaves the app, when a reminder is due, and every half hour and as a new study day starts while
 * the phone is awake ([scheduleNext]).
 */
object TodayWidget {
    fun refresh(context: Context) {
        val app = context.applicationContext as OuiLearnApp
        val manager = AppWidgetManager.getInstance(app) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(app, TodayWidgetReceiver::class.java))
        if (ids.isEmpty()) return
        app.scope.launch {
            try {
                update(app, manager, ids)
            } catch (_: Exception) {
                // A widget that can't be refreshed keeps showing its last numbers.
            }
        }
    }

    /** Suspends until the widget is updated, for background workers that must finish before returning. */
    suspend fun refreshNow(context: Context) {
        val app = context.applicationContext as OuiLearnApp
        val manager = AppWidgetManager.getInstance(app) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(app, TodayWidgetReceiver::class.java))
        if (ids.isEmpty()) return
        try {
            update(app, manager, ids)
        } catch (_: Exception) {
            // A widget that can't be refreshed keeps showing its last numbers.
        }
    }

    /**
     * The widget's layouts, each drawn for its size rather than one layout with parts hidden: the
     * count alone for the smallest widget, one row with a short label, a narrow one without the
     * button, the usual three by two with the Study button beside the count, and a tall one that
     * spreads out. [minWidthDp] and [minHeightDp] are the smallest size each fits in at the default
     * text size, with no word cut or shortened; [TodayWidgetLayoutTest] checks them.
     */
    internal enum class Fit(val minWidthDp: Float, val minHeightDp: Float, val layout: Int) {
        Tiny(0f, 0f, R.layout.widget_today_tiny),
        Small(140f, 0f, R.layout.widget_today_small),
        Square(120f, 120f, R.layout.widget_today_square),
        Medium(200f, 130f, R.layout.widget_today),
        Tall(240f, 230f, R.layout.widget_today_tall),
        ;

        val hasButton get() = this == Medium || this == Tall
        val hasGoalText get() = this == Medium || this == Tall
    }

    /**
     * The largest layout that fits a widget [widthDp] by [heightDp]. Larger text needs more room,
     * so [textScale] (the system font size) raises each layout's minimum width and height with it.
     */
    internal fun fit(widthDp: Int, heightDp: Int, textScale: Float = 1f): Fit {
        val scale = textScale.coerceAtLeast(1f)
        return Fit.entries.last { widthDp >= it.minWidthDp * scale && heightDp >= it.minHeightDp * scale }
    }

    internal suspend fun update(app: OuiLearnApp, manager: AppWidgetManager, ids: IntArray) {
        // Without room to open the learner's data the widget keeps its last numbers until the next refresh.
        val container = app.openAgain() ?: return scheduleNext(app, Settings().dayStartHour)
        // Set before waiting for the words, so a refresh that doesn't finish still has a next one.
        scheduleNext(app, container.settings.current().dayStartHour)
        container.deckReady.first { it }
        val settings = container.settings.current()
        val today = if (settings.onboarded) container.stats.today().first() else null
        // The application context keeps the language it started with; read the current choice.
        val context = AppLanguage.wrap(app)
        val textScale = context.resources.configuration.fontScale.coerceAtLeast(1f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // The launcher picks the largest layout that fits each widget, and switches as it is resized.
            val sized = RemoteViews(
                Fit.entries.associate {
                    SizeF(maxOf(it.minWidthDp * textScale, SMALLEST_DP), maxOf(it.minHeightDp * textScale, SMALLEST_DP)) to views(context, settings, today, it)
                },
            )
            manager.updateAppWidget(ids, sized)
        } else {
            for (id in ids) {
                // Portrait size, the one most phones show the home screen at: as wide as the cells
                // are narrowest and as tall as they are tallest.
                val options = manager.getAppWidgetOptions(id)
                val width = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
                val height = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0
                val fit = if (width > 0 && height > 0) fit(width, height, textScale) else Fit.Medium
                manager.updateAppWidget(id, views(context, settings, today, fit))
            }
        }
    }

    private const val SMALLEST_DP = 40f

    /**
     * Sets the next refresh: in half an hour, or as the next study day starts if that is sooner.
     * The alarm doesn't wake the phone. Android delivers it as soon as the phone is next awake, so
     * the numbers are fresh when the screen comes on, and a sleeping phone isn't woken every half
     * hour to draw a widget no one sees, as the system's own widget timer did.
     */
    internal fun scheduleNext(context: Context, dayStartHour: Int, now: Long = System.currentTimeMillis()) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        alarms.setWindow(AlarmManager.RTC, nextRefresh(now, StudyDay(dayStartHour)), REFRESH_WINDOW_MS, refreshIntent(context))
    }

    internal fun nextRefresh(now: Long, day: StudyDay): Long = minOf(now + REFRESH_MS, day.end(now))

    fun cancelRefresh(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(refreshIntent(context))
    }

    private fun refreshIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, TodayWidgetReceiver::class.java).setAction(ACTION_REFRESH),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    internal const val ACTION_REFRESH = "app.ouilearn.widget.REFRESH"
    internal const val REFRESH_MS = 30 * 60_000L

    // Android 12 and newer stretch a shorter window to ten minutes.
    private const val REFRESH_WINDOW_MS = 10 * 60_000L

    internal fun views(context: Context, settings: Settings, today: TodayProgress?, fit: Fit): RemoteViews {
        val views = RemoteViews(context.packageName, fit.layout)
        val res = context.resources
        views.setOnClickPendingIntent(android.R.id.background, open(context))
        if (fit.hasButton) {
            views.setOnClickPendingIntent(R.id.widget_study, study(context))
            views.setTextViewText(R.id.widget_study, context.getString(R.string.shortcut_study))
        }

        if (fit == Fit.Tiny) return tinyViews(context, views, today)
        if (today == null) {
            views.setViewVisibility(R.id.widget_count, View.GONE)
            views.setTextViewText(R.id.widget_count_label, context.getString(R.string.widget_setup))
            if (fit != Fit.Small) views.setViewVisibility(R.id.widget_goal_bar, View.GONE)
            if (fit.hasGoalText) views.setViewVisibility(R.id.widget_goal_text, View.GONE)
            if (fit.hasButton) views.setViewVisibility(R.id.widget_study, View.GONE)
            if (fit == Fit.Tall) {
                views.setViewVisibility(R.id.widget_breakdown, View.GONE)
                views.setViewVisibility(R.id.widget_streak, View.GONE)
            }
            return views
        }

        val left = today.offered.cards
        views.setViewVisibility(R.id.widget_count, if (left > 0) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.widget_count, left.toString())
        // The narrow layouts have room for a short label only; "today" is in the larger ones.
        val toStudy = if (fit == Fit.Small || fit == Fit.Square) R.string.widget_to_study_short else R.string.widget_to_study
        views.setTextViewText(R.id.widget_count_label, context.getString(if (left > 0) toStudy else R.string.widget_done))
        if (fit.hasButton) views.setViewVisibility(R.id.widget_study, if (left > 0) View.VISIBLE else View.GONE)

        val goal = settings.dailyGoal.coerceAtLeast(1)
        if (fit != Fit.Small) {
            views.setViewVisibility(R.id.widget_goal_bar, View.VISIBLE)
            views.setProgressBar(R.id.widget_goal_bar, goal, today.reviewedToday.coerceAtMost(goal), false)
        }
        val goalText = if (today.streak.goalMetToday) {
            context.getString(R.string.today_goal_met)
        } else {
            context.getString(R.string.widget_goal, today.reviewedToday, goal)
        }
        val streak = today.streak.current
        val streakText = if (streak > 0) res.getQuantityString(R.plurals.streak_days, streak, streak) else null
        if (fit == Fit.Tall) {
            // The streak has its own place at the top, and the count says what it is made of.
            views.setViewVisibility(R.id.widget_streak, if (streakText != null) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_streak, streakText.orEmpty())
            views.setViewVisibility(R.id.widget_breakdown, if (left > 0) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.widget_breakdown, context.getString(R.string.widget_breakdown, today.offered.due, today.offered.fresh))
            views.setViewVisibility(R.id.widget_goal_text, View.VISIBLE)
            views.setTextViewText(R.id.widget_goal_text, goalText)
        } else if (fit.hasGoalText) {
            // The streak is left to the tall layout, so the usual size fits three cells on a crowded home screen.
            views.setViewVisibility(R.id.widget_goal_text, View.VISIBLE)
            views.setTextViewText(R.id.widget_goal_text, goalText)
        }
        return views
    }

    /**
     * The smallest widget shows the count alone, or a check mark when nothing is left. The label it
     * has no room for is read out by screen readers instead.
     */
    private fun tinyViews(context: Context, views: RemoteViews, today: TodayProgress?): RemoteViews {
        if (today == null) {
            views.setViewVisibility(R.id.widget_count, View.GONE)
            views.setViewVisibility(R.id.widget_count_label, View.VISIBLE)
            // The sentence asking to set the app up is cut short at this size. The name fits, and
            // screen readers get the sentence.
            views.setTextViewText(R.id.widget_count_label, context.getString(R.string.app_name))
            views.setContentDescription(android.R.id.background, context.getString(R.string.widget_setup))
            return views
        }
        val left = today.offered.cards
        views.setViewVisibility(R.id.widget_count_label, View.GONE)
        views.setViewVisibility(R.id.widget_count, View.VISIBLE)
        views.setTextViewText(R.id.widget_count, if (left > 0) left.toString() else "✓")
        views.setContentDescription(
            android.R.id.background,
            if (left > 0) "$left ${context.getString(R.string.widget_to_study)}" else context.getString(R.string.widget_done),
        )
        return views
    }

    /** Opens the app as the launcher icon does, bringing back whatever screen was open. */
    private fun open(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, OuiLearnActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .putExtra(Launch.EXTRA_TODAY, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun study(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        1,
        Intent(context, OuiLearnActivity::class.java)
            .setAction(Launch.ACTION_STUDY)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

class TodayWidgetReceiver : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TodayWidget.ACTION_REFRESH) return super.onReceive(context, intent)
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidgetReceiver::class.java))
        if (ids.isEmpty()) return TodayWidget.cancelRefresh(context)
        onUpdate(context, manager, ids)
    }

    override fun onDisabled(context: Context) {
        TodayWidget.cancelRefresh(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as OuiLearnApp
        // Reading progress takes a moment: keep the receiver alive until the widget is filled in.
        val pending = goAsync()
        app.scope.launch {
            try {
                kotlinx.coroutines.withTimeout(8_000L) {
                    TodayWidget.update(app, manager, ids)
                }
            } catch (_: Exception) {
                // Left as it was; the next refresh tries again.
            } finally {
                pending.finish()
            }
        }
    }

    /** Resized on the home screen: Android 12 and newer pick the layout themselves, older ones need it redrawn. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        onUpdate(context, manager, intArrayOf(id))
    }
}
