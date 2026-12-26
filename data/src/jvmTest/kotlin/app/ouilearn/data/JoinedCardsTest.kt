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

import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Example
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LISTED
import app.ouilearn.data.db.ReviewEntity
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One word on two cards, the learner's and the deck's: joining them may lose nothing, and neither may undoing it. */
class JoinedCardsTest {
    private val db = memoryDatabase()
    private val settings = SettingsRepository(testSettingsStore())
    private val progress = testProgress(db)
    private val deck = DeckRepository(db, settings, ContentRepository(SourceAssets()))
    private val day = 86_400_000L
    private val now = System.currentTimeMillis()

    // Progress is written in the background; closing the database under a write crashes SQLite.
    @After
    fun tearDown() = runBlocking {
        progress.flush()
        db.close()
    }

    private val valise = Entry(
        id = "lx-valise-noun", type = EntryType.Word, level = Level.A2, term = "valise", en = listOf("suitcase"), gender = Gender.Feminine, pos = "nom",
        examples = listOf(Example("Ma valise est lourde.", "My suitcase is heavy.")),
    )

    private suspend fun install(vararg entries: Entry) {
        DeckInstaller(db).install(Deck("core", 1, "Core", "CC BY-SA 4.0", entries.toList()))
        deck.invalidateCaches()
    }

    private suspend fun own(term: String = "la valise", vararg en: String = arrayOf("suitcase"), change: (Entry) -> Entry = { it }) =
        deck.own.save(change(Entry(id = "", type = EntryType.Word, level = Level.B1, term = term, en = en.toList(), gender = Gender.Feminine)))

    private suspend fun card(id: String, direction: Direction = Direction.Recognition) = db.cards().forEntry(id).single { it.direction == direction }

    /** A card reviewed [reps] times, last [ago] days ago, with its reviews. */
    private suspend fun learn(id: String, ago: Int, reps: Int = 4, direction: Direction = Direction.Recognition, change: (CardEntity) -> CardEntity = { it }) {
        db.reviews().insertAll(
            (0 until reps).map {
                ReviewEntity(entryId = id, direction = direction, reviewedAt = now - (ago + 7 * it) * day - id.length, rating = 3, stateBefore = CardState.Review, intervalMinutes = 1440, durationMs = 2000)
            },
        )
        val card = CardEntity(
            id, direction, CardState.Review, stability = 10.0 + ago, difficulty = 5.0, due = now + (30 - ago) * day, lastReview = now - ago * day,
            reps = reps, lapses = 1, introducedAt = now - (ago + 7 * reps) * day,
        )
        db.cards().upsertAll(listOf(change(card)))
    }

    private suspend fun note(id: String) = db.notes().all().single { it.entryId == id }.text

    private suspend fun join(id: String) = deck.joiner.join(deck.sameCards(id)!!)!!

    /** Everything that joining touches, with the reviews by what they say and not by their row. */
    private suspend fun everything() = listOf(
        db.entries().custom().map { it.copy(updatedAt = 0) }.toSet(),
        db.cards().all().toSet(),
        db.reviews().all().map { it.copy(id = 0) }.toSet(),
        db.readNotes().let { notes -> notes.onWords to notes.free.map { it.copy(links = emptyList(), words = emptyList()) }.toSet() },
        db.deletedNotes(),
        db.freeNotes().words().toSet(),
        db.freeNotes().links().toSet(),
    )

    @Test
    fun bothPagesFindTheOther() = runBlocking {
        val id = own()
        assertNull("no deck has it yet", deck.sameCards(id))
        install(valise, valise.copy(id = "lx-sac-noun", term = "sac", en = listOf("bag")))
        assertEquals(id to valise.id, deck.sameCards(id)!!.let { it.own.id to it.deck.id })
        assertEquals(deck.sameCards(id), deck.sameCards(valise.id))
        assertNull(deck.sameCards("lx-sac-noun"))
        assertNull(deck.sameCards("nothing"))
        assertEquals("nothing changes until it is asked for", 1, db.entries().custom().size)
        val other = own("sac", "bug")
        assertNull("another meaning", deck.sameCards(other))
    }

    @Test
    fun thePageSeesACardThatIsMadeOrDeleted() = runBlocking {
        install(valise)
        val same = deck.observeSame(valise.id)
        assertNull(same.first())
        val id = own()
        assertEquals(id, same.first()?.own?.id)
        deck.own.delete(id)
        assertNull(same.first())
    }

    @Test
    fun theDecksCardTakesOverTheProgress() = runBlocking {
        val id = own()
        learn(id, ago = 3)
        learn(id, ago = 5, reps = 2, direction = Direction.Production)
        install(valise)
        val before = card(id)
        val reviews = db.reviews().all().map { it.copy(id = 0, entryId = valise.id) }
        val all = everything()
        val joined = join(id)

        assertEquals(before.copy(entryId = valise.id, priority = LISTED), card(valise.id))
        assertEquals(2, card(valise.id, Direction.Production).reps)
        assertEquals(reviews.toSet(), db.reviews().all().map { it.copy(id = 0) }.toSet())
        assertNull(db.entries().get(id))
        assertTrue(db.cards().forEntry(id).isEmpty() && db.notes().all().isEmpty())
        assertEquals("the deck's own words stay", "valise", db.entries().get(valise.id)!!.term)

        repeat(2) { deck.joiner.undo(joined) }
        assertEquals(all, everything())
    }

    /** The deck's card was started and the learner's wasn't. */
    @Test
    fun anOwnCardNeverStartedTakesNothingAway() = runBlocking {
        val id = own()
        install(valise)
        learn(valise.id, ago = 2)
        val before = card(valise.id)
        val all = everything()
        val joined = join(valise.id)
        assertEquals(before.copy(priority = LISTED), card(valise.id))
        deck.joiner.undo(joined)
        assertEquals(all, everything())
        assertEquals(CardState.New, card(id).state)
    }

    /** Answers to each card, by how many days ago. Returns the card they make, and the one that all of them given to one card make. */
    private suspend fun joinedAndOne(own: List<Pair<Double, Rating>>, deck: List<Pair<Double, Rating>>): Pair<CardEntity, CardEntity> {
        val study = StudyRepository(db)
        suspend fun answer(id: String, ago: Double, rating: Rating) =
            study.grade(card(id), rating, Settings(), durationMs = 1000, now = now - (ago * day).toLong())
        val id = own()
        install(valise, valise.copy(id = "one", term = "malle", en = listOf("trunk")))
        for ((ago, rating) in own) answer(id, ago, rating)
        for ((ago, rating) in deck) answer(valise.id, ago, rating)
        val firm = if (card(id).stability > card(valise.id).stability) own else deck
        val since = (own + deck - firm.toSet()).filter { it.first < firm.last().first }
        for ((ago, rating) in firm + since) answer("one", ago, rating)
        val counted = db.reviews().all().count { it.entryId != "one" }
        join(id)
        assertEquals(counted, card(valise.id).reps)
        assertEquals(counted, db.reviews().all().count { it.entryId == valise.id })
        return card(valise.id) to card("one")
    }

    private val months = listOf(200.0, 199.0, 190.0, 160.0, 30.0).map { it to Rating.Good }

    /** The offer is often found when the deck's card comes up as a new one, for a word known for months. */
    @Test
    fun aWordKnownForMonthsIsNotNewAgain() = runBlocking {
        val (joined, one) = joinedAndOne(own = months, deck = listOf(0.01 to Rating.Good))
        assertEquals(CardState.Review, joined.state)
        assertEquals(one.stability, joined.stability, 0.001)
        assertEquals(one.lastReview, joined.lastReview)
        assertTrue("due in months", joined.due > now + 100 * day)
    }

    @Test
    fun theOwnCardMetTodayKeepsTheDecksMemory() = runBlocking {
        val (joined, one) = joinedAndOne(own = listOf(3.0 to Rating.Good, 0.02 to Rating.Hard), deck = months)
        assertEquals(one.stability, joined.stability, 0.001)
        assertTrue("due in months", joined.due > now + 100 * day)
    }

    @Test
    fun aWordJustForgottenOnTheOtherCardComesBackSoon() = runBlocking {
        val (joined, one) = joinedAndOne(own = months, deck = listOf(5.0 to Rating.Good, 0.01 to Rating.Again))
        assertEquals(CardState.Relearning, joined.state)
        assertEquals(one.stability, joined.stability, 0.001)
        assertTrue("due today", joined.due < now + day)
    }

    @Test
    fun answersFromBeforeTheFirmerCardsLastChangeNothing() = runBlocking {
        val (joined, one) = joinedAndOne(own = months, deck = listOf(40.0 to Rating.Again, 39.0 to Rating.Good))
        assertEquals(one.stability, joined.stability, 0.001)
        assertEquals(one.lastReview, joined.lastReview)
    }

    /** A mark leaves no review to grade again, and is the newest thing the learner said about the word. */
    @Test
    fun aMarkMadeSinceGoesOn() = runBlocking {
        val id = own()
        install(valise)
        learn(id, ago = 30, reps = 9) { it.copy(stability = 400.0) }
        learn(valise.id, ago = 3) { it.copy(stability = 40.0) }
        StudyRepository(db).setFlag(valise.id, Flag.Shaky, Settings())
        val marked = card(valise.id)
        val first = card(id).introducedAt
        val all = everything()
        val joined = join(id)
        assertEquals(marked.copy(priority = LISTED, reps = 13, lapses = 2, introducedAt = first), card(valise.id))
        deck.joiner.undo(joined)
        assertEquals(all, everything())
    }

    /** Reviews that a card says it had and that aren't there, as after a damaged backup: the last answer goes on. */
    @Test
    fun ofTwoCardsWithoutTheirReviewsTheOneAnsweredLastGoesOn() = runBlocking {
        for (ownLast in listOf(true, false)) {
            val id = own()
            install(valise)
            learn(id, ago = if (ownLast) 1 else 9, reps = 3)
            learn(valise.id, ago = if (ownLast) 9 else 1, reps = 5)
            val last = card(if (ownLast) id else valise.id)
            val first = db.cards().forEntry(id).plus(db.cards().forEntry(valise.id)).mapNotNull { it.introducedAt }.min()
            val all = everything()
            val joined = join(id)
            assertEquals(last.copy(entryId = valise.id, priority = LISTED, reps = 8, lapses = 2, introducedAt = first), card(valise.id))
            assertEquals(8, db.reviews().all().count { it.entryId == valise.id })
            deck.joiner.undo(joined)
            assertEquals(all, everything())
            deck.own.delete(id)
            db.reviews().deleteAll()
            db.cards().upsertAll(db.cards().forEntry(valise.id).map { CardEntity(entryId = it.entryId, direction = it.direction) })
        }
    }

    @Test
    fun marksAreKeptAndAnIgnoredCardDoesNotTakeTheWordOut() = runBlocking {
        suspend fun flagAfter(mine: Flag, theirs: Flag, theirsStarted: Boolean = false): Flag {
            val id = own()
            install(valise)
            db.cards().upsertAll(db.cards().forEntry(id).map { it.copy(flag = mine) })
            db.cards().upsertAll(db.cards().forEntry(valise.id).map { CardEntity(entryId = valise.id, direction = it.direction, flag = theirs) })
            if (theirsStarted) learn(valise.id, ago = 1) { it.copy(flag = theirs) }
            val joined = join(id)
            val flag = card(valise.id).flag
            deck.joiner.undo(joined)
            deck.own.delete(id)
            return flag
        }
        assertEquals(Flag.Shaky, flagAfter(Flag.Shaky, Flag.None))
        assertEquals("the learner took the word out", Flag.Ignored, flagAfter(Flag.Ignored, Flag.None))
        assertEquals("they study the deck's card", Flag.None, flagAfter(Flag.Ignored, Flag.None, theirsStarted = true))
        assertEquals("they made a card of a word they had ignored", Flag.None, flagAfter(Flag.None, Flag.Ignored))
    }

    /** The own card was in the reviews whatever the settings leave out, so the word stays there. */
    @Test
    fun aWordOfTheOtherRegionStaysInTheReviews() = runBlocking {
        settings.update { it.copy(region = Region.Quebec, studyOtherRegion = false, startLevel = Level.B1) }
        val id = own()
        learn(id, ago = 40)
        install(valise.copy(region = Region.France))
        val scope = StudyScope(settings.current())
        suspend fun due() = db.cards().due(scope, until = now + day, dayStart = now, limit = 10).map { it.entryId }
        assertEquals(listOf(id), due())
        join(id)
        assertEquals(listOf(valise.id), due())
    }

    @Test
    fun whatTheLearnerWroteGoesIntoTheNote() = runBlocking {
        val id = own("la valise", "suitcase", "a burden") {
            it.copy(examples = listOf(Example("J’ai deux valises.", "I have two suitcases."), Example("Ma valise est lourde.", "")), notes = "from class")
        }
        install(valise)
        deck.saveNote(id, "rhymes with « crise »")
        deck.saveNote(valise.id, "like « valet »")
        val all = everything()
        val joined = join(id)
        assertEquals(
            "like « valet »\n\nrhymes with « crise »\n\nune valise = a burden\n\nJ’ai deux valises.\nI have two suitcases.\n\nfrom class",
            note(valise.id),
        )
        assertEquals(setOf(valise.id), db.notes().all().map { it.entryId }.toSet())
        deck.joiner.undo(joined)
        assertEquals(all, everything())
    }

    /** The deck has the sentence, but not what the learner wrote under it. */
    @Test
    fun theLearnersOwnEnglishOfAnExampleIsKept() = runBlocking {
        val id = own { it.copy(examples = listOf(Example("Ma valise est lourde.", "My case weighs a ton."))) }
        install(valise)
        join(id)
        assertEquals("Ma valise est lourde.\nMy case weighs a ton.", note(valise.id))
    }

    @Test
    fun freeNotesNameTheDecksCard() = runBlocking {
        val id = own()
        install(valise, valise.copy(id = "sac", term = "sac", en = listOf("bag")))
        val onlyOwn = deck.notes.add("Voyage", "un", links = listOf(NoteLinkKind.Entry to id, NoteLinkKind.Entry to "sac"))
        for (word in listOf("sac", id)) deck.notes.addWord(onlyOwn, word)
        val both = deck.notes.add("Bagages", "deux", links = listOf(NoteLinkKind.Entry to id, NoteLinkKind.Entry to valise.id))
        for (word in listOf(id, "sac", valise.id)) deck.notes.addWord(both, word)
        val all = everything()
        val joined = join(id)
        val notes = db.readNotes().free.associateBy { it.id }
        assertEquals(listOf("sac", valise.id), notes.getValue(onlyOwn).words.map { it.entryId })
        assertEquals(listOf(valise.id, "sac"), notes.getValue(onlyOwn).links.map { it.targetId })
        assertEquals(listOf("sac", valise.id), notes.getValue(both).words.map { it.entryId })
        assertEquals(listOf(valise.id), notes.getValue(both).links.map { it.targetId })
        deck.joiner.undo(joined)
        assertEquals(all, everything())
    }

    /** A review between joining and undoing stays, and the learner's card is back as well. */
    @Test
    fun undoKeepsAnAnswerGivenSince() = runBlocking {
        val id = own()
        learn(id, ago = 3)
        install(valise)
        val before = card(id)
        val joined = join(id)
        StudyRepository(db).grade(card(valise.id), Rating.Good, Settings(), durationMs = 1000)
        val answered = card(valise.id)
        deck.joiner.undo(joined)
        assertEquals(before, card(id))
        assertEquals(answered, card(valise.id))
        assertEquals(1, db.reviews().all().count { it.entryId == valise.id })
        assertEquals(4, db.reviews().all().count { it.entryId == id })
    }

    /** A note written on the joined card since is the learner's newest word on it. */
    @Test
    fun undoKeepsANoteWrittenSince() = runBlocking {
        val id = own()
        deck.saveNote(id, "un")
        install(valise)
        val joined = join(id)
        deck.saveNote(valise.id, "un, deux")
        deck.joiner.undo(joined)
        assertEquals(mapOf(id to "un", valise.id to "un, deux"), db.notes().all().associate { it.entryId to it.text })
    }

    @Test
    fun aCardGoneMeanwhileChangesNothing() = runBlocking {
        val id = own()
        install(valise)
        val same = deck.sameCards(id)!!
        deck.own.delete(id)
        val all = everything()
        assertNull(deck.joiner.join(same))
        assertEquals(all, everything())
    }

    /** What is left is a card like any other, so the backup says nothing that an older version doesn't know. */
    @Test
    fun aBackupHoldsTheJoinedCard() = runBlocking {
        val manager = BackupManager(PlainFiles, db, deck, settings, "test", MutableStateFlow(true), progress)
        suspend fun export() = File.createTempFile("export", ".ouilearn", tempDir()).also { manager.export(it, null) }
        val id = own { it.copy(notes = "from class") }
        learn(id, ago = 3)
        deck.saveNote(id, "un")
        install(valise)
        val earlier = export()
        join(id)
        val joined = everything()
        val file = export()
        manager.reset()
        manager.import(file, null)
        assertEquals(joined.take(3), everything().take(3))
        assertEquals("un\n\nfrom class", note(valise.id))

        // One from before brings the learner's card back, and with it the offer. The note stays on the deck's card.
        manager.import(earlier, null)
        assertNotNull(deck.sameCards(valise.id))
        assertEquals(4, card(id).reps)
        assertEquals(CardState.New, card(valise.id).state)
        assertTrue(db.notes().all().any { "un" in it.text })
    }
}
