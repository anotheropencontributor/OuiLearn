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

import android.app.Application
import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import app.ouilearn.R
import app.ouilearn.data.Settings
import app.ouilearn.data.Streak
import app.ouilearn.data.TodayProgress
import app.ouilearn.widget.TodayWidget.Fit
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws each of the widget's layouts at the smallest size it is picked for, in English and both kinds
 * of French, at the default and two larger font sizes. It fails if anything would be cut off, if a word is split
 * across two lines, or if a label is shortened with "…" (the line that asks to open the app may be). It also finds
 * the narrowest and the lowest each layout could go, and writes both in the report. The pictures go to
 * build/layout-check/widget-*, which CI uploads.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30, 36], qualifiers = "xhdpi", application = Application::class)
class TodayWidgetLayoutTest(private val qualifiers: String, private val fontScale: Float) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} font {1}")
        fun params(): List<Array<Any>> = listOf(
            arrayOf("en", 1.0f),
            arrayOf("fr", 1.0f),
            arrayOf("en", 1.3f),
            arrayOf("fr", 1.3f),
            arrayOf("fr-rCA", 1.0f),
            arrayOf("fr-rCA", 1.3f),
            arrayOf("en-night", 1.0f),
            arrayOf("en", 2.0f),
            arrayOf("fr", 2.0f),
            arrayOf("fr-rCA", 2.0f),
        )

        /** The smallest cell of a launcher with many of them, and the lowest the widget can be made (minResizeHeight). */
        private const val NARROWEST_DP = 56f
        private const val LOWEST_DP = 50f
        private const val SETUP = "setup"
    }

    private val settings = Settings(onboarded = true, dailyGoal = 30)
    private val busy = TodayProgress(reviewedToday = 12, dueNow = 148, newAvailable = 20, newToday = 0, streak = Streak(128, 128, false))
    private val done = TodayProgress(reviewedToday = 34, dueNow = 0, newAvailable = 0, newToday = 20, streak = Streak(5, 9, true))
    private val nothing = TodayProgress(reviewedToday = 0, dueNow = 0, newAvailable = 0, newToday = 0, streak = Streak(0, 9, false))
    private val states: List<Pair<String, (Context, Fit) -> RemoteViews>> = listOf(
        "busy" to { context, fit -> TodayWidget.views(context, settings, busy, 0, fit) },
        "done" to { context, fit -> TodayWidget.views(context, settings, done, 112, fit) },
        "nothing" to { context, fit -> TodayWidget.views(context, settings, nothing, 0, fit) },
        SETUP to { context, fit -> TodayWidget.asking(context, settings, R.string.widget_setup, fit) },
    )

    @Test
    fun everyLayoutFitsTheSmallestSizeItIsPickedFor() {
        val system = Resources.getSystem()
        system.configuration.fontScale = fontScale
        // Deprecated since Android 14, which scales sp by fontScale; set too for code that still reads it.
        @Suppress("DEPRECATION")
        system.displayMetrics.scaledDensity = system.displayMetrics.density * fontScale
        RuntimeEnvironment.setQualifiers("+$qualifiers")
        val context: Context = RuntimeEnvironment.getApplication()
        val out = File("build/layout-check/widget-$qualifiers-$fontScale-${android.os.Build.VERSION.SDK_INT}").apply { deleteRecursively(); mkdirs() }
        val problems = mutableListOf<String>()
        val needs = mutableListOf<String>()

        val textScale = TodayWidget.textScale(context)
        for (fit in Fit.entries) {
            val height = maxOf(fit.minHeightDp(textScale), LOWEST_DP)
            val narrowest = maxOf(fit.minWidthDp(textScale), NARROWEST_DP)
            // The narrowest width it is picked for, and a typical phone width for four cells.
            for (width in listOf(narrowest, 300f)) {
                if (width < narrowest) continue
                for ((state, views) in states) {
                    val name = "${fit.name.lowercase()}-${width.toInt()}x${height.toInt()}-$state"
                    val view = draw(context, views(context, fit), width, height)
                    problems(view, shortenedIsFine = state == SETUP).forEach { problems += "$qualifiers $fontScale $name: $it" }
                    val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(bitmap))
                    File(out, "$name.jpg").outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                }
            }
            fun drawsCleanly(width: Float, height: Float) = states.all { (state, views) ->
                problems(draw(context, views(context, fit), width, height), shortenedIsFine = state == SETUP).isEmpty()
            }
            // How small it could go, in steps of 4 dp: first as narrow, at the height it is picked from, then as low.
            val width = (NARROWEST_DP.toInt()..600 step 4).firstOrNull { drawsCleanly(it.toFloat(), height) }
            val low = (LOWEST_DP.toInt()..600 step 4).firstOrNull { drawsCleanly(narrowest, it.toFloat()) }
            needs += "${fit.name} is picked from ${narrowest.toInt()} by ${height.toInt()} dp and needs ${width ?: "more than 600"} by ${low ?: "more than 600"}, text x${"%.2f".format(textScale)}"
        }
        File(out, "report.txt").writeText(
            "Widget, $qualifiers, font $fontScale: " +
                (if (problems.isEmpty()) "everything fits\n" else problems.joinToString("\n", postfix = "\n")) +
                needs.joinToString("\n", postfix = "\n"),
        )
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    private fun draw(context: Context, views: RemoteViews, widthDp: Float, heightDp: Float): View {
        val view = views.apply(context, FrameLayout(context))
        val density = context.resources.displayMetrics.density
        val w = (widthDp * density).toInt()
        val h = (heightDp * density).toInt()
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        return view
    }

    /**
     * Every shown view that reaches outside the root's padding, every word split across two lines,
     * and, unless [shortenedIsFine], every text cut short with "…".
     */
    private fun problems(root: View, shortenedIsFine: Boolean): List<String> {
        val found = mutableListOf<String>()
        val top = root.paddingTop
        val bottom = root.height - root.paddingBottom
        val left = root.paddingLeft
        val right = root.width - root.paddingRight
        fun isWord(c: Char) = c.isLetterOrDigit() || c == '’' || c == '\''
        fun walk(v: View, x0: Int, y0: Int) {
            if (v.visibility != View.VISIBLE) return
            val x = x0 + v.left
            val y = y0 + v.top
            val id = if (v.id != View.NO_ID) v.resources.getResourceEntryName(v.id) else v.javaClass.simpleName
            if (v !== root && v.height > 0 && (y < top - 1 || y + v.height > bottom + 1)) {
                found += "$id runs from ${y}px to ${y + v.height}px, outside $top..$bottom"
            }
            if (v !== root && v.width > 0 && (x < left - 1 || x + v.width > right + 1)) {
                found += "$id runs from ${x}px to ${x + v.width}px across, outside $left..$right"
            }
            if (v is TextView && v.layout != null) {
                val text = v.layout.text
                for (line in 0 until v.layout.lineCount) {
                    if (!shortenedIsFine && v.layout.getEllipsisCount(line) > 0) found += "$id is cut short: \"$text\""
                    val start = v.layout.getLineStart(line)
                    if (line > 0 && start in 1 until text.length && isWord(text[start - 1]) && isWord(text[start])) {
                        found += "$id splits a word: \"${text.subSequence(0, start)}|${text.subSequence(start, text.length)}\""
                    }
                }
                if (v.layout.height > v.height - v.compoundPaddingTop - v.compoundPaddingBottom + 1) {
                    found += "$id is ${v.layout.height}px of text in ${v.height}px"
                }
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i), if (v === root) 0 else x, if (v === root) 0 else y)
        }
        walk(root, 0, 0)
        return found.distinct()
    }
}
