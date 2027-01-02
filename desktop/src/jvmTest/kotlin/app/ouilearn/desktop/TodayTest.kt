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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.reading.ReadingForm
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.Rating
import app.ouilearn.core.text.Punctuation
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.today.TodayTile
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.LastActivity
import app.ouilearn.data.ReadingPosition
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDay
import app.ouilearn.data.appClock
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.today.TodayViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** Today with the real deck: its tiles moved, taken off, and put back, and what it offers next. */
@OptIn(ExperimentalTestApi::class)
class TodayTest {
    @Test
    fun tilesAreMovedTakenOffAndPutBack() = withApp({ it.copy(firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Conjugation")
            assertEquals(emptyList(), tiles(app), "until one is changed the level decides")
            assertEquals(0f, scrollRoom(), "a phone of regular size shows the whole page")

            // Held, a tile comes loose, and the drop saves the new order.
            val from = place("Le or la?")
            val to = place("Expressions")
            onAllNodes(isRoot()).onFirst().performTouchInput {
                down(from)
                advanceEventTime(800)
                repeat(8) { moveBy((to - from) / 8f) }
                up()
            }
            waitUntil(timeoutMillis = 30_000) { tiles(app).isNotEmpty() }
            assertEquals(listOf("Conjugation", "Expressions", "Gender", "Notes"), tiles(app))
            assertTrue(shows("Done"), "the tiles can still be moved")

            // The same without dragging, as a screen reader and a keyboard have it.
            action("My notes", "Move “My notes” earlier")
            waitUntil(timeoutMillis = 30_000) { tiles(app).last() == "Gender" }
            // Undo puts back what the page showed, so the page has to show the move first.
            waitUntil(timeoutMillis = 30_000) { place("My notes").x < place("Le or la?").x }
            click("Take Conjugation off Today")
            waitUntil(timeoutMillis = 30_000) { "Conjugation" !in tiles(app) }
            waitFor("Conjugation is off Today")
            click("Undo")
            waitUntil(timeoutMillis = 30_000) { "Conjugation" in tiles(app) }
            assertEquals(listOf("Conjugation", "Expressions", "Notes", "Gender"), tiles(app))

            click("Add")
            click("Linking words")
            waitUntil(timeoutMillis = 30_000) { tiles(app).last() == "LinkingWords" }
            click("Done")
            waitFor("Edit")
        }
    }

    /** The tiles stop moving when Today's tab is tapped again and when another page takes its place, however soon the learner is back. */
    @Test
    fun editEndsWhenTodayIsLeftOrItsTabIsTappedAgain() = withApp({ it.copy(firstDays = false, animations = true) }) { app ->
        runDesktopComposeUiTest(width = 1280, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            fun edit() {
                click("Edit")
                assertTrue(shows("Done") && !shows("Edit"))
            }
            fun ended(by: String) = assertTrue(shows("Edit") && !shows("Done"), "the tiles still move after $by")
            fun tab(name: String) = onAllNodes(named(name) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            fun keys(key: Key) = onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(commandKey) { pressKey(key) } }

            edit()
            click("Take Conjugation off Today")
            waitUntil(timeoutMillis = 30_000) { tiles(app).isNotEmpty() && "Conjugation" !in tiles(app) }
            click("Today")
            ended("a tap on its tab")
            assertFalse("Conjugation" in tiles(app), "a tile taken off stays off")

            for ((way, there, back) in listOf<Triple<String, () -> Unit, () -> Unit>>(
                Triple("the tabs", { val _ = tab("Browse") }, { val _ = tab("Today") }),
                Triple("the shortcuts", { keys(Key.Two) }, { keys(Key.One) }),
                Triple("the search", { keys(Key.K) }, { keys(Key.One) }),
            )) {
                edit()
                // Today is still sliding away when it is asked for again.
                mainClock.autoAdvance = false
                there()
                repeat(6) { mainClock.advanceTimeByFrame() }
                back()
                mainClock.autoAdvance = true
                waitForIdle()
                waitFor("Edit", "Done")
                ended(way)
            }
        }
    }

    /** The last of three fills its row, and is held and let go anywhere along it. */
    @Test
    fun aTileAloneInItsRowFillsIt() = withApp({ it.copy(firstDays = false, todayTiles = listOf("Conjugation", "Gender", "Expressions")) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Expressions")
            waitForIdle()
            fun box(tile: String) = onAllNodes(hasText(tile) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
            fun drag(from: Offset, to: Offset) {
                onAllNodes(isRoot()).onFirst().performTouchInput {
                    down(from)
                    advanceEventTime(800)
                    repeat(8) { moveBy((to - from) / 8f) }
                    up()
                }
                waitForIdle()
            }
            assertEquals(box("Conjugation").left, box("Expressions").left)
            assertEquals(box("Le or la?").right, box("Expressions").right)

            // Held by its right end, it goes to the place on the right.
            val end = Offset(place("Le or la?").x, place("Expressions").y)
            drag(end, place("Le or la?"))
            waitUntil(timeoutMillis = 30_000) { tiles(app) == listOf("Conjugation", "Expressions", "Gender") }
            assertEquals(box("Expressions").right, box("Le or la?").right)

            // Straight down from the right is far enough too.
            drag(place("Expressions"), end)
            waitUntil(timeoutMillis = 30_000) { tiles(app) == listOf("Conjugation", "Gender", "Expressions") }
        }
    }

    /** On a computer five tiles are three and two, not four and one. */
    @Test
    fun aWideWindowLeavesNoTileAlone() = withApp({ it.copy(firstDays = false, todayTiles = listOf("Conjugation", "Gender", "Expressions", "Notes", "Topics")) }) { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("My notes")
            waitForIdle()
            fun box(tile: String) = onAllNodes(hasText(tile) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
            assertTrue(box("My notes").top > box("Expressions").top)
            assertEquals(box("My notes").top, box("Topics").top)
            assertEquals(box("Expressions").right, box("Topics").right)
        }
    }

    /** Its page dates the last review by the answers given. Marking the word is no review. */
    @Test
    fun aWordStillSlippingOpensItsPage() = withApp({ it.copy(firstDays = false) }) { app ->
        val term = runBlocking {
            val d = app.container
            val settings = d.settings.current()
            val id = d.study.buildQueue(settings).first { it.direction == Direction.Recognition }.entryId
            val start = nowMillis() - 20 * 86_400_000L
            for ((i, rating) in listOf(Rating.Easy, Rating.Again, Rating.Easy, Rating.Again, Rating.Easy).withIndex()) {
                d.study.grade(d.study.cards(id).first { it.direction == Direction.Recognition }, rating, settings, 1_000, start + i * 86_400_000L)
            }
            d.study.setFlag(id, Flag.Shaky, settings)
            d.deck.get(id)!!.let { Articles.withArticle(it) ?: it.term }
        }
        for (width in listOf(1280, 800)) runDesktopComposeUiTest(width = width, height = 1400) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Still slipping")
            assertTrue(onAllNodes(hasText(term) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot.height >= 48f)
            click(term)
            waitFor("Seen 5 times", substring = true)
            // A page with room for it shows every card's figures in place of this line.
            if (width == 800) waitFor("Last review on ", substring = true)
        }
    }

    @Test
    fun aMouseMovesATileByItsHandle() = withApp({ it.copy(firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Common mistakes")
            fun drag(from: Offset, to: Offset) {
                onAllNodes(isRoot()).onFirst().performMouseInput {
                    moveTo(from)
                    press()
                    repeat(8) { moveBy((to - from) / 8f) }
                    release()
                }
                waitForIdle()
            }

            // Anywhere else on a tile a mouse only clicks.
            drag(place("Conjugation"), place("Topics"))
            assertEquals(emptyList(), tiles(app))

            drag(handle("Le or la?"), handle("My notes"))
            waitUntil(timeoutMillis = 30_000) { tiles(app).isNotEmpty() }
            assertEquals(listOf("Conjugation", "Expressions", "Notes", "Gender"), tiles(app).take(4))
            assertTrue(shows("Edit") && shows("Something else"), "the drop opens nothing")
        }
    }

    @Test
    fun undoGoesOnceTheTilesChangeAgain() = withApp({ it.copy(firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Edit")
            click("Edit")
            click("Take Conjugation off Today")
            waitFor("Undo")
            click("Add")
            click("Linking words")
            waitUntil(timeoutMillis = 30_000) { !shows("Undo") }
            waitUntil(timeoutMillis = 30_000) { "LinkingWords" in tiles(app) }
            assertEquals(listOf("Gender", "Expressions", "Notes", "LinkingWords"), tiles(app))
        }
    }

    /** On a slow or full device the second tap comes before the page shows the first one's change. */
    @Test
    fun aTileChangedBeforeTheLastChangeIsSavedLosesNeither() = withApp({ it.copy(firstDays = false) }) { app ->
        val vm = TodayViewModel(app.container)
        val shown = listOf(TodayTile.Conjugation, TodayTile.Gender, TodayTile.Notes)
        fun saved(vararg names: String) {
            val saved = runBlocking { withTimeoutOrNull(10_000) { app.container.settings.settings.first { it.todayTiles == names.toList() } } }
            assertEquals(names.toList(), saved?.todayTiles ?: tiles(app))
        }
        val notes = OpenNotes(app.container)
        vm.takeOff(shown, TodayTile.Gender, notes)
        vm.takeOff(shown, TodayTile.Conjugation, notes)
        vm.addTile(shown, TodayTile.Mistakes)
        saved("Notes", "Mistakes")
        notes.unsay()
        vm.takeOff(shown, TodayTile.Notes, notes)
        // The tap that came twice. Undo is still for the first one.
        vm.takeOff(shown, TodayTile.Notes, notes)
        saved("Mistakes")
        runBlocking { withTimeout(10_000) { notes.message.first { it != null }!!.act() } }
        vm.addTile(shown, TodayTile.Topics)
        saved("Notes", "Mistakes", "Topics")
    }

    /** The word, and not the edge of its button, ends where the tiles do. */
    @Test
    fun editEndsWhereTheTilesDo() = withApp({ it.copy(firstDays = false, todayTiles = listOf("Conjugation", "Gender")) }) { app ->
        runDesktopComposeUiTest(width = 360, height = 732) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Edit")
            waitForIdle()
            val word = onAllNodes(hasText("Edit") and !hasClickAction(), useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot
            val tiles = listOf("Conjugation", "Le or la?").maxOf { onAllNodes(hasText(it) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot.right }
            assertEquals(tiles, word.right, 1f)
        }
    }

    /** A wide window keeps the page Settings was left on, and the link goes to its folder all the same. */
    @Test
    fun theLinkToTheLimitsOpensTheirFolder() = withApp({ it.copy(firstDays = false, maxReviewsPerDay = 1) }) { app ->
        runBlocking {
            val settings = app.container.settings.current()
            val longAgo = nowMillis() - 60 * 86_400_000L
            app.container.study.buildQueue(settings, now = longAgo).take(3).forEach { app.container.study.grade(it, Rating.Easy, settings, 5_000, longAgo) }
        }
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Change this")
            click("Settings")
            click("Help and about")
            click("About OuiLearn")
            waitFor("AI disclosure")
            click("Today")
            click("Change this")
            waitFor("New cards per day")
            assertFalse(shows("AI disclosure"))
        }
        // On a phone the limits are further down than the page shows, also when the folder was left at its top.
        runDesktopComposeUiTest(width = 360, height = 732) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Change this")
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("New cards per day")).onFirst().isDisplayed() }
            click("Back")
            click("Today")
            click("Change this")
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("New cards per day")).onFirst().isDisplayed() }
            click("Back")
            click("Study")
            click("Today")
            click("Change this")
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("New cards per day")).onFirst().isDisplayed() }
            // The folder is still open from there, scrolled to its limits.
            click("Today")
            click("Change this")
            waitUntil(timeoutMillis = 30_000) { shows("New cards per day") }
            waitForIdle()
            assertTrue(onAllNodes(hasText("New cards per day")).onFirst().isDisplayed())
        }
    }

    /** One answer can reach the day's goal and end the routine. The two notes would lie over each other. The switch that the routine had for itself up to 2.2.0 decides nothing. */
    @Test
    fun theNoteAboutTheRoutineWaitsForTheOneAboutTheGoal() = goalThenRoutine(Routine(confetti = false), "Routine done for today!")

    /** A lesson on the list doesn't hold up the day, and the second note says that it is still there. */
    @Test
    fun theNoteAboutTheRoutineNamesWhatIsLeftAfterTheGoal() = goalThenRoutine(
        Routine(items = Routine().items + RoutineItem(RoutineKind.NamedLesson, 1, of = "b1-if")), "Done for today! A lesson or text is still on your list.",
    )

    private fun goalThenRoutine(steps: Routine, routine: String) = withApp({ it.copy(firstDays = false, dailyGoal = 1, newPerDay = 5, routine = steps) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Study")
            click("Show answer")
            waitFor("Easy", substring = true)
            onAllNodes(named("Easy", substring = true) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            val goal = "Daily goal reached"
            waitFor(goal)
            waitUntil(timeoutMillis = 30_000) {
                assertFalse(shows(goal) && shows(routine))
                shows(routine)
            }
        }
    }

    /** From the welcome back to the end of the first batch, with the question that someone who updates gets. */
    @Test
    fun afterABreakTodayOffersTheGoalAndAsksOnce() = withApp({ it.copy(firstDays = false, dailyGoal = 2, newPerDay = 10, newWaitAfterBreak = null) }) { app ->
        runBlocking {
            val settings = app.container.settings.current()
            val longAgo = nowMillis() - 60 * 86_400_000L
            app.container.study.buildQueue(settings, now = longAgo).take(6).forEach { app.container.study.grade(it, Rating.Easy, settings, 5_000, longAgo) }
        }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Good to see you again")
            assertTrue(shows("Study all 16") && shows("10 of the 16 cards are new."))
            click("Keep them together")
            waitFor("Should new words wait?")
            click("Yes, wait")
            waitUntil(timeoutMillis = 30_000) { !shows("Should new words wait?") }
            assertEquals(true, runBlocking { app.container.settings.current().newWaitAfterBreak })
            assertTrue(shows("Study all 6") && shows("New words come back when 2 or fewer are left."))

            click("Start with 2")
            repeat(2) {
                click("Show answer")
                waitFor("Easy", substring = true)
                onAllNodes(named("Easy", substring = true) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
                waitForIdle()
            }
            waitFor("2 cards done")
            waitFor("The other 4 can wait.")
            assertTrue(shows("Study 2 more"))
            click("Done")
            waitFor("4 cards are left")
            assertTrue(shows("You’ve done 2 today."))
        }
    }

    /** The day's part and what is left for later, and back to all of them, which can be taken back. */
    @Test
    fun aLongBreakCanBeSpreadOverSeveralDays() = withApp({ it.copy(firstDays = false, dailyGoal = 2, newPerDay = 10) }) { app ->
        runBlocking {
            val settings = app.container.settings.current()
            val longAgo = nowMillis() - 60 * 86_400_000L
            app.container.study.buildQueue(settings, now = longAgo).take(8).forEach { app.container.study.grade(it, Rating.Easy, settings, 5_000, longAgo) }
        }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Spread out the reviews?")
            assertTrue(shows("8 are waiting. If you spread them out, you get up to 5 a day for about 4 days", substring = true))
            click("Spread them out")
            waitFor("5 cards are ready")
            assertTrue(shows("Still to come: 3, over about 2 days. New words come back after that."))
            assertFalse(shows("Spread out the reviews?"))
            val spread = runBlocking { app.container.settings.current() }
            click("Stop spreading them out")
            waitFor("Good to see you again")
            assertTrue(shows("Study all 8") && !shows("Spread out the reviews?"))
            click("Undo")
            waitFor("5 cards are ready")
            assertEquals(spread, runBlocking { app.container.settings.current() })
            onNode(named("Study") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
            repeat(5) {
                click("Show answer")
                waitFor("Easy", substring = true)
                onAllNodes(named("Easy", substring = true) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
                waitForIdle()
            }
            waitFor("These reviews were left for another day.")
            click("Done")
            waitFor("Done for today")
            assertTrue(shows("Still to come: 3, over about 2 days. New words come back after that."))
        }
    }

    /** The button beside Study has the day's new cards while they wait, then a few more, and the offer brings them back. */
    @Test
    fun newWordsAreOneTapAwayAndComeBackAfterTwoWeeks() = withApp({ it.copy(firstDays = false, dailyGoal = 5, newPerDay = 2) }) { app ->
        val day = 86_400_000L
        val longAgo = nowMillis() - 90 * day
        runBlocking {
            val study = app.container.study
            val settings = app.container.settings.current()
            val cards = study.buildQueue(settings.copy(newPerDay = 16), now = longAgo).take(16)
            cards.forEach { study.grade(it, Rating.Easy, settings, 5_000, longAgo) }
            // Back for two weeks, a card at a time. A week without one would be a break of its own, which the app notes.
            for ((i, daysAgo) in listOf(14, 9, 4, 1).withIndex()) study.grade(cards[i], Rating.Easy, settings, 5_000, nowMillis() - daysAgo * day)
            app.container.settings.update { it.copy(afterBreak = longAgo) }
        }
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Ready for new words again?")
            assertTrue(shows("You still have 12 cards to review. New words would come back at 1 a day."))
            assertTrue(shows("Study all 12") && shows("New words come back when 5 or fewer are left."))
            click("Learn 2 new cards")
            repeat(2) {
                click("Show answer")
                waitFor("Easy", substring = true)
                onAllNodes(named("Easy", substring = true) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
                waitForIdle()
            }
            waitFor("Study 5 more")
            click("Done")
            // Those don't end the wait, and with the day's done the button has a few more.
            waitFor("Learn 5 new cards")
            assertTrue(shows("New words come back when 5 or fewer are left."))

            runBlocking { app.container.settings.update { it.copy(newPerDay = 20, dailyGoal = 10) } }
            waitFor("Ready for new words again?")
            click("Yes, bring them back")
            waitUntil(timeoutMillis = 30_000) { !shows("Ready for new words again?") }
            val s = runBlocking { app.container.settings.current() }
            assertEquals(s.afterBreak, s.newWordsBack)
            waitFor("Learn 18 new cards")
            assertFalse(shows("New words come back when 10 or fewer are left."))
        }
    }

    @Test
    fun aTextJustFinishedLeavesTodayAtOnce() = withApp({ it.copy(firstDays = false, startLevel = Level.A2) }) { app ->
        val text = runBlocking { app.container.content.reading().texts.first { it.level == Level.A2 && !it.paged } }
        app.container.readingPositions.save(text.id, ReadingPosition(0, 1))
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Continue")
            assertTrue(shows(text.title))
            app.container.activityProgress.markReading(text.id, true)
            waitUntil(timeoutMillis = 30_000) { !shows("Continue") }
            assertFalse(shows("Not finished yet", substring = true))
        }
    }

    /** It says so in place of the panel's name, since the two don't fit on the one line a phone has for them. */
    @Test
    fun theLineOverAnUnfinishedLessonIsNeverCut() = withApp({ it.copy(firstDays = false) }) { app ->
        app.container.lastActivity.record(ActivityKind.Lesson, "a1-greetings")
        for ((language, line) in listOf(AppLanguage.French to "Pas encore terminé · Leçon · A1", AppLanguage.English to "Not finished yet · Lesson · A1")) {
            app.languages.setLanguage(language)
            runDesktopComposeUiTest(width = 360, height = 732) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor(line)
            }
        }
        app.languages.setLanguage(AppLanguage.French)
        app.container.lessonProgress.mark("a1-greetings", true)
        runDesktopComposeUiTest(width = 360, height = 732) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("La suite pour vous · Leçon · A1")
        }
    }

    /** In the first days, with a word that comes back in a few minutes: the longest words the page has for its lines. */
    @Test
    fun theButtonsUnderAnUnfinishedLessonShareALineAndThePageStillFits() = withApp({ it.copy(firstDays = true) }) { app ->
        runBlocking {
            val settings = app.container.settings.current()
            app.container.study.grade(app.container.study.buildQueue(settings).first(), Rating.Again, settings, 1_000, nowMillis())
        }
        app.container.lastActivity.record(ActivityKind.Lesson, "a1-greetings")
        for ((language, names) in listOf(AppLanguage.English to listOf("Continue", "Something else", "When you have a minute"), AppLanguage.French to listOf("Reprendre", "Autre chose", "Quand vous avez une minute"))) {
            app.languages.setLanguage(language)
            runDesktopComposeUiTest(width = 360, height = 720) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                names.forEach { waitFor(it) }
                waitForIdle()
                val (first, second) = names.take(2).map { onNode(hasText(it) and hasClickAction()).fetchSemanticsNode().boundsInRoot }
                assertEquals(first.center.y, second.center.y, 1f)
                assertTrue(first.right < second.left)
                assertEquals(0f, scrollRoom(), "the whole page fits in $language")
            }
        }
    }

    /** With text too large for one line, each button is as wide as the panel. */
    @Test
    fun buttonsTooLongForOneLineStandOneUnderTheOther() = withApp({ it.copy(firstDays = true) }) { app ->
        app.container.lastActivity.record(ActivityKind.Lesson, "a1-greetings")
        runBlocking { app.container.settings.update { it.copy(uiTextScale = 1.4f) } }
        runDesktopComposeUiTest(width = 360, height = 1400) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            val (first, second) = listOf("Back to the lesson", "Something else").map {
                waitFor(it)
                onNode(hasText(it) and hasClickAction()).fetchSemanticsNode().boundsInRoot
            }
            assertEquals(first.width, second.width)
            assertEquals(first.left, second.left)
            assertTrue(first.bottom <= second.top)
        }
    }

    @Test
    fun whatIsPickedInsteadStaysAndEnterStartsTheCards() = withApp({ it.copy(firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Something else")
            click("Something else")
            // The last of the three is the drill; with no lesson done it is Le or la.
            waitUntil(timeoutMillis = 30_000) { count("Le or la?") > 1 }
            val _ = onAllNodes(hasText("Le or la?") and hasClickAction()).fetchSemanticsNodes().last().config[SemanticsActions.OnClick].action?.invoke()
            waitFor("Practise", "Practice")
            assertEquals(LastActivity(ActivityKind.Gender), app.container.lastActivity.chosen.value?.activity)

            onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.Enter) }
            waitUntil(timeoutMillis = 30_000) { !shows("Something else") }
        }
    }

    /**
     * The sizes are those of phones 792 and 915 dp high, less their status and gesture bars, and some
     * more for a phone whose bars are taller. With a lesson done, the next one's name takes two lines in English.
     */
    @Test
    fun theFirstDaysFitAPhone() = withApp({ it.copy(startLevel = Level.A1) }) { app ->
        fun fits(language: AppLanguage, minute: String, sizes: List<Pair<Int, Int>>) {
            app.languages.setLanguage(language)
            for ((width, height) in sizes) {
                runDesktopComposeUiTest(width = width, height = height) {
                    setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                    waitFor(minute)
                    waitForIdle()
                    assertEquals(0f, scrollRoom(), "$language at $width by $height")
                    assertFalse(shows("Lire") && shows("Texte court"), "one text is enough")
                }
            }
        }
        val french = listOf(AppLanguage.French, AppLanguage.QuebecFrench)
        val phones = listOf(360 to 700, 360 to 732, 412 to 820, 412 to 851)
        for (level in listOf(Level.A1, Level.B2)) {
            runBlocking { app.container.settings.update { it.copy(startLevel = level) } }
            if (level == Level.B2) suggestText(app)
            french.forEach { fits(it, "Quand vous avez une minute", phones) }
            fits(AppLanguage.English, "When you have a minute", phones)
        }
        // From here on it is about the lesson, and what was chosen on another day no longer counts.
        suggestText(app, day = 0)
        runBlocking {
            app.container.settings.update { it.copy(startLevel = Level.A1) }
            app.container.lessonProgress.record(app.container.content.lessons().lessons.first().id, LessonScore(10, 10))
        }
        fits(AppLanguage.English, "When you have a minute", listOf(360 to 720, 412 to 830))

        // Right after the first session its cards come back within minutes, which takes the panel two lines to say.
        runBlocking {
            val settings = app.container.settings.current()
            val now = nowMillis()
            app.container.study.buildQueue(settings, now = now).forEach { app.container.study.grade(it, Rating.Again, settings, 5_000, now) }
        }
        french.forEach { fits(it, "Quand vous avez une minute", listOf(360 to 720, 412 to 820)) }
    }

    /** What the page leaves goes to its gaps, so it ends just above the tabs and nothing stands close for no reason. */
    @Test
    fun aPhoneSharesOutTheHeightItHasLeft() = withApp({ it.copy(startLevel = Level.B2) }) { app ->
        suggestText(app)
        fun DesktopComposeUiTest.leftOver(): Float {
            val tabs = onAllNodes(hasContentDescription("Browse") or hasText("Browse")).fetchSemanticsNodes().minOf { it.boundsInRoot.top }
            return tabs - onAllNodes((hasText("Le or la?") or hasText("Conjugation")) and hasClickAction()).fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }
        }
        for ((width, height) in listOf(360 to 700, 360 to 720, 360 to 732, 393 to 780)) runDesktopComposeUiTest(width = width, height = height) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("When you have a minute")
            waitForIdle()
            assertEquals(0f, scrollRoom(), "$width by $height")
            assertTrue(leftOver() in 12f..26f, "$width by $height leaves ${leftOver()} dp")

            // Without the routine there is more to share out, and the gaps take what they may of it.
            val routine = onAllNodes(hasText("Your routine")).onFirst().fetchSemanticsNode().boundsInRoot
            runBlocking { app.container.settings.update { it.copy(routine = Routine(enabled = false)) } }
            waitUntil(timeoutMillis = 30_000) { !shows("Your routine") }
            waitForIdle()
            assertEquals(0f, scrollRoom(), "$width by $height without the routine")
            assertTrue(leftOver() < 26f + routine.height, "$width by $height leaves ${leftOver()} dp without the routine")
            runBlocking { app.container.settings.update { it.copy(routine = Routine()) } }
        }
    }

    /** A tall phone with few tiles has a lesson under them. It never makes the page scroll, and goes when a tile needs its room. */
    @Test
    fun aPhoneWithRoomLeftSuggestsALesson() = withApp({
        it.copy(startLevel = Level.A1, todayTiles = listOf("ShortText", "Gender"), routine = Routine(items = listOf(RoutineItem(RoutineKind.Conjugation, 10))))
    }) { app ->
        val lesson = "Say hello and goodbye"
        fun DesktopComposeUiTest.box(text: String) = onAllNodes(hasText(text) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
        for ((width, height, room) in listOf(Triple(360, 724, true), Triple(412, 851, true), Triple(360, 600, false))) runDesktopComposeUiTest(width = width, height = height) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Le or la?")
            waitForIdle()
            assertEquals(room, shows(lesson), "$width by $height")
            if (!room) return@runDesktopComposeUiTest
            assertEquals(0f, scrollRoom(), "$width by $height")
            val row = box(lesson)
            assertTrue(row.top - box("Le or la?").bottom in 9f..11f && row.height >= 60f, "$row")
            val tabs = onAllNodes(hasContentDescription("Browse") or hasText("Browse")).fetchSemanticsNodes().minOf { it.boundsInRoot.top }
            assertTrue(tabs - row.bottom >= 12f, "$row is close to the tabs")

            // The heading stands midway between the card above it and the tiles. What the card has under its button counts here too.
            val heading = onAllNodes(hasText("When you have a minute")).onFirst().fetchSemanticsNode().boundsInRoot
            val above = heading.top - onAllNodes(named("Start")).onFirst().fetchSemanticsNode().boundsInRoot.bottom
            assertTrue(above < 28f, "$above over the heading")
        }
        runDesktopComposeUiTest(width = 360, height = 724) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor(lesson)
            val before = tiles(app)
            runBlocking { app.container.settings.update { it.copy(todayTiles = before + listOf("Topics", "Conjugation")) } }
            waitUntil(timeoutMillis = 30_000) { shows("Topics") && !shows(lesson) }
            assertEquals(0f, scrollRoom(), "with four tiles")
            runBlocking { app.container.settings.update { it.copy(todayTiles = before) } }
            waitFor(lesson)
            click(lesson)
            waitUntil(timeoutMillis = 30_000) { !shows("Le or la?") }
        }
    }

    @Test
    fun theFirstDaysFitAWideWindow() = withApp({ it }) { app ->
        for ((width, height) in listOf(1280 to 720, 1280 to 800, 800 to 1232)) {
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("When you have a minute")
                assertTrue(shows("Le or la?") && shows("Topics") && shows("Conjugation") && shows("Expressions"))
                assertEquals(0f, scrollRoom(), "$width by $height")
            }
        }
    }

    /** With no words to list yet, a maximised window has expressions to read, and a smaller one keeps its room for the text. */
    @Test
    fun theFirstDayFillsALargeWindowWithExpressions() = withApp({ it.copy(startLevel = Level.A1) }) { app ->
        val expressions = runBlocking {
            val settings = app.container.settings.current()
            val day = StudyDay(settings.dayStartHour).dayNumber(appClock.now().toEpochMilliseconds())
            app.container.deck.trainers.expressionsToRead(Level.A1, settings.region, day, 12)
        }
        assertEquals(12, expressions.map { it.id }.toSet().size)
        for ((width, height, count) in listOf(Triple(1280, 800, 0), Triple(1920, 1000, 10), Triple(1920, 1080, 12))) {
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("When you have a minute")
                waitForIdle()
                assertEquals(count > 0, shows("Expressions at your level"), "$width by $height")
                assertEquals(count, onAllNodes(hasClickAction() and SemanticsMatcher("an expression") { node ->
                    expressions.any { item -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == Punctuation.english(item.meanings.first()) } }
                }).fetchSemanticsNodes().size, "$width by $height")
                assertEquals(0f, scrollRoom(), "$width by $height")
            }
        }
    }

    /** The list takes only what is left: a longer text still shows whole, and tiles added or a lesson left halfway don't push it off the window. */
    @Test
    fun theExpressionsLeaveTheRestOfTheFirstDayItsRoom() = withApp({ it.copy(startLevel = Level.B1) }) { app ->
        fun page(what: String, lesson: Boolean = false) = runDesktopComposeUiTest(width = 1920, height = 1080) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("When you have a minute")
            if (lesson) waitFor("Continue")
            waitForIdle()
            val layouts = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { node ->
                buildList { val _ = node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(this) }.firstOrNull()
            }
            val text = layouts.maxBy { it.layoutInput.text.length }
            assertTrue(text.layoutInput.text.length > 200, "$what: the text is on the page")
            assertFalse(text.didOverflowHeight, "$what: the short text shows whole")
            assertEquals(0f, scrollRoom(), what)
        }
        page("as it is")
        val lesson = runBlocking { app.container.content.lessons().lessons.last { it.level == Level.A2 }.id }
        app.container.lastActivity.record(ActivityKind.Lesson, lesson)
        page("with a lesson left halfway", lesson = true)
        app.container.lastActivity.finished(ActivityKind.Lesson, lesson)
        runBlocking { app.container.settings.update { it.copy(todayTiles = (listOf(TodayTile.ShortText) + TodayTile.entries).distinct().take(9).map { tile -> tile.name }) } }
        page("with nine tiles")
    }

    /** The expressions are read when a window is first large enough for them, and the tiles don't go away meanwhile. */
    @Test
    fun aWindowMadeLargerKeepsItsTilesAndOpensAnExpression() = withApp({ it.copy(startLevel = Level.A1) }) { app ->
        runDesktopComposeUiTest(width = 1920, height = 1080) {
            var size by mutableStateOf(IntSize(1000, 1080))
            setContent {
                val window = LocalWindowInfo.current
                val resized = object : WindowInfo by window {
                    override val containerSize get() = size
                }
                CompositionLocalProvider(LocalWindowInfo provides resized) {
                    Box(Modifier.size(size.width.dp, size.height.dp)) { Screens(app, launch = null, onLaunchHandled = {}) }
                }
            }
            waitFor("Le or la?")
            waitForIdle()
            assertFalse(shows("Expressions at your level"))
            mainClock.autoAdvance = false
            size = IntSize(1920, 1080)
            waitUntil(timeoutMillis = 30_000) {
                mainClock.advanceTimeByFrame()
                assertTrue(shows("Le or la?"), "the tiles stay")
                shows("Expressions at your level")
            }
            mainClock.autoAdvance = true
            waitForIdle()
            val list = onAllNodes(named("Expressions at your level")).onFirst().fetchSemanticsNode().boundsInRoot.bottom
            val row = onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { it.boundsInRoot.top >= list }.minBy { it.boundsInRoot.top }
            val (french, english) = row.config[SemanticsProperties.Text].map { it.text }
            onAllNodes(hasText(french) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            waitFor("Back")
            waitUntil("$french opens its card", timeoutMillis = 30_000) { shows(french) && shows(english, substring = true) }
            click("Back")
            waitFor("Expressions at your level")
        }
    }

    /** Nothing changes until a tile does, and then the learner's tiles stay, the short text among them. */
    @Test
    fun theTilesOfTheFirstDaysCanBeChanged() = withApp({ it.copy(startLevel = Level.A1) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 851) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("When you have a minute")
            click("Edit")
            click("Done")
            assertEquals(emptyList(), tiles(app))

            click("Edit")
            click("Take Topics off Today")
            waitUntil(timeoutMillis = 30_000) { tiles(app) == listOf("ShortText", "Gender", "Conjugation") }
            click("Add")
            click("Linking words")
            waitUntil(timeoutMillis = 30_000) { tiles(app) == listOf("ShortText", "Gender", "Conjugation", "LinkingWords") }
            click("Done")
            waitFor("When you have a minute")
            assertTrue(shows("Short text") && shows("Linking words") && !shows("Topics"))
        }
    }

    /** A wide window has the start of the text in place of its tile, and that can go and come back too. */
    @Test
    fun theTextBesideTheFirstTilesCanBeTakenOff() = withApp({ it.copy(startLevel = Level.A1) }) { app ->
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("When you have a minute")
            assertFalse(shows("Short text"))
            click("Edit")
            click("Take Short text off Today")
            waitUntil(timeoutMillis = 30_000) { tiles(app) == listOf("Gender", "Topics", "Conjugation", "Expressions") }
            click("Add")
            click("Short text")
            waitUntil(timeoutMillis = 30_000) { tiles(app) == listOf("Gender", "Topics", "Conjugation", "Expressions", "ShortText") }
            waitFor("Take Short text off Today")
        }
    }

    /** With large text in a low window, the tiles beside the text once ran over the line above them. */
    @Test
    fun largeTextKeepsTheFirstTilesUnderTheirHeading() = withApp({
        it.copy(startLevel = Level.A1, uiTextScale = 1.4f, todayTiles = listOf("ShortText", "Gender", "Topics", "Conjugation", "Mistakes", "EasierWords", "Notes"))
    }) { app ->
        runDesktopComposeUiTest(width = 1024, height = 600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("When you have a minute")
            waitForIdle()
            fun box(name: String) = onAllNodes(hasText(name) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
            assertTrue(box("Le or la?").top >= box("Edit").bottom, "${box("Le or la?")} ${box("Edit")}")
        }
    }

    /** Where the window has room for only some of the words, it shows the ones learned last. */
    @Test
    fun aLowWindowListsTheNewestOfTheFirstWords() = withApp({ it.copy(startLevel = Level.A1) }) { app ->
        val names = runBlocking {
            val d = app.container
            val settings = d.settings.current()
            val yesterday = nowMillis() - 24 * 3_600_000L
            d.study.buildQueue(settings, now = yesterday).forEachIndexed { i, card -> d.study.grade(card, Rating.Easy, settings, 5_000, yesterday + i * 1_000L) }
            val today = LocalDate.fromEpochDays(StudyDay(settings.dayStartHour).dayNumber(nowMillis()))
            val last = d.stats.learned(today.minus(7, DateTimeUnit.DAY), today).first().takeLast(8).map { it.id }
            val entries = d.deck.getAll(last)
            last.map { id -> entries.getValue(id).let { Articles.inList(it) ?: it.term }.replace('\'', '’') }
        }
        assertEquals(8, names.size)
        runDesktopComposeUiTest(width = 1280, height = 720) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Your words so far")
            waitForIdle()
            assertEquals(names.takeLast(4), names.filter { shows(it) })
        }
    }

    /** Two exercises are tiles only for a learner who adds them, two across even on a small phone. */
    @Test
    fun listeningAndSituationsCanBeAddedAsTiles() = withApp({ it.copy(firstDays = false, startLevel = Level.A2, todayTiles = listOf("Gender", "LinkingWords")) }) { app ->
        runDesktopComposeUiTest(width = 360, height = 732) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Edit")
            for (name in listOf("Listen to a text", "What to say")) {
                click("Add")
                click(name)
            }
            waitUntil(timeoutMillis = 30_000) { tiles(app) == listOf("Gender", "LinkingWords", "Listening", "SituationDrill") }
            click("Done")
            waitForIdle()
            fun top(name: String) = onAllNodes(hasText(name) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot.top
            assertEquals(top("Listen to a text"), top("What to say"))
            click("What to say")
            waitFor("What would you say?")
        }
    }

    @Test
    fun aStepAddedToTheRoutineTakesThePlaceOfNextForYou() = withApp({ it.copy(firstDays = false, startLevel = Level.A2) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 851) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Flashcards every day")
            waitFor("Something else")
            assertTrue(scrollRoom() < 12f, "the page still fits a phone with the routine on it")
            click("Add a step")
            click("Conjugation")
            click("Any tense")
            click("Save")
            waitFor("0 of 1 done")
            assertFalse(shows("Something else"))
            click("Start")
            waitUntil(timeoutMillis = 30_000) { !shows("0 of 1 done") }
        }
    }

    /** What comes next takes longer to read than the routine, whose card used to be put somewhere else until then. */
    @Test
    fun theRoutineShowsWhereItStays() {
        for ((width, height) in listOf(1280 to 800, 412 to 867, 800 to 1280)) {
            // A new app each time, since the second start of one has everything at hand.
            withApp({ it.copy(firstDays = false, routine = Routine(items = listOf(RoutineItem(RoutineKind.Conjugation, 10)))) }) { app ->
                runDesktopComposeUiTest(width = width, height = height) {
                    setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                    waitFor("Your routine")
                    fun card() = listOf("Your routine", "0 of 1 done", "Start").map { text -> onAllNodes(named(text)).fetchSemanticsNodes(atLeastOneRootRequired = false).firstOrNull()?.boundsInRoot }
                    val first = card()
                    waitFor("Le or la?")
                    waitForIdle()
                    assertEquals(first, card(), "$width by $height")
                }
            }
        }
    }

    /** A question keeps its place beside the study panel, with the steps in the third card. Then Next for you has the first of them. */
    @Test
    fun onAWideWindowTheStepsAreListedBesideAQuestion() = withApp({
        it.copy(firstDays = false, dailyGoal = 2, newWaitAfterBreak = null, routine = Routine(items = listOf(RoutineItem(RoutineKind.Conjugation, 10))))
    }) { app ->
        runBlocking {
            val settings = app.container.settings.current()
            val longAgo = nowMillis() - 60 * 86_400_000L
            app.container.study.buildQueue(settings, now = longAgo).take(5).forEach { app.container.study.grade(it, Rating.Easy, settings, 5_000, longAgo) }
        }
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Yes, wait")
            waitFor("0 of 1 done")
            assertTrue(shows("Conjugation"), "the step is listed")
            assertFalse(shows("Start"), "Next for you has the button")
            assertFalse(shows("0 of 10"), "a step that hasn’t begun shows no count")
            click("Yes, wait")
            waitUntil(timeoutMillis = 30_000) { !shows("Yes, wait") }
            waitFor("10 right answers")
            assertTrue(shows("Something else"))
        }
    }

    /** Three cards side by side from a window about 1,000 wide, all as high as each other. A narrower one keeps two, with the routine under them. */
    @Test
    fun theRoutineIsAThirdCardWhereThreeHaveRoom() = withApp({ it.copy(firstDays = false) }) { app ->
        for ((width, height, three) in listOf(Triple(1920, 1080, true), Triple(1280, 760, true), Triple(1030, 760, true), Triple(960, 700, false))) {
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("Your routine")
                waitFor("Something else")
                // The days studied are read after the rest.
                if (three) waitFor("Wednesday", substring = true)
                waitForIdle()
                fun top(text: String) = onAllNodes(named(text)).onFirst().fetchSemanticsNode().boundsInRoot
                assertEquals(three, top("Your routine").bottom < top("Something else").top, "$width by $height")
                assertEquals(three, shows("Wednesday", substring = true), "$width by $height shows the week")
                assertTrue(shows("Flashcards every day"))
                assertFalse(shows("0 of 25"), "the study panel has the count already")
            }
        }
    }

    /** The window's size when it isn't maximised, with everything Today can have on it: nothing is cut off at the foot. */
    @Test
    fun theUsualWindowHoldsAllOfToday() {
        val steps = listOf(RoutineItem(RoutineKind.NamedLesson, of = "b2-formal-letter")) + listOf(RoutineKind.Conjugation, RoutineKind.LeOuLa, RoutineKind.Situations, RoutineKind.Mistakes).map { RoutineItem(it) }
        for (count in listOf(0, 1, 2, 3, 4, 5)) {
            withApp({ it.copy(firstDays = false, startLevel = Level.B2, routine = if (count == 0) it.routine else Routine(items = steps.takeLast(count))) }) { app ->
                app.container.readingPositions.save("trois-mousquetaires-simple", ReadingPosition(0, 1), beside = false)
                for ((width, height) in listOf(1280 to 760, 1920 to 1020)) runDesktopComposeUiTest(width = width, height = height) {
                    setContent { Screens(app, launch = null, onLaunchHandled = {}, zooms = true) }
                    waitFor("Continue")
                    waitFor("Common mistakes")
                    if (count > 0) waitFor("0 of $count done")
                    // The kind and the title share a line. The title is read from a file, and comes late.
                    if (count == 5) waitFor("Lesson: Write a cover letter", substring = true)
                    // The days studied, for the week, come late too.
                    if (count < 4) waitFor("Wednesday", substring = true)
                    waitForIdle()
                    assertEquals(0f, scrollRoom(), "$count steps, $width by $height")
                    assertEquals(count < 4, shows("Wednesday", substring = true), "$count steps, $width by $height shows the week")
                    assertEquals(count == 5, shows("1 more step"), "$count steps, $width by $height")
                }
            }
        }
    }

    /** One or two steps have the room for a long title in the narrowest window with three cards, and the week stays. More take a line each. */
    @Test
    fun aLongStepTakesTwoLinesWhereThereAreFew() {
        val steps = listOf(RoutineItem(RoutineKind.Conjugation, 10, of = VerbTense.ConditionnelPasse.name), RoutineItem(RoutineKind.LeOuLa), RoutineItem(RoutineKind.Mistakes))
        for (count in 1..3) withApp({ it.copy(firstDays = false, startLevel = Level.B2, routine = Routine(items = steps.take(count))) }) { app ->
            app.languages.setLanguage(AppLanguage.French)
            for ((width, height) in listOf(1030 to 760, 1280 to 760)) runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("Conjugaison\u00a0: Conditionnel", substring = true)
                // The days studied are read after the rest.
                if (count < 3) waitFor("mercredi", substring = true)
                waitForIdle()
                val drawn = mutableListOf<TextLayoutResult>()
                onAllNodes(hasText("Conjugaison\u00a0: Conditionnel", substring = true), useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(drawn) }
                val lines = drawn.single()
                if (count < 3) assertFalse(lines.hasVisualOverflow, "$count steps, $width by $height") else assertEquals(1, lines.lineCount)
            }
        }
    }

    /** The words that slip stand under Continue there, as many as the window has room for. */
    @Test
    fun theUsualWindowHoldsTheWordsThatSlipToo() {
        for (count in listOf(1, 2, 4)) withApp({ it.copy(firstDays = false, startLevel = Level.B2) }) { app ->
            app.container.readingPositions.save("trois-mousquetaires-simple", ReadingPosition(0, 1), beside = false)
            runBlocking {
                val study = app.container.study
                val settings = app.container.settings.current()
                val start = nowMillis() - 20 * 86_400_000L
                study.buildQueue(settings).filter { it.direction == Direction.Recognition }.map { it.entryId }.take(count).forEach { id ->
                    for ((i, rating) in listOf(Rating.Easy, Rating.Again, Rating.Easy, Rating.Again, Rating.Easy).withIndex()) {
                        study.grade(study.cards(id).first { it.direction == Direction.Recognition }, rating, settings, 1_000, start + i * 86_400_000L)
                    }
                    study.setFlag(id, Flag.Shaky, settings)
                }
            }
            for ((width, height) in listOf(1280 to 760, 1920 to 1020)) runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}, zooms = true) }
                waitFor("Continue")
                waitFor("Common mistakes")
                waitFor("Still slipping")
                waitForIdle()
                assertEquals(0f, scrollRoom(), "$count words, $width by $height")
            }
        }
    }

    /** A step that is done makes room for the next, and isn't among those said to be left. */
    @Test
    fun theStepsThatDoNotFitAreCountedWithoutThoseDone() = withApp({
        it.copy(firstDays = false, routine = Routine(items = listOf(RoutineKind.Mistakes, RoutineKind.Conjugation, RoutineKind.LeOuLa, RoutineKind.Situations, RoutineKind.LinkingWords).map { kind -> RoutineItem(kind, if (kind == RoutineKind.Mistakes) 1 else 10) }))
    }) { app ->
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("1 more step")
            app.container.activityProgress.recordMistakeDrill()
            waitFor("1 of 5 done")
            waitUntil(timeoutMillis = 30_000) { !shows("1 more step") }
        }
    }

    /** Where Next for you isn't there to name a lesson, a step for any lesson leads to all of them. */
    @Test
    fun withoutNextForYouAnyLessonOpensTheList() {
        for ((width, height) in listOf(412 to 851, 960 to 700)) withApp({
            it.copy(firstDays = false, startLevel = Level.B1, routine = Routine(items = listOf(RoutineItem(RoutineKind.Lessons, 1))))
        }) { app ->
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("0 of 1 done")
                waitFor("Practice and notes")
                click("Start")
                waitUntil(timeoutMillis = 30_000) { !shows("0 of 1 done") }
                waitForIdle()
                assertEquals(null, app.container.lastActivity.leftLesson(), "$width by $height")
            }
        }
    }

    /** The routine and Next for you never ask for two lessons: both lead to the same one. */
    @Test
    fun aLessonOfTheRoutineIsTheOneThatComesNext() = withApp({
        it.copy(firstDays = false, startLevel = Level.B1, routine = Routine(items = listOf(RoutineItem(RoutineKind.Reviews), RoutineItem(RoutineKind.Lessons, 1))))
    }) { app ->
        fun opened(button: String): String? {
            runDesktopComposeUiTest(width = 1280, height = 800) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("Start the lesson")
                waitFor("0 of 1 done")
                if (button == "Lessons") onAllNodes(hasText(button) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick) else click(button)
                waitUntil(timeoutMillis = 30_000) { app.container.lastActivity.leftLesson() != null }
            }
            return app.container.lastActivity.leftLesson()?.id.also { app.container.lastActivity.clear() }
        }
        val next = opened("Start the lesson")
        assertEquals(next, opened("Lessons"))
    }

    /** With only a lesson above them the tiles take the rest of an upright window, and in two columns on a computer they stop at a quarter of its height. */
    @Test
    fun theTilesFillAnUprightWindowAndStopSoonerInAWideOne() = withApp({ it.copy(firstDays = false) }) { app ->
        for ((width, height) in listOf(800 to 1280, 1280 to 720, 1440 to 900, 1920 to 1080)) {
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("Common mistakes")
                waitForIdle()
                val last = onAllNodes(hasText("Common mistakes") and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
                assertEquals(0f, scrollRoom(), "$width by $height")
                if (width < height) assertTrue(height - last.bottom in 0f..40f, "$width by $height leaves ${height - last.bottom} dp empty")
                else assertTrue(last.height in 98f..minOf(height / 4f, 220f), "$width by $height has tiles ${last.height} dp high")
            }
        }
    }

    /** A large window lists expressions under low tiles, whole and to the foot of the page. A smaller one has no room for them. */
    @Test
    fun expressionsFillALargeWindowUnderTheTiles() = withApp({ it.copy(firstDays = false, startLevel = Level.B2) }) { app ->
        for ((width, height) in listOf(1536 to 817, 1920 to 1080, 1280 to 720)) {
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("Common mistakes")
                if (height < 800) {
                    waitForIdle()
                    assertFalse(shows("Expressions at your level"))
                    return@runDesktopComposeUiTest
                }
                waitFor("Expressions at your level")
                waitForIdle()
                assertEquals(0f, scrollRoom(), "$width by $height")
                val tile = onAllNodes(hasText("Common mistakes") and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
                assertTrue(tile.height in 98f..160f, "$width by $height has tiles ${tile.height} dp high")
                val last = onAllNodes(hasClickAction()).fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }
                assertTrue(height - last in 0f..100f, "$width by $height leaves ${height - last} dp empty")
            }
        }
    }

    /** Whatever the window, everything on the page can be scrolled clear of the tabs. */
    @Test
    fun nothingStaysUnderTheTabs() = withApp({ it.copy(firstDays = false) }) { app ->
        for ((size, scale) in listOf((360 to 752) to 1f, (393 to 793) to 1f, (412 to 867) to 1.4f, (915 to 388) to 1f, (800 to 1232) to 1f)) {
            runBlocking { app.container.settings.update { it.copy(uiTextScale = scale) } }
            runDesktopComposeUiTest(width = size.first, height = size.second) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                waitFor("My notes")
                val page = onAllNodes(scrolls).onFirst()
                page.performSemanticsAction(SemanticsActions.ScrollBy) { val _ = it(0f, 5_000f) }
                waitForIdle()
                val last = onAllNodes(hasText("My notes") and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
                val tabs = onAllNodes(hasContentDescription("Browse")).fetchSemanticsNodes().map { it.boundsInRoot }.filter { it.top > size.second / 2 && size.first < 600 }
                assertTrue(last.height > 0 && last.bottom <= (tabs.minOfOrNull { it.top } ?: size.second.toFloat()), "$size at $scale: $last, $tabs")
            }
        }
    }

    private val scrolls = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    private fun DesktopComposeUiTest.scrollRoom(): Float =
        onAllNodes(scrolls).onFirst().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].maxValue()

    private fun tiles(app: DesktopApp): List<String> = runBlocking { app.container.settings.current().todayTiles }

    private fun DesktopComposeUiTest.place(tile: String): Offset =
        onAllNodes(hasText(tile) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot.center

    private fun DesktopComposeUiTest.handle(tile: String): Offset =
        onAllNodes(hasText(tile) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot.topRight + Offset(-20f, 20f)

    private fun DesktopComposeUiTest.action(tile: String, label: String) {
        val node = onAllNodes(hasText(tile) and hasClickAction()).onFirst().fetchSemanticsNode()
        val _ = node.config[SemanticsActions.CustomActions].first { it.label == label }.action()
        waitForIdle()
    }

    private fun named(text: String, substring: Boolean = false) = hasText(text, substring) or hasContentDescription(text, substring)

    private fun DesktopComposeUiTest.count(text: String) = onAllNodes(named(text)).fetchSemanticsNodes(atLeastOneRootRequired = false).size

    private fun DesktopComposeUiTest.shows(text: String, substring: Boolean = false) =
        onAllNodes(named(text, substring)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(vararg texts: String, substring: Boolean = false) = waitUntil(timeoutMillis = 60_000) { texts.any { shows(it, substring) } }

    private fun DesktopComposeUiTest.click(text: String) {
        val button = named(text) and hasClickAction()
        waitUntil(timeoutMillis = 60_000) { inFront(button).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        inFront(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    /** A beginner's next text is the one they know most of, the same on both pages, and each says how much that is. */
    @Test
    fun todayAndReadingSuggestTheTextABeginnerKnowsMostOf() = withDesktopApp({ pastSetup(it).copy(startLevel = Level.A1, firstDays = false) }, day = TEXT_DAY) { app ->
        val container = app.container
        val (title, known) = runBlocking {
            val texts = container.content.reading().texts.filter { it.level == Level.A1 }
            // One from further down the list, which wouldn't have its turn for weeks.
            val text = texts.last { it.kind == ReadingKind.Retold }
            val words = container.deck.finder.textUses().inEach(listOf(text.id)).getValue(text.id)
            for (word in words.take(words.size / 2)) container.study.mark(word, Flag.Mastered, container.settings.current())
            texts.filter { it != text }.take(3).forEach { container.activityProgress.markReading(it.id, true) }
            text.title to container.deck.finder.knownIn(Level.A1).getValue(text.id)
        }
        assertTrue(known.known >= 10, "$known")
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            // A phone of this height has no line to spare for it, so it stands beside the panel's name.
            waitFor("Next for you · You already know ${known.known} words in it")
            assertTrue(shows(title))
            assertEquals(0f, scrollRoom())
            click("Learn")
            click("Reading")
            waitFor("You already know ${known.known} words in it, so it comes next.")
            assertTrue(shows("Next at your level") && shows(title))
        }
    }

    /** The form of an everyday text has the word already, where a story's doesn't. */
    @Test
    fun nextForYouCallsATextATextOnce() = withApp({ it.copy(startLevel = Level.A2, firstDays = false) }) { app ->
        val everyday = runBlocking { app.container.content.reading().texts.first { it.form == ReadingForm.Everyday && it.culture == null && it.level == Level.A2 } }
        app.container.lastActivity.choose(LastActivity(ActivityKind.Reading, everyday.id), studyDay(app))
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor(everyday.title)
            assertTrue(shows("A2 everyday text", substring = true))
            assertFalse(shows("Text · A2", substring = true))
        }
    }

    /**
     * Makes Next for you suggest a text whose title fits on one line of a phone. From B2 on there is another
     * text each study day, and one in five of the titles takes two lines, which the smallest phones scroll for.
     */
    private fun suggestText(app: DesktopApp, day: Long = studyDay(app)) =
        app.container.lastActivity.choose(LastActivity(ActivityKind.Reading, "belle-bete-souper"), day)

    private fun studyDay(app: DesktopApp): Long =
        StudyDay(runBlocking { app.container.settings.current() }.dayStartHour).dayNumber(nowMillis())

    private fun withApp(change: (Settings) -> Settings, test: (DesktopApp) -> Unit) = withDesktopApp({ change(pastSetup(it)) }, test = test)
}
