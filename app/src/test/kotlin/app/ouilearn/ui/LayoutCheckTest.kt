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

package app.ouilearn.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ActivityScenario
import androidx.work.testing.WorkManagerTestInitHelper
import app.ouilearn.MainActivity
import app.ouilearn.OuiLearnApp
import app.ouilearn.R
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * Walks through setup and the main screens on a small phone (360 dp wide) in English and French, at normal
 * and large font sizes. Saves a screenshot of each screen to build/layout-check and lists every
 * text cut short with an ellipsis or broken in the middle of a word.
 *
 * It does not fail on what it finds: layout is a judgement call, so read report.txt and the
 * screenshots. CI uploads them as the layout-check artifact.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h740dp-xhdpi", application = LayoutCheckApp::class)
class LayoutCheckTest(private val language: String, private val fontScale: Float) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} font {1}")
        fun params(): List<Array<Any>> = listOf(
            arrayOf("en", 1.0f),
            arrayOf("fr", 1.0f),
            arrayOf("en", 1.3f),
            arrayOf("fr", 1.3f),
        )
    }

    @get:Rule
    val compose = createEmptyComposeRule()

    private val out = File("build/layout-check/$language-$fontScale").apply { deleteRecursively(); mkdirs() }
    private val findings = linkedSetOf<String>()
    private val errors = mutableListOf<String>()
    private lateinit var activity: MainActivity
    private var shot = 0

    @Test
    fun walkThroughTheApp() {
        RuntimeEnvironment.setQualifiers("+$language")
        RuntimeEnvironment.setFontScale(fontScale)
        val app = RuntimeEnvironment.getApplication() as OuiLearnApp
        val deadline = System.currentTimeMillis() + 180_000
        while (!app.container.deckReady.value && System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(50)
        }
        // Settings live in a process-wide DataStore, so start each run from a fresh install's state.
        // The tour is a dialog, which Robolectric does not draw, so it is marked as seen.
        runBlocking { app.container.settings.update { it.copy(onboarded = false, tutorialSeen = true) } }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity = it }
            step("onboarding") { onboarding() }
        }
        // Finishing setup navigates from a coroutine that Robolectric runs off the main thread,
        // so mark setup done and start again, as the app does on its next launch.
        runBlocking { app.container.settings.update { it.copy(onboarded = true) } }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity = it }
            step("today") { waitFor(R.string.today_start); capture("today"); scrollCapture("today", 2) }
            step("topics") { click(R.string.topics_title); waitFor(R.string.topics_study); capture("topics"); scrollCapture("topics", 3); back() }
            step("le or la") { gender() }
            step("study") { study() }
            step("browse") { browse() }
            step("learn") { learn() }
            step("progress") { click(R.string.nav_progress); waitFor(R.string.stats_streak); capture("progress"); scrollCapture("progress", 2) }
            step("settings") { settings() }
        }

        val report = buildString {
            appendLine("Layout check: $language, font scale $fontScale, 360 dp wide")
            appendLine()
            appendLine("Text problems (${findings.size}):")
            findings.forEach { appendLine("- $it") }
            appendLine()
            appendLine("Steps that could not run (${errors.size}):")
            errors.forEach { appendLine("- $it") }
        }
        File(out, "report.txt").writeText(report)
        println(report)
    }

    private fun onboarding() {
        capture("onboarding-welcome")
        scrollCapture("onboarding-welcome", 1)
        click(R.string.onboarding_set_up)
        capture("onboarding-level")
        tryClick(R.string.selfcheck_open)
        scrollCapture("onboarding-level", 4)
        for (name in listOf("region", "pace", "topics", "practice", "finish")) {
            clickFirstOf(R.string.action_next, R.string.action_skip)
            capture("onboarding-$name")
            scrollCapture("onboarding-$name", 2)
        }
    }

    private fun gender() {
        click(R.string.gender_title)
        waitFor(R.string.gender_feminine_endings)
        capture("gender-lesson")
        scrollCapture("gender-lesson", 3)
        click(R.string.gender_start)
        waitFor(R.string.gender_pick_m)
        capture("gender-question")
        click(R.string.gender_pick_m)
        capture("gender-answer")
        back()
        back()
    }

    private fun study() {
        click(R.string.nav_today)
        waitFor(R.string.today_start)
        click(R.string.today_start)
        waitFor(R.string.study_show_answer)
        capture("study-question")
        click(R.string.study_show_answer)
        capture("study-answer")
        scrollCapture("study-answer", 2)
        back()
    }

    private fun browse() {
        click(R.string.nav_browse)
        capture("browse")
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("relou")
        idle()
        capture("browse-search")
        val result = hasText("relou") and hasClickAction() and !hasSetTextAction()
        compose.waitUntil(20_000) { compose.onAllNodes(result).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        compose.onAllNodes(result).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        waitFor(R.string.entry_your_progress)
        capture("entry")
        scrollCapture("entry", 4)
        back()
    }

    private fun learn() {
        click(R.string.nav_phrasebook)
        waitFor(R.string.lessons_for_you)
        capture("lessons")
        scrollCapture("lessons", 3)
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToIndex(0)
        idle()
        // The first lesson picked for a new A1 learner.
        val first = if (language == "fr") "Dire bonjour et au revoir" else "Say hello and goodbye"
        compose.onAllNodes(hasText(first) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        waitFor(R.string.lesson_phrases)
        capture("lesson")
        scrollCapture("lesson", 6)
        val start = hasText(activity.resources.getQuantityString(R.plurals.lesson_start, 9, 9).substringBefore("("), substring = true) and hasClickAction()
        compose.onAllNodes(start).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        waitFor(R.string.lesson_gap_prompt)
        capture("lesson-exercise")
        back()
        click(R.string.sayit_tab_reading)
        waitFor(R.string.reading_intro)
        capture("reading")
        compose.onAllNodes(hasText("Le corbeau et le renard") and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        waitFor(R.string.reading_tap_hint)
        capture("reading-text")
        scrollCapture("reading-text", 2)
        back()
        click(R.string.sayit_tab_situations)
        waitFor(R.string.phrasebook_practise)
        capture("situations")
        scrollCapture("situations", 2)
        // The shortcuts sit at the top of a lazy list, so bring them back before clicking one.
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToIndex(0)
        idle()
        click(R.string.mistakes_title)
        waitFor(R.string.mistakes_practise_mix)
        capture("mistakes")
        back()
        click(R.string.nav_phrasebook)
        waitFor(R.string.phrasebook_practise)
        click(R.string.phrasebook_practise)
        waitFor(R.string.practise_reveal)
        capture("practise")
        click(R.string.practise_reveal)
        capture("practise-revealed")
        back()
    }

    private fun settings() {
        click(R.string.nav_settings)
        capture("settings")
        scrollCapture("settings", 12)
        // The folders with the most rows, and the colour swatches.
        val folders = listOf(
            R.string.settings_general to "general",
            R.string.settings_study to "study",
            R.string.settings_appearance to "appearance",
            R.string.settings_effects to "effects",
        )
        for ((title, name) in folders) {
            click(title)
            capture("settings-$name")
            scrollCapture("settings-$name", 4)
            back()
        }
    }

    private fun step(name: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            errors += "$name: ${t.javaClass.simpleName}: ${t.message?.lineSequence()?.firstOrNull()}"
            runCatching { capture("failed-$name") }
        }
    }

    private fun s(id: Int) = activity.getString(id)

    private fun idle() {
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
        compose.waitForIdle()
    }

    private fun exists(id: Int) = compose.onAllNodes(hasText(s(id))).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    private fun waitFor(id: Int) {
        compose.waitUntil(20_000) { exists(id) }
    }

    /** Clicks through semantics rather than touch, so a node half off screen or under a dialog still works. */
    private fun click(id: Int) {
        compose.onAllNodes(hasText(s(id)) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
    }

    private fun tryClick(id: Int) {
        if (exists(id)) runCatching { click(id) }
    }

    private fun clickFirstOf(vararg ids: Int) {
        val id = ids.first { exists(it) }
        click(id)
    }

    private fun back() {
        compose.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        idle()
    }

    private fun scrollCapture(name: String, times: Int) {
        repeat(times) { i ->
            val scrollable = compose.onAllNodes(hasScrollAction()).fetchSemanticsNodes(atLeastOneRootRequired = false)
            if (scrollable.isEmpty()) return
            val before = compose.onAllNodes(hasScrollAction()).onFirst().fetchSemanticsNode()
                .config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke()
            compose.onAllNodes(hasScrollAction()).onFirst().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 1000f) }
            idle()
            val after = compose.onAllNodes(hasScrollAction()).onFirst().fetchSemanticsNode()
                .config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke()
            if (before != null && before == after) return
            idle()
            capture("$name-scroll${i + 1}")
        }
    }

    private fun capture(name: String) {
        idle()
        val roots = compose.onAllNodes(isRoot()).fetchSemanticsNodes().size
        for (i in 0 until roots) {
            val bitmap = compose.onAllNodes(isRoot())[i].captureToImage().asAndroidBitmap()
            val suffix = if (i > 0) "-layer$i" else ""
            val file = "%02d-%s%s".format(++shot, name, suffix)
            File(out, "$file.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            // A smaller copy that CI prints into the log, for reading without the artifact.
            val small = Bitmap.createScaledBitmap(bitmap, bitmap.width * 2 / 3, bitmap.height * 2 / 3, true)
            File(out, "small").apply { mkdirs() }.resolve("$file.jpg").outputStream().use {
                small.compress(Bitmap.CompressFormat.JPEG, 70, it)
            }
        }
        checkText(name)
    }

    private fun checkText(screen: String) {
        val nodes = compose
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
        for (node in nodes) {
            val results = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
            val r = results.firstOrNull() ?: continue
            val text = r.layoutInput.text.text
            if (text.isBlank()) continue
            val problems = mutableListOf<String>()
            // Overflow flags are unreliable under Robolectric's fonts (every line reports it), so clipping
            // is judged from the screenshots; ellipses and words broken across lines are reliable.
            if ((0 until r.lineCount).any { r.isLineEllipsized(it) }) problems += "ellipsized"
            for (line in 0 until r.lineCount - 1) {
                val end = r.getLineEnd(line)
                if (end in 1 until text.length && text[end - 1].isLetter() && text[end].isLetter()) {
                    problems += "word broken at «${text.substring(maxOf(0, end - 8), minOf(text.length, end + 8))}»"
                }
            }
            if (problems.isNotEmpty()) {
                val shown = text.replace('\n', ' ').let { if (it.length > 70) it.take(70) + "…" else it }
                findings += "[$screen] \"$shown\" (${r.size.width}x${r.size.height}px, ${r.lineCount} lines): ${problems.joinToString()}"
            }
        }
    }
}

/** The real app, with WorkManager set up for tests first (reminders schedule work on start). */
class LayoutCheckApp : OuiLearnApp() {
    override fun onCreate() {
        WorkManagerTestInitHelper.initializeTestWorkManager(this)
        super.onCreate()
    }
}
