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

package app.ouilearn.data

import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.SessionCards.Next
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionCardsTest {
    private fun review(id: String, direction: Direction = Direction.Recognition) = CardEntity(id, direction, CardState.Review, reps = 1)

    private fun fresh(id: String) = CardEntity(id, Direction.Recognition)

    private fun step(id: String, due: Long) = CardEntity(id, Direction.Recognition, CardState.Learning, due = due, reps = 1)

    private fun session(vararg cards: CardEntity, practice: Boolean = false) = SessionCards(practice).apply { add(cards.toList()) }

    private fun Next.id() = (this as Next.Show).card.entryId

    /** Answers the card on screen, which is then [after]. */
    private fun SessionCards.answer(after: CardEntity, rating: Rating = Rating.Good) =
        answered(after, rating, Undo(current!!, after, reviewId = 0))

    private fun SessionCards.practise(rating: Rating, times: Int = 1) = repeat(times) {
        practised(rating)
        next(0)
    }

    @Test
    fun aCardComesBackOnceItsStepIsOver() {
        val session = session(fresh("a"), review("b"), review("c"))
        assertEquals("a", session.next(0).id())
        session.answer(step("a", due = 60), Rating.Again)
        assertEquals("b", session.next(10).id())
        session.answer(review("b"))
        // Its step ended while « b » was on screen, so it goes before the rest.
        assertEquals("a", session.next(60).id())
        session.answer(step("a", due = 600))
        assertEquals("c", session.next(70).id())
        session.answer(review("c"))
        assertEquals(Next.Wait(until = 600), session.next(80))
        assertNull(session.current)
        assertEquals(1, session.left)
        assertEquals("a", session.next(600).id())
        session.answer(review("a"))
        assertEquals(Next.Done, session.next(601))
    }

    @Test
    fun studyingAheadTakesTurnsWithoutWaiting() {
        val session = session(step("a", due = 100), step("b", due = 200))
        assertEquals(Next.Wait(until = 100), session.next(0))
        session.studyAhead()
        assertEquals("a", session.next(0).id())
        session.answer(step("a", due = 50))
        assertEquals("b", session.next(0).id())
        session.answer(review("b"))
        assertEquals("a", session.next(0).id())
        session.answer(step("a", due = 50))
        // Alone, it is asked again at once.
        assertEquals("a", session.next(0).id())
    }

    @Test
    fun onlyCardsTheSessionDoesntHoldAreNew() {
        val session = session(review("a"), step("b", due = 100), review("c"))
        session.next(0)
        val other = review("a", Direction.Production)
        assertEquals(listOf(other, review("d")), session.newTo(listOf(review("a"), step("b", 5), review("c"), other, other, review("d"))))
    }

    @Test
    fun undoPutsTheCardBackAndKeepsTheOneOnScreenNext() {
        val session = session(fresh("a"), review("b"), review("c"))
        session.next(0)
        val before = session.current!!
        session.answer(step("a", due = 60), Rating.Again)
        session.next(0)
        assertTrue(session.canUndo)
        session.takeBack(session.lastAnswer()!!)
        assertEquals(before, session.current)
        assertFalse(session.canUndo)
        assertEquals(2, session.left)
        assertEquals(emptySet<String>() to emptySet(), session.words(new = setOf("a")))
        session.answer(review("a"))
        assertEquals("b", session.next(0).id())
        assertEquals("c", session.next(0).id())
    }

    @Test
    fun anUndoneCardStudiedAheadDoesntHoldBackOneThatIsDue() {
        val session = session(review("a"), step("b", due = 100), step("c", due = 200))
        session.next(0)
        session.answer(review("a"))
        session.studyAhead()
        assertEquals("b", session.next(0).id())
        session.answer(step("b", due = 900))
        assertEquals("c", session.next(0).id())
        // Back to « b », while « c » waits in due order.
        session.takeBack(session.lastAnswer()!!)
        session.answer(step("b", due = 50))
        assertEquals("b", session.next(60).id())
    }

    @Test
    fun onlyTheLastTwentyAnswersCanBeUndone() {
        val session = session(*Array(25) { review("$it") })
        repeat(25) {
            session.next(0)
            session.answer(session.current!!)
        }
        assertEquals(20, generateSequence { session.lastAnswer() }.count())
    }

    @Test
    fun aMarkedWordLeavesWithEveryCardAndNothingBeforeItCanBeUndone() {
        val session = session(review("a"), fresh("b"), review("b", Direction.Production), step("b", due = 100).copy(direction = Direction.Listening), review("c"))
        session.next(0)
        session.answer(review("a"), Rating.Again)
        session.next(0)
        session.marked("b", Flag.Mastered)
        assertFalse(session.canUndo)
        assertEquals("c", session.next(0).id())
        assertEquals(0, session.left)
    }

    @Test
    fun aWordMarkedNotSureStaysAmongThoseThatSlippedAndAKnownOneLeaves() {
        for ((flag, slipped) in listOf(Flag.Shaky to setOf("a"), Flag.Mastered to emptySet(), Flag.Ignored to emptySet())) {
            val session = session(review("a"))
            session.next(0)
            session.answer(step("a", due = 0), Rating.Again)
            session.next(0)
            session.marked("a", flag)
            assertEquals(slipped, session.words(new = emptySet()).second, flag.name)
        }
    }

    @Test
    fun theWordsMetComeBeforeThoseThatSlipped() {
        val session = session(fresh("new"), review("old"), review("fine"))
        for (rating in listOf(Rating.Again, Rating.Again, Rating.Good)) {
            session.next(0)
            session.answer(review(session.current!!.entryId), rating)
        }
        assertEquals(setOf("new") to setOf("old"), session.words(new = setOf("new", "unseen")))
    }

    @Test
    fun aWordAnsweredElsewhereComesBackOnlyForAStepToDo() {
        val session = session(review("a"), review("a", Direction.Production), review("b"), review("c"))
        session.next(0)
        session.answeredElsewhere(step("a", due = 100))
        assertEquals("b", session.next(0).id())
        session.answeredElsewhere(review("b"))
        assertEquals("c", session.next(0).id())
        assertEquals(1, session.left)
        assertEquals("a", session.next(100).id())
    }

    @Test
    fun theOtherDirectionOfAChangedWordIsRefreshedWhereItWaits() {
        val session = session(review("a"), review("b"), review("a", Direction.Production))
        session.next(0)
        val changed = listOf(Direction.Recognition, Direction.Production).map { review("a", it).copy(priority = 1) }
        session.refresh(changed[0], changed)
        assertEquals(changed[0], session.current)
        session.next(0)
        assertEquals(Next.Show(changed[1]), session.next(0))
    }

    @Test
    fun easierWordsTurnedOffLeaveUnlessAlreadyStudied() {
        val session = session(review("a"), fresh("b"), review("c"), fresh("d"))
        session.next(0)
        session.removeNew(setOf("b", "c"))
        assertEquals(listOf("c", "d"), List(2) { session.next(0).id() })
    }

    @Test
    fun aPracticeCardAnsweredAgainComesBackAfterThreeOthers() {
        val session = session(*Array(6) { step("$it", due = 1_000) }, practice = true)
        assertEquals("0", session.next(0).id())
        val order = List(7) {
            session.practised(if (it == 0) Rating.Again else Rating.Good)
            (session.next(0) as? Next.Show)?.card?.entryId
        }
        assertEquals(listOf("1", "2", "3", "0", "4", "5", null), order)
    }

    @Test
    fun undoInPracticeTakesTheCardBackOutOfTheQueue() {
        val session = session(review("a"), review("b"), review("c"), practice = true)
        session.next(0)
        session.practise(Rating.Again)
        assertEquals("b", session.current?.entryId)
        assertEquals("a", session.takeBackPractised()?.entryId)
        assertEquals(2, session.left)
        assertNull(session.takeBackPractised())
        session.practise(Rating.Good, times = 2)
        assertEquals("c", session.current?.entryId)
        assertEquals(0, session.left)
    }

    @Test
    fun theWordsThatSlippedCanBeGoneOverOnceMore() {
        val session = session(fresh("new"), review("old"), review("fine"))
        for (rating in listOf(Rating.Again, Rating.Again, Rating.Good)) {
            session.next(0)
            session.answer(review(session.current!!.entryId), rating)
        }
        assertEquals(listOf("old"), session.slipped(new = setOf("new")).map { it.entryId })
    }
}
