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
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.StringRes
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.ouilearn.OuiLearnActivity
import app.ouilearn.OuiLearnApp
import app.ouilearn.R
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDay
import app.ouilearn.data.TodayProgress
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.Launch
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.now
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The home-screen widget: how many cards are left today, progress towards the daily goal, the streak
 * on the tall layout, and a button that goes straight into a study session. It is refreshed when the learner
 * leaves the app, when a reminder is due, and as a new study day starts ([scheduleNext]). Nothing
 * else changes its numbers: they take in every card due until the study day ends.
 */
object TodayWidget {
    fun refresh(context: Context) {
        val app = context.applicationContext as OuiLearnApp
        app.scope.launch { refreshNow(app) }
    }

    /** Suspends until the widget shows its final numbers, for background workers that must finish before returning. */
    suspend fun refreshNow(context: Context) {
        val app = context.applicationContext as OuiLearnApp
        val manager = AppWidgetManager.getInstance(app) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(app, TodayWidgetReceiver::class.java))
        if (ids.isEmpty()) return
        try {
            if (!update(app, manager, ids)) {
                app.container.deckReady.first { it }
                update(app, manager, ids)
            }
        } catch (_: Exception) {
            // A widget that can't be refreshed keeps showing its last numbers.
        }
    }

    /**
     * The widget's layouts, each drawn for its size rather than one layout with parts hidden: the
     * count alone for the smallest widget, one row with a short label, a narrow one without the
     * button, one row with the Study button at its end, with and without room for the goal, the usual
     * three by two with the button beside the goal, and a tall one that spreads out.
     *
     * The smallest size each fits in, with no word cut or shortened, has a part that stays as it is
     * (margins, the bar, the button's height) and a part that grows with the text. The four numbers
     * are those of the default text size; [TodayWidgetLayoutTest] checks them.
     */
    internal enum class Fit(
        val layout: Int,
        private val fixedWidthDp: Float,
        private val textWidthDp: Float,
        private val fixedHeightDp: Float,
        private val textHeightDp: Float,
    ) {
        Tiny(R.layout.widget_today_tiny, 0f, 0f, 0f, 0f),
        Small(R.layout.widget_today_small, 42f, 98f, 0f, 33f),
        Square(R.layout.widget_today_square, 36f, 84f, 60f, 58f),
        Wide(R.layout.widget_today_wide, 96f, 133f, 0f, 33f),
        WideGoal(R.layout.widget_today_wide_goal, 96f, 133f, 34f, 34f),
        Medium(R.layout.widget_today, 64f, 126f, 62f, 68f),
        Tall(R.layout.widget_today_tall, 40f, 168f, 76f, 147f),
        ;

        val hasButton get() = this != Tiny && this != Small && this != Square
        val hasGoalBar get() = this != Tiny && this != Small && this != Wide
        val hasGoalText get() = this == Medium || this == Tall

        fun minWidthDp(textScale: Float) = fixedWidthDp + textWidthDp * textScale.coerceAtLeast(1f)
        fun minHeightDp(textScale: Float) = fixedHeightDp + textHeightDp * textScale.coerceAtLeast(1f)
    }

    /** The largest layout that fits a widget [widthDp] by [heightDp] with text [textScale] times its default size. */
    internal fun fit(widthDp: Int, heightDp: Int, textScale: Float = 1f): Fit =
        Fit.entries.last { widthDp >= it.minWidthDp(textScale) && heightDp >= it.minHeightDp(textScale) }

    /**
     * How much larger than its default the widget's text is drawn. Android 14 and newer grow it by
     * less than the font size in Settings says.
     */
    internal fun textScale(context: Context): Float {
        val metrics = context.resources.displayMetrics
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, LABEL_SP, metrics) / metrics.density / LABEL_SP
    }

    private const val LABEL_SP = 14f

    /**
     * The sizes Android 12 and newer choose between. The launcher takes the one nearest to the widget
     * of those that fit, so the two layouts higher than one row are there at the width of the one-row
     * layout too: without that a wide widget two rows high would get the one-row layout.
     */
    internal fun sizes(textScale: Float): Map<SizeF, Fit> {
        fun Fit.size(widthDp: Float = 0f) =
            SizeF(maxOf(minWidthDp(textScale), widthDp, SMALLEST_DP), maxOf(minHeightDp(textScale), SMALLEST_DP))
        return Fit.entries.associateBy { it.size() } +
            listOf(Fit.Medium, Fit.Tall).associateBy { it.size(Fit.Wide.minWidthDp(textScale)) }
    }

    /**
     * Draws what can be shown now. False when the decks are still going in, as in the first minutes
     * after an update: the widget then shows the numbers of the cards there are, as Today does, or asks
     * to open the app while there are none, and wants another update once they are in.
     *
     * [blank] is for a widget that has lost what it showed, which Android does to it when the phone
     * starts and when the app is updated. It is never left that way.
     */
    internal suspend fun update(app: OuiLearnApp, manager: AppWidgetManager, ids: IntArray, blank: Boolean = false): Boolean {
        // Set first, so a refresh that doesn't finish still has a next one.
        schedule(app, System.currentTimeMillis() + RETRY_MS)
        val container = app.openAgain()
        if (container == null) {
            // Without room to open the learner's data the widget keeps its last numbers until then.
            if (blank) ask(app, manager, ids)
            return true
        }
        val settings = container.settings.current()
        val ready = container.deckReady.value
        // The application context keeps the language it started with; read the current choice.
        val context = AppLanguage.now(app)
        when {
            !settings.onboarded -> {
                draw(context, manager, ids) { asking(context, settings, R.string.widget_setup, it) }
                scheduleNext(app, settings.dayStartHour)
                return true
            }
            !ready && settings.deckVersions.isEmpty() -> draw(context, manager, ids) { asking(context, settings, R.string.widget_waiting, it) }
            else -> {
                val today = container.stats.today().first()
                val tomorrow = if (today.offered.cards == 0) container.stats.cardsTomorrow().first() else 0
                draw(context, manager, ids) { views(context, settings, today, tomorrow, it) }
            }
        }
        scheduleNext(app, settings.dayStartHour)
        return ready
    }

    /** Asks to open the app, on a widget that would be blank and whose numbers can't be read now. */
    internal fun ask(app: OuiLearnApp, manager: AppWidgetManager, ids: IntArray) {
        val context = AppLanguage.now(app)
        draw(context, manager, ids) { asking(context, Settings(), R.string.widget_waiting, it) }
    }

    private fun draw(context: Context, manager: AppWidgetManager, ids: IntArray, views: (Fit) -> RemoteViews) {
        val textScale = textScale(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // The launcher switches by itself as the widget is resized.
            manager.updateAppWidget(ids, RemoteViews(sizes(textScale).mapValues { views(it.value) }))
            return
        }
        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            fun shown(width: String, height: String): RemoteViews {
                val w = options?.getInt(width) ?: 0
                val h = options?.getInt(height) ?: 0
                return views(if (w > 0 && h > 0) fit(w, h, textScale) else Fit.Medium)
            }
            // Upright, the cells are at their narrowest and tallest; on its side, at their widest and lowest.
            val upright = shown(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            val onItsSide = shown(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            manager.updateAppWidget(id, RemoteViews(onItsSide, upright))
        }
    }

    private const val SMALLEST_DP = 40f

    /**
     * Sets the next refresh, for the start of the next study day. The alarm doesn't wake the phone.
     * Android delivers it as soon as the phone is next awake, so the new day's number is there when
     * the screen comes on.
     */
    internal fun scheduleNext(context: Context, dayStartHour: Int, now: Long = System.currentTimeMillis()) =
        schedule(context, StudyDay(dayStartHour).end(now))

    private fun schedule(context: Context, at: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        alarms.setWindow(AlarmManager.RTC, at, REFRESH_WINDOW_MS, refreshIntent(context))
    }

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

    /** How long after a refresh that didn't finish the next one is tried. */
    internal const val RETRY_MS = 30 * 60_000L

    // Android 12 and newer stretch a shorter window to ten minutes.
    private const val REFRESH_WINDOW_MS = 10 * 60_000L

    // The launcher puts these into the views it already shows, so both kinds below set all that either changes.

    /** The numbers of [today], or once the day is done a check mark and how many cards come [tomorrow]. */
    internal fun views(context: Context, settings: Settings, today: TodayProgress, tomorrow: Int, fit: Fit): RemoteViews {
        val views = RemoteViews(context.packageName, fit.layout)
        val res = context.resources
        val left = today.offered.cards
        val label = context.getString(
            when {
                left == 0 -> if (today.reviewedToday > 0) R.string.widget_done else R.string.today_nothing_title
                // The one-row and narrow layouts have room for a short label only; "today" is in the larger ones.
                fit.hasGoalText -> R.string.widget_to_study
                else -> R.string.widget_to_study_short
            },
        )
        fun number(n: Int) = grouped(n, french = res.configuration.locales[0].language == "fr")
        val count = number(left)
        views.setOnClickPendingIntent(android.R.id.background, open(context))
        views.show(R.id.widget_count, left > 0)
        views.show(R.id.widget_done_mark, left == 0)
        views.show(R.id.widget_count_label, fit != Fit.Tiny)
        views.setTextViewText(R.id.widget_count, count)
        views.setTextViewText(R.id.widget_count_label, label)
        if (fit == Fit.Tiny) {
            // No room for the label: screen readers get it.
            views.setContentDescription(android.R.id.background, if (left > 0) "$count ${context.getString(R.string.widget_to_study)}" else label)
        }
        if (fit.hasButton) {
            views.show(R.id.widget_study, left > 0)
            views.setTextViewText(R.id.widget_study, context.getString(R.string.shortcut_study))
            views.setOnClickPendingIntent(R.id.widget_study, study(context))
        }

        val goal = settings.dailyGoal.coerceAtLeast(1)
        if (fit.hasGoalBar) {
            views.show(R.id.widget_goal_bar, true)
            views.setProgressBar(R.id.widget_goal_bar, goal, today.reviewedToday.coerceAtMost(goal), false)
        }
        if (fit.hasGoalText) {
            views.show(R.id.widget_goal_text, true)
            views.setTextViewText(
                R.id.widget_goal_text,
                if (today.streak.goalMetToday) context.getString(R.string.today_goal_met) else context.getString(R.string.widget_goal, today.reviewedToday, goal),
            )
            val more = when {
                left == 0 -> if (tomorrow > 0) res.getQuantityString(R.plurals.today_tomorrow, tomorrow, tomorrow) else null
                fit == Fit.Tall ->
                    context.getString(R.string.widget_to_review, number(today.offered.due)) + "\n" + context.getString(R.string.widget_new, number(today.offered.fresh))
                else -> null
            }
            views.show(R.id.widget_breakdown, more != null)
            views.setTextViewText(R.id.widget_breakdown, more.orEmpty())
        }
        if (fit == Fit.Tall) {
            // The other layouts leave the streak out, so the usual size fits three cells on a crowded home screen.
            val streak = today.streak.current
            views.show(R.id.widget_streak, streak > 0)
            views.setTextViewText(R.id.widget_streak, if (streak > 0) res.getQuantityString(R.plurals.streak_days, streak, streak) else "")
        }
        views.paint(settings)
        return views
    }

    /** The widget while it has no numbers to show: [text] asks to open the app, and so does the button. */
    internal fun asking(context: Context, settings: Settings, @StringRes text: Int, fit: Fit): RemoteViews {
        val views = RemoteViews(context.packageName, fit.layout)
        views.setOnClickPendingIntent(android.R.id.background, open(context))
        views.show(R.id.widget_count, false)
        views.show(R.id.widget_done_mark, false)
        views.show(R.id.widget_count_label, true)
        if (fit == Fit.Tiny) {
            // The sentence is cut short at this size. The name fits, and screen readers get the sentence.
            views.setTextViewText(R.id.widget_count_label, context.getString(R.string.app_name))
            views.setContentDescription(android.R.id.background, context.getString(text))
        } else {
            views.setTextViewText(R.id.widget_count_label, context.getString(text))
        }
        if (fit.hasButton) {
            views.show(R.id.widget_study, true)
            views.setTextViewText(R.id.widget_study, context.getString(R.string.widget_open))
            views.setOnClickPendingIntent(R.id.widget_study, open(context))
        }
        if (fit.hasGoalBar) views.show(R.id.widget_goal_bar, false)
        if (fit.hasGoalText) {
            // Invisible, not gone: it keeps the button at its end of the row.
            views.setViewVisibility(R.id.widget_goal_text, View.INVISIBLE)
            views.show(R.id.widget_breakdown, false)
        }
        if (fit == Fit.Tall) views.show(R.id.widget_streak, false)
        views.paint(settings)
        return views
    }

    private fun RemoteViews.show(id: Int, shown: Boolean) = setViewVisibility(id, if (shown) View.VISIBLE else View.GONE)

    /**
     * Has the widget drawn again once the decks are in. The broadcast that asked for it can't wait
     * that long, and Android may freeze the app as soon as it is over; a worker keeps it going.
     */
    internal fun drawOnceReady(context: Context) {
        WorkManager.getInstance(context)
            .enqueueUniqueWork("widget", ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<WidgetWorker>().build())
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

/** Waits for the decks of an update and then draws the widget ([TodayWidget.drawOnceReady]). */
class WidgetWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // Under the ten minutes Android gives a job, which it would otherwise start again.
        withTimeoutOrNull(9 * 60_000L) { TodayWidget.refreshNow(applicationContext) }
        return Result.success()
    }
}

class TodayWidgetReceiver : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TodayWidget.ACTION_REFRESH) return super.onReceive(context, intent)
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidgetReceiver::class.java))
        if (ids.isEmpty()) return TodayWidget.cancelRefresh(context)
        draw(context, manager, ids, blank = false)
    }

    override fun onDisabled(context: Context) {
        TodayWidget.cancelRefresh(context)
    }

    /** From Android itself: the widget is new, or the phone has started, or the app was updated, and nothing is drawn. */
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = draw(context, manager, ids, blank = true)

    private fun draw(context: Context, manager: AppWidgetManager, ids: IntArray, blank: Boolean) {
        val app = context.applicationContext as OuiLearnApp
        // Reading progress takes a moment: keep the receiver alive until the widget is filled in.
        val pending = goAsync()
        app.scope.launch {
            try {
                val drawn = withTimeoutOrNull(8_000L) { TodayWidget.update(app, manager, ids, blank) }
                if (drawn == null && blank) TodayWidget.ask(app, manager, ids)
                // Not for a slow phone whose decks are in: the alarm tries that one again.
                if (drawn != true && app.opened.value?.deckReady?.value == false) TodayWidget.drawOnceReady(app)
            } catch (_: Exception) {
                if (blank) TodayWidget.ask(app, manager, ids)
            } finally {
                pending.finish()
            }
        }
    }

    /** Resized on the home screen: Android 12 and newer pick the layout themselves, older ones need it redrawn. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) draw(context, manager, intArrayOf(id), blank = false)
    }
}
