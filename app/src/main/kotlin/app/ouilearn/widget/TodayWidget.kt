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

package app.ouilearn.widget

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
import app.ouilearn.Launch
import app.ouilearn.MainActivity
import app.ouilearn.OuiLearnApp
import app.ouilearn.R
import app.ouilearn.data.Settings
import app.ouilearn.data.TodayProgress
import app.ouilearn.ui.AppLanguage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The home-screen widget: how many cards are left today, progress towards the daily goal and the
 * streak, with a button that goes straight into a study session. It is refreshed when the learner
 * leaves the app, when a reminder is due, and every half hour by the system, which also covers the
 * start of a new study day.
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
     * How much fits: a widget made shorter than its full height drops the app name, then the Study
     * button (the whole widget still opens the app), instead of cutting off what's at the bottom.
     */
    internal enum class Fit(val minHeightDp: Float) { Small(0f), Medium(150f), Full(190f) }

    internal fun fit(heightDp: Int): Fit = Fit.entries.last { heightDp >= it.minHeightDp }

    internal suspend fun update(app: OuiLearnApp, manager: AppWidgetManager, ids: IntArray) {
        app.container.deckReady.first { it }
        val settings = app.container.settings.current()
        val today = if (settings.onboarded) app.container.stats.today().first() else null
        // The application context keeps the language it started with; read the current choice.
        val context = AppLanguage.wrap(app)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // The launcher picks the largest layout that fits each widget, and switches as it is resized.
            val sized = RemoteViews(Fit.entries.associate { SizeF(MIN_WIDTH_DP, it.minHeightDp) to views(context, settings, today, it) })
            manager.updateAppWidget(ids, sized)
        } else {
            for (id in ids) {
                // Portrait height: the size most phones show the home screen at.
                val height = manager.getAppWidgetOptions(id)?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0
                manager.updateAppWidget(id, views(context, settings, today, if (height > 0) fit(height) else Fit.Full))
            }
        }
    }

    private const val MIN_WIDTH_DP = 140f

    private fun views(context: Context, settings: Settings, today: TodayProgress?, fit: Fit): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_today)
        val res = context.resources
        views.setOnClickPendingIntent(android.R.id.background, open(context))
        views.setOnClickPendingIntent(R.id.widget_study, study(context))
        views.setTextViewText(R.id.widget_study, context.getString(R.string.shortcut_study))
        views.setViewVisibility(R.id.widget_title, if (fit == Fit.Full) View.VISIBLE else View.GONE)

        if (today == null) {
            views.setViewVisibility(R.id.widget_count, View.GONE)
            views.setTextViewText(R.id.widget_count_label, context.getString(R.string.widget_setup))
            views.setViewVisibility(R.id.widget_goal_bar, View.GONE)
            views.setViewVisibility(R.id.widget_goal_text, View.GONE)
            views.setViewVisibility(R.id.widget_study, View.GONE)
            return views
        }

        val left = today.dueNow + today.newAvailable
        views.setViewVisibility(R.id.widget_count, if (left > 0) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.widget_count, left.toString())
        views.setTextViewText(
            R.id.widget_count_label,
            context.getString(if (left > 0) R.string.widget_to_study else R.string.widget_done),
        )
        views.setViewVisibility(R.id.widget_study, if (left > 0 && fit != Fit.Small) View.VISIBLE else View.GONE)

        val goal = settings.dailyGoal.coerceAtLeast(1)
        views.setViewVisibility(R.id.widget_goal_bar, View.VISIBLE)
        views.setProgressBar(R.id.widget_goal_bar, goal, today.reviewedToday.coerceAtMost(goal), false)
        val goalText = if (today.streak.goalMetToday) {
            context.getString(R.string.today_goal_met)
        } else {
            context.getString(R.string.widget_goal, today.reviewedToday, goal)
        }
        val streak = today.streak.current
        views.setViewVisibility(R.id.widget_goal_text, View.VISIBLE)
        views.setTextViewText(
            R.id.widget_goal_text,
            if (streak > 0) "$goalText · ${res.getQuantityString(R.plurals.streak_days, streak, streak)}" else goalText,
        )
        return views
    }

    /** Opens the app as the launcher icon does, bringing back whatever screen was open. */
    private fun open(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun study(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        1,
        Intent(context, MainActivity::class.java)
            .setAction(Launch.ACTION_STUDY)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

class TodayWidgetReceiver : AppWidgetProvider() {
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
