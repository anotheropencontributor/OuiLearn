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

package app.ouilearn.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.core.whichtense.TenseQuestion
import app.ouilearn.core.whichtense.WhichTense
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.LastActivity
import app.ouilearn.data.TenseAnswering
import app.ouilearn.data.Trainer
import app.ouilearn.data.WhichTensePractice
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.CentredOverviewFrame
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.conjugation.ConjugationScreen
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.whichtense.CompareTensesScreen
import app.ouilearn.ui.whichtense.WhichTenseDrillScreen
import app.ouilearn.ui.whichtense.WhichTenseScreen
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Which tense?: its first page, a round as a learner answers it, and the page that compares the tenses. */
@OptIn(ExperimentalTestApi::class)
class WhichTensePagesTest : RoundTests() {
    private val tenses: WhichTense by lazy { runBlocking { container.content.whichTense() } }

    /** Every verb to answer in [group], by its story as the page has it. */
    private fun verbs(group: TenseGroup): Map<String, TenseQuestion.InStory> =
        Level.entries.flatMap { tenses.stories(group, setOf(it)) }.flatMap { story -> tenses.questions(story.gaps.indices.map { "${story.id}:$it" }) }
            .filterIsInstance<TenseQuestion.InStory>().associateBy { asked(it) }

    /** The story with the verbs before this one in, this one as it is given, and the rest in brackets. */
    private fun asked(question: TenseQuestion.InStory): String = squeezed(
        question.pieces.withIndex().joinToString("") { (i, piece) ->
            val gap = question.story.gaps.getOrNull(i) ?: return@joinToString piece
            val subject = if (gap.subject.isEmpty()) "" else gap.subject + " "
            piece + when {
                i < question.at -> gap.choices.first().form
                i == question.at -> "$subject ${gap.verb} "
                else -> "$subject(${gap.verb})"
            }
        },
    )

    private fun squeezed(text: String) = plain(text).replace(Regex(" +"), " ").trim()

    private fun DesktopComposeUiTest.question(all: Map<String, TenseQuestion.InStory>): TenseQuestion.InStory? = texts().firstNotNullOfOrNull { all[squeezed(it)] }

    private fun DesktopComposeUiTest.next() {
        press("Next")
        waitForIdle()
    }

    /** What is underlined on the page. */
    private fun DesktopComposeUiTest.underlined(): List<String> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .flatMap { text -> text.spanStyles.filter { it.item.textDecoration == TextDecoration.Underline }.map { text.text.substring(it.start, it.end) } }

    /** Goes through an endless round of [group] until [stop] has seen what it looks for, and answers the rest right. */
    private fun DesktopComposeUiTest.until(group: TenseGroup, stop: (TenseQuestion.InStory) -> Boolean) {
        val all = verbs(group)
        repeat(150) {
            waitUntil(timeoutMillis = 60_000) { shows("Which tense fits the story?") || shows("These are all good French. Which one says this?") }
            val question = question(all)
            if (question != null && stop(question)) return
            if (onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()) press("Show answer") else pick(question?.answer?.form)
            waitForIdle()
            next()
        }
        error("no such question")
    }

    /** Picks the choice that starts with [form], or the first one. */
    private fun DesktopComposeUiTest.pick(form: String?) {
        val names = setOf("présent", "passé composé", "imparfait", "plus-que-parfait", "futur simple", "conditionnel", "conditionnel passé", "subjonctif", "subjonctif passé", "futur proche", "futur antérieur", "passé simple", "infinitif", "infinitif passé", "passé récent")
        val choices = onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.substringBefore(" · ") in names } }
        val node = choices.firstOrNull { node -> form != null && plain(node.config[SemanticsProperties.Text].first().text).equals(plain(form), ignoreCase = true) } ?: choices.first()
        onNode(SemanticsMatcher("the choice") { it.id == node.id }).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun DesktopComposeUiTest.type(text: String) {
        onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(text)
        onAllNodes(hasSetTextAction()).onFirst().performImeAction()
        waitForIdle()
    }

    @Composable
    private fun Drill(groups: String?, endless: Boolean = false) = CompositionLocalProvider(LocalOpenNotes provides OpenNotes(container)) {
        WhichTenseDrillScreen(groups, endless, onBack = {}, onOpenLink = {}, onOpenNote = {})
    }

    @BeforeTest
    fun atB1() = runBlocking {
        container.settings.update { it.copy(startLevel = Level.B1) }
        container.whichTenseSetup.choose(WhichTensePractice(setOf(TenseGroup.Si), TenseAnswering.Choose))
    }

    /** A phone on its side has no room for the reason under the question, so it stands beside it. */
    @Test
    fun theReasonShowsOnAPhoneOnItsSide() = play({ Drill(TenseGroup.ImparfaitPasseCompose.id, endless = true) }, width = 640, height = 360) {
        val all = verbs(TenseGroup.ImparfaitPasseCompose)
        waitUntil(timeoutMillis = 60_000) { question(all) != null || shows("These are all good French. Which one says this?") }
        pick(question(all)?.answer?.form)
        waitUntil(timeoutMillis = 10_000) { shows("Next") }
        waitForIdle()
        val reason = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).fetchSemanticsNodes().maxOf { it.boundsInRoot.height }
        assertTrue(reason > 60f, "$reason of the reason shows")
    }

    /** Beside the sidebar there is no room for the answers next to the story, and its lines would be too long to follow. */
    @Test
    fun aStoryOnAnUprightTabletIsNoWiderThanOtherQuestions() = play({ InFrame { Drill(TenseGroup.ImparfaitPasseCompose.id, endless = true) } }, width = 800, height = 1280) {
        waitUntil(timeoutMillis = 60_000) { shows("Check") || texts().size > 4 }
        waitForIdle()
        val widest = onAllNodes(hasClickAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes().maxOf { it.boundsInRoot.width }
        assertTrue(widest <= 640f, "$widest")
    }

    @Composable
    private fun InFrame(page: @Composable () -> Unit) =
        CompositionLocalProvider(LocalWideLayout provides true) { CentredOverviewFrame(640.dp) { _, _ -> page() } }

    @Test
    fun aRoundWithAMiss() = play({ Drill(null) }) {
        val chosen = container.lastActivity.chosen
        container.lastActivity.choose(LastActivity(ActivityKind.WhichTense), 20_000)
        val all = verbs(TenseGroup.Si)
        waitUntil(timeoutMillis = 60_000) { question(all) != null || shows("These are all good French. Which one says this?") }
        var asked = 0
        // The round can open with a question that has no story.
        while (question(all) == null) {
            pick(null)
            waitForIdle()
            asked++
            next()
        }
        val first = question(all)!!
        assertEquals(emptyList(), underlined(), "nothing points to the answer before it is given")
        pick(first.choices.first { !first.accepts(it) }.form)
        waitForIdle()
        assertTrue(shows("Not quite") && shows("See the rule"), "${texts()}")
        assertTrue(texts().any { plain(first.answer.form) in it })
        if (first.gap.hint != null) assertTrue(underlined().isNotEmpty(), "the word that points to it is marked")
        // Turning the phone keeps the answer and the round.
        leaveAndComeBack()
        waitUntil(timeoutMillis = 30_000) { shows("Next") }
        next()
        asked++
        while (!shows("Another round")) {
            val question = question(all)
            pick(question?.answer?.form ?: tenses.stories(TenseGroup.Si, setOf(Level.B1)).firstOrNull { it.which.isNotEmpty() }?.which?.first()?.fr)
            waitForIdle()
            asked++
            next()
        }
        val result = runBlocking { withTimeout(10_000) { container.settings.settings.first { Trainer.WhichTense in it.trainerResults } } }.trainerResults.getValue(Trainer.WhichTense)
        assertEquals(asked, result.asked)
        assertEquals(result.right, container.activityProgress.totals.value.whichTenseRight)
        waitUntil(timeoutMillis = 10_000) { chosen.value == null }
        assertTrue(first.story.id in container.askedQuestions.of(Trainer.WhichTense), "the story waits in the rounds after this one")
        // What was missed is there with its reason, and can be asked again.
        assertTrue(texts().any { "You answered" in it }, "${texts()}")
        press("Practise what you missed")
        waitUntil(timeoutMillis = 30_000) { texts().any { it.startsWith("1 of ") } }
    }

    @Test
    fun twoQuestionsWithNoStoryInARowAreBothAnswered() {
        // The others were asked already, so they wait until these are over.
        runBlocking { container.askedQuestions.add(Trainer.WhichTense, tenses.stories(TenseGroup.Si, Level.entries.toSet()).filter { it.which.isEmpty() }.map { it.id }) }
        play({ Drill("si") }) {
            for (number in 1..2) {
                waitUntil("question $number", timeoutMillis = 60_000) { shows("These are all good French. Which one says this?") && texts().any { it.startsWith("$number of ") } }
                pick(null)
                waitUntil("an answer to question $number", timeoutMillis = 10_000) { shows("Next") }
                next()
            }
        }
    }

    @Test
    fun anotherTenseThatFitsIsRightAndSaysWhatItMeans() = play({ Drill("imparfait-passe-compose", endless = true) }) {
        lateinit var question: TenseQuestion.InStory
        until(TenseGroup.ImparfaitPasseCompose) { question = it; it.also.isNotEmpty() }
        val also = question.also.first()
        pick(also.form)
        waitForIdle()
        assertTrue(shows("Right"), "${texts()}")
        assertTrue(texts().any { "is the usual answer." in it && plain(question.answer.form).lowercase() in it.lowercase() }, "${texts()}")
        assertTrue(plain(tenses.note(also)!!.en) in texts(), "${texts()}")
    }

    @Test
    fun aTypedAnswerSaysWhatWasWrong() {
        container.whichTenseSetup.choose(WhichTensePractice(setOf(TenseGroup.Si), TenseAnswering.Type))
        play({ Drill("si", endless = true) }) {
            lateinit var question: TenseQuestion.InStory
            // A tense that isn't in question costs nothing, and the field stays open.
            until(TenseGroup.Si) { question = it; it.gap.infinitive == "avoir" || it.answer.form.length > 6 }
            val wrong = question.answer.form.dropLast(1) + "zz"
            type(wrong)
            assertTrue(shows("The right tense, but not its form") || shows("Not quite"), "${texts()}")
            next()
            until(TenseGroup.Si) { question = it; true }
            type(question.answer.form)
            assertTrue(shows("Right"), "${question.answer.form} ${texts()}")
            next()
            until(TenseGroup.Si) { question = it; it.choices.any { choice -> !it.accepts(choice) } }
            type(question.choices.first { !question.accepts(it) }.form)
            assertTrue(shows("Not quite"), "${texts()}")
        }
    }

    /** The answer that starts the typing once turned its own question into a typed one when the phone was turned. */
    @Test
    fun aQuestionWithChoicesKeepsThem() {
        container.whichTenseSetup.choose(WhichTensePractice(setOf(TenseGroup.ImparfaitPasseCompose), TenseAnswering.ChooseThenType))
        play({ Drill("imparfait-passe-compose", endless = true) }) {
            until(TenseGroup.ImparfaitPasseCompose) { true }
            repeat(WhichTensePractice.TYPED_AFTER) { container.whichTenseSetup.answered(TenseGroup.ImparfaitPasseCompose, true) }
            leaveAndComeBack()
            waitUntil(timeoutMillis = 60_000) { shows("Which tense fits the story?") }
            assertTrue(onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty(), "${texts()}")
        }
    }

    @Test
    fun theFirstPageHasTheGroupsOfTheLevelAndTakesMore() {
        val started = ArrayList<Pair<String?, Boolean>>()
        val opened = ArrayList<AppLink>()
        container.whichTenseSetup.clear()
        play({ WhichTenseScreen(null, onBack = {}, onPractise = { groups, endless -> started += groups to endless }, onOpenLink = { opened += it }, onOpenNote = {}) }, height = 2400) {
            waitUntil(timeoutMillis = 30_000) { "About 10 questions from 6 groups" in texts() }
            assertTrue("Recommended for B1" in texts(), "${texts()}")
            press("Depuis")
            assertEquals("depuis" to false, started.last())
            onAllNodes(hasText("Compare the tenses") and hasClickAction()).onFirst().performClick()
            assertEquals(LinkKind.CompareTenses, opened.last().kind)
            press("Change")
            waitForIdle()
            onNode(hasText("Conditionnel passé") and hasClickAction()).performScrollTo().performClick()
            waitForIdle()
            press("Start practising")
            assertEquals(null to false, started.last())
            assertEquals(TenseGroup.startingAt(Level.B1) + TenseGroup.ConditionnelPasse, container.whichTenseSetup.practice.value?.groups)
        }
    }

    @Test
    fun aWideWindowHasEveryGroupWithItsRule() {
        val started = ArrayList<String?>()
        play(
            { CompositionLocalProvider(LocalWideLayout provides true, LocalOpenNotes provides OpenNotes(container)) { WhichTenseScreen(null, onBack = {}, onPractise = { groups, _ -> started += groups }, onOpenLink = {}, onOpenNote = {}) } },
            width = 1440, height = 1400,
        ) {
            waitUntil(timeoutMillis = 60_000) { shows("When the meaning changes") }
            assertTrue(!shows("All 16"), "${texts()}")
            onNodeWithContentDescription("How Depuis works").performClick()
            waitUntil(timeoutMillis = 30_000) { shows("Practise this group") }
            press("Practise this group")
            waitForIdle()
            assertEquals(listOf<String?>("depuis"), started)
        }
    }

    @Test
    fun theTensesSideBySide() {
        for ((wide, width) in listOf(false to 400, true to 1440)) {
            val opened = ArrayList<AppLink>()
            play({ CompositionLocalProvider(LocalWideLayout provides wide, LocalOpenNotes provides OpenNotes(container)) { CompareTensesScreen(onBack = {}, onOpenLink = { opened += it }, onOpenNote = {}) } }, width = width, height = 3000) {
                waitUntil(timeoutMillis = 60_000) { shows("il pleuvait") }
                onAllNodes(hasText("il pleuvait") and hasClickAction()).onFirst().performClick()
                waitUntil(timeoutMillis = 30_000) { shows("Which tense? Imparfait or passé composé") }
                press("Which tense? Imparfait or passé composé")
                assertEquals(LinkKind.WhichTense to "imparfait-passe-compose", opened.last().let { it.kind to it.id })
            }
        }
    }

    @Test
    fun conjugationLeadsToIt() {
        val opened = ArrayList<AppLink>()
        play({ ConjugationScreen(onBack = {}, onOpenLink = { opened += it }) }, height = 2400) {
            waitUntil(timeoutMillis = 60_000) { shows("Which one to use, in short stories") }
            onNode(hasText("Which one to use, in short stories") and hasClickAction()).performClick()
            assertEquals(LinkKind.WhichTense to "", opened.single().let { it.kind to it.id })
        }
    }

    /** A step for one group is named by it on Today and opens its questions. */
    @Test
    fun aStepForOneGroupOpensThatGroup() = withDesktopApp({ pastSetup(it).copy(firstDays = false, startLevel = Level.B1, routine = Routine(items = listOf(RoutineItem(RoutineKind.WhichTense, 10, of = "si")))) }) { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            val step = hasText("Which tense? Sentences with si") and hasClickAction()
            waitUntil("the step in the routine", 30_000) { onAllNodes(step).fetchSemanticsNodes().isNotEmpty() }
            waitUntil("the group in what comes next", 30_000) { onAllNodes(hasText("Sentences with si · 10 right answers", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(step).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            waitUntil("its questions", 30_000) { onAllNodes(hasText("1 of ", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        }
    }
}
