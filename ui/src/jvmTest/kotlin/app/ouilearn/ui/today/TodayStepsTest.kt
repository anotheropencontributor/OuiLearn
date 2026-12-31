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

package app.ouilearn.ui.today

import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.GrammarPointFile
import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.reading.CultureGroup
import app.ouilearn.core.reading.KnownWords
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingParagraph
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.routine.ItemStatus
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.today.TodayTile
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.ActivityTotals
import app.ouilearn.data.BackFromBreak
import app.ouilearn.data.CardPace
import app.ouilearn.data.ConjugationChoices
import app.ouilearn.data.FormDraft
import app.ouilearn.data.FormKind
import app.ouilearn.data.LastActivity
import app.ouilearn.data.NextLevel
import app.ouilearn.data.Offer
import app.ouilearn.data.Offered
import app.ouilearn.data.ReadingPosition
import app.ouilearn.data.Settings
import app.ouilearn.data.Spread
import app.ouilearn.data.Streak
import app.ouilearn.data.StudiedDay
import app.ouilearn.data.StudyDay
import app.ouilearn.data.TodayProgress
import app.ouilearn.ui.StudyRoute
import app.ouilearn.ui.lessons.LessonsUi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What Today suggests in each state, and what its study panel says. */
class TodayStepsTest {
    private fun lesson(id: String, practice: Practice = Practice()) = Lesson(id = id, level = Level.A1, title = id, goal = id, tip = id, practice = practice)

    private fun text(id: String) = ReadingText(
        id = id, level = Level.A1, kind = ReadingKind.Written, title = id, titleEn = id, author = "", work = "", year = 2026,
        paragraphs = List(4) { ReadingParagraph("Une phrase.", "A sentence.") },
    )

    private val lessons = listOf(lesson("hello"), lesson("past", Practice(tenses = listOf(VerbTense.PasseCompose.name))), lesson("food"))
    private val texts = listOf("tale", "note", "letter").map(::text)

    private fun ui(
        day: Long = LESSON_DAY,
        done: Set<String> = emptySet(),
        read: Set<String> = emptySet(),
        unfinished: List<String> = emptyList(),
        leftLesson: String? = null,
        textIsLater: Boolean = false,
        chosen: LastActivity? = null,
        offer: Offer? = null,
        draft: FormDraft? = null,
        routine: Routine = Routine(),
        own: List<ReadingText> = emptyList(),
        // Texts read a while ago, so that the learner is past their first lessons.
        earlier: Set<String> = setOf("first", "second", "third"),
        known: Map<String, KnownWords> = emptyMap(),
    ) = StepsUi(
        lessons = LessonsUi(lessons, emptyMap(), Settings(startLevel = Level.A1, routine = routine), GrammarPoints(GrammarPointFile(1, emptyList(), emptyList())), emptyMap(), emptyMap(), done.associateWith { true }),
        finished = done.associateWith { 1L },
        texts = texts,
        ownTexts = own,
        totals = ActivityTotals(readingsDone = read + earlier),
        positions = unfinished.associateWith { ReadingPosition(0, 2) },
        unfinished = unfinished,
        leftLesson = leftLesson,
        textIsLater = textIsLater,
        chosen = chosen,
        offer = offer,
        draft = draft,
        day = day,
        known = known,
    )

    private fun left(kind: RoutineKind, target: Int = 1, of: String? = null) = ItemStatus(RoutineItem(kind, target, of = of), 0)

    @Test
    fun theFirstStepLeftOfTheRoutineComesNext() {
        fun next(vararg steps: ItemStatus, ui: StepsUi = ui(), back: BackFromBreak? = null) = todaySteps(ui, wide = true, back, DayPlan(left = steps.toList())).next
        assertEquals("food", assertIs<Step.ToLesson>(next(left(RoutineKind.NamedLesson, of = "food"), left(RoutineKind.LeOuLa, 10))).lesson.id)
        assertEquals("note", assertIs<Step.ToText>(next(left(RoutineKind.NamedText, of = "note"))).text.id)
        assertEquals(Step.ToDrill(Drill(RoutineKind.Conjugation, setOf(VerbTense.Present)), 10), next(left(RoutineKind.Conjugation, 10, VerbTense.Present.name)))
        for (kind in listOf(RoutineKind.LeOuLa, RoutineKind.Expressions, RoutineKind.Constructions, RoutineKind.LinkingWords, RoutineKind.Mistakes, RoutineKind.Situations)) {
            val step = assertNotNull(next(left(kind, 5)))
            assertTrue(step.route != null && step.activity != null, "$kind")
        }
        val topics = ui().copy(topics = listOf(Topic("food", "Food", summary = "", entries = emptyList())))
        assertEquals(StudyRoute("food"), next(left(RoutineKind.Topic, 10, "food"), ui = topics)?.route)
        // One no longer in the app gives its turn to the next.
        assertIs<Step.ToDrill>(next(left(RoutineKind.NamedLesson, of = "gone"), left(RoutineKind.Topic, 10, "gone"), left(RoutineKind.LeOuLa, 10)))
        assertTrue(assertIs<Step.ToLesson>(next(left(RoutineKind.Lessons), ui = ui(day = TEXT_DAY, leftLesson = "past"))).unfinished, "a lesson left halfway is the one to do")
        // What the learner picks instead and what the app asks still go first.
        assertEquals("food", assertIs<Step.ToLesson>(next(left(RoutineKind.LeOuLa, 10), ui = ui(chosen = LastActivity(ActivityKind.Lesson, "food")))).lesson.id)
        assertIs<Step.Offered>(next(left(RoutineKind.LeOuLa, 10), ui = ui(offer = Offer.HigherLevel(NextLevel(Level.A1, Level.A2, 90)))))
    }

    @Test
    fun aStepForCultureOpensATextAboutIt() {
        val culture = listOf("snow", "bread").map { text(it).copy(culture = CultureGroup.Life) }
        val plan = DayPlan(left = listOf(left(RoutineKind.Culture)))
        fun next(ui: StepsUi) = todaySteps(ui.copy(texts = texts + culture), wide = true, plan = plan)
        val first = next(ui())
        assertEquals("snow", assertIs<Step.ToText>(first.next).text.id)
        assertEquals(first.next, first.fitting[RoutineKind.Culture])
        assertEquals("bread", assertIs<Step.ToText>(next(ui(read = setOf("snow"))).next).text.id)
        assertEquals("bread", assertIs<Step.ToText>(next(ui(unfinished = listOf("tale", "bread"))).next).text.id)
        // Once all are read they come round again, a new one each day.
        val again = (0L..1L).map { assertIs<Step.ToText>(next(ui(day = it, read = setOf("snow", "bread"))).next).text.id }
        assertEquals(setOf("snow", "bread"), again.toSet())
        // After one of them, the day has had its text.
        assertIs<Step.ToLesson>(todaySteps(ui(day = TEXT_DAY), wide = true, plan = DayPlan(done = setOf(RoutineKind.Culture))).next)
    }

    /** Study has the cards beside it, so they are never what comes next. */
    @Test
    fun theFlashcardsOfTheRoutineAreNeverNext() {
        val cards = listOf(left(RoutineKind.Reviews, 25), left(RoutineKind.NewWords, 10))
        for (day in LESSON_DAY..TEXT_DAY) assertEquals(todaySteps(ui(day = day), wide = true), todaySteps(ui(day = day), wide = true, plan = DayPlan(left = cards)))
        assertIs<Step.ToDrill>(todaySteps(ui(), wide = true, plan = DayPlan(left = cards + left(RoutineKind.LeOuLa, 10))).next)
    }

    @Test
    fun anyLessonOfTheRoutineIsTheOneThatComesNext() {
        val any = DayPlan(left = listOf(left(RoutineKind.LeOuLa, 10), left(RoutineKind.Lessons), left(RoutineKind.Readings)))
        val first = todaySteps(ui(), wide = true, plan = any)
        assertEquals(setOf(RoutineKind.Lessons, RoutineKind.Readings, RoutineKind.LeOuLa), first.fitting.keys)
        assertEquals(first.next, first.fitting[RoutineKind.LeOuLa])
        val later = todaySteps(ui(), wide = true, plan = DayPlan(left = any.left.drop(1)))
        assertEquals(first.fitting[RoutineKind.Lessons], later.next)
        val picked = todaySteps(ui(chosen = LastActivity(ActivityKind.Lesson, "food")), wide = true, plan = any)
        assertEquals(picked.next, picked.fitting[RoutineKind.Lessons])
    }

    /** A phone with room left has a row under its tiles, and it never names what the page has already. */
    @Test
    fun theRowUnderTheTilesHasSomethingNew() {
        fun row(ui: StepsUi = ui(), tiles: List<TodayTile> = emptyList(), asks: Set<RoutineKind> = emptySet(), alone: Boolean = true, text: ReadingText? = null) =
            todaySteps(ui, wide = false).let { it.toFill(it.next.takeUnless { alone }, tiles, asks, text) }
        assertEquals("hello", assertIs<Step.ToLesson>(row()).lesson.id)
        assertIs<Step.ToText>(row(alone = false), "a lesson is next already")
        assertIs<Step.ToLesson>(row(ui(day = TEXT_DAY), alone = false), "a text is next already")
        for (kind in listOf(RoutineKind.Lessons, RoutineKind.NamedLesson)) assertIs<Step.ToText>(row(asks = setOf(kind)))
        assertEquals("hello", assertIs<Step.ToLesson>(row(asks = setOf(RoutineKind.NamedText))).lesson.id)

        val both = setOf(RoutineKind.Lessons, RoutineKind.Readings)
        assertEquals(RoutineKind.LeOuLa, assertIs<Step.ToDrill>(row(asks = both)).drill.kind)
        assertEquals(RoutineKind.Conjugation, assertIs<Step.ToDrill>(row(asks = both, tiles = listOf(TodayTile.Gender))).drill.kind)
        assertEquals(RoutineKind.Conjugation, assertIs<Step.ToDrill>(row(asks = both + RoutineKind.LeOuLa)).drill.kind)
        assertNull(row(asks = both, tiles = TodayTile.entries))
        assertIs<Step.ToDrill>(row(asks = setOf(RoutineKind.Lessons), tiles = listOf(TodayTile.ShortText)), "one text is enough")
        assertIs<Step.ToDrill>(row(ui(earlier = emptySet()), alone = false), "a beginner has no text yet")

        // What was left halfway comes first, unless a tile opens it.
        val halfway = ui(unfinished = listOf("note"))
        assertEquals("note", assertIs<Step.ToText>(row(halfway, tiles = listOf(TodayTile.ShortText))).text.id)
        assertIs<Step.ToLesson>(row(halfway, tiles = listOf(TodayTile.ShortText), text = texts[1]))
        assertTrue(assertIs<Step.ToLesson>(row(ui(leftLesson = "food"))).unfinished)
    }

    @Test
    fun theRoutinesStepCanBePickedAgain() {
        val plan = DayPlan(left = listOf(left(RoutineKind.LeOuLa, 10)))
        assertFalse(todaySteps(ui(), wide = true, plan = plan).others.any { it is Step.ToDrill && it.drill.kind == RoutineKind.LeOuLa })
        val picked = todaySteps(ui(chosen = LastActivity(ActivityKind.Lesson, "food")), wide = true, plan = plan)
        val back = picked.others.first()
        assertEquals(Step.ToDrill(Drill(RoutineKind.LeOuLa), 10), back)
        assertEquals(back, todaySteps(ui(chosen = back.activity), wide = true, plan = plan).next, "with how much is left")
    }

    @Test
    fun aDayWhoseLessonIsDoneDoesNotSuggestAnother() {
        for (kind in listOf(RoutineKind.Lessons, RoutineKind.NamedLesson)) for (day in LESSON_DAY..TEXT_DAY) for (wide in listOf(true, false)) {
            val steps = todaySteps(ui(day = day), wide, plan = DayPlan(done = setOf(kind)))
            assertIs<Step.ToText>(steps.next)
            assertTrue(steps.others.any { it is Step.ToLesson }, "it can still be picked")
        }
        assertIs<Step.ToLesson>(todaySteps(ui(day = TEXT_DAY), wide = true, plan = DayPlan(done = setOf(RoutineKind.Readings))).next)
        assertIs<Step.ToDrill>(todaySteps(ui(), wide = true, plan = DayPlan(done = setOf(RoutineKind.Readings, RoutineKind.NamedLesson))).next)
    }

    @Test
    fun aDrillTheRoutineHadTodayIsNotSuggestedAgain() {
        val lessonAndText = setOf(RoutineKind.Lessons, RoutineKind.Readings)
        val drills = setOf(RoutineKind.LeOuLa, RoutineKind.Conjugation, RoutineKind.Expressions, RoutineKind.Constructions, RoutineKind.LinkingWords)
        for (wide in listOf(true, false)) {
            fun steps(done: Set<RoutineKind>, ui: StepsUi = ui()) = todaySteps(ui, wide, plan = DayPlan(done = done))
            // The lesson that was finished teaches a tense, so its own drill is the first choice.
            val finished = ui(done = setOf("past"))
            assertEquals(RoutineKind.Conjugation, assertIs<Step.ToDrill>(steps(lessonAndText, finished).next).drill.kind)
            assertEquals(RoutineKind.LeOuLa, assertIs<Step.ToDrill>(steps(lessonAndText + RoutineKind.Conjugation, finished).next).drill.kind)
            for (last in drills) assertEquals(last, assertIs<Step.ToDrill>(steps(lessonAndText + drills - last).next).drill.kind)
            val others = steps(setOf(RoutineKind.Conjugation), finished).others
            assertEquals(RoutineKind.LeOuLa, others.filterIsInstance<Step.ToDrill>().single().drill.kind, "nor under Something else")

            val all = lessonAndText + drills
            assertIs<Step.ToText>(steps(all).next)
            assertTrue(steps(all).others.any { it is Step.ToLesson })
            assertIs<Step.ToLesson>(steps(all, ui().copy(texts = emptyList())).next)
            assertNotNull(steps(all, ui(done = lessons.mapTo(HashSet()) { it.id }).copy(texts = emptyList())).next, "never empty")
        }
    }

    @Test
    fun aTextLeftHalfwayIsQuotedFromThere() {
        val text = text("tale").copy(paragraphs = List(6) { ReadingParagraph("Phrase $it.", "", page = "Page $it".takeIf { _ -> it == 3 }) })
        assertEquals("Phrase 0.\nPhrase 1.\nPhrase 2.\nPhrase 3.\nPhrase 4.\nPhrase 5.", quoteFrom(text, lines = 5))
        assertEquals("Phrase 4.\nPhrase 5.", quoteFrom(text, lines = 5, at = ReadingPosition(1, 1)))
        assertEquals("Phrase 4.", quoteFrom(text, lines = 2, at = ReadingPosition(1, 1)))
        assertEquals("Phrase 3.\nPhrase 4.\nPhrase 5.", quoteFrom(text, lines = 5, at = ReadingPosition(1, 9)), "a paragraph the text no longer has")
    }

    @Test
    fun aBeginnersTextIsTheOneTheyKnowMostOf() {
        val known = mapOf("tale" to KnownWords(20, 60), "note" to KnownWords(30, 50), "letter" to KnownWords(25, 50))
        // The same one until it is read, on Today as in Reading, with the next best under Something else.
        for (day in listOf(TEXT_DAY, TEXT_DAY + 3, TEXT_DAY + 6)) {
            val steps = todaySteps(ui(day = day, known = known), wide = false)
            val next = assertIs<Step.ToText>(steps.next)
            assertEquals("note" to known["note"], next.text.id to next.known)
            assertEquals("letter", steps.others.filterIsInstance<Step.ToText>().single().text.id)
        }
        val ui = ui(day = LESSON_DAY, known = known)
        assertEquals("note", shortText(texts, ui, todaySteps(ui, wide = true).next)?.id)
        assertEquals("letter", assertIs<Step.ToText>(todaySteps(ui(day = TEXT_DAY, read = setOf("note"), known = known), wide = false).next).text.id)
        // What was left unfinished doesn't need a reason.
        assertEquals(null, assertIs<Step.ToText>(todaySteps(ui(unfinished = listOf("note"), known = known), wide = false).next).known)
        // Hardly any words yet: the texts take turns as before, and no line counts them.
        val few = known.mapValues { it.value.copy(known = 3) }
        assertEquals(todaySteps(ui(day = TEXT_DAY), wide = false).next, todaySteps(ui(day = TEXT_DAY, known = few), wide = false).next)
    }

    @Test
    fun anOfferComesFirstThenWhatIsUnfinishedThenALessonOrAText() {
        val offer = Offer.HigherLevel(NextLevel(Level.A1, Level.A2, 90))
        val left = listOf("tale")
        assertIs<Step.Offered>(todaySteps(ui(offer = offer, unfinished = left), wide = false).next)
        assertEquals("tale", assertIs<Step.ToText>(todaySteps(ui(unfinished = left), wide = false).next).text.id)
        assertEquals("hello", assertIs<Step.ToLesson>(todaySteps(ui(), wide = false).next).lesson.id)
        assertIs<Step.ToText>(todaySteps(ui(day = TEXT_DAY), wide = false).next)
    }

    /** Today puts the routine where it will stay before the steps are read, so the two have to agree. */
    @Test
    fun whatGoesBeforeTheRoutineIsKnownBeforeTheSteps() {
        val offer = Offer.HigherLevel(NextLevel(Level.A1, Level.A2, 90))
        val draft = FormDraft("draft", FormKind.Card)
        val asking = back(away = false, ask = true)
        for (wide in listOf(false, true)) for (after in listOf(null, asking, asking.copy(askNewWait = false), asking.copy(askNewWait = false, askNewBack = true)))
            for (offered in listOf(null, offer)) for (written in listOf(null, draft)) {
                val next = todaySteps(ui(offer = offered, draft = written), wide, after).next
                assertEquals(next?.activity == null, asksFirst(after, offered, written, wide), "wide $wide, $after, $offered, $written")
            }
    }

    @Test
    fun aBeginnerGetsLessonsUntilThreeThingsAreDone() {
        for (day in 0L..9L) assertIs<Step.ToLesson>(todaySteps(ui(day = day, earlier = setOf("first", "second")), wide = false).next, "day $day")
        // The texts are still there to pick.
        assertTrue(todaySteps(ui(day = TEXT_DAY, earlier = emptySet()), wide = false).others.any { it is Step.ToText })
    }

    @Test
    fun aTextOfTheLearnersOwnIsOnlyOfferedToFinish() {
        val own = listOf(text("note-song"))
        assertEquals("note-song", assertIs<Step.ToText>(todaySteps(ui(own = own, unfinished = listOf("note-song")), wide = false).next).text.id)
        for (day in LESSON_DAY..LESSON_DAY + 20) {
            val steps = todaySteps(ui(day = day, own = own), wide = false)
            assertTrue((steps.others + steps.next).none { it is Step.ToText && it.text.id == "note-song" })
        }
    }

    @Test
    fun aWideWindowPutsWhatIsUnfinishedUnderContinue() {
        val steps = todaySteps(ui(unfinished = listOf("tale")), wide = true)
        assertIs<Step.ToLesson>(steps.next)
        assertEquals("tale", assertIs<Step.ToText>(steps.resume).text.id)
        assertNull(todaySteps(ui(unfinished = listOf("tale")), wide = false).resume)
    }

    /** What the app closed over is the one thing that would be hunted for, so it comes before what is unfinished and what was picked. */
    @Test
    fun aDraftComesRightAfterTheQuestions() {
        val draft = FormDraft("one", FormKind.Card, name = "chat")
        val offer = Offer.HigherLevel(NextLevel(Level.A1, Level.A2, 90))
        val phone = todaySteps(ui(draft = draft, unfinished = listOf("tale"), chosen = LastActivity(ActivityKind.Gender)), wide = false)
        assertEquals(Step.ToDraft(draft), phone.next)
        assertTrue(phone.others.any { it is Step.ToText && it.text.id == "tale" })
        assertIs<Step.Offered>(todaySteps(ui(draft = draft, offer = offer), wide = false).next)
        // A wide window goes on suggesting something, with the draft under Continue.
        val wide = todaySteps(ui(draft = draft, unfinished = listOf("tale")), wide = true)
        assertIs<Step.ToLesson>(wide.next)
        assertEquals(Step.ToDraft(draft), wide.resume)
    }

    @Test
    fun aFinishedTextOrLessonIsNeverUnfinished() {
        assertTrue(assertIs<Step.ToLesson>(todaySteps(ui(leftLesson = "past"), wide = false).next).unfinished)
        for (wide in listOf(false, true)) {
            val steps = todaySteps(ui(unfinished = listOf("tale"), read = setOf("tale"), leftLesson = "past", done = setOf("past")), wide)
            val next = assertIs<Step.ToLesson>(steps.next)
            assertFalse(next.unfinished)
            assertNotEquals("past", next.lesson.id)
            assertNull(steps.resume)
        }
    }

    @Test
    fun ofALessonAndATextLeftHalfwayTheLaterOneComesFirst() {
        fun left(textIsLater: Boolean, wide: Boolean) = todaySteps(ui(unfinished = listOf("tale"), leftLesson = "past", textIsLater = textIsLater), wide)
        assertEquals("past", assertIs<Step.ToLesson>(left(textIsLater = false, wide = false).next).lesson.id)
        assertEquals("past", assertIs<Step.ToLesson>(left(textIsLater = false, wide = true).resume).lesson.id)
        assertEquals("tale", assertIs<Step.ToText>(left(textIsLater = true, wide = true).resume).text.id)
        val steps = left(textIsLater = true, wide = false)
        assertEquals("tale", assertIs<Step.ToText>(steps.next).text.id)
        // The other one is still there, and still says that it isn't finished.
        assertTrue(steps.others.filterIsInstance<Step.ToLesson>().single().let { it.lesson.id == "past" && it.unfinished })
    }

    @Test
    fun continueNeverNamesWhatNextForYouShows() {
        // The lesson that fits is also the one left halfway.
        val steps = todaySteps(ui(leftLesson = "hello", unfinished = listOf("tale")), wide = true)
        val next = assertIs<Step.ToLesson>(steps.next)
        assertEquals("hello", next.lesson.id)
        assertTrue(next.unfinished)
        assertEquals("tale", assertIs<Step.ToText>(steps.resume).text.id)
    }

    @Test
    fun somethingElseOffersALessonATextAndADrillThatAreNotShown() {
        for (day in 0L..9L) for (wide in listOf(false, true)) {
            val steps = todaySteps(ui(day = day, unfinished = listOf("tale"), done = setOf("past")), wide)
            assertEquals(listOf(Step.ToLesson::class, Step.ToText::class, Step.ToDrill::class), steps.others.map { it::class }, "day $day")
            val shown = listOfNotNull(steps.next, steps.resume).map { it.route }
            assertTrue(steps.others.none { it.route in shown }, "day $day")
            assertEquals(setOf(VerbTense.PasseCompose), assertIs<Step.ToDrill>(steps.others.last()).drill.tenses)
        }
    }

    @Test
    fun whatTheLearnerPicksStaysUntilItIsDone() {
        val steps = todaySteps(ui(unfinished = listOf("tale")), wide = false)
        for (picked in steps.others) {
            val again = todaySteps(ui(unfinished = listOf("tale"), chosen = picked.activity), wide = false)
            assertEquals(picked.route, again.next?.route)
        }
        val food = LastActivity(ActivityKind.Lesson, "food")
        assertEquals("food", assertIs<Step.ToLesson>(todaySteps(ui(chosen = food), wide = false).next).lesson.id)
        assertEquals("hello", assertIs<Step.ToLesson>(todaySteps(ui(chosen = food, done = setOf("food")), wide = false).next).lesson.id)
        // One this version doesn't have is passed over.
        assertEquals("hello", assertIs<Step.ToLesson>(todaySteps(ui(chosen = LastActivity(ActivityKind.Lesson, "gone")), wide = false).next).lesson.id)
    }

    @Test
    fun aTextLeftHalfwayCanStillBePickedAfterSomethingElse() {
        val steps = todaySteps(ui(unfinished = listOf("tale"), chosen = LastActivity(ActivityKind.Gender)), wide = false)
        assertIs<Step.ToDrill>(steps.next)
        val text = steps.others.filterIsInstance<Step.ToText>().single()
        assertEquals("tale", text.text.id)
        assertEquals(ReadingPosition(0, 2), text.at)
        assertEquals("tale", assertIs<Step.ToText>(todaySteps(ui(unfinished = listOf("tale"), chosen = text.activity), wide = false).next).text.id)
    }

    @Test
    fun aTextTheRoutineHasForALaterDayIsLeftForIt() {
        fun later(day: Long, id: String) = Routine(items = listOf(RoutineItem(RoutineKind.NamedText, of = id, from = day + 2)))
        for (day in TEXT_DAY..TEXT_DAY + 6) for (id in listOf("tale", "note", "letter")) {
            val ui = ui(day = day, routine = later(day, id))
            val steps = todaySteps(ui, wide = false)
            val offered = (listOf(steps.next) + steps.others).filterIsInstance<Step.ToText>().map { it.text.id }
            assertTrue(offered.isNotEmpty() && id !in offered, "day $day offers $offered")
            assertNotEquals(id, shortText(texts, ui, steps.next)?.id)
        }
        // Its day has come, or the learner has started it already.
        assertTrue((0L..2L).any { assertIs<Step.ToText>(todaySteps(ui(day = TEXT_DAY + it * 3, routine = Routine(items = listOf(RoutineItem(RoutineKind.NamedText, of = "tale", from = TEXT_DAY)))), wide = false).next).text.id == "tale" })
        assertEquals("tale", assertIs<Step.ToText>(todaySteps(ui(unfinished = listOf("tale"), routine = later(LESSON_DAY, "tale")), wide = false).next).text.id)
    }

    @Test
    fun withEveryTextReadTheOnePickedStillStays() {
        val steps = todaySteps(ui(read = texts.mapTo(HashSet()) { it.id }), wide = false)
        val text = steps.others.filterIsInstance<Step.ToText>().single()
        assertEquals(text.route, todaySteps(ui(read = texts.mapTo(HashSet()) { it.id }, chosen = text.activity), wide = false).next?.route)
    }

    @Test
    fun theLastTextToReadGoesOnceItIsReadToo() {
        val picked = LastActivity(ActivityKind.Reading, "tale")
        val now = StudyDay(Settings().dayStartHour).let { day -> System.currentTimeMillis().let { it to day.dayNumber(it) } }
        val all = ui(day = now.second, read = texts.mapTo(HashSet()) { it.id }, chosen = picked)
        val steps = todaySteps(all.copy(totals = all.totals.copy(readingDates = mapOf("tale" to now.first))), wide = false)
        assertTrue((steps.others + steps.next).none { it is Step.ToText && it.text.id == "tale" })
        // Read on an earlier day, it can be picked again.
        val before = todaySteps(all.copy(totals = all.totals.copy(readingDates = mapOf("tale" to now.first - 3 * 86_400_000L))), wide = false)
        assertEquals("tale", assertIs<Step.ToText>(before.next).text.id)
    }

    @Test
    fun withEveryLessonDoneThereAreTextsAndADrill() {
        val all = lessons.mapTo(HashSet()) { it.id }
        assertIs<Step.ToText>(todaySteps(ui(done = all), wide = false).next)
        assertEquals(RoutineKind.Conjugation, assertIs<Step.ToDrill>(todaySteps(ui(done = all), wide = false).others.last()).drill.kind)
    }

    private fun study(
        due: Int = 0, fresh: Int = 0, waiting: Int = 0, held: Int = 0, beyond: Int = 0, met: Boolean = false,
        paused: Boolean = false, noneLeft: Boolean = false, firstDays: Int? = null, loading: Boolean = false, back: BackFromBreak? = null,
    ) = StudyUi(
        Settings(),
        TodayProgress(
            reviewedToday = 0, dueNow = due + waiting, newAvailable = fresh, newToday = 0, streak = Streak(0, 0, met),
            newPaused = paused, waiting = waiting, reviewsHeld = held, newBeyond = beyond, newNoneLeft = noneLeft, back = back,
        ),
        pace = CardPace(1, 1), firstDays = firstDays, loading = loading,
    )

    @Test
    fun theStudyPanelHasOneStateForEachOfTheDaysTurns() {
        assertEquals(StudyState.Loading, studyState(study(loading = true, firstDays = 0)))
        assertEquals(StudyState.FirstWords, studyState(study(fresh = 15, firstDays = 0)))
        assertEquals(StudyState.Ready, studyState(study(due = 3, fresh = 15, firstDays = 1)))
        assertEquals(StudyState.GoalReached, studyState(study(due = 3, met = true)))
        assertEquals(StudyState.StepsLeft, studyState(study(waiting = 4, beyond = 5, met = true)))
        assertEquals(StudyState.MaxReached, studyState(study(held = 84, met = true)))
        assertEquals(StudyState.NoneLeft, studyState(study(noneLeft = true)))
        assertEquals(StudyState.Done, studyState(study(beyond = 5, met = true)))
    }

    private fun back(away: Boolean = true, last: StudiedDay? = StudiedDay(9, 12), ask: Boolean = false) =
        BackFromBreak(offered = Offered(20, 0), away = away, lastStudied = last, askNewWait = ask)

    /** A learner back from a break sees that and nothing about a pause or a goal, until no card is left for the day. */
    @Test
    fun afterABreakThePanelHasItsOwnState() {
        assertEquals(StudyState.AfterBreak, studyState(study(due = 184, back = back())))
        assertEquals(StudyState.AfterBreak, studyState(study(due = 164, met = true, paused = true, back = back(away = false))))
        assertEquals(StudyState.MaxReached, studyState(study(held = 84, met = true, back = back(away = false))))
    }

    @Test
    fun theQuestionAboutNewWordsComesBeforeEverythingElse() {
        val offer = Offer.HigherLevel(NextLevel(Level.A1, Level.A2, 90))
        for (wide in listOf(false, true)) {
            val steps = todaySteps(ui(offer = offer, unfinished = listOf("tale")), wide, back(ask = true))
            assertEquals(Step.NewWait, steps.next)
            assertNull(steps.next?.route)
            assertIs<Step.Offered>(todaySteps(ui(offer = offer), wide, back()).next)
        }
    }

    /** Two weeks after a break, with the number of new words a day that a goal of 20 cards has room for. */
    @Test
    fun theOfferToBringNewWordsBackComesBeforeEverythingElseToo() {
        val offer = Offer.HigherLevel(NextLevel(Level.A1, Level.A2, 90))
        val asks = back(away = false).copy(askNewBack = true, left = 77)
        for (wide in listOf(false, true)) {
            val steps = todaySteps(ui(offer = offer, unfinished = listOf("tale")), wide, asks)
            assertEquals(Step.NewBack(left = 77, few = 2), steps.next)
            assertNull(steps.next?.route)
            assertNull(steps.next?.activity)
        }
    }

    /** Before the question about new words, which wait anyway while the reviews are spread. */
    @Test
    fun theQuestionWhetherToSpreadTheReviewsComesFirst() {
        val plan = Spread(perDay = 40, days = 21)
        val asks = back(ask = true).copy(askSpread = plan, left = 328, from = 5)
        for (wide in listOf(false, true)) {
            val steps = todaySteps(ui(unfinished = listOf("tale")), wide, asks)
            assertEquals(Step.Spread(plan, waiting = 328, from = 5), steps.next)
            assertNull(steps.next?.route)
            assertNull(steps.next?.activity)
        }
    }

    @Test
    fun spreadReviewsHaveTheirOwnState() {
        val spread = back(away = false).copy(spread = Spread(perDay = 40, days = 14))
        assertEquals(StudyState.Spread, studyState(study(due = 40, held = 200, met = true, paused = true, back = spread)))
        assertEquals(StudyState.MaxReached, studyState(study(held = 200, met = true, back = spread)))
        assertEquals(NewCards(15, more = false), newCards(StudyState.Spread, study(due = 40, held = 200, back = spread).today.copy(newWaiting = 15)))
    }

    /** On the first day back a very short text, unless the learner chose or left something. */
    @Test
    fun theFirstDayBackStartsWithAShortText() {
        assertTrue(texts.all { it.minutes <= 2 })
        val first = assertIs<Step.ToText>(todaySteps(ui(), wide = false, back = back()).next)
        assertTrue(first.short)
        val later = back(away = false)
        assertIs<Step.ToLesson>(todaySteps(ui(), wide = false, back = back(away = false, last = StudiedDay(1, 20))).next, "not the first day")
        assertTrue(assertIs<Step.ToText>(todaySteps(ui(), wide = false, back = later).next).short)
        assertFalse(assertIs<Step.ToText>(todaySteps(ui(unfinished = listOf("tale")), wide = false, back = back()).next).short)
        assertIs<Step.ToLesson>(todaySteps(ui(chosen = LastActivity(ActivityKind.Lesson, "food")), wide = false, back = back()).next)
        assertIs<Step.ToLesson>(todaySteps(ui(read = texts.mapTo(HashSet()) { it.id }), wide = false, back = back()).next)
        // A long one, or one of another level, is no way back in.
        val long = ui().let { ui -> ui.copy(texts = ui.texts.map { it.copy(paragraphs = List(200) { ReadingParagraph("Une phrase bien plus longue que les autres.", "") }) }) }
        assertIs<Step.ToLesson>(todaySteps(long, wide = false, back = back()).next)
        assertIs<Step.ToLesson>(todaySteps(ui().let { ui -> ui.copy(texts = ui.texts.map { it.copy(level = Level.C1) }) }, wide = false, back = back()).next)
    }

    /** Paused new cards need a word about it, and never read as a day that is done. */
    @Test
    fun whileNewCardsArePausedThePanelSaysSo() {
        assertEquals(StudyState.Paused, studyState(study(due = 200, held = 14, paused = true)))
        assertEquals(StudyState.Paused, studyState(study(due = 200, held = 14, paused = true, met = true)))
        assertEquals(StudyState.MaxReached, studyState(study(held = 14, paused = true)))
    }

    /** New cards have their own button on any day, also once the daily maximum is reached. */
    @Test
    fun newCardsAreOneTapAway() {
        fun button(state: StudyState, due: Int, fresh: Int = 0, waiting: Int = 0, more: Int = 0) =
            newCards(state, study(due = due, fresh = fresh, held = 14).today.copy(newWaiting = waiting, newMore = more))
        assertEquals(NewCards(11, more = false), button(StudyState.Ready, due = 41, fresh = 11))
        assertEquals(NewCards(5, more = true), button(StudyState.GoalReached, due = 41, more = 5))
        assertEquals(NewCards(15, more = false), button(StudyState.Paused, due = 200, waiting = 15))
        assertEquals(NewCards(15, more = false), button(StudyState.MaxReached, due = 0, waiting = 15))
        assertEquals(NewCards(5, more = true), button(StudyState.MaxReached, due = 0, more = 5))
        assertNull(button(StudyState.FirstWords, due = 0, fresh = 15))
        assertNull(button(StudyState.Ready, due = 0, fresh = 15), "Study has the same cards")
        assertNull(button(StudyState.StepsLeft, due = 0, more = 5), "its own button has them")
    }

    /** Eight new cards answered Good are eight reviews of a goal of fifteen, and their second step gives the rest. */
    @Test
    fun cardsInTheirFirstStepsAreOfferedWhileTheGoalIsOpen() {
        fun offered(ui: StudyUi) = stepsForGoal(studyState(ui), ui.today)
        assertTrue(offered(study(waiting = 8, beyond = 5)))
        assertFalse(offered(study(waiting = 8, beyond = 5, met = true)), "then a few more new ones come first, as before")
        assertFalse(offered(study(waiting = 8, due = 3)))
        assertFalse(offered(study(beyond = 5)))
    }

    @Test
    fun theFirstDaysEndAfterSixDaysOrTenThingsDone() {
        val settings = Settings()
        assertTrue(inFirstDays(settings, studiedBefore = 0, practised = 0))
        assertTrue(inFirstDays(settings, studiedBefore = 5, practised = 9))
        assertFalse(inFirstDays(settings, studiedBefore = 6, practised = 0))
        assertFalse(inFirstDays(settings, studiedBefore = 1, practised = 10))
        assertFalse(inFirstDays(settings.copy(firstDays = false), studiedBefore = 0, practised = 0), "someone who updates")
    }

    @Test
    fun theConjugationTileAsksAboutTheLastLessonsTensesUnlessTheLearnerPickedTheirOwn() {
        val finished = mapOf("past" to 5L, "food" to 9L)
        val level = TileTenses.of(Level.A1, ConjugationChoices(), lessons, emptyMap(), right = 40)
        assertEquals(TileTenses(ConjugationDrill.defaultTenses(Level.A1), fromLesson = false, level = Level.A1), level)
        assertEquals(TileTenses(setOf(VerbTense.PasseCompose), fromLesson = true), TileTenses.of(Level.A1, ConjugationChoices(), lessons, finished, right = 0))
        val own = ConjugationChoices(tenses = setOf(VerbTense.Subjonctif), tensesPicked = true)
        assertEquals(TileTenses(setOf(VerbTense.Subjonctif), fromLesson = false), TileTenses.of(Level.A1, own, lessons, finished, right = 0))
    }

    @Test
    fun conjugationStartsWithThePresentUntilItsLessonIsDone() {
        val present = lesson("verbs", Practice(tenses = listOf(VerbTense.Present.name)))
        fun tenses(finished: Map<String, Long>, right: Int, level: Level = Level.A1) = TileTenses.of(level, ConjugationChoices(), lessons + present, finished, right).tenses
        assertEquals(setOf(VerbTense.Present), tenses(emptyMap(), right = 0))
        assertEquals(setOf(VerbTense.Present), tenses(emptyMap(), right = 29))
        // Someone who has practised before the update keeps the tenses they had.
        assertEquals(ConjugationDrill.defaultTenses(Level.A1), tenses(emptyMap(), right = 30))
        assertEquals(ConjugationDrill.defaultTenses(Level.A2), tenses(emptyMap(), right = 0, level = Level.A2))
    }

    @Test
    fun aQuoteIsWholeSentences() {
        assertEquals("Il y a une pizza.", firstSentences("Il y a une pizza."))
        assertEquals("Oui. Non ! D’accord.", firstSentences("Oui. Non ! D’accord. " + "Et puis une phrase bien plus longue que les autres, qui ne tient pas."))
        assertEquals("« Je voudrais ce boudin !\u00a0» dit-il.", firstSentences("« Je voudrais ce boudin !\u00a0» dit-il."))
    }

    @Test
    fun theLineShownFromATextIsMoreThanAGreeting() {
        fun quoted(vararg fr: String) = oneLine(text("note").copy(paragraphs = fr.map { ReadingParagraph(it, "") }))
        assertEquals("Il y a une pizza dans le frigo pour toi.", quoted("Salut Léa !", "Il y a une pizza dans le frigo pour toi. À ce soir !"))
        assertEquals("Salut Léa !", quoted("Salut Léa !", "À ce soir !"))
    }

    @Test
    fun theShortTextOfTheFirstDaysIsNeverTheOneUnderContinue() {
        for (day in LESSON_DAY..TEXT_DAY) {
            val ui = ui(day = day, unfinished = listOf("tale"))
            val steps = todaySteps(ui, wide = true)
            assertEquals("tale", assertIs<Step.ToText>(steps.resume).text.id)
            assertTrue(shortText(texts, ui, steps.next)?.id in setOf("note", "letter"), "day $day")
        }
    }

    private companion object {
        const val LESSON_DAY = 1L
        const val TEXT_DAY = 3L
    }
}
