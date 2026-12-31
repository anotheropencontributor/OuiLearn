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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.LookedUp
import app.ouilearn.data.LookedUpKind
import app.ouilearn.data.ReadingPosition
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.components.BarSearch
import app.ouilearn.ui.components.LocalNativeBar
import app.ouilearn.ui.components.NativeBar
import app.ouilearn.ui.components.NativeBarButton
import app.ouilearn.ui.platform.nowMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** The one search, the pages it opens, and the way back from each. */
@OptIn(ExperimentalTestApi::class)
class LearnAndBrowseTest {
    private val hint = "Search words, lessons, and texts"
    private val pick = "Pick a result to see it here."

    @Test
    fun theSearchFindsALessonAPointAndAPage() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click(hint)
            search("object pronouns")
            click("Direct object pronouns")
            click("Use le, la, and les")
            click("Back")
            waitFor("In the texts")
            click("Back")
            // Coming back keeps what was typed.
            waitFor("Direct object pronouns")

            search("zzzz")
            waitFor("Nothing found for “zzzz”")
            waitFor("Add it as my own card")

            search("routine")
            click("Routine")
            click("Back")
            waitFor("Pages")

            search("share")
            click("Share my progress")
            click("Back")
            search("calendar")
            click("Calendar and reviews")
            click("Back")
            waitFor("Pages")
        }
    }

    /** Where the system draws the bar, as on iOS, it is asked for the cursor as the search opens, and not on coming back to it. */
    @Test
    fun aSearchInTheSystemsBarStartsWithTheCursorInIt() = withApp { app ->
        var asked = 0
        var typeIn: ((String) -> Unit)? = null
        var goBack: (() -> Unit)? = null
        val bar = object : NativeBar {
            override fun title(title: String) = Unit
            override fun back(onBack: (() -> Unit)?) {
                goBack = onBack
            }
            override fun holdBack(held: Boolean) = Unit
            override fun buttons(buttons: List<NativeBarButton>) = Unit
            override fun search(search: BarSearch?) {
                typeIn = search?.onQuery
            }
            override fun focusSearch() {
                asked++
            }
            override fun foot(argb: Int?) = Unit
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { CompositionLocalProvider(LocalNativeBar provides bar) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("Learn")
            assertEquals(0, asked)
            click("Search words, lessons, and texts")
            waitUntil(timeoutMillis = 30_000) { asked == 1 && typeIn != null }
            runOnIdle { typeIn?.invoke("object pronouns") }
            click("Direct object pronouns")
            waitFor("In the texts")
            runOnIdle { goBack?.invoke() }
            waitFor("Direct object pronouns")
            waitForIdle()
            assertEquals(1, asked)
        }
    }

    /** A sentence of a grammar page opens its text there, and the learner's own place in it stays. */
    @Test
    fun aTextOpenedAtASentenceKeepsThePlaceOfTheLearner() = withApp { app ->
        val place = ReadingPosition(page = 1, paragraph = 2)
        app.container.readingPositions.save(NECKLACE, place)
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Grammar")
            click("Past participle agreement")
            waitFor("cette rivière de diamants")
            onAllNodes(hasText("cette rivière de diamants", substring = true) and hasClickAction()).onFirst().performScrollTo()
            click("cette rivière de diamants", substring = true)
            waitFor("Show the English")
            waitFor("cette rivière de diamants que tu m’as prêtée")
            assertEquals(place, app.container.readingPositions.of(NECKLACE))
            click("Back")
            waitFor("In the texts")
            assertEquals(place, app.container.readingPositions.of(NECKLACE))
        }
    }

    /** Reading around a sentence near the start of a long text doesn't cost the learner their place further on. */
    @Test
    fun scrollingATextOpenedAtASentenceKeepsThePlaceToo() = withApp { app ->
        val place = ReadingPosition(page = 2, paragraph = 1)
        app.container.readingPositions.save(FAIRY_TALE, place)
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Grammar")
            click("Although and even if")
            val quote = "bien qu’il ne l’eût point encore vue"
            waitFor(quote)
            onAllNodes(hasText(quote, substring = true) and hasClickAction()).onFirst().performScrollTo()
            click(quote, substring = true)
            waitFor("Show the English")
            waitFor(quote)
            // Up to the start of the text, and down past its first paragraphs.
            for (down in List(3) { true } + List(5) { false }) {
                onAllNodes(hasScrollToIndexAction()).onFirst().performTouchInput { if (down) swipeDown() else swipeUp() }
                waitForIdle()
            }
            assertEquals(place, app.container.readingPositions.of(FAIRY_TALE))
        }
    }

    @Test
    fun comingBackFromAResultKeepsThePlaceInTheList() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 500) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click(hint)
            search("negation")
            waitFor("Words")
            click("Say never, nothing, nobody")
            click("Back")
            waitFor("Say never, nothing, nobody")
            waitForIdle()
            assertTrue(onAllNodes(hasText("Say never, nothing, nobody")).fetchSemanticsNodes().isNotEmpty())
            // A new search starts at the top again.
            search("routine")
            waitFor("Words")
        }
    }

    /** The words wait for their page to be in place the first time only, so coming back finds the same rows. */
    @Test
    fun comingBackFromAWordKeepsThePlaceInAllWords() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("All words")
            val row = hasClickAction() and hasAnyAncestor(hasScrollToIndexAction())
            // Four rows are only there once the words are, and not in the row of filters.
            waitUntil(timeoutMillis = 30_000) { onAllNodes(row).fetchSemanticsNodes().size > 4 }
            onAllNodes(hasScrollToIndexAction()).onLast().performScrollToIndex(200)
            waitForIdle()
            fun rows() = onAllNodes(row).fetchSemanticsNodes().map { it.config.getOrNull(SemanticsProperties.Text)?.joinToString() to it.boundsInRoot.top }
            val before = rows()
            onAllNodes(row)[before.size / 2].performClick()
            waitForIdle()
            assertTrue(rows() != before, "a word is open")
            onAllNodes(hasContentDescription("Back")).onFirst().performClick()
            waitForIdle()
            assertEquals(before, rows())
        }
    }

    /** On a phone held sideways the choices above the words would leave room for only one. */
    @Test
    fun aLowWindowScrollsTheChoicesAwayWithTheWords() = withApp { app ->
        runDesktopComposeUiTest(width = 800, height = 360) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Expressions")
            waitFor("à base de")
            waitFor("Kind: All kinds")
            onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(20)
            waitForIdle()
            assertTrue(onAllNodes(hasContentDescription("Kind: All kinds")).fetchSemanticsNodes().isEmpty())
            // Another search starts at the top, with the choices back in view.
            onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("lapin")
            waitFor("Kind: All kinds")
        }
    }

    /** A tap on another part while the last one's rows are still built out of sight, at any moment of that: the page is always one of the three, whole. */
    @Test
    fun aSecondTapWhileTheListChangesLeavesNoMixedPage() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("All words")
            val row = hasClickAction() and hasAnyAncestor(hasScrollToIndexAction())
            // Those built ahead below the page have no place yet.
            fun rows() = onAllNodes(row).fetchSemanticsNodes().filter { it.boundsInRoot.height > 0 }.map { it.config.getOrNull(SemanticsProperties.Text)?.joinToString() to it.boundsInRoot.top }
            fun tap(name: String) = onAllNodes(hasContentDescription(name, substring = true) and isSelectable()).onFirst().performClick()
            waitUntil("the list", 30_000) { rows().size > 4 }
            val parts = listOf("Words", "Expressions", "All")
            val whole = parts.associateWith { name ->
                val before = rows()
                tap(name)
                waitUntil(name, 30_000) { rows() != before }
                waitForIdle()
                rows()
            }
            mainClock.autoAdvance = false
            for (frames in 0..12) for (second in parts) {
                tap(parts[(parts.indexOf(second) + 1) % 3])
                repeat(frames) {
                    mainClock.advanceTimeByFrame()
                    Thread.sleep(3)
                    assertTrue(rows() in whole.values, "$second after $frames frames: ${rows()}")
                }
                tap(second)
                waitUntil("$second after $frames frames", 30_000) {
                    mainClock.advanceTimeByFrame()
                    assertTrue(rows() in whole.values, "$second after $frames frames: ${rows()}")
                    rows() == whole[second]
                }
            }
        }
    }

    /** Whichever of its two places the list is at, coming back from a word finds it where it was. */
    @Test
    fun comingBackToAnotherPartFindsItsPlace() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("All words")
            val row = hasClickAction() and hasAnyAncestor(hasScrollToIndexAction())
            fun rows() = onAllNodes(row).fetchSemanticsNodes().map { it.config.getOrNull(SemanticsProperties.Text)?.joinToString() to it.boundsInRoot.top }
            waitUntil("the list", 30_000) { rows().size > 4 }
            for (part in listOf("Words", "Expressions")) {
                val top = rows()
                onAllNodes(hasContentDescription(part, substring = true) and isSelectable()).onFirst().performClick()
                waitUntil(part, 30_000) { rows() != top }
                waitForIdle()
                onAllNodes(hasScrollToIndexAction()).onLast().performScrollToIndex(300)
                waitForIdle()
                val before = rows()
                onAllNodes(row)[3].performClick()
                waitUntil("the word", 30_000) { rows() != before }
                click("Back")
                waitUntil("$part again", 30_000) { rows() == before }
            }
        }
    }

    /**
     * All, words, and expressions change places in one frame: the rows, the choices for expressions alone, and the
     * line with their number. Whichever went first would move the others.
     */
    @Test
    fun anotherPartOfTheListComesInAllAtOnce() {
        for (animations in listOf(true, false)) withDesktopApp({ pastSetup(it).copy(animations = animations) }) { app ->
            runDesktopComposeUiTest(width = 412, height = 915) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                click("Browse")
                val inList = hasAnyAncestor(hasScrollToIndexAction())
                val seen = hasClickAction() and inList or hasContentDescription("Kind: All kinds") or hasContentDescription("Filters") or hasText("results", substring = true)
                fun page() = onAllNodes(seen).fetchSemanticsNodes().map { node ->
                    (node.config.getOrNull(SemanticsProperties.Text) ?: node.config.getOrNull(SemanticsProperties.ContentDescription)).orEmpty().joinToString() to node.boundsInRoot.top
                }
                fun has(text: String) = page().any { text in it.first }
                fun switch(name: String, where: String) {
                    val before = page()
                    onAllNodes(hasContentDescription(name, substring = true) and isSelectable()).onFirst().performClick()
                    waitUntil("$name, $where", 10_000) {
                        mainClock.advanceTimeByFrame()
                        page() != before
                    }
                    val after = page()
                    assertEquals(name == "Expressions", has("All kinds"), "$name, $where")
                    assertEquals(name == "Expressions", has(" results"), "$name, $where")
                    assertTrue(after.size > 8, "a page of rows: $name, $where, $after")
                    repeat(30) { frame ->
                        mainClock.advanceTimeByFrame()
                        assertEquals(after, page(), "$name, $where, frame $frame")
                    }
                }
                fun everyWay(where: String, names: List<String> = listOf("Words", "Expressions", "All", "Expressions", "Words", "All")) {
                    waitUntil(where, 30_000) { page().size > 8 }
                    mainClock.autoAdvance = false
                    mainClock.advanceTimeBy(1_000)
                    for (name in names) switch(name, "$where, animations $animations")
                    mainClock.autoAdvance = true
                }
                click("All words")
                everyWay("the whole list")
                onAllNodes(hasScrollToIndexAction()).onLast().performScrollToIndex(300)
                waitForIdle()
                everyWay("from further down")
                search("faire")
                waitUntil("the search", 30_000) { page().first { it.first != "Filters" }.first.startsWith("faire") }
                everyWay("a search")
                click("Back")
                click("Level")
                // The most common cards of a level are all words, so the first page of all cards looks like the first page of words.
                everyWay("a level", listOf("Expressions", "Words", "Expressions", "All"))
            }
        }
    }

    /** « erions » is in no card, but it ends thousands of verb forms, and those are a filter away. */
    @Test
    fun aSearchWithNoMatchKeepsTheFilters() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("All words")
            val order = hasContentDescription("Sort order", substring = true)
            waitUntil(timeoutMillis = 30_000) { onAllNodes(order).fetchSemanticsNodes().isNotEmpty() }
            search("erions")
            waitFor("No cards match.")
            assertTrue(onAllNodes(order).fetchSemanticsNodes().isEmpty())
            click("Filters")
            click("Conjugated verb forms")
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("No cards match.")).fetchSemanticsNodes().isEmpty() }
            waitFor("erions")
        }
    }

    @Test
    fun aWideWindowShowsWhatIsOpenBesideTheList() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click(hint)
            search("negation")
            waitFor(pick)
            click("Negation")
            waitFor("Common mistakes")
            assertTrue(onAllNodes(hasText(pick)).fetchSemanticsNodes().isEmpty())
            // The list is still there beside the point.
            assertTrue(onAllNodes(hasText("Words")).fetchSemanticsNodes().isNotEmpty())
        }
    }

    /** The tab a card is written from stands beside it in the folded sidebar, and a click there leaves a draft. */
    @Test
    fun aHalfWrittenCardIsntLostToTheTabItCameFrom() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            for (tab in listOf("Browse", "Today")) {
                click(tab)
                click("Add a card")
                waitFor("Save")
                search("dépanneur")
                // Under the search it stays open.
                click("Search")
                waitFor("Find a word in French")
                click(tab)
                waitFor("dépanneur")
                click(tab)
                waitFor("Draft kept")
                waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("Save")).fetchSemanticsNodes().isEmpty() }
                click("Add a card")
                waitFor("dépanneur")
                click("Discard")
                waitFor("Draft discarded")
                click(tab)
                waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("Save")).fetchSemanticsNodes().isEmpty() }
            }
        }
    }

    /** Another tab ends what was open inside Browse. Back from a page over it doesn't. */
    @Test
    fun browseOpensOnItsOwnPageAfterAnotherTab() = withApp { app ->
        for ((width, height) in listOf(412 to 915, 1440 to 900)) {
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                fun inList() = onAllNodes(hasText("Search French or English")).fetchSemanticsNodes().isNotEmpty()
                for (tab in listOf("Learn", "Today", "Settings")) {
                    click("Browse")
                    click("All words", substring = true)
                    waitUntil(timeoutMillis = 30_000) { inList() }
                    click(tab)
                    waitUntil(timeoutMillis = 30_000) { !inList() }
                    click("Browse")
                    waitFor("Find by")
                    assertTrue(!inList(), "the list is open again after $tab")
                }
                click("All words", substring = true)
                waitUntil(timeoutMillis = 30_000) { inList() }
                click("Add a card")
                waitFor("Save")
                click("Cancel")
                waitUntil("the list is still open", timeoutMillis = 30_000) { inList() }
            }
        }
    }

    /** Another tab ends the visit, and the next one starts at the top. A page opened from Browse is the same visit. */
    @Test
    fun browseStartsAtItsTopAfterAnotherTab() = withApp { app ->
        // A phone, a tablet, and a laptop, each too low for the whole page, and a window with the topics on it.
        for ((width, height) in listOf(412 to 340, 900 to 340, 1280 to 340, 1920 to 600)) {
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                click("Browse")
                for (tab in listOf("Learn", "Settings", "Today")) {
                    val left = scrollBrowse()
                    click("Grammar")
                    waitFor("Back")
                    click("Back")
                    waitFor("Find by")
                    assertEquals(left, browsePlace(), "back from a page, at $width")
                    click(tab)
                    waitUntil(timeoutMillis = 30_000) { onAllNodes(browsePage).fetchSemanticsNodes().isEmpty() }
                    click("Browse")
                    waitFor("Find by")
                    assertEquals(0f, browsePlace(), "after $tab, at $width")
                }
            }
        }
    }

    /** Android closed the app in the background: the open page is made again from what was saved. */
    @Test
    fun theListInBrowseIsOpenAgainWhenThePagesAreMadeAnew() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            var shown by mutableStateOf(true)
            var registry = SaveableStateRegistry(null) { true }
            setContent {
                if (shown) {
                    val owner = remember { object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() } }
                    CompositionLocalProvider(LocalSaveableStateRegistry provides registry, LocalViewModelStoreOwner provides owner) {
                        Screens(app, launch = null, onLaunchHandled = {})
                    }
                }
            }
            click("Learn")
            click("Browse")
            click("All words", substring = true)
            waitForIdle()
            val saved = runOnIdle { registry.performSave() }
            shown = false
            waitForIdle()
            registry = SaveableStateRegistry(saved) { true }
            shown = true
            waitFor("Search French or English")
            click("Back")
            waitFor("Find by")
        }
    }

    /** What is written on a page inside Browse is kept when another tab ends that page. */
    @Test
    fun aHalfWrittenCardInBrowseStaysAsADraftAfterAnotherTab() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Add a card")
            waitFor("Save")
            search("dépanneur")
            click("Learn")
            waitFor("Draft kept")
            click("Browse")
            waitFor("Find by")
            click("Add a card")
            waitFor("dépanneur")
        }
    }

    /** Only Browse starts again: a lesson left for another tab is still open in Learn. */
    @Test
    fun aLessonStaysOpenInLearnBesideTheSidebar() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Lessons")
            click("Introduce yourself", substring = true)
            waitFor("Back")
            click("Browse")
            waitFor("Find by")
            click("Learn")
            waitFor("Back")
        }
    }

    @Test
    fun aTopicOpensOnItsOwnPageAndIsPutInFocusThere() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Topics")
            waitFor("Open one to see its words")
            click("Weather and seasons", substring = true)
            waitFor("Count as reviews")
            click("Focus on this")
            waitFor("How should its words come into your new cards?")
            click("This topic first", substring = true)
            waitUntil(timeoutMillis = 30_000) { "weather" in runBlocking { app.container.settings.current() }.topics }
            waitFor("In focus, comes first")
            click("Back")
            waitFor("Open one to see its words")
            waitFor("In focus")
        }
    }

    /** The topics stay in place while Browse is open, and one put in focus since comes first the next time. */
    @Test
    fun aTopicPutInFocusLeadsTheNextTimeBrowseOpens() = withApp { app ->
        runDesktopComposeUiTest(width = 1920, height = 1080) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            fun place(topic: String) = onAllNodes(hasText(topic, substring = true) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot.topLeft
            click("Browse")
            waitFor("Health and medicine")
            waitForIdle()
            val before = place("Health and medicine")
            val first = place("Introducing yourself and others")
            click("Health and medicine", substring = true)
            click("Focus on this")
            click("This topic first", substring = true)
            waitFor("In focus, comes first")
            click("Back")
            waitFor("In focus")
            waitForIdle()
            assertEquals(before, place("Health and medicine"))
            click("Today")
            click("Browse")
            waitFor("In focus")
            waitForIdle()
            assertEquals(first, place("Health and medicine"))
        }
    }

    /** Without words, a column for My notes alone would be nearly empty. */
    @Test
    fun withoutWordsMyNotesStandsWithTheOtherPlaces() = withApp { app ->
        runDesktopComposeUiTest(width = 1920, height = 1080) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            waitFor("Find by")
            waitForIdle()
            fun box(name: String) = onAllNodes(hasText(name) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
            assertEquals(box("Level").top, box("My notes").top)
            assertEquals(box("Level").height, box("My notes").height)
            click("My notes")
            waitFor("Back")
        }
    }

    /** With only one kind of words so far, nothing stands beside an empty half, and the last topics fill their row. Three kinds share a row. */
    @Test
    fun aTileAloneTakesTheWholeWidth() = withApp { app ->
        val (_, known, unsure) = runBlocking {
            val settings = app.container.settings.current()
            val cards = app.container.study.buildQueue(settings)
            app.container.study.grade(cards.first(), Rating.Good, settings, 1_000, nowMillis())
            cards.map { it.entryId }.distinct()
        }
        runDesktopComposeUiTest(width = 360, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            fun width(text: String) = onAllNodes(hasText(text) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot.width
            click("Browse")
            waitFor("Learning (1\u00A0word)")
            assertEquals(width("My notes"), width("Learning (1\u00A0word)"))
            runBlocking {
                val settings = app.container.settings.current()
                app.container.study.setFlag(known, Flag.Mastered, settings)
                app.container.study.setFlag(unsure, Flag.Shaky, settings)
            }
            waitFor("Not sure")
            waitFor("Known")
            fun tile(text: String) = onAllNodes(hasText(text) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
            waitForIdle()
            assertEquals(1, listOf("Learning", "Known", "Not sure").map { tile(it).top }.distinct().size)
            val edge = tile("My notes").right
            assertEquals(edge, tile("Not sure").right, 1f)
            click("Topics")
            waitFor("Open one to see its words")
            onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Arts and culture"))
            assertEquals(edge, tile("Arts and culture").right, 1f)
        }
    }

    /** Looking words up comes before learning any, and a large window has its history then too. */
    @Test
    fun aLaptopShowsTheTopicsAndTheHistoryBeforeAnyWordIsLearned() = withApp { app ->
        runBlocking { app.container.lookUps.record(LookedUp(LookedUpKind.Card, "lx-chien-noun")).join() }
        for (width in listOf(1280, 1440)) runDesktopComposeUiTest(width = width, height = 800) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            waitFor("Food and cooking")
            assertTrue(onAllNodes(hasText("Topics") and hasClickAction()).fetchSemanticsNodes().isEmpty())
            click("History")
            waitFor("Back")
        }
    }

    /** On an ordinary phone everything on Browse shows at once, down to the last tile, and nothing lies behind the tabs. */
    @Test
    fun browseFitsAPhone() = withApp { app ->
        runBlocking {
            val settings = app.container.settings.current()
            app.container.study.setFlag(app.container.study.buildQueue(settings).first().entryId, Flag.Mastered, settings)
            app.container.lookUps.record(LookedUp(LookedUpKind.Card, "lx-chien-noun")).join()
        }
        runDesktopComposeUiTest(width = 360, height = 740) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            waitFor("Known (1\u00A0word)")
            waitForIdle()
            fun box(text: String) = onNode((hasText(text) or hasContentDescription(text)) and hasClickAction()).fetchSemanticsNode().boundsInRoot
            assertEquals(box("My notes").top, box("History").top)
            val tiles = listOf("Topics", "Expressions", "Grammar", "Situations", "Level", "All words").map(::box)
            assertEquals(listOf(2, 2, 2), tiles.groupBy { it.top }.map { it.value.size })
            assertEquals(1, tiles.map { it.size }.distinct().size, "the tiles are $tiles")
            val tabs = onNode(hasContentDescription("Browse") and isSelectable()).fetchSemanticsNode().boundsInRoot
            assertTrue(tiles.last().bottom < tabs.top, "the last tile ends at ${tiles.last().bottom}, and the tabs start at ${tabs.top}")
            assertEquals(0f, onNode(browsePage).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].maxValue(), "the page scrolls")
        }
    }

    /** The page builds only the topics on the screen, and still comes back to where it was left. */
    @Test
    fun theTopicsComeBackWhereTheyWereLeft() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Topics")
            waitFor("Open one to see its words")
            fun last() = onNode(hasText("Arts and culture") and hasClickAction())
            // Its first item is the line at the top.
            onNode(hasScrollToNodeAction()).performScrollToIndex(13)
            waitForIdle()
            val top = last().fetchSemanticsNode().boundsInRoot.top
            last().performClick()
            waitFor("Count as reviews")
            click("Back")
            waitFor("Arts and culture")
            waitForIdle()
            assertEquals(top, last().fetchSemanticsNode().boundsInRoot.top)
            assertTrue(onAllNodes(hasText("Open one to see its words", substring = true)).fetchSemanticsNodes().isEmpty(), "back at the top")
        }
    }

    /** Too large for two columns, each topic takes a line of its own. */
    @Test
    fun theTopicsShowAtTheLargestTextToo() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(uiTextScale = 1.4f) } }
        runDesktopComposeUiTest(width = 360, height = 800) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Topics")
            waitFor("Open one to see its words")
            val topics = listOf("Introducing yourself and others", "Daily life and routine").map { onNode(hasText(it, substring = true) and hasClickAction()).fetchSemanticsNode() }
            assertTrue(topics.all { it.size.height >= 64 }, "too low: ${topics.map { it.size }}")
            assertTrue(topics[1].boundsInRoot.top >= topics[0].boundsInRoot.bottom)
        }
    }

    /** Listening is reached from Practice, so the way back goes there and not to the reading list. */
    @Test
    fun listeningGoesBackToPractice() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Practice")
            click("Listen to a text")
            waitFor("Listen")
            click("Back")
            waitFor("All practice")
        }
    }

    private val browsePage = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and hasAnyDescendant(hasText("Find by"))

    private fun DesktopComposeUiTest.browsePlace(): Float =
        onNode(browsePage).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    /** Scrolls the first page of Browse down a little, and returns how far. */
    private fun DesktopComposeUiTest.scrollBrowse(): Float {
        waitFor("Find by")
        onNode(browsePage).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 60f) }
        waitForIdle()
        return browsePlace().also { assertTrue(it > 0f, "the page doesn't scroll") }
    }

    private fun DesktopComposeUiTest.search(text: String) {
        waitUntil(timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(text)
    }

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(timeoutMillis = 30_000) {
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun DesktopComposeUiTest.click(name: String, substring: Boolean = false) {
        val button = (hasContentDescription(name) or hasText(name, substring)) and hasClickAction() and !hasSetTextAction()
        fun shown() = onAllNodes(button).fetchSemanticsNodes().isNotEmpty()
        waitUntil(timeoutMillis = 30_000) {
            if (!shown()) { val _ = runCatching { onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(button) } }
            shown()
        }
        // A touch would land on the tab bar where a row lies behind it.
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) = withDesktopApp(test = test)

    private companion object {
        /** « La Parure », by Maupassant. */
        const val NECKLACE = "la-parure"

        /** « La Belle aux cheveux d'or », by Madame d'Aulnoy. */
        const val FAIRY_TALE = "belle-aux-cheveux-d-or"
    }
}
