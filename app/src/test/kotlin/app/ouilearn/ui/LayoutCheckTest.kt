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

package app.ouilearn.ui

import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ActivityScenario
import androidx.work.testing.WorkManagerTestInitHelper
import app.ouilearn.OuiLearnActivity
import app.ouilearn.OuiLearnApp
import app.ouilearn.core.routine.Routine
import app.ouilearn.data.ThemeMode
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.about_title
import app.ouilearn.ui.res.action_add_card
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.action_continue
import app.ouilearn.ui.res.action_discard
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.browse_every_word
import app.ouilearn.ui.res.browse_find_by
import app.ouilearn.ui.res.browse_home_search
import app.ouilearn.ui.res.conj_show_answer
import app.ouilearn.ui.res.conj_tenses_title
import app.ouilearn.ui.res.conj_type_instead
import app.ouilearn.ui.res.conj_title
import app.ouilearn.ui.res.draft_title
import app.ouilearn.ui.res.edit_gender_help
import app.ouilearn.ui.res.edit_more
import app.ouilearn.ui.res.gender_feminine_endings
import app.ouilearn.ui.res.gender_masculine
import app.ouilearn.ui.res.gender_pick_m
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.grammar_in_texts
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.lesson_gap_prompt
import app.ouilearn.ui.res.lesson_phrases
import app.ouilearn.ui.res.lesson_start
import app.ouilearn.ui.res.lessons_next
import app.ouilearn.ui.res.lessons_start_next
import app.ouilearn.ui.res.links_where_used
import app.ouilearn.ui.res.listen_no_voice
import app.ouilearn.ui.res.listen_stop
import app.ouilearn.ui.res.listen_to_text
import app.ouilearn.ui.res.mistakes_practise_this
import app.ouilearn.ui.res.mistakes_title
import app.ouilearn.ui.res.moved_body
import app.ouilearn.ui.res.moved_title
import app.ouilearn.ui.res.nav_browse
import app.ouilearn.ui.res.nav_phrasebook
import app.ouilearn.ui.res.nav_progress
import app.ouilearn.ui.res.nav_settings
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.note_text_hint
import app.ouilearn.ui.res.notes_new
import app.ouilearn.ui.res.notes_title
import app.ouilearn.ui.res.phrase_levels_title
import app.ouilearn.ui.res.phrase_linking_title
import app.ouilearn.ui.res.practice_situations
import app.ouilearn.ui.res.practise_reveal
import app.ouilearn.ui.res.progress_history
import app.ouilearn.ui.res.progress_lessons_reading
import app.ouilearn.ui.res.progress_rule
import app.ouilearn.ui.res.rate_easy
import app.ouilearn.ui.res.rate_good
import app.ouilearn.ui.res.reading_level_shown
import app.ouilearn.ui.res.reading_read_it
import app.ouilearn.ui.res.reading_show_english
import app.ouilearn.ui.res.routine_add_step
import app.ouilearn.ui.res.routine_change
import app.ouilearn.ui.res.routine_edit
import app.ouilearn.ui.res.routine_first_weeks
import app.ouilearn.ui.res.routine_how_much
import app.ouilearn.ui.res.routine_one_lesson
import app.ouilearn.ui.res.routine_one_topic
import app.ouilearn.ui.res.routine_paste
import app.ouilearn.ui.res.routine_paste_show
import app.ouilearn.ui.res.routine_ready_verbs
import app.ouilearn.ui.res.routine_search_lessons
import app.ouilearn.ui.res.routine_share
import app.ouilearn.ui.res.routine_share_copy
import app.ouilearn.ui.res.routine_steps
import app.ouilearn.ui.res.routine_use_beside_own
import app.ouilearn.ui.res.routine_use_week_beside_own
import app.ouilearn.ui.res.routines_active
import app.ouilearn.ui.res.routines_for_all
import app.ouilearn.ui.res.routines_none_saved
import app.ouilearn.ui.res.sayit_tab_lessons
import app.ouilearn.ui.res.sayit_tab_practice
import app.ouilearn.ui.res.sayit_tab_reading
import app.ouilearn.ui.res.sayit_tab_situations
import app.ouilearn.ui.res.search_words
import app.ouilearn.ui.res.settings_about
import app.ouilearn.ui.res.settings_appearance
import app.ouilearn.ui.res.settings_effects
import app.ouilearn.ui.res.settings_general
import app.ouilearn.ui.res.settings_study
import app.ouilearn.ui.res.setup_check
import app.ouilearn.ui.res.setup_done
import app.ouilearn.ui.res.setup_learn_word
import app.ouilearn.ui.res.setup_level
import app.ouilearn.ui.res.setup_level_check
import app.ouilearn.ui.res.share_empty_title
import app.ouilearn.ui.res.share_in_words
import app.ouilearn.ui.res.share_keep
import app.ouilearn.ui.res.share_title
import app.ouilearn.ui.res.stats_lessons
import app.ouilearn.ui.res.stats_streak
import app.ouilearn.ui.res.study_check
import app.ouilearn.ui.res.study_show_answer
import app.ouilearn.ui.res.study_wait_go
import app.ouilearn.ui.res.study_wait_later
import app.ouilearn.ui.res.tense_passe_compose
import app.ouilearn.ui.res.today_done_title
import app.ouilearn.ui.res.today_edit
import app.ouilearn.ui.res.today_else
import app.ouilearn.ui.res.today_goal_left
import app.ouilearn.ui.res.today_goal_met
import app.ouilearn.ui.res.today_study_button
import app.ouilearn.ui.res.topics_intro
import app.ouilearn.ui.res.topics_practice_counts
import app.ouilearn.ui.res.topics_title
import app.ouilearn.ui.res.trainer_change
import app.ouilearn.ui.res.trainer_start
import app.ouilearn.ui.res.word_add
import java.io.File
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertTrue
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
 * and large font sizes, and on a tablet held both ways.
 * Saves a screenshot of each screen to build/layout-check and lists every
 * text cut short with an ellipsis or broken in the middle of a word.
 *
 * It does not fail on what it finds: layout is a judgement call, so read report.txt and the
 * screenshots. CI uploads them as the layout-check artifact.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h740dp-xhdpi", application = LayoutCheckApp::class)
class LayoutCheckTest(private val language: String, private val fontScale: Float, private val screen: Screen, private val dark: Boolean) {

    /** The screen sizes walked through, as Android resource qualifiers. */
    enum class Screen(val label: String, val qualifiers: String) {
        Phone("360 dp wide", ""),
        TabletLandscape("tablet in landscape, 1280 by 800 dp", "-sw800dp-w1280dp-h800dp-xlarge-land"),
        TabletPortrait("tablet in portrait, 800 by 1280 dp", "-sw800dp-w800dp-h1280dp-xlarge-port"),
    }


    companion object {
        /** From this many lines on, a text that ends in an ellipsis is the start of a longer one. */
        private const val EXCERPT_LINES = 3

        /** What the code of a shared routine begins with. */
        private const val CODE_START = "OuiLearn-routine:"

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} font {1} {2} dark {3}")
        fun params(): List<Array<Any>> = listOf(
            arrayOf("en", 1.0f, Screen.Phone, false),
            arrayOf("fr", 1.0f, Screen.Phone, false),
            arrayOf("en", 1.3f, Screen.Phone, false),
            arrayOf("fr", 1.3f, Screen.Phone, false),
            arrayOf("en", 1.0f, Screen.TabletLandscape, false),
            arrayOf("fr", 1.0f, Screen.TabletPortrait, false),
            // Québec French and the dark theme, which the runs above don't reach.
            arrayOf("fr-rCA", 1.0f, Screen.Phone, true),
            arrayOf("en", 1.0f, Screen.TabletPortrait, true),
            // Large text on a tablet held sideways, where two columns share the width.
            arrayOf("fr", 1.3f, Screen.TabletLandscape, true),
        )
    }

    @get:Rule
    val compose = createEmptyComposeRule()

    private val out = File(
        "build/layout-check/$language-$fontScale" + (if (screen == Screen.Phone) "" else "-${screen.name}") + if (dark) "-dark" else "",
    ).apply { deleteRecursively(); mkdirs() }
    private val findings = linkedSetOf<String>()
    private val errors = mutableListOf<String>()
    private val configurations = mutableListOf<String>()
    private lateinit var activity: OuiLearnActivity
    private var shot = 0

    @Test
    fun walkThroughTheApp() {
        // Font scale first, then the language: RuntimeEnvironment.setFontScale updates the live
        // configuration in place, which Robolectric overwrites with a stale copy once anything has
        // made a configuration context (as AppLanguage.wrap does), so it set neither. setQualifiers
        // starts from a copy of the system configuration, so it carries the font scale through.
        val system = Resources.getSystem()
        system.configuration.fontScale = fontScale
        // Deprecated since Android 14, which scales sp by fontScale; set too for code that still reads it.
        @Suppress("DEPRECATION")
        system.displayMetrics.scaledDensity = system.displayMetrics.density * fontScale
        RuntimeEnvironment.setQualifiers("+$language${screen.qualifiers}")
        // The shared screens choose their strings by the default locale.
        Locale.setDefault(if (language == "en") Locale.US else Locale.forLanguageTag(language.replace("-r", "-")))
        val app = RuntimeEnvironment.getApplication() as OuiLearnApp
        val deadline = System.currentTimeMillis() + 180_000
        while (!app.container.deckReady.value && System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(50)
        }
        // Settings live in a process-wide DataStore, so start each run from a fresh install's state.
        // The tour is a dialog, which Robolectric does not draw, so it is marked as seen.
        runBlocking {
            app.container.settings.update {
                it.copy(onboarded = false, tutorialSeen = true, theme = if (dark) ThemeMode.Dark else ThemeMode.System)
            }
        }

        ActivityScenario.launch(OuiLearnActivity::class.java).use { scenario ->
            scenario.onActivity { activity = it }
                checkConfiguration("setup")
            step("onboarding") { onboarding() }
        }
        // Finishing setup navigates from a coroutine that Robolectric runs off the main thread,
        // so mark setup done and start again, as the app does on its next launch.
        runBlocking { app.container.settings.update { it.copy(onboarded = true) } }
        ActivityScenario.launch(OuiLearnActivity::class.java).use { scenario ->
            scenario.onActivity { activity = it }
            checkConfiguration("app")
            step("today") { compose.waitUntil(20_000) { studyButtonShown() && exists(Res.string.today_else) }; capture("today"); scrollCapture("today", 2) }
            step("tiles on today") { tiles() }
            step("new card") { newCard() }
            step("topics") { topics() }
            step("le or la") { gender() }
            step("linking words") { phrases() }
            step("study") { study() }
            step("browse") { browse() }
            step("learn") { learn() }
            step("my notes") { notes() }
            step("progress") { progress() }
            step("routine") { click(Res.string.nav_progress); waitFor(Res.string.routine_edit); click(Res.string.routine_edit); capture("routine"); scrollCapture("routine", 2); routinePages() }
            step("conjugation") { conjugation() }
            step("mistake drill") { mistakeDrill() }
            step("settings") { settings() }
            step("about") { click(Res.string.nav_settings); click(Res.string.settings_about); click(Res.string.about_title); capture("about"); scrollCapture("about", 2) }
            step("what has moved") { click(Res.string.nav_settings); click(Res.string.settings_about); click(Res.string.moved_title); waitFor(Res.string.moved_body); capture("moved"); scrollCapture("moved", 3); back() }
            // Last, since it uses up the day's cards: a short day with a small goal, to reach the
            // screens that come once the cards are in their steps and once they are done.
            // The settings outlive a run, so they are put back for the next one.
            step("study to the end") {
                var newPerDay = 0
                var dailyGoal = 0
                runBlocking {
                    app.container.settings.update {
                        newPerDay = it.newPerDay
                        dailyGoal = it.dailyGoal
                        it.copy(newPerDay = 4, dailyGoal = 6)
                    }
                }
                try {
                    studyToTheEnd()
                } finally {
                    runBlocking { app.container.settings.update { it.copy(newPerDay = newPerDay, dailyGoal = dailyGoal) } }
                }
            }
        }

        val report = buildString {
            appendLine("Layout check: $language, font scale $fontScale, ${screen.label}" + if (dark) ", dark theme" else "")
            appendLine()
            configurations.forEach { appendLine(it) }
            appendLine()
            appendLine("Text problems (${findings.size}):")
            findings.forEach { appendLine("- $it") }
            appendLine()
            appendLine("Steps that could not run (${errors.size}):")
            errors.forEach { appendLine("- $it") }
        }
        File(out, "report.txt").writeText(report)
        println(report)
        // A step that stops leaves its pages undrawn, so an empty list of text problems would say nothing about them.
        assertTrue("Steps that could not run:\n" + errors.joinToString("\n"), errors.isEmpty())
    }

    /** Setup: the French to learn, the level with its check, the first word, and the pace. */
    private fun onboarding() {
        capture("setup-welcome")
        scrollCapture("setup-welcome", 2)
        click(Res.string.action_continue)
        waitFor(Res.string.setup_level)
        capture("setup-level")
        scrollCapture("setup-level", 2)
        click(Res.string.setup_level_check)
        waitFor(Res.string.setup_check)
        capture("setup-check")
        scrollCapture("setup-check", 2)
        back()
        waitFor(Res.string.setup_level)
        click(Res.string.setup_learn_word)
        compose.waitUntil(60_000) { exists(Res.string.study_show_answer) }
        capture("setup-word")
        click(Res.string.study_show_answer)
        capture("setup-word-answer")
        scrollCapture("setup-word-answer", 2)
        val good = hasContentDescription(s(Res.string.rate_good), substring = true) and hasClickAction()
        compose.onAllNodes(good).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(20_000) { exists(Res.string.setup_done) }
        capture("setup-pace")
        scrollCapture("setup-pace", 2)
    }

    /** Progress, the pages one tap down from it, and the picture of it to share. */
    private fun progress() {
        click(Res.string.nav_progress)
        waitFor(Res.string.progress_rule)
        capture("progress")
        scrollCapture("progress", 2)
        click(Res.string.progress_rule)
        capture("progress-rule")
        click(Res.string.progress_history)
        waitFor(Res.string.stats_streak)
        capture("progress-history")
        scrollCapture("progress-history", 2)
        back()
        waitFor(Res.string.progress_lessons_reading)
        click(Res.string.progress_lessons_reading)
        waitFor(Res.string.stats_lessons)
        capture("progress-lessons")
        back()
        waitFor(Res.string.share_title)
        click(Res.string.share_title)
        compose.waitUntil(20_000) { exists(Res.string.share_in_words) || exists(Res.string.share_empty_title) }
        capture("share")
        scrollCapture("share", 2)
        tryClick(Res.string.share_keep)
        capture("share-keep")
    }

    /** A step added from its list, the step's own page, the message that shares the routine, and the other routines. */
    private fun routinePages() {
        // The settings outlive a run: a step that is there already can't be added, and the next run starts without one.
        val app = RuntimeEnvironment.getApplication() as OuiLearnApp
        try {
            click(Res.string.routine_add_step)
            waitFor(Res.string.routine_one_topic)
            capture("routine-add")
            scrollCapture("routine-add", 1)
            click(Res.string.routine_one_lesson)
            waitFor(Res.string.routine_search_lessons)
            capture("routine-lessons")
            back()
            click(Res.string.conj_title)
            waitFor(Res.string.tense_passe_compose)
            click(Res.string.tense_passe_compose)
            waitFor(Res.string.routine_how_much)
            capture("routine-step")
            click(Res.string.action_save)
            // With room for it, the message is on the page already.
            if (!exists(Res.string.routine_share_copy)) {
                click(Res.string.routine_share)
                waitFor(Res.string.routine_share_copy)
            }
            capture("routine-share")
            if (!exists(Res.string.routine_steps)) back()
            click(Res.string.routine_change)
            waitFor(Res.string.routine_ready_verbs)
            capture("routines")
            scrollCapture("routines", 1)
            click(Res.string.routine_first_weeks)
            // Beside the steps above, it names both choices.
            val firstWeek = runBlocking { getString(Res.string.routine_use_week_beside_own, 1) }
            compose.waitUntil(20_000) { compose.onAllNodes(hasText(firstWeek)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
            capture("routine-weeks")
            scrollCapture("routine-weeks", 1)
            back()
            waitFor(Res.string.routine_ready_verbs)
            click(Res.string.routine_ready_verbs)
            waitFor(Res.string.routine_use_beside_own)
            capture("routine-preview")
            click(Res.string.routine_use_beside_own)
            waitFor(Res.string.routines_none_saved)
            capture("routines-two")
            scrollCapture("routines-two", 1)
            click(Res.string.routine_paste)
            waitFor(Res.string.routine_paste_show)
            capture("routine-paste")
            back()
            back()
            waitFor(Res.string.routines_for_all)
            capture("routine-two")
            scrollCapture("routine-two", 1)
            back()
            click(Res.string.nav_today)
            waitFor(Res.string.routines_active)
            capture("today-two-routines")
        } finally {
            runBlocking { app.container.settings.update { it.copy(routine = Routine(), besideRoutines = emptyList(), savedRoutines = emptyList()) } }
        }
    }

    private fun gender() {
        click(Res.string.gender_title)
        waitFor(Res.string.gender_feminine_endings)
        capture("gender-lesson")
        scrollCapture("gender-lesson", 3)
        click(Res.string.trainer_start)
        waitFor(Res.string.gender_pick_m)
        capture("gender-question")
        click(Res.string.gender_pick_m)
        capture("gender-answer")
        back()
        back()
    }

    /** The Linking words trainer: its first page, every choice behind Change, a question, and the answer with its explanation. */
    private fun phrases() {
        click(Res.string.nav_phrasebook)
        click(Res.string.sayit_tab_practice)
        waitFor(Res.string.phrase_linking_title)
        click(Res.string.phrase_linking_title)
        // The first load builds the word finder that cuts the gaps, which is slow under Robolectric.
        compose.waitUntil(180_000) { exists(Res.string.trainer_start) }
        capture("phrases")
        scrollCapture("phrases", 2)
        click(Res.string.trainer_change)
        waitFor(Res.string.phrase_levels_title)
        capture("phrases-setup")
        scrollCapture("phrases-setup", 2)
        back()
        click(Res.string.trainer_start)
        waitFor(Res.string.action_close)
        capture("phrases-question")
        // The choices are the buttons with text on them, apart from the one that gives the answer.
        val skip = setOf(s(Res.string.conj_show_answer))
        val choice = hasClickAction() and SemanticsMatcher("a choice") { node ->
            node.config.getOrNull(SemanticsProperties.Role) == Role.Button &&
                node.config.getOrNull(SemanticsProperties.Text)?.joinToString("")?.let { it.isNotBlank() && it !in skip } == true
        }
        compose.onAllNodes(choice).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        capture("phrases-answer")
        scrollCapture("phrases-answer", 1)
        back()
        back()
    }

    /** Conjugation: its first page, every choice behind Change, and the first question, chosen from three forms and then typed. */
    private fun conjugation() {
        click(Res.string.nav_phrasebook)
        click(Res.string.sayit_tab_practice)
        waitFor(Res.string.conj_title)
        click(Res.string.conj_title)
        waitFor(Res.string.trainer_start)
        capture("conjugation")
        scrollCapture("conjugation", 3)
        click(Res.string.trainer_change)
        waitFor(Res.string.conj_tenses_title)
        capture("conjugation-setup")
        scrollCapture("conjugation-setup", 3)
        back()
        click(Res.string.trainer_start)
        waitFor(Res.string.conj_type_instead)
        capture("conjugation-choices")
        click(Res.string.conj_type_instead)
        waitFor(Res.string.conj_show_answer)
        capture("conjugation-question")
    }

    /** A mixed drill from Common mistakes, opened from the Learn tab. */
    private fun mistakeDrill() {
        click(Res.string.nav_phrasebook)
        click(Res.string.sayit_tab_practice)
        waitFor(Res.string.mistakes_title)
        click(Res.string.mistakes_title)
        waitFor(Res.string.trainer_start)
        click(Res.string.trainer_start)
        waitFor(Res.string.action_close)
        capture("mistake-drill")
        // The mix also has typed questions.
        if (exists(Res.string.study_check)) return
        // Whichever choice this is, the panel at the foot says so, with its reason and Next.
        val choice = hasClickAction() and SemanticsMatcher("a choice") { node ->
            node.config.getOrNull(SemanticsProperties.Role) == Role.Button && node.config.getOrNull(SemanticsProperties.Text)?.joinToString("")?.isNotBlank() == true
        }
        compose.onAllNodes(choice).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        capture("mistake-answer")
    }

    /** Today once the first days are over: the practice tiles, then the same while they can be moved. */
    private fun tiles() {
        val app = RuntimeEnvironment.getApplication() as OuiLearnApp
        runBlocking { app.container.settings.update { it.copy(firstDays = false) } }
        try {
            compose.waitUntil(20_000) { exists(Res.string.today_edit) && exists(Res.string.today_else) }
            capture("today-tiles")
            scrollCapture("today-tiles", 2)
            click(Res.string.today_edit)
            capture("today-moving")
            scrollCapture("today-moving", 2)
            click(Res.string.action_done)
        } finally {
            // The settings outlive a run, and the next one starts with the page for the first days.
            runBlocking { app.container.settings.update { it.copy(firstDays = true) } }
        }
    }

    /** A card of the learner's own: a noun, whose gender is asked, and all that More details holds. */
    private fun newCard() {
        click(Res.string.nav_today)
        click(Res.string.action_add_card)
        compose.waitUntil(20_000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size > 1 }
        // A wide window has the rest of the form in a second column.
        val folded = exists(Res.string.edit_more)
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("l’arbre")
        compose.onAllNodes(hasSetTextAction())[1].performTextInput("tree")
        waitFor(Res.string.edit_gender_help)
        capture("new-card")
        click(Res.string.gender_masculine)
        if (folded) click(Res.string.edit_more)
        capture("new-card-details")
        scrollCapture("new-card-details", 3)
        // Leaves a draft, which Today offers and the form has again.
        back()
        click(Res.string.nav_today)
        click(Res.string.action_add_card)
        waitFor(Res.string.draft_title)
        capture("new-card-draft")
        click(Res.string.action_discard)
        back()
    }

    private fun study() {
        click(Res.string.nav_today)
        compose.waitUntil(20_000) { studyButtonShown() }
        compose.onAllNodes(studyButton()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        waitFor(Res.string.study_show_answer)
        capture("study-question")
        click(Res.string.study_show_answer)
        capture("study-answer")
        scrollCapture("study-answer", 2)
        back()
    }

    private fun studyToTheEnd() {
        click(Res.string.nav_today)
        compose.waitUntil(20_000) { studyButtonShown() }
        compose.onAllNodes(studyButton()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        // Good leaves a new card in a learning step, so the session stops on the screen that waits for them.
        gradeAll(Res.string.rate_good)
        if (exists(Res.string.study_wait_later)) {
            settle { shown(runBlocking { getPluralString(Res.plurals.today_goal_left, 2, 2) }) }
            capture("study-waiting")
            val studyNow = runBlocking { getPluralString(Res.plurals.study_wait_go, 2) }
            compose.onAllNodes(hasText(studyNow) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            idle()
            gradeAll(Res.string.rate_easy)
        }
        waitFor(Res.string.action_done)
        settle { shown(s(Res.string.today_goal_met)) }
        capture("study-end")
        scrollCapture("study-end", 1)
        click(Res.string.action_done)
        waitFor(Res.string.today_done_title)
        capture("today-done")
    }

    private fun shown(text: String) =
        compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    /** Counts read from the database reach a screen a moment after it opens. Waits for them, then goes on either way. */
    private fun settle(condition: () -> Boolean) {
        val _ = runCatching { compose.waitUntil(10_000, condition) }
    }

    /** Answers each card the session shows with [rating], until it has no card to show. */
    private fun gradeAll(rating: StringResource) {
        fun stopped() = exists(Res.string.study_wait_later) || exists(Res.string.action_done)
        repeat(30) {
            compose.waitUntil(20_000) { exists(Res.string.study_show_answer) || stopped() }
            if (stopped()) return
            click(Res.string.study_show_answer)
            // The button says more than its name to a screen reader: "Good, comes back in 10 minutes".
            val button = hasContentDescription(s(rating), substring = true) and hasClickAction()
            compose.waitUntil(20_000) { compose.onAllNodes(button).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
            compose.onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            idle()
        }
    }

    private fun browse() {
        click(Res.string.nav_browse)
        waitFor(Res.string.browse_home_search)
        capture("browse")
        scrollCapture("browse", 1)
        click(Res.string.browse_home_search)
        compose.waitUntil(20_000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        // Found in every group, and the picture waits for the results.
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("subjonctif")
        waitFor(Res.string.grammar_title)
        capture("search")
        scrollCapture("search", 3)
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("relou")
        idle()
        // Its card is headed « relou/reloue ».
        val result = hasText("relou", substring = true) and hasClickAction() and !hasSetTextAction()
        compose.waitUntil(20_000) { compose.onAllNodes(result).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        compose.onAllNodes(result).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        waitFor(Res.string.links_where_used)
        capture("entry")
        scrollCapture("entry", 4)
        backUntil(Res.string.browse_find_by)
        click(Res.string.browse_every_word)
        waitFor(Res.string.search_words)
        // Meanings keep to one line in this list, so the words shown are some with short ones.
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("bientôt")
        compose.waitUntil(20_000) { shown("à bientôt") }
        capture("words")
        backUntil(Res.string.browse_find_by)
        click(Res.string.grammar_title)
        val point = hasText("Imparfait") and hasClickAction()
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(point)
        capture("grammar")
        compose.onAllNodes(point).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        waitFor(Res.string.grammar_in_texts)
        capture("grammar-point")
        backUntil(Res.string.browse_find_by)
        situations()
    }

    /** Situations, one of them, and one of its expressions. */
    private fun situations() {
        click(Res.string.sayit_tab_situations)
        waitFor(Res.string.practice_situations)
        capture("situations")
        scrollCapture("situations", 2)
        // A situation's page and the full page of one of its expressions. On a wide tablet both
        // have their overview beside them, as the text and the lesson above do.
        // Situations are filed under their kind, which opens on a click. A wide page has the first one open.
        val kind = hasText(if (language.startsWith("fr")) "Salutations et politesse" else "Greetings and politeness") and hasClickAction()
        val situation = hasText(if (language.startsWith("fr")) "Dire bonjour" else "Saying hello") and hasClickAction()
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(kind)
        if (compose.onAllNodes(situation).fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty()) {
            compose.onAllNodes(kind).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            idle()
        }
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(situation)
        compose.onAllNodes(situation).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        val expression = hasText("bonjour") and hasClickAction()
        compose.waitUntil(20_000) { compose.onAllNodes(expression).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        capture("situation")
        scrollCapture("situation", 2)
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToIndex(0)
        idle()
        compose.onAllNodes(expression).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        waitFor(Res.string.links_where_used)
        capture("entry-page")
        scrollCapture("entry-page", 4)
        // The way into the drill sits at the top of the list, which opens there again.
        backUntil(Res.string.browse_find_by)
        click(Res.string.sayit_tab_situations)
        waitFor(Res.string.practice_situations)
        click(Res.string.practice_situations)
        waitFor(Res.string.practise_reveal)
        capture("practise")
        click(Res.string.practise_reveal)
        capture("practise-revealed")
        backUntil(Res.string.browse_find_by)
    }

    private fun openText(title: String) {
        val card = hasText(title) and hasClickAction()
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(card)
        compose.onAllNodes(card).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        // The reader's English button, always in its top bar; the tap hint can sit below a long note at large text sizes.
        waitFor(Res.string.reading_show_english)
    }

    private fun topics() {
        click(Res.string.nav_browse)
        waitFor(Res.string.browse_home_search)
        waitFor(Res.string.topics_title)
        val health = hasText(if (language.startsWith("fr")) "Santé" else "Health", substring = true) and hasClickAction()
        // A tablet on its side shows the topics on Browse itself, so no tile leads to their list.
        val list = compose.onAllNodes(named(Res.string.topics_title) and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        if (list) {
            click(Res.string.topics_title)
            // A wide window has the first topic open beside the list, and no line above the list.
            compose.waitUntil(20_000) { exists(Res.string.topics_intro) || exists(Res.string.topics_practice_counts) }
        }
        val wide = !exists(Res.string.topics_intro)
        capture("topics")
        if (list) {
            // Large text leaves it below the screen, where it isn't built yet.
            compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(health)
            idle()
        }
        compose.onAllNodes(health).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        waitFor(Res.string.topics_practice_counts)
        capture("topic")
        scrollCapture("topic", 1)
        if (!wide) {
            back()
            compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(0)
            waitFor(Res.string.topics_intro)
            scrollCapture("topics", 3)
        }
        back()
        click(Res.string.nav_today)
        waitFor(Res.string.gender_title)
    }

    private fun learn() {
        click(Res.string.nav_phrasebook)
        click(Res.string.sayit_tab_reading)
        waitFor(Res.string.reading_read_it)
        capture("reading")
        openText("Le corbeau et le renard")
        capture("reading-text")
        scrollCapture("reading-text", 2)
        back()
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(0)
        idle()
        // A long read opens on its first page, with the page controls. The first ones are at higher levels.
        val level = s(Res.string.reading_level_shown).substringBefore("%")
        compose.onAllNodes(hasContentDescription(level, substring = true)).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        compose.onAllNodes(hasText("C1", substring = true) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        openText("La Parure")
        capture("reading-long")
        scrollCapture("reading-long", 3)
        back()
        click(Res.string.sayit_tab_lessons)
        waitFor(Res.string.lessons_next)
        capture("lessons")
        scrollCapture("lessons", 3)
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToIndex(0)
        idle()
        click(Res.string.lessons_start_next)
        waitFor(Res.string.lesson_phrases)
        capture("lesson")
        scrollCapture("lesson", 6)
        // A lesson not practised yet has its Practise button at the end on a phone, and beside the
        // page on a wide window. A long lesson can still be mid-page after the captures.
        val start = hasText(runBlocking { getPluralString(Res.plurals.lesson_start, 9, 9) }.substringBefore("("), substring = true) and hasClickAction()
        if (compose.onAllNodes(start).fetchSemanticsNodes().isEmpty()) {
            compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(start)
            idle()
        }
        compose.onAllNodes(start).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        waitFor(Res.string.lesson_gap_prompt)
        capture("lesson-exercise")
        // Back from an exercise lands on the lesson's page first: go back until the tabs show.
        backUntil(Res.string.sayit_tab_practice)
        click(Res.string.sayit_tab_practice)
        waitFor(Res.string.mistakes_title)
        capture("practice")
        click(Res.string.listen_to_text)
        waitFor(Res.string.action_listen)
        capture("listen")
        click(Res.string.action_listen)
        // With no voice here, the page can say so instead.
        compose.waitUntil(20_000) { exists(Res.string.listen_stop) || exists(Res.string.listen_no_voice) }
        capture("listening")
        backUntil(Res.string.mistakes_title)
        click(Res.string.mistakes_title)
        waitFor(Res.string.trainer_start)
        capture("mistakes")
        // One mistake's page: its title is French in both languages.
        val mistake = hasText("20 ans", substring = true) and hasClickAction()
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(mistake)
        compose.onAllNodes(mistake).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
        val practise = hasText(runBlocking { getPluralString(Res.plurals.mistakes_practise_this, 3, 3) }.substringBefore("("), substring = true) and hasClickAction()
        compose.waitUntil(20_000) { compose.onAllNodes(practise).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        capture("mistake")
        back()
        back()
    }

    private fun notes() {
        click(Res.string.nav_browse)
        click(Res.string.notes_title)
        waitFor(Res.string.notes_new)
        capture("notes-none")
        click(Res.string.notes_new)
        waitFor(Res.string.note_text_hint)
        compose.onAllNodes(hasSetTextAction()).onLast().performTextInput("Le passé composé\nune étagère")
        // The line at the foot has the word at the cursor.
        waitFor(Res.string.word_add)
        capture("note")
        backUntil(Res.string.notes_new)
        waitFor(Res.string.notes_new)
        capture("notes")
    }

    private fun settings() {
        click(Res.string.nav_settings)
        capture("settings")
        scrollCapture("settings", 12)
        // The folders with the most rows, and the colour swatches.
        val folders = listOf(
            Res.string.settings_general to "general",
            Res.string.settings_study to "study",
            Res.string.settings_appearance to "appearance",
            Res.string.settings_effects to "effects",
        )
        for ((title, name) in folders) {
            // Beside the folder list, Back from the first folder leaves Settings.
            if (!exists(title)) click(Res.string.nav_settings)
            click(title)
            capture("settings-$name")
            scrollCapture("settings-$name", 4)
            back()
        }
    }

    /**
     * Notes the language and font scale the screens were really drawn with. A run that silently
     * falls back to English at the normal size would otherwise look like a clean pass.
     */
    private fun checkConfiguration(where: String) {
        fun describe(config: Configuration) =
            "${config.locales.toLanguageTags().ifEmpty { "none" }}, font scale ${config.fontScale}"
        val used = activity.resources.configuration
        configurations += "Configuration ($where): screens ${describe(used)}; app ${describe(activity.application.resources.configuration)}; " +
            "system ${describe(Resources.getSystem().configuration)}; default locale ${Locale.getDefault().toLanguageTag()}"
        val locale = if (used.locales.isEmpty) null else used.locales.get(0)
        val region = language.substringAfter("-r", "")
        val rightLanguage = locale != null && locale.language == language.substringBefore("-r") && (region.isEmpty() || locale.country == region)
        if (!rightLanguage || used.fontScale != fontScale) {
            errors += "$where: drawn in ${describe(used)} instead of $language, font scale $fontScale"
        }
    }

    private fun step(name: String, block: () -> Unit) {
        try {
            if (::activity.isInitialized && name != "onboarding") home()
            block()
        } catch (t: Throwable) {
            val reason = t.message?.lineSequence()?.map { it.trim() }?.filter { it.isNotEmpty() }?.take(2)?.joinToString(" ")
            errors += "$name: ${t.javaClass.simpleName}: $reason"
            val _ = runCatching { capture("failed-$name") }
        }
    }

    private fun s(id: StringResource) = runBlocking { getString(id) }

    private fun studyButton() = hasText(s(Res.string.today_study_button)) and hasClickAction()

    private fun studyButtonShown() = compose.onAllNodes(studyButton()).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    private fun idle() {
        compose.waitForIdle()
        ShadowLooper.idleMainLooper()
        compose.waitForIdle()
    }

    /** Text on screen, or the name of something shown as an icon alone, such as a tab. */
    private fun named(id: StringResource) = hasText(s(id)) or hasContentDescription(s(id))

    private fun exists(id: StringResource) = compose.onAllNodes(named(id)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    private fun waitFor(id: StringResource) {
        compose.waitUntil(20_000) { exists(id) }
    }

    /** Clicks through semantics rather than touch, so a node half off screen or under a dialog still works. */
    private fun click(id: StringResource) {
        compose.onAllNodes(named(id) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        idle()
    }

    private fun tryClick(id: StringResource) {
        if (exists(id)) { val _ = runCatching { click(id) } }
    }

    /**
     * Goes back until the navigation bar shows, so a step that stopped partway (on a screen without
     * the bar) doesn't stop every step after it.
     */
    private fun home() {
        repeat(6) {
            if (exists(Res.string.nav_today) && exists(Res.string.nav_settings)) return
            back()
        }
    }

    private fun backUntil(id: StringResource) {
        repeat(4) {
            if (exists(id)) return
            back()
        }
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
            compose.onAllNodes(hasScrollAction()).onFirst().performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy -> val _ = scrollBy(0f, 1000f) }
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
            // Its pixels aren't on the heap, so hundreds of pictures would wait there for a collection.
            bitmap.recycle()
        }
        checkText(name)
    }

    private fun checkText(screen: String) {
        val nodes = compose
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
        for (node in nodes) {
            val results = mutableListOf<TextLayoutResult>()
            val _ = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
            val r = results.firstOrNull() ?: continue
            val text = r.layoutInput.text.text
            if (text.isBlank()) continue
            val problems = mutableListOf<String>()
            // Overflow flags are unreliable under Robolectric's fonts (every line reports it), so clipping
            // is judged from the screenshots; ellipses and words broken across lines are reliable.
            // The start of a text on Today fills the room there is, so its end is cut on purpose.
            if (r.lineCount < EXCERPT_LINES && (0 until r.lineCount).any { r.isLineEllipsized(it) }) problems += "ellipsized"
            // The code of a shared routine has no spaces to break at.
            val code = text.indexOf(CODE_START).let { if (it < 0) text.length else it }
            for (line in 0 until r.lineCount - 1) {
                val end = r.getLineEnd(line)
                if (end in 1 until code && text[end - 1].isLetter() && text[end].isLetter()) {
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
