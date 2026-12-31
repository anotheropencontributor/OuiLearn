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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.reading.OwnParagraph
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.LongGoal
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.writeTransaction
import app.ouilearn.ui.BrowseRoute
import app.ouilearn.ui.DrillRoute
import app.ouilearn.ui.EntryRoute
import app.ouilearn.ui.GenderDrillRoute
import app.ouilearn.ui.GenderRoute
import app.ouilearn.ui.LessonRoute
import app.ouilearn.ui.ListenRoute
import app.ouilearn.ui.MistakeRoute
import app.ouilearn.ui.Navigator
import app.ouilearn.ui.OwnTextRoute
import app.ouilearn.ui.PhraseRoute
import app.ouilearn.ui.PhrasebookRoute
import app.ouilearn.ui.ProgressPartRoute
import app.ouilearn.ui.ReadingRoute
import app.ouilearn.ui.RouteScreen
import app.ouilearn.ui.RoutinePartRoute
import app.ouilearn.ui.RoutineRoute
import app.ouilearn.ui.RoutinesRoute
import app.ouilearn.ui.ShareProgressRoute
import app.ouilearn.ui.SituationRoute
import app.ouilearn.ui.StudyRoute
import app.ouilearn.ui.TabState
import app.ouilearn.ui.TriageRoute
import app.ouilearn.ui.WordsRoute
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PagesReading
import app.ouilearn.ui.components.RewardsBreakdownSheet
import app.ouilearn.ui.entry.EntryViewModel
import app.ouilearn.ui.phrasebook.LearnSection
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.stats.ProgressPart
import app.ouilearn.ui.theme.LocalAnimations
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Pages before what they show is read: they say nothing that isn't so, and nothing moves once the rest is there. */
@OptIn(ExperimentalTestApi::class)
class WhilePagesLoadTest : RoundTests() {
    private val nav = object : Navigator {
        override fun open(route: Any) = Unit
        override fun close() = true
        override fun replace(route: Any) = Unit
        override fun showTab(index: Int) = Unit
        override fun openSettings(folder: String) = Unit
        override fun finishSetup() = Unit
        override fun restart() = Unit
    }

    private fun page(route: Any, wide: Boolean = false, learnTab: Int = 0): @Composable () -> Unit = {
        CompositionLocalProvider(LocalWideLayout provides wide) { RouteScreen(route, nav, TabState(learnTab = learnTab, onLearnTab = {})) }
    }

    private val held = CountDownLatch(1)

    /**
     * Keeps every thread that reads for the app busy until [held] is let go, so a page opened now stays as it is
     * before anything is read. With [filesOnly], what is read already can still be searched.
     */
    private fun holdReading(filesOnly: Boolean = false) {
        val lanes = IO_THREADS + if (filesOnly) 0 else Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val busy = CountDownLatch(lanes)
        val scope = CoroutineScope(Job())
        repeat(lanes) { i ->
            scope.launch(if (i < IO_THREADS) Dispatchers.IO else Dispatchers.Default) {
                busy.countDown()
                held.await(60, TimeUnit.SECONDS)
            }
        }
        busy.await(5, TimeUnit.SECONDS)
    }

    /** Opens [page] with nothing read yet, looks at it, and again once [loaded] says that the rest is there. */
    private fun whileLoading(page: @Composable () -> Unit, width: Int = 400, height: Int = 1000, before: DesktopComposeUiTest.() -> Unit, loaded: DesktopComposeUiTest.() -> Boolean, after: DesktopComposeUiTest.() -> Unit) {
        holdReading()
        try {
            play(page, width, height) {
                waitForIdle()
                before()
                held.countDown()
                waitUntil("the page is read", timeoutMillis = 60_000) { loaded() }
                waitForIdle()
                after()
            }
        } finally {
            held.countDown()
        }
    }

    /** Where each button of the bar stands, by what a screen reader calls it. */
    private fun DesktopComposeUiTest.bar(): Map<String, Float> = onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { it.boundsInRoot.bottom < BAR }
        .mapNotNull { node -> node.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()?.let { it to node.boundsInRoot.left } }.toMap()

    private fun buttonsStay(route: Any, button: String, wide: Boolean = false) {
        var first = emptyMap<String, Float>()
        whileLoading(
            page(route, wide),
            width = if (wide) 1000 else 400,
            before = {
                // A screen reader finds the button in its place and says that it can't be used yet.
                onNodeWithContentDescription(button).assertHasClickAction().assertIsNotEnabled()
                first = bar()
            },
            loaded = { onAllNodes(hasClickAction()).fetchSemanticsNodes().any { it.config.getOrNull(SemanticsProperties.ContentDescription) == listOf(button) && SemanticsProperties.Disabled !in it.config } },
            after = {
                onNodeWithContentDescription(button).assertIsEnabled()
                assertEquals(first, bar())
            },
        )
    }

    @Test
    fun theButtonsOfATextStay() = buttonsStay(ReadingRoute("train-en-retard"), "Report a problem with this text")

    @Test
    fun theButtonsOfALessonStay() = buttonsStay(LessonRoute("b1-if"), "Mark as done")

    @Test
    fun theButtonsOfALessonStayInAWideWindow() = buttonsStay(LessonRoute("b1-if"), "Report a problem with this lesson", wide = true)

    @Test
    fun theButtonsOfAMistakeStay() = buttonsStay(MistakeRoute("age"), "Report a problem with this explanation")

    @Test
    fun theButtonsOfASituationStay() = buttonsStay(SituationRoute("greet"), "Report a problem with this situation", wide = true)

    @Test
    fun theButtonsOfASessionStay() = buttonsStay(StudyRoute(), "More options")

    /** On a page high enough for a whole lesson. The words are read last and stand over the button that starts the questions. */
    @Test
    fun theButtonThatStartsALessonStays() {
        var first: Float? = null
        fun DesktopComposeUiTest.start() = onAllNodes(hasText("Practise (", substring = true) and hasClickAction()).fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.top
        whileLoading(
            page(LessonRoute("b1-if")),
            height = 4_000,
            before = {},
            loaded = {
                first = first ?: start()
                shows("Words in this lesson")
            },
            after = {
                val now = assertNotNull(start())
                assertEquals(first ?: now, now)
            },
        )
    }

    /** The first start puts the word list in place for a while, and without room for it that never ends. */
    @Test
    fun aLessonStartsBeforeTheWordListIsThere() {
        val installing = object : AppServices by container {
            override val deckReady = MutableStateFlow(false)
        }
        play({ CompositionLocalProvider(LocalAppServices provides installing, content = page(LessonRoute("b1-if"))) }, height = 4_000) {
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("Practise (", substring = true) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
            assertFalse(shows("Words in this lesson"))
            installing.deckReady.value = true
            waitUntil(timeoutMillis = 30_000) { shows("Words in this lesson") }
        }
    }

    @Test
    fun aHiddenReportButtonLeavesNoGap() {
        runBlocking { container.settings.update { it.copy(reportButtons = false) } }
        val report = "Report a problem with this explanation"
        whileLoading(page(MistakeRoute("age")), before = { assertFalse(report in bar()) }, loaded = { texts().size > 3 }, after = { assertFalse(report in bar()) })
    }

    @Test
    fun aDrillOfOneMistakeIsNeverCalledAMix() =
        whileLoading(page(DrillRoute("age")), before = { assertFalse(shows("Mixed practice")) }, loaded = { onAllNodes(hasClickAction()).fetchSemanticsNodes().size > 3 }, after = { assertFalse(shows("Mixed practice")) })

    @Test
    fun aSavedRoutineIsNeverListedWithoutItsNames() {
        val saved = Routine(name = "Trips", items = listOf(RoutineItem(RoutineKind.Topic, 10, of = "travel"), RoutineItem(RoutineKind.NamedLesson, 1, of = "b1-if")))
        runBlocking { container.settings.update { it.copy(savedRoutines = listOf(saved)) } }
        fun DesktopComposeUiTest.nameless() = texts().any { "Lesson to finish" in it || "Topic words practised" in it }
        whileLoading(
            page(RoutinesRoute),
            before = { assertFalse(nameless()) },
            loaded = {
                assertFalse(nameless())
                texts().any { "If I were" in it }
            },
            after = {},
        )
    }

    /** On a tablet held upright. */
    @Test
    fun theMessageThatSharesARoutineWaitsForTheStepsOverIt() {
        runBlocking { container.settings.update { it.copy(routine = Routine(items = listOf(RoutineItem(RoutineKind.NamedLesson, 1, of = "b1-if")))) } }
        whileLoading(
            page(RoutineRoute(), wide = true),
            width = 700,
            before = { assertFalse(shows("Share this routine")) },
            loaded = { shows("If I were…") },
            after = { assertTrue(shows("Share this routine")) },
        )
    }

    @Test
    fun theButtonsOfAGoalStay() {
        runBlocking { container.settings.update { it.copy(routine = it.routine.copy(goals = listOf(LongGoal(GoalKind.WordsKnown), LongGoal(GoalKind.Lessons)))) } }
        play(page(RoutinePartRoute("Goals"))) {
            // Where each − and + is, from the first time they show until the counts are there.
            fun buttons() = onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { it.boundsInRoot.top > BAR }.map { it.boundsInRoot }
            waitUntil(timeoutMillis = 30_000) { buttons().size > 4 }
            val first = buttons()
            waitUntil(timeoutMillis = 30_000) { texts().count { " of " in it } == 2 }
            assertEquals(first, buttons())
        }
    }

    private fun DesktopComposeUiTest.loading() = onAllNodesWithContentDescription("Loading…").fetchSemanticsNodes().isNotEmpty()

    /** The page says that it is loading once the wait is long, and no longer when [shown] is there. */
    private fun saysThatItIsLoading(page: @Composable () -> Unit, shown: String, width: Int = 400) = whileLoading(
        page,
        width = width,
        before = {
            assertFalse(loading(), "A short wait shows nothing")
            assertFalse(shows(shown))
            mainClock.advanceTimeBy(1_000)
            assertTrue(loading())
        },
        loaded = { shows(shown) },
        after = { assertFalse(loading()) },
    )

    @Test
    fun aSlowPageSaysThatItIsLoading() = saysThatItIsLoading(page(EntryRoute("lx-voiture-noun")), "une voiture")

    @Test
    fun theLessonsSayThatTheyAreLoading() = saysThatItIsLoading(page(PhrasebookRoute, learnTab = LearnSection.Lessons.ordinal), "Next lesson")

    @Test
    fun theTextsSayThatTheyAreLoading() = saysThatItIsLoading(page(PhrasebookRoute, learnTab = LearnSection.Reading.ordinal), "Search")

    @Test
    fun theTextsToListenToSayThatTheyAreLoading() = saysThatItIsLoading(page(ListenRoute), "Search")

    @Test
    fun practiceSaysThatItIsLoading() = saysThatItIsLoading(page(PhrasebookRoute, learnTab = LearnSection.Practice.ordinal), "Le or la?")

    @Test
    fun aRoundOfEndingsSaysThatItIsLoading() = saysThatItIsLoading(page(GenderDrillRoute(infinite = false, endingsMode = true)), "Is this ending masculine or feminine?")

    @Test
    fun aTextToChangeSaysThatItIsLoading() {
        val id = runBlocking { container.texts.add(OwnText("La neige", listOf(OwnParagraph("Il neige ce matin.")))) }
        saysThatItIsLoading(page(OwnTextRoute(id)), "La neige")
    }

    /** A window that has become large waits for the topics, which are counted only then. */
    @Test
    fun browseSaysThatItIsLoadingItsTopics() {
        var wide by mutableStateOf(false)
        try {
            play({ page(BrowseRoute, wide)() }, width = 1400) {
                waitUntil("the page is read", timeoutMillis = 60_000) { shows("Topics") }
                holdReading()
                wide = true
                waitForIdle()
                assertFalse(loading(), "A short wait shows nothing")
                mainClock.advanceTimeBy(1_000)
                assertTrue(loading())
                held.countDown()
                waitUntil("the topics are counted", timeoutMillis = 60_000) { shows("Topics") }
                assertFalse(loading())
            }
        } finally {
            held.countDown()
        }
    }

    /** What another card says about the word is there with the page, once the first page has read all of them. */
    @Test
    fun aWordsPageOpensWithItsRegionalWords() {
        runBlocking { container.deck.get("lx-voiture-noun")!!.let { container.deck.taughtBeside(it.id) + container.deck.namedBeside(it) } }
        whileLoading(
            page(EntryRoute("lx-voiture-noun")),
            before = {},
            loaded = { shows("une voiture").also { if (it) assertTrue(listOf("un char", "une bagnole").all { word -> word in texts() }) } },
            after = {},
        )
    }

    /** A page opened before the file of forms is read, as from the widget. */
    @Test
    fun theWordsBesideAWordDoNotWaitForItsForms() {
        val formsRead = CountDownLatch(1)
        val content = ContentRepository { path ->
            if (path == ContentRepository.FORMS_ASSET) formsRead.await(60, TimeUnit.SECONDS)
            ClasspathAssets.read(path)
        }
        val deck = DeckRepository(container.data.database, container.settings, content)
        val id = "lx-voiture-noun"
        try {
            val vm = EntryViewModel(content, deck, container.deckReady, container.scope, container.settings, container.speaker, container.study, container.lookUps, container.genderHistory, id)
            runBlocking {
                // The page on screen before this one has read the spellings.
                deck.taughtBeside(id)
                deck.namedBeside(assertNotNull(deck.get(id)))
                assertNotNull(withTimeout(30_000) { vm.state.first { it != null } }?.beside)
            }
            vm.viewModelScope.cancel()
        } finally {
            formsRead.countDown()
        }
    }

    /** Back pressed before a busy database has let the card go. */
    @Test
    fun aDeletedCardHasItsUndoAlsoWhenThePageClosesAtOnce() = runBlocking {
        val id = container.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "un zinzin", en = listOf("a thingummy")))
        val vm = EntryViewModel(container.content, container.deck, container.deckReady, container.scope, container.settings, container.speaker, container.study, container.lookUps, container.genderHistory, id)
        val undo = CompletableDeferred<suspend () -> Unit>()
        val busy = CompletableDeferred<Unit>()
        val done = CompletableDeferred<Unit>()
        val other = launch(Dispatchers.IO) {
            container.data.database.writeTransaction {
                busy.complete(Unit)
                done.await()
            }
        }
        busy.await()
        vm.delete { undo.complete(it) }
        vm.viewModelScope.cancel()
        done.complete(Unit)
        other.join()
        val back = withTimeout(30_000) { undo.await() }
        assertNull(container.deck.get(id))
        back()
        assertNotNull(container.deck.get(id))
        Unit
    }

    @Test
    fun theEndingOfTheDayHasItsPlace() {
        val heading = "An ending and its exceptions"
        var top = 0f
        fun DesktopComposeUiTest.top() = onNodeWithText(heading).fetchSemanticsNode().boundsInRoot.top
        whileLoading(
            page(GenderRoute),
            before = {
                top = top()
                assertFalse(loading(), "A short wait shows nothing")
                mainClock.advanceTimeBy(1_000)
                assertTrue(loading(), "The empty panel says that something comes")
            },
            loaded = { shows("See its words") },
            after = {
                assertEquals(top, top())
                assertFalse(loading())
            },
        )
    }

    @Test
    fun aMarkInTheWordListSaysWhoseItIs() {
        runBlocking { container.study.setFlag("lx-voiture-noun", Flag.Mastered, container.settings.current()) }
        play(page(WordsRoute(show = "Known"))) {
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("I know it") and hasContentDescription("Marked by you"), useUnmergedTree = false).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    private fun DesktopComposeUiTest.wordRows() = onAllNodes(hasClickAction() and hasAnyAncestor(hasScrollToIndexAction())).fetchSemanticsNodes()

    /** The first rows are built out of sight. The ring stays until they are there, or the page would be empty again after it. */
    @Test
    fun theWordListIsNeverEmptyAfterItsRing() {
        fun DesktopComposeUiTest.ring() = onAllNodesWithContentDescription("Looking through the words…").fetchSemanticsNodes().isNotEmpty()
        whileLoading(
            page(WordsRoute()),
            before = {
                mainClock.advanceTimeBy(1_000)
                assertTrue(ring())
                mainClock.autoAdvance = false
            },
            loaded = {
                mainClock.advanceTimeByFrame()
                val rows = wordRows().size
                assertTrue(rows > 0 || ring())
                rows > 0
            },
            after = {},
        )
    }

    /** The lessons of a family are in a file of their own, which can be read after its cards were found. */
    @Test
    fun theLessonsOfAFamilyComeAfterItsCardsToo() = play(page(WordsRoute(part = "Expressions"))) {
        waitUntil(timeoutMillis = 30_000) { wordRows().size > 4 }
        waitForIdle()
        holdReading(filesOnly = true)
        try {
            onNodeWithContentDescription("Family: All families").performClick()
            val animals = hasContentDescription("Animals, ", substring = true) and hasClickAction()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(animals).fetchSemanticsNodes().isNotEmpty() }
            onNode(animals).performClick()
            waitUntil(timeoutMillis = 30_000) { "appeler un chat un chat" in texts() }
            waitForIdle()
            assertFalse(shows("Lessons on this"))
        } finally {
            held.countDown()
        }
        waitUntil(timeoutMillis = 30_000) { shows("Lessons on this") }
    }

    /** The rows of a short list slide when it changes. A letter typed stops that, which isn't another list yet. */
    @Test
    fun theWordsStayInPlaceUntilWhatIsTypedIsFound() = play({ CompositionLocalProvider(LocalAnimations provides true) { page(WordsRoute(part = "Expressions", family = "Animals"))() } }) {
        fun rows() = onAllNodes(hasClickAction() and hasAnyAncestor(hasScrollToIndexAction())).fetchSemanticsNodes()
            .map { row -> row.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text to row.boundsInRoot.top }
        waitUntil(timeoutMillis = 30_000) { rows().size > 4 }
        waitForIdle()
        onAllNodes(hasScrollToIndexAction()).onLast().performScrollToIndex(60)
        waitForIdle()
        val before = rows()
        mainClock.autoAdvance = false
        onNode(hasSetTextAction()).performTextInput("a")
        repeat(5) { frame ->
            mainClock.advanceTimeByFrame()
            assertEquals(before, rows(), "frame $frame")
        }
    }

    @Test
    fun starsAndPointsShowNoTotalUntilTheReviewsAreCounted() {
        runBlocking {
            val settings = container.settings.current()
            container.study.buildQueue(settings).take(3).forEach { container.study.grade(it, Rating.Good, settings, 1_000) }
        }
        whileLoading(
            { RewardsBreakdownSheet(onDismiss = {}) },
            before = { assertEquals(emptyList(), totals()) },
            loaded = {
                val points = totals()
                assertTrue(points.isEmpty() || points == listOf("6 points"), "$points")
                points.isNotEmpty()
            },
            after = {},
        )
    }

    /** The total over the list, as a screen reader finds it. The rows below it that count no review are right from the start. */
    private fun DesktopComposeUiTest.totals(): List<String> = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
        .flatMap { it.config[SemanticsProperties.Text] }.map { it.text }.takeWhile { !it.startsWith("You earn these") }.filter { it.matches(Regex("[\\d,]+ points")) }

    /** On Android the slide waits for a page that is being read, which would otherwise be built half-way through it. */
    private fun comesInWhole(route: Any, shown: String, learnTab: Int = 0) {
        whileLoading(
            page(route, learnTab = learnTab),
            before = { assertTrue(PagesReading.any, "the page asks the slide to wait") },
            loaded = { shows(shown) },
            after = { assertFalse(PagesReading.any) },
        )
    }

    @Test
    fun aSessionComesInWithItsCard() = comesInWhole(StudyRoute(), "Show answer")

    @Test
    fun theDetailsOfProgressComeInWhole() = comesInWhole(ProgressPartRoute(ProgressPart.History.name), "Cards")

    @Test
    fun thePictureOfTheProgressComesInWithItsPage() {
        runBlocking {
            val settings = container.settings.current()
            container.study.buildQueue(settings).take(3).forEach { container.study.grade(it, Rating.Easy, settings, 1_000) }
        }
        comesInWhole(ShareProgressRoute, "The same in words")
    }

    @Test
    fun thePageWithoutAPictureComesInWhole() {
        runBlocking {
            val settings = container.settings.current()
            container.study.grade(container.study.buildQueue(settings).first(), Rating.Good, settings, 1_000)
        }
        comesInWhole(ShareProgressRoute, "Nothing to share yet")
    }

    @Test
    fun theLessonsComeInWhole() = comesInWhole(PhrasebookRoute, "Next lesson", learnTab = LearnSection.Lessons.ordinal)

    @Test
    fun practiceComesInWhole() = comesInWhole(PhrasebookRoute, "All practice", learnTab = LearnSection.Practice.ordinal)

    @Test
    fun aLessonsRoundOfPhrasesComesInWithItsFirstQuestion() {
        val phrases = runBlocking { container.content.lessons().lessons }.map { it.practice.phrases(PhraseKind.Expressions) }.first { it.size > 3 }
        comesInWhole(PhraseRoute(PhraseKind.Expressions.name, Practice.idKey(phrases)), "1 of 10")
    }

    @Test
    fun aWordToSortComesInWithItsPage() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.B1) } }
        comesInWhole(TriageRoute, "I know it")
    }

    private companion object {
        /** As many as [Dispatchers.IO] runs at once. */
        const val IO_THREADS = 64

        /** The bar ends above this. */
        const val BAR = 72f
    }
}
