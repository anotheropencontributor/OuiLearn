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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.ShareSpan
import app.ouilearn.data.StudyDay
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.platform.toPng
import app.ouilearn.ui.platform.weekStart
import app.ouilearn.ui.share.KeptWord
import app.ouilearn.ui.share.ShareColors
import app.ouilearn.ui.share.ShareContent
import app.ouilearn.ui.share.CourseShareViewModel
import app.ouilearn.ui.share.SharePicture
import app.ouilearn.ui.share.ShareViewModel
import app.ouilearn.ui.share.rememberSharePicture
import java.nio.ByteBuffer
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.isoDayNumber

/** Progress, its pages, and the picture to share, in the whole app. */
@OptIn(ExperimentalTestApi::class)
class ProgressTest {
    /** A learner of today: twenty words known, one still being learned, and a lesson done. */
    private fun learn(app: DesktopApp) = runBlocking {
        val d = app.container
        d.settings.update { it.copy(newPerDay = 30) }
        val settings = d.settings.current()
        val start = StudyDay(settings.dayStartHour).start(nowMillis())
        val new = d.study.buildQueue(settings).filter { it.direction == Direction.Recognition }.distinctBy { it.entryId }
        for ((i, card) in new.take(KNOWN + 1).withIndex()) d.study.grade(card, if (i < KNOWN) Rating.Easy else Rating.Again, settings, 1_000, start + 1_000L * i)
        d.lessonProgress.record(d.content.lessons().lessons.first().id, LessonScore(10, 10))
    }

    /** The daily goal reached on each of the [days] before today. */
    private fun meetTheGoal(app: DesktopApp, days: Int) = runBlocking {
        val d = app.container
        val today = StudyDay(d.settings.current().dayStartHour).dayNumber(nowMillis())
        for (ago in 1..days) d.activityProgress.recordGoalMet(today - ago)
    }

    @Test
    fun progressLeadsWithWordsKnownAndKeepsTheRestOneTapDown() = withApp { app ->
        learn(app)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Progress")
            waitFor("French words known")
            waitFor("$KNOWN")
            waitFor("+$KNOWN in 7 days")
            waitFor("1 being learned")
            // The bars say their numbers in words, the paler part included.
            assertTrue(shows("A1, $KNOWN of ", substring = true) && shows(", 1 being learned", substring = true))
            click("Calendar and reviews")
            waitFor("Study calendar")
            waitFor("Best goal streak")
            click("Back")
            click("Lessons and reading")
            waitFor("Stars and points")
        }
    }

    /** They were marked when they got their cards, which a new learner was never there for. */
    @Test
    fun smallWordsAreExplainedOnlyToWhoeverHasSomeMarked() = withApp { app ->
        val rule = "Small words such as"
        runDesktopComposeUiTest(width = 412, height = 1200) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Progress")
            click("What counts as known?")
            waitFor("It counts straight away", substring = true)
            assertFalse(shows(rule, substring = true))
            runBlocking { app.container.study.setFlag("mot-je", Flag.Mastered, app.container.settings.current()) }
            waitFor(rule, substring = true)
        }
    }

    /** The dot in the day says it to the eye alone, and a screen reader already hears it. */
    @Test
    fun aDayOfTheCalendarSaysThatItsGoalWasReached() = withApp { app ->
        learn(app)
        meetTheGoal(app, 2)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Progress")
            click("Calendar and reviews")
            waitFor("Goal reached", substring = true)
            val met = hasContentDescription("Goal reached", substring = true) and hasClickAction()
            waitUntil("the two days", 30_000) { onAllNodes(met).fetchSemanticsNodes().size == 2 }
            onAllNodes(met).onFirst().performClick()
            waitFor("· Goal reached", substring = true)
            onAllNodes(hasContentDescription("0 reviews", substring = true) and hasClickAction() and !met).onFirst().performClick()
            waitUntil("no goal on that day", 30_000) { !shows("· Goal reached", substring = true) }
        }
    }

    @Test
    fun theWordsAProgressCountsAreOneTapAway() = withApp { app ->
        learn(app)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Progress")
            click("French words known")
            // The list's own count of all it shows.
            waitFor("Known")
            waitFor("All $KNOWN")
            click("Back")
            waitFor("Your routine")
            click("A1, $KNOWN of ", substring = true)
            // Of the level, what is known and what is being learned.
            waitFor("All ${KNOWN + 1}")
            click("Back")
            waitFor("Your routine")
        }
    }

    @Test
    fun aRoutineOfFlashcardsShowsTheStreakOfTheGoalAndTakesAnotherStep() = withApp { app ->
        learn(app)
        meetTheGoal(app, days = 3)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Progress")
            waitFor("Your routine")
            waitFor("3 days in a row")
            // The words known come first, the routine second, and the week isn't there twice.
            assertTrue(top("French words known") < top("Your routine"))
            assertTrue(top("Your routine") < top("Calendar and reviews"))
            assertTrue(!shows("This week"))
            // The goal's streak stands on the card, so the row under it doesn't say it again.
            assertTrue(!shows("goal reached", substring = true))
            click("Calendar and reviews")
            // The same number there, for the streak and the best one.
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("3")).fetchSemanticsNodes().size >= 2 }
            click("Back")
            click("Add a step")
            click("Any lessons")
            click("Save")
            waitUntil(timeoutMillis = 30_000) { !shows("Add a step") }
            assertEquals(listOf(RoutineKind.Reviews, RoutineKind.Lessons), runBlocking { app.container.settings.current() }.routine.items.map { it.kind })
            // Now the two streaks differ, and each has its own place.
            waitFor("goal reached 3 days in a row", substring = true)
            assertTrue(!shows("3 days in a row"))
            click("Edit routine")
            waitFor("Show my routine")
        }
    }

    @Test
    fun restDaysDoNotShortenTheStreakOfARoutineOfFlashcards() = withApp { app ->
        learn(app)
        val d = app.container
        runBlocking {
            val today = StudyDay(d.settings.current().dayStartHour).dayNumber(nowMillis())
            // Every second day for a week, today among them, and none of the days between.
            val done = (2..6 step 2).map { today - it }
            val saved = d.activityProgress.export()
            d.activityProgress.replace(saved.copy(goalDays = done, routineDays = done, restDays = done.map { it + 1 }, restDaysThrough = today - 1))
            d.activityProgress.load()
            val days = (listOf(today) + done).map { Routine.isoDayOf(it) }.toSet()
            d.settings.update { it.copy(routine = Routine(days = days), dailyGoal = 200) }
        }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Progress")
            waitFor("3 days in a row")
            waitFor("Add a step")
            // The same routine on every day from now on: what was a rest day stays one.
            runBlocking { d.settings.update { it.copy(routine = Routine()) } }
            waitForIdle()
            waitFor("3 days in a row")
        }
    }

    @Test
    fun aRoutineWithoutStepsKeepsItsStreak() = withApp { app ->
        learn(app)
        val d = app.container
        runBlocking {
            val today = StudyDay(d.settings.current().dayStartHour).dayNumber(nowMillis())
            // The app looks at the days gone by as it starts, and would write over these.
            withTimeout(30_000) { while (d.activityProgress.export().restDaysThrough != today - 1) delay(10) }
            // Done until four days ago, when its last step was taken out.
            d.activityProgress.replace(d.activityProgress.export().copy(goalDays = emptyList(), routineDays = (4..6).map { today - it }, restDays = (1..3).map { today - it }, restDaysThrough = today - 1))
            d.activityProgress.load()
            d.settings.update { it.copy(routine = Routine(items = emptyList()), dailyGoal = 200) }
        }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Progress")
            waitFor("3 days in a row")
            waitFor("No steps yet")
            assertTrue(!shows("Rest day.", substring = true))
            runBlocking { d.settings.update { it.copy(routine = Routine(items = listOf(RoutineItem(RoutineKind.Mistakes)))) } }
            waitFor("Common mistakes")
            waitFor("3 days in a row")
        }
    }

    @Test
    fun onlyDaysSinceTheFirstReviewCanBeMissed() = withApp { app ->
        learn(app)
        val d = app.container
        var firstDay = 1
        fun missed(expected: Int) = runDesktopComposeUiTest(width = 360, height = 1600) {
            setContent {
                firstDay = weekStart().isoDayNumber
                Screens(app, launch = null, onLaunchHandled = {})
            }
            click("Progress")
            waitFor("Your routine")
            waitUntil(timeoutMillis = 30_000) { descriptions().any { it.endsWith(", today, Studied") } }
            waitUntil("$expected days not done", 30_000) { descriptions().count { it.endsWith(", not done") } == expected }
        }
        missed(0)
        val before = runBlocking {
            val s = d.settings.current()
            val now = nowMillis()
            val card = d.study.buildQueue(s).first()
            d.study.grade(card, Rating.Good, s, 1_000, now - 8 * 24 * 3_600_000L)
            val today = Routine.isoDayOf(StudyDay(s.dayStartHour).dayNumber(now))
            (today - firstDay + 7) % 7
        }
        missed(before)
    }

    @Test
    fun aRoutineThatIsOffLeavesTheWeekAndAWayBack() = withApp { app ->
        learn(app)
        meetTheGoal(app, days = 2)
        runBlocking { app.container.settings.update { it.copy(routine = it.routine.copy(enabled = false)) } }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Progress")
            waitFor("This week")
            assertTrue(!shows("Your routine"))
            click("Set up a routine")
            waitFor("Show my routine")
        }
    }

    @Test
    fun theRoutineIsWholeOnASmallPhoneInFrenchAndLeadsTheSecondColumn() = withApp { app ->
        learn(app)
        runBlocking {
            app.container.settings.update {
                val items = listOf(RoutineItem(RoutineKind.Reviews, it.dailyGoal), RoutineItem(RoutineKind.Conjugation, 10, "PasseCompose"), RoutineItem(RoutineKind.Lessons, 1))
                it.copy(routine = Routine(items = items, name = "Mes soirs"))
            }
        }
        for (language in listOf(AppLanguage.French, AppLanguage.QuebecFrench)) {
            app.languages.setLanguage(language)
            runDesktopComposeUiTest(width = 360, height = 800) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                click("Progrès")
                waitFor("Mes soirs")
                val lessons = hasText("Leçons") and hasText("sur 1", substring = true) and hasClickAction()
                waitUntil(timeoutMillis = 30_000) { onAllNodes(lessons).fetchSemanticsNodes().isNotEmpty() }
                val last = onAllNodes(lessons).onFirst().fetchSemanticsNode().boundsInRoot
                assertTrue(last.height >= 48f, last.toString())
                assertTrue(last.bottom < top("Aujourd’hui"), "$language: $last")
            }
        }
        app.languages.setLanguage(AppLanguage.English)
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Progress")
            waitFor("Mes soirs")
            val known = onNodeWithText("French words known").fetchSemanticsNode().boundsInRoot
            val routine = onNodeWithText("Mes soirs").fetchSemanticsNode().boundsInRoot
            assertTrue(routine.left > known.right)
            assertTrue(routine.top < known.bottom)
            // The step and the panel with each level's lessons, which only a wide window has.
            onAllNodes(hasText("Lessons") and hasClickAction()).assertCountEquals(2).onLast().performSemanticsAction(SemanticsActions.OnClick)
            waitFor("Next lesson")
        }
    }

    @Test
    fun theRoutineIsInTheFirstListOfSettings() = withApp { app ->
        for (width in listOf(412, 1280)) runDesktopComposeUiTest(width = width, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            waitFor("Show my routine")
        }
    }

    /** The first cards have been answered, and none is known yet. */
    @Test
    fun thereIsNoPictureOfReviewsAlone() = withApp { app ->
        runBlocking {
            val settings = app.container.settings.current()
            app.container.study.grade(app.container.study.buildQueue(settings).first(), Rating.Good, settings, 1_000)
        }
        runDesktopComposeUiTest(width = 1280, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Progress")
            click("Share my progress")
            waitFor("Nothing to share yet")
            assertTrue(!shows("Save the picture") && !shows("The same in words"))
        }
    }

    /** A week of first cards, long ago, has nothing for a picture. The words marked **I know it** are in So far all the same. */
    @Test
    fun aBareWeekLeavesTheWayToTheRest() = withApp { app ->
        runBlocking {
            val d = app.container
            val settings = d.settings.current()
            val card = d.study.buildQueue(settings).first()
            d.study.grade(card, Rating.Good, settings, 1_000, nowMillis() - 30 * 86_400_000L)
            d.study.setFlagAll(d.deck.allEntries().map { it.id }.filter { it != card.entryId }.take(30), Flag.Mastered, settings)
        }
        runDesktopComposeUiTest(width = 1280, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Progress")
            click("Share my progress")
            waitFor("So far")
            assertTrue(!shows("Nothing to share yet"))
            click("So far")
            waitFor("The same in words")
        }
    }

    @Test
    fun thePictureSaysWhatTheLearnerDidAndNothingElse() = withApp { app ->
        learn(app)
        runDesktopComposeUiTest(width = 1280, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Progress")
            click("Share my progress")
            waitFor("The same in words")
            // A first week has none before it, so the page opens on this one.
            val words = picture()
            assertTrue(words.startsWith("My week in French, "), words)
            assertTrue("$KNOWN new words, with " in words, words)
            assertTrue("Lesson: " in words, words)
            for (never in listOf("streak", "goal", "%", "A1", "level", "star", "minute", "review")) assertTrue(never !in words, words)
            // The sidebar's Progress leads back from its pages.
            click("Progress")
            waitFor("What counts as known?")
            click("Share my progress")
            waitFor("The same in words")
            // Each word on it is a button, and each part can go.
            val shown = descriptions().filter { it.startsWith("Change “") }
            assertEquals(5, shown.size)
            click("Lesson")
            waitUntil(timeoutMillis = 30_000) { "Lesson" !in picture() }
            click("A word to keep")
            waitUntil(timeoutMillis = 30_000) { "A word to keep: " in picture() }
            // The note takes the place of the fifth card.
            assertEquals(5, descriptions().count { it.startsWith("Change “") })
            click(shown.first())
            waitFor("Choose another word")
        }
    }

    private val course = """
        OuiLearn-routine:2:
        course | French 102
        week 1 | | Daily life
        every day | flashcards
        from Tue | lesson | a2-routine | Describe your day
        week 2 | | A week off
        week 3 | | Food
        Tue Thu | topic | food | 10
        from Tue | lesson | a2-routine | Describe your day
        from Tue | lesson | a1-introduce | Introduce yourself
        week 4 | | The exam
        from Tue | lesson | a2-phone | Make a phone call
        :end
    """.trimIndent()

    /** The routine in weeks above is kept, and its week [inUse] is in use. */
    private fun keepCourse(app: DesktopApp, inUse: Int?): String = runBlocking {
        val d = app.container
        val read = checkNotNull(d.courses.arriving(course)).read
        assertEquals(emptyList(), read.errors)
        val kept = d.courses.keep(checkNotNull(read.course))
        if (inUse != null) d.settings.update { it.copy(routine = kept.course.week(inUse)!!.toUse(kept.course.name, kept.id)) }
        kept.id
    }

    private fun finish(app: DesktopApp, vararg lessons: String) = lessons.forEach { app.container.lessonProgress.record(it, LessonScore(10, 10)) }

    @Test
    fun thePictureOfARoutineSaysWhatIsDoneOfItAlone() = withApp { app ->
        keepCourse(app, inUse = 3)
        finish(app, "a2-routine", "a1-cafe")
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            click("French 102")
            waitFor("1 of 3 lessons")
            click("Share my progress")
            waitFor("The same in words")
            // Empty while the picture is being drawn.
            fun words() = descriptions().singleOrNull { it.startsWith("French 102, ") }.orEmpty()
            assertTrue(words().startsWith("French 102, week 3 of 4. 1 of 3 lessons. "), words())
            for (never in listOf("streak", "goal", "%", "A2", "level", "star", "minute", "review", "day in a row")) assertTrue(never !in words(), words())
            click("Out of how many")
            waitUntil(timeoutMillis = 30_000) { "1 lesson done. " in words() }
            click("Week")
            // One lesson names itself, with nothing about the one that is left.
            waitUntil(timeoutMillis = 30_000) { words().startsWith("French 102, week 3: Food. Lesson: Describe your day. ") }
            assertTrue(!shows("Out of how many"))
            click("Earlier")
            waitUntil(timeoutMillis = 30_000) { "week 1: Daily life" in words() }
            click("Back")
            click("Week 1: Daily life")
            click("Share my progress in week 1")
            waitUntil(timeoutMillis = 30_000) { "week 1: Daily life" in words() }
        }
    }

    @Test
    fun aRoutineNobodyUsesOrHasBegunOffersNoPicture() = withApp { app ->
        keepCourse(app, inUse = null)
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Settings")
            click("Routine")
            click("Change")
            click("French 102")
            waitFor("Week 4: The exam")
            waitForIdle()
            assertTrue(!shows("Share my progress"))
        }
    }

    @Test
    fun theWeeksOfAPictureAreThoseWithSomethingDone() = withApp { app ->
        fun pictures(id: String, start: Int? = null) = runBlocking {
            withTimeout(30_000) { CourseShareViewModel(id, start, app.container).let { vm -> vm to vm.state.first { it.pictures != null } } }
        }
        val id = keepCourse(app, inUse = 3)
        assertEquals(emptyList(), pictures(id).second.pictures)
        // Someone who works ahead can share the week they did.
        finish(app, "a2-phone")
        val (vm, ahead) = pictures(id)
        assertEquals(listOf(null, 4), ahead.pictures!!.map { it.week?.number })
        assertEquals(null, ahead.shown!!.week)
        vm.showWeeks(true)
        assertEquals(4, vm.state.value.shown!!.week!!.number)
        vm.step(1)
        vm.step(-1)
        assertEquals(4, vm.state.value.shown!!.week!!.number)
        // With nothing done in the week in use, the one before it comes first.
        runBlocking {
            val exam = app.container.courses.get(id)!!.week(4)!!.toUse("French 102", id)
            app.container.settings.update { it.copy(routine = exam) }
        }
        app.container.lessonProgress.mark("a2-phone", false)
        finish(app, "a2-routine")
        val (late, _) = pictures(id)
        late.showWeeks(true)
        assertEquals(3, late.state.value.shown!!.week!!.number)
        assertEquals(1, pictures(id, start = 1).second.shown!!.week!!.number)
        // Once the teacher has taken the last week out, whoever is still in it isn't in "week 4 of 3".
        runBlocking { app.container.courses.get(id)!!.let { app.container.courses.replace(id, it.copy(weeks = it.weeks.dropLast(1))) } }
        assertEquals(4 to null, runBlocking { app.container.settings.current().routine.week } to pictures(id).second.shown!!.now)
    }

    @Test
    fun aStepPastTheEndDoesNothingAndAWordIsOnThePictureOnce() = withApp { app ->
        learn(app)
        val d = app.container
        val vm = ShareViewModel(d.share, d.stats, d.deck, d.content, d.settings, d.files)
        runBlocking {
            val first = withTimeout(30_000) { vm.state.first { it.content != null } }
            vm.step(-1)
            vm.step(1)
            assertEquals(first, vm.state.value)

            val shown = checkNotNull(first.content).shown
            val keep = checkNotNull(first.content?.keep)
            assertTrue(keep !in shown)
            fun now() = checkNotNull(vm.state.value.content)
            vm.choose(0, shown[1])
            assertEquals(listOf(shown[1], shown[0]) + shown.drop(2), now().shown)
            vm.choose(0, keep)
            assertEquals(listOf(keep, shown[0]) + shown.drop(2), now().shown)
            assertEquals(shown[1], now().keep)
            vm.choose(null, keep)
            assertEquals(listOf(shown[1], shown[0]) + shown.drop(2), now().shown)
            assertEquals(keep, now().keep)
        }
    }

    @Test
    fun aQuietWeekThatIsOverHasItsWordsWithoutTodaysCount() = withApp { app ->
        val d = app.container
        val vm = runBlocking {
            d.settings.update { it.copy(newPerDay = 30) }
            val s = d.settings.current()
            val week = 7 * 24 * 3_600_000L
            val now = StudyDay(s.dayStartHour).start(nowMillis()) + 1_000L
            val new = d.study.buildQueue(s).filter { it.direction == Direction.Recognition }.distinctBy { it.entryId }.take(KNOWN)
            for ((i, card) in new.withIndex()) d.study.grade(card, Rating.Easy, s, 1_000, now - 3 * week + 1_000L * i)
            for ((i, card) in new.withIndex()) {
                val known = d.study.cards(card.entryId).single { it.direction == Direction.Recognition }
                d.study.grade(known, Rating.Good, s, 1_000, now - week + 1_000L * i)
            }
            d.lessonProgress.record(d.content.lessons().lessons.first().id, LessonScore(10, 10))
            ShareViewModel(d.share, d.stats, d.deck, d.content, d.settings, d.files)
        }
        fun read() = runBlocking { checkNotNull(withTimeout(30_000) { vm.state.first { it.content != null } }.content) }
        // The page opens on the last week that is over.
        val over = read()
        assertTrue(over.keeping)
        assertEquals(5, over.shown.size)
        assertEquals(null, over.figure)
        vm.step(1)
        val underWay = read()
        assertTrue(underWay.keeping)
        assertEquals(KNOWN, underWay.figure)
        vm.step(-1)
        vm.step(-1)
        val first = read()
        assertTrue(!first.keeping)
        assertEquals(KNOWN, first.figure)
        vm.show(ShareSpan.SoFar)
        assertEquals(KNOWN, read().figure)
    }

    @Test
    fun theFileHoldsThePictureAndNothingAboutTheLearner() = runDesktopComposeUiTest {
        lateinit var picture: SharePicture
        val content = ShareContent("My week in French", "14 to 20 December", listOf("le voisin", "une forêt", "ranger"), "12", "new words", keep = KeptWord("A word to keep", "la clé", "key"))
        setContent { picture = rememberSharePicture(content, ShareColors(Color(0xFF33579B))) }
        val png = runOnIdle { picture.render().toPng() }
        val image = ImageIO.read(png.inputStream())
        assertEquals(1080 to 1350, image.width to image.height)
        // A PNG is a list of blocks: a length, a name, and the bytes. Text, dates, and places have names of their own.
        val blocks = buildList {
            var at = 8
            while (at < png.size) {
                add(png.decodeToString(at + 4, at + 8))
                at += 12 + ByteBuffer.wrap(png, at, 4).int
            }
        }
        assertEquals(emptySet(), blocks.toSet() - setOf("IHDR", "sRGB", "sBIT", "IDAT", "IEND"))
    }

    private fun DesktopComposeUiTest.descriptions(): List<String> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)).fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }

    private fun DesktopComposeUiTest.picture(): String = descriptions().single { it.startsWith("My ") }

    private fun DesktopComposeUiTest.waitFor(text: String, substring: Boolean = false) = waitUntil("“$text” shows", 30_000) { shows(text, substring) }

    private fun DesktopComposeUiTest.shows(text: String, substring: Boolean = false): Boolean =
        onAllNodes(hasText(text, substring) or hasContentDescription(text, substring)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.top(text: String): Float =
        onAllNodes(hasText(text) or hasContentDescription(text)).onFirst().fetchSemanticsNode().boundsInRoot.top

    private fun DesktopComposeUiTest.click(name: String, substring: Boolean = false) {
        val button = (hasContentDescription(name, substring) or hasText(name, substring)) and hasClickAction()
        waitUntil("“$name” can be clicked", 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) = withDesktopApp(english = EnglishChoice.UK, test = test)

    private companion object {
        const val KNOWN = 20
    }
}
