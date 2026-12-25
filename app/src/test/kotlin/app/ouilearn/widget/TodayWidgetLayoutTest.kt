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
import android.widget.TextView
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
 * of French, at the default and a large font size. It fails if anything would be cut off, if a word is split
 * across two lines, or if a label is shortened with "…" (the setup message may be). It also finds
 * the narrowest width each layout really needs and writes it in the report. The pictures go to
 * build/layout-check/widget-*, which CI prints and uploads.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "xhdpi", application = Application::class)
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
        )

        /** The smallest the launcher lets the widget be (minResizeWidth and minResizeHeight). */
        private const val NARROWEST_DP = 100f
        private const val LOWEST_DP = 50f
    }

    private val settings = Settings(onboarded = true, dailyGoal = 30)
    private val busy = TodayProgress(reviewedToday = 12, dueNow = 148, newAvailable = 20, newToday = 0, streak = Streak(128, 128, false))
    private val done = TodayProgress(reviewedToday = 34, dueNow = 0, newAvailable = 0, newToday = 20, streak = Streak(5, 9, true))
    private val states = listOf("busy" to busy, "done" to done, "setup" to null)

    @Test
    fun everyLayoutFitsTheSmallestSizeItIsPickedFor() {
        val system = Resources.getSystem()
        system.configuration.fontScale = fontScale
        // Deprecated since Android 14, which scales sp by fontScale; set too for code that still reads it.
        @Suppress("DEPRECATION")
        system.displayMetrics.scaledDensity = system.displayMetrics.density * fontScale
        RuntimeEnvironment.setQualifiers("+$qualifiers")
        val context: Context = RuntimeEnvironment.getApplication()
        val out = File("build/layout-check/widget-$qualifiers-$fontScale/small").apply { deleteRecursively(); mkdirs() }
        val problems = mutableListOf<String>()
        val needs = mutableListOf<String>()

        for (fit in Fit.entries) {
            val height = maxOf(fit.minHeightDp * fontScale, LOWEST_DP)
            val narrowest = maxOf(fit.minWidthDp * fontScale, NARROWEST_DP)
            // The narrowest width it is picked for, and a typical phone width for four cells.
            for (width in listOf(narrowest, 300f)) {
                for ((state, today) in states) {
                    val name = "${fit.name.lowercase()}-${width.toInt()}x${height.toInt()}-$state"
                    val view = draw(context, fit, today, width, height)
                    problems(view, shortenedIsFine = today == null).forEach { problems += "$qualifiers $fontScale $name: $it" }
                    val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(bitmap))
                    File(out, "$name.jpg").outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                }
            }
            // How narrow it could go: the first width, in steps of 5 dp, where every state draws cleanly.
            val need = (NARROWEST_DP.toInt()..500 step 5).firstOrNull { w ->
                states.all { (_, today) -> problems(draw(context, fit, today, w.toFloat(), height), shortenedIsFine = today == null).isEmpty() }
            }
            needs += "${fit.name} needs ${need ?: "more than 500"} dp wide at ${height.toInt()} dp high, " +
                "${if (need == null) "?" else "%.0f".format(need / fontScale)} dp at the default text size (set to ${fit.minWidthDp.toInt()})"
        }
        File(out.parentFile, "report.txt").writeText(
            "Widget, $qualifiers, font $fontScale: " +
                (if (problems.isEmpty()) "everything fits\n" else problems.joinToString("\n", postfix = "\n")) +
                needs.joinToString("\n", postfix = "\n"),
        )
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    private fun draw(context: Context, fit: Fit, today: TodayProgress?, widthDp: Float, heightDp: Float): View {
        val view = TodayWidget.views(context, settings, today, fit).apply(context, FrameLayout(context))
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
