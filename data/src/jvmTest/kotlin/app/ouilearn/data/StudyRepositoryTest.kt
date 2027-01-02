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

import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.ASKED
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StudyRepositoryTest {
    private lateinit var db: OuiDatabase
    private lateinit var repo: StudyRepository
    private val settings = Settings(newPerDay = 5)

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        repo = StudyRepository(db)
        val entries = (1..20).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A2, term = "mot$it", en = listOf("word $it")) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun newCardsAreCountedPerWord() = runBlocking {
        val queue = repo.buildQueue(settings)
        assertEquals(5, queue.size)
        assertEquals(5, queue.map { it.entryId }.toSet().size)
        assertTrue("production cards wait for a later day", queue.all { it.direction == Direction.Recognition })
    }

    @Test
    fun sortingWordsDoesNotUseUpNewCards() = runBlocking {
        (1..8).forEach { repo.setFlag("w$it", if (it % 2 == 0) Flag.Mastered else Flag.Shaky, settings) }
        val fresh = repo.buildQueue(settings).filter { it.state == app.ouilearn.core.srs.CardState.New }
        assertEquals(5, fresh.size)
        assertTrue(fresh.none { it.entryId in (1..8).map { n -> "w$n" } })
    }

    /** Answers dated years ahead, from a clock that was wrong, must not keep a word's other direction away until then. */
    @Test
    fun answersFromAClockThatWasAheadHoldNothingBack() = runBlocking {
        val ahead = noon + 900 * day
        val both = settings.copy(staggerDirections = true, newPerDay = 40, levels = setOf(Level.A2), types = setOf(EntryType.Word))
        db.cards().upsertAll(
            (1..20).map { n ->
                db.cards().forEntry("w$n").first { it.direction == Direction.Recognition }
                    .copy(state = CardState.Review, introducedAt = ahead, lastReview = ahead, due = ahead + 3 * day, reps = 1, stability = 3.0, difficulty = 5.0)
            },
        )
        assertEquals(20, freshCount(both))
        val session = repo.buildQueue(both, now = noon)
        assertEquals(20, session.size)
        assertTrue(session.all { it.direction == Direction.Production })

        makeReview("w1", Direction.Production, noon - day)
        assertEquals(listOf("w1"), repo.buildQueue(both.copy(newPerDay = 0), now = noon).map { it.entryId })
        assertEquals(1, repo.observeDueCount(both, now = noon).first())
    }

    @Test
    fun learnItComesFirst() = runBlocking {
        repo.prioritise("w20")
        assertEquals("w20", repo.buildQueue(settings).first().entryId)
    }

    @Test
    fun wordsAddedOnPurposeComeWhateverTheFilters() = runBlocking {
        // An Arts and culture word with that topic not focused, and a Québec word for a learner in France.
        val stanza = Entry(id = "t1", type = EntryType.Word, level = Level.C1, term = "strophe", en = listOf("stanza"))
        DeckInstaller(db).install(
            Deck(
                id = "topics", version = 1, name = "Topics", license = "CC BY-SA 4.0", entries = listOf(stanza),
                topics = listOf(Topic(id = "culture", title = "Arts and culture", summary = "", entries = listOf("t1"))),
            ),
        )
        val boring = Entry(id = "q1", type = EntryType.Expression, level = Level.B1, term = "c'est plate", en = listOf("it's boring"), region = Region.Quebec)
        DeckInstaller(db).install(Deck(id = "frequency", version = 1, name = "Frequency", license = "CC BY-SA 4.0", entries = listOf(boring)))
        val plenty = settings.copy(newPerDay = 30, levels = setOf(Level.A2), types = setOf(EntryType.Word))
        assertTrue(repo.buildQueue(plenty).none { it.entryId == "t1" || it.entryId == "q1" })
        // Today's count is of words: the twenty A2 words, each only in its recognition direction today.
        assertEquals(20, freshCount(plenty))

        repo.prioritise("t1")
        repo.prioritise("q1")
        assertEquals(setOf("t1", "q1"), repo.buildQueue(plenty).take(2).map { it.entryId }.toSet())
        assertEquals(22, freshCount(plenty))

        // Once learned, the Québec word keeps coming back although the learner studies France French.
        makeReview("q1", Direction.Recognition, noon - day)
        assertTrue(repo.buildQueue(plenty, now = noon).any { it.entryId == "q1" && it.state == CardState.Review })
        assertEquals(1, repo.observeDueCount(plenty, now = noon).first())
    }

    @Test
    fun swearWordsNeverComeUpUnasked() = runBlocking {
        // Children use the app: an unlisted word is never a new card or part of a level until the
        // learner adds it themselves from Browse.
        val swear = Entry(id = "s1", type = EntryType.Word, level = Level.A2, term = "juron", en = listOf("swear word"), unlisted = true)
        DeckInstaller(db).install(Deck(id = "frequency", version = 1, name = "Frequency", license = "CC BY-SA 4.0", entries = listOf(swear)))
        val plenty = settings.copy(newPerDay = 30, levels = setOf(Level.A2), types = setOf(EntryType.Word))
        val regions = plenty.regionsToStudy.map { it.name }
        assertTrue(repo.buildQueue(plenty).none { it.entryId == "s1" })
        assertEquals(20, freshCount(plenty))
        assertEquals(20, db.cards().observeLevelProgress(StudyScope(plenty)).first().single { it.level == "A2" }.total)

        repo.prioritise("s1")
        assertEquals("s1", repo.buildQueue(plenty).first().entryId)
        assertEquals(21, db.cards().observeLevelProgress(StudyScope(plenty)).first().single { it.level == "A2" }.total)
    }

    @Test
    fun aPassedLessonsSentencesJoinTheNewCardsAndNothingElse() = runBlocking {
        fun sentence(lesson: String, n: Int) = Entry(
            id = "ls-$lesson-$n", type = EntryType.Sentence, level = Level.A2, term = "Phrase $n.", en = listOf("Sentence $n."),
            tags = listOf(lesson), unlisted = true,
        )
        val sentences = (1..3).map { sentence("a2-time", it) } + sentence("a2-time-off", 1)
        DeckInstaller(db).install(Deck(id = "sentences", version = 1, name = "Sentences", license = "CC BY-SA 4.0", entries = sentences))
        val plenty = settings.copy(newPerDay = 30)
        val regions = plenty.regionsToStudy.map { it.name }
        assertTrue(repo.buildQueue(plenty).none { it.entryId.startsWith("ls-") })
        assertEquals(20, freshCount(plenty))

        repo.setFlag("ls-a2-time-3", Flag.Ignored, plenty)
        assertEquals(2, repo.addLessonSentences(listOf("a2-time")))
        assertEquals(setOf("ls-a2-time-1", "ls-a2-time-2"), repo.buildQueue(plenty).map { it.entryId }.filter { it.startsWith("ls-") }.toSet())
        // Once started, a sentence is a card in the queue but never a word of its level.
        makeReview("ls-a2-time-1", Direction.Recognition, noon - day)
        assertEquals(20, db.cards().observeLevelProgress(StudyScope(plenty)).first().single { it.level == "A2" }.total)
        // A lesson passed again adds nothing twice.
        assertEquals(0, repo.addLessonSentences(listOf("a2-time")))
    }

    @Test
    fun aLongQueueOfLessonSentencesLeavesRoomForWords() = runBlocking {
        val words = (1..20).map { Entry(id = "f$it", type = EntryType.Word, level = Level.A2, term = "fréquent$it", en = listOf("frequent $it"), rank = it) }
        val harder = Entry(id = "h1", type = EntryType.Word, level = Level.B1, term = "difficile", en = listOf("hard"), rank = 1)
        DeckInstaller(db).install(Deck(id = "frequency", version = 1, name = "Frequency", license = "CC BY-SA 4.0", entries = words + harder))
        // Several lessons passed: far more sentences than two days of new cards.
        val sentences = (1..40).map {
            Entry(
                id = "ls-a2-time-$it", type = EntryType.Sentence, level = Level.A2, term = "Phrase $it.", en = listOf("Sentence $it."),
                tags = listOf("a2-time"), unlisted = true,
            )
        }
        DeckInstaller(db).install(Deck(id = "sentences", version = 1, name = "Sentences", license = "CC BY-SA 4.0", entries = sentences))
        assertEquals(40, repo.addLessonSentences(listOf("a2-time")))
        // A word asked for that sorts after the sentences, being of a harder level.
        repo.prioritise("h1")

        val queue = repo.buildQueue(settings.copy(newPerDay = 9), now = noon).map { it.entryId }
        assertEquals(9, queue.size)
        assertEquals("a third of the day's new cards", 3, queue.count { it.startsWith("ls-") })
        assertTrue("the word asked for still comes", "h1" in queue)
        assertTrue("and so do ordinary words", queue.count { it.startsWith("f") } >= 3)
    }

    /** From the second day on, words come back in their other direction, and share what the sentences leave. */
    @Test
    fun wordsKeepComingEveryDayWhileLessonSentencesWait() = runBlocking {
        installFrequency(words("f", Level.A2, 200))
        val sentences = (1..90).map {
            Entry(
                id = "ls-a2-time-$it", type = EntryType.Sentence, level = Level.A2, term = "Phrase $it.", en = listOf("Sentence $it."),
                tags = listOf("a2-time"), unlisted = true,
            )
        }
        DeckInstaller(db).install(Deck(id = "sentences", version = 1, name = "Sentences", license = "CC BY-SA 4.0", entries = sentences))
        repo.addLessonSentences(listOf("a2-time"))

        for ((perDay, words) in mapOf(15 to 5, 8 to 2, 2 to 0, 1 to 0)) {
            db.cards().upsertAll(db.cards().all().map { CardEntity(it.entryId, it.direction, priority = it.priority) })
            val days = (1..12).map { n ->
                val now = noon + n * day
                val new = repo.buildQueue(settings.copy(newPerDay = perDay), now = now).filter { it.state == CardState.New }
                db.cards().upsertAll(new.map { it.copy(state = CardState.Review, introducedAt = now, lastReview = now, due = now + 60 * day, reps = 1, stability = 60.0, difficulty = 5.0) })
                assertEquals(perDay, new.size)
                new
            }
            val firstMet = days.map { new -> new.count { !it.entryId.startsWith("ls-") && it.direction == Direction.Recognition } }
            assertTrue("$perDay a day: $firstMet", firstMet.all { it >= words })
            assertTrue("$perDay a day: $firstMet", firstMet.sum() >= perDay * 12 / 4)
            val share = if (perDay >= 3) perDay / 3 * 12 else perDay * 12 / 3
            assertEquals("a third of them are sentences", share, days.sumOf { new -> new.count { it.entryId.startsWith("ls-") } })
        }
    }

    /** With listening cards there are three directions, and a word not met yet has its turn every third day. So has a sentence. */
    @Test
    fun aSentenceNeverTakesEveryTurnOfTheNewWords() = runBlocking {
        installFrequency(words("f", Level.A2, 100))
        val sentences = (1..40).map {
            Entry(id = "ls-$it", type = EntryType.Sentence, level = Level.A2, term = "Phrase $it.", en = listOf("Sentence $it."), tags = listOf("a2-time"), unlisted = true)
        }
        DeckInstaller(db).install(Deck(id = "sentences", version = 1, name = "Sentences", license = "CC BY-SA 4.0", entries = sentences))
        repo.addLessonSentences(listOf("a2-time"))
        repo.addListeningCards()
        // Words met before, with their other directions still to come.
        for (n in 1..40) startYesterday("f$n")

        for (perDay in 1..2) {
            val three = settings.copy(newPerDay = perDay, listeningCards = true)
            val started = (1..18).flatMap { n ->
                val now = noon + (18 * perDay + n) * day
                val new = repo.buildQueue(three, now = now).filter { it.state == CardState.New }
                db.cards().upsertAll(new.map { it.copy(state = CardState.Review, introducedAt = now, lastReview = now, due = now + 60 * day, reps = 1, stability = 60.0, difficulty = 5.0) })
                new
            }
            val (asSentence, asWord) = started.partition { it.entryId.startsWith("ls-") }
            assertEquals("$perDay a day", 6 * perDay, asSentence.size)
            assertTrue("$perDay a day", asWord.count { it.direction == Direction.Recognition } >= 3)
        }
    }

    /** The share is for the words' sake: once there are none, sentences fill the day that Today promises. */
    @Test
    fun sentencesFillADayThatHasNoWordsLeft() = runBlocking {
        val sentences = (1..30).map {
            Entry(id = "ls-$it", type = EntryType.Sentence, level = Level.A2, term = "Phrase $it.", en = listOf("Sentence $it."), tags = listOf("a2-time"), unlisted = true)
        }
        DeckInstaller(db).install(Deck(id = "sentences", version = 1, name = "Sentences", license = "CC BY-SA 4.0", entries = sentences))
        repo.addLessonSentences(listOf("a2-time"))
        val b2 = settings.copy(newPerDay = 9, levels = setOf(Level.B2), startLevel = Level.B2, mixEasierWords = false)
        assertEquals(9, repo.buildQueue(b2, now = noon).size)
        repo.prioritise("w1")
        assertEquals(setOf("w1"), repo.buildQueue(b2, now = noon).map { it.entryId }.filter { it.startsWith("w") }.toSet())
        assertEquals(9, repo.buildQueue(b2, now = noon).size)
    }

    /** A session left halfway and opened again doesn't start the day's share of sentences once more. */
    @Test
    fun theShareOfSentencesIsTheDaysAndNotTheSessions() = runBlocking {
        val sentences = (1..40).map {
            Entry(id = "ls-$it", type = EntryType.Sentence, level = Level.A2, term = "Phrase $it.", en = listOf("Sentence $it."), tags = listOf("a2-time"), unlisted = true)
        }
        DeckInstaller(db).install(Deck(id = "sentences", version = 1, name = "Sentences", license = "CC BY-SA 4.0", entries = sentences))
        repo.addLessonSentences(listOf("a2-time"))
        val nine = settings.copy(newPerDay = 9)
        var started = 0
        repeat(9) {
            val next = repo.buildQueue(nine, now = noon).filter { it.state == CardState.New }.maxBy { it.entryId.startsWith("ls-") }
            if (next.entryId.startsWith("ls-")) started++
            db.cards().upsert(next.copy(state = CardState.Review, introducedAt = noon, lastReview = noon, due = noon + 9 * day, reps = 1))
        }
        assertEquals(3, started)
    }

    /** « être », « homme », « maison », and not only the most frequent words, which are nearly all verbs. */
    @Test
    fun aBeginnersFirstWordsHaveThingsToPictureAmongThem() = runBlocking {
        val opening = NewCardReader.OPENING_WORDS
        // Far down by frequency, as « pain » is.
        installFrequency(
            words("f", Level.A1, 300) + opening.mapIndexed { n, id -> Entry(id = id, type = EntryType.Word, level = Level.A1, term = id, en = listOf(id), rank = 1_000 - n) },
        )
        val a1 = settings.copy(newPerDay = 20, newCardOrder = NewCardOrder.ByFrequency)
        val first = repo.buildQueue(a1, now = noon).map { it.entryId }
        val dealt = listOf("lx-oui-adv") + (opening - "lx-oui-adv")
        assertEquals("« oui » is one of the first phrases", dealt.take(first.size), first)
        assertTrue("no level above", repo.buildQueue(a1.copy(startLevel = Level.B1, mixEasierWords = false), now = noon).none { it.entryId in opening })
        assertTrue("nor a learner's own order", repo.buildQueue(a1.copy(newCardOrder = NewCardOrder.Random), now = noon).map { it.entryId } != first)

        // Someone who has met as many words already goes on by frequency.
        for (n in 1..opening.size) startYesterday("f$n")
        val later = repo.buildQueue(a1, now = noon + day).filter { it.state == CardState.New && it.direction == Direction.Recognition }
        assertTrue(later.isNotEmpty() && later.none { it.entryId in opening })
    }

    /** By their ids in the deck, and for everyone who starts at A1, whichever French they learn. */
    @Test
    fun theOpeningWordsAreInTheDeck() = runBlocking {
        val deck = DeckParser.parse(SourceAssets().read("deck/frequency.json")).entries.associateBy { it.id }
        val opening = NewCardReader.OPENING_WORDS
        assertEquals(opening.distinct(), opening)
        for (id in opening) {
            val entry = deck.getValue(id)
            assertEquals(id, listOf(Level.A1, EntryType.Word, Region.All, false), listOf(entry.level, entry.type, entry.region, entry.unlisted))
        }
    }

    /** Five easier words a day is the usual number, and some learners take three new cards. */
    @Test
    fun easierWordsLeaveRoomForTheLearnersLevel() = runBlocking {
        installFrequency(words("e", Level.A1, 40) + words("c", Level.B2, 40))
        val b2 = settings.copy(startLevel = Level.B2, mixEasierWords = true, easierPerDay = 5)
        suspend fun check(easier: Int, s: Settings, now: Long) {
            val session = repo.buildSession(s, now = now)
            assertEquals("${s.newPerDay} a day", listOf(easier, s.newPerDay - easier), listOf(session.easier.size, session.cards.count { it.entryId.startsWith("c") }))
        }
        // Someone from before easier words followed the pace, or who set the number themselves.
        for ((perDay, easier) in mapOf(1 to 0, 2 to 1, 3 to 2, 8 to 5, 15 to 5)) {
            check(easier, b2.copy(newPerDay = perDay, easierFollowsPace = null), noon)
            check(easier, b2.copy(newPerDay = perDay, easierFollowsPace = false), noon)
        }
        // A third, over three days where a day doesn't divide.
        for ((perDay, easier) in mapOf(1 to 0, 2 to 2, 3 to 3, 8 to 8, 15 to 15, 30 to 15)) {
            val s = b2.copy(newPerDay = perDay)
            val three = (0..2).map { s.mostEasier(perDay, StudyDay(s.dayStartHour).dayNumber(noon + it * 86_400_000L)) }
            assertEquals("$perDay a day", easier, three.sum())
            three.forEachIndexed { n, share -> check(share, s, noon + n * 86_400_000L) }
        }
    }

    @Test
    fun anEasierWordWaitsForTheOneAskedForThatSaysTheSame() = runBlocking {
        val easy = listOf("week-end", "jour").mapIndexed { n, id -> Entry(id = id, type = EntryType.Word, level = Level.B1, term = id, en = listOf(id), rank = 10 - n) }
        val asked = Entry(id = "fin", type = EntryType.Word, level = Level.B2, term = "fin", en = listOf("fin"), rank = 1, variants = listOf(Alternative("week-end", card = "week-end")))
        installFrequency(easy + asked + words("c", Level.B2, 10))
        val b2 = settings.copy(startLevel = Level.B2, levels = setOf(Level.B2), mixEasierWords = true, easierPerDay = 1)
        assertEquals(setOf("week-end"), repo.buildSession(b2, now = noon).easier)
        repo.prioritise("fin")
        val session = repo.buildSession(b2, now = noon)
        assertEquals(setOf("jour"), session.easier)
        assertTrue(session.cards.any { it.entryId == "fin" })
    }

    @Test
    fun topicsChosenFirstComeBeforeEverythingElse() = runBlocking {
        val health = (1..3).map { Entry(id = "h$it", type = EntryType.Word, level = Level.B1, term = "santé$it", en = listOf("health $it")) }
        val work = (1..3).map { Entry(id = "k$it", type = EntryType.Word, level = Level.A2, term = "travail$it", en = listOf("work $it")) }
        DeckInstaller(db).install(
            Deck(
                id = "topics", version = 1, name = "Topics", license = "CC BY-SA 4.0", entries = health + work,
                topics = listOf(
                    Topic(id = "health", title = "Health", summary = "", entries = health.map { it.id }),
                    Topic(id = "work", title = "Work", summary = "", entries = work.map { it.id }),
                ),
            ),
        )
        val focused = settings.copy(topics = setOf("health", "work"))
        // Mixed in, the B1 health words wait behind the easier A2 words.
        assertTrue(repo.buildQueue(focused).none { it.entryId.startsWith("h") })

        // First, they take the first places, and the rest of the day's new cards come as usual.
        val queue = repo.buildQueue(focused.copy(firstTopics = setOf("health")))
        assertEquals(5, queue.size)
        assertEquals(setOf("h1", "h2", "h3"), queue.take(3).map { it.entryId }.toSet())
        // A topic that is no longer focused is not put first.
        assertTrue(repo.buildQueue(settings.copy(firstTopics = setOf("health"))).none { it.entryId.startsWith("h") })
    }

    @Test
    fun aTopicSessionTakesOnlyThatTopicsNewWords() = runBlocking {
        val health = listOf(
            Entry(id = "h1", type = EntryType.Word, level = Level.B1, term = "santé", en = listOf("health")),
            Entry(id = "h2", type = EntryType.Word, level = Level.A1, term = "fièvre", en = listOf("fever")),
            Entry(id = "h3", type = EntryType.Word, level = Level.A2, term = "rhume", en = listOf("cold"), region = Region.Quebec),
            Entry(id = "h4", type = EntryType.Word, level = Level.A2, term = "merde", en = listOf("shit"), unlisted = true),
            Entry(id = "h5", type = EntryType.Word, level = Level.C2, term = "asthénie", en = listOf("asthenia")),
        )
        DeckInstaller(db).install(
            Deck(
                id = "topics", version = 1, name = "Topics", license = "CC BY-SA 4.0", entries = health,
                topics = listOf(Topic(id = "health", title = "Health", summary = "", entries = health.map { it.id } + "w1")),
            ),
        )
        // A word added on purpose outside the topic stays out of it.
        repo.prioritise("w20")
        val learner = settings.copy(levels = setOf(Level.A1, Level.A2, Level.B1), region = Region.France, studyOtherRegion = false)
        val fresh = repo.buildSession(learner, topic = "health", now = noon).cards.filter { it.state == CardState.New }
        assertEquals(setOf("h1", "h2", "w1"), fresh.map { it.entryId }.toSet())

        // One asked for comes in its topic too, whatever its region or level.
        repo.prioritise("h3")
        repo.prioritise("h5")
        val asked = repo.buildSession(learner, topic = "health", now = noon).cards.filter { it.state == CardState.New }
        assertEquals(setOf("h3", "h5", "h1", "h2", "w1"), asked.map { it.entryId }.toSet())
    }

    @Test
    fun wordsAddedOnPurposeComeBeforeTopicsChosenFirst() = runBlocking {
        val health = (1..6).map { Entry(id = "h$it", type = EntryType.Word, level = Level.B1, term = "santé$it", en = listOf("health $it")) }
        DeckInstaller(db).install(
            Deck(
                id = "topics", version = 1, name = "Topics", license = "CC BY-SA 4.0", entries = health,
                topics = listOf(Topic(id = "health", title = "Health", summary = "", entries = health.map { it.id })),
            ),
        )
        repo.prioritise("w20")
        val queue = repo.buildQueue(settings.copy(topics = setOf("health"), firstTopics = setOf("health")))
        assertEquals(5, queue.size)
        assertEquals("w20", queue.first().entryId)
        assertTrue(queue.drop(1).all { it.entryId.startsWith("h") })
    }

    private suspend fun installFrequent(level: Level = Level.A2, count: Int = 20) {
        val words = (1..count).map { Entry(id = "f$it", type = EntryType.Word, level = level, term = "fréquent$it", en = listOf("frequent $it"), rank = it) }
        DeckInstaller(db).install(Deck(id = "frequency", version = 1, name = "Frequency", license = "CC BY-SA 4.0", entries = words))
    }

    @Test
    fun oneNewCardInFiveIsAnExpression() = runBlocking {
        // setUp's twenty entries are in the core deck, the expressions and idioms.
        installFrequent()
        val queue = repo.buildQueue(settings.copy(newPerDay = 10, sharePhrases = false), now = noon).map { it.entryId }
        assertEquals(listOf("f1", "f2", "f3", "f4"), queue.take(4))
        assertTrue(queue[4].startsWith("w"))
        assertEquals(listOf("f5", "f6", "f7", "f8"), queue.subList(5, 9))
        assertTrue(queue[9].startsWith("w"))

        val oneInThree = repo.buildQueue(settings.copy(newPerDay = 6, sharePhrases = false, phraseEvery = 3), now = noon).map { it.entryId.take(1) }
        assertEquals(listOf("f", "f", "w", "f", "f", "w"), oneInThree)
    }

    @Test
    fun theMixCarriesOnFromEarlierDays() = runBlocking {
        installFrequent()
        // Two words started on an earlier day: the next phrase comes after two more words, not four.
        listOf("f1", "f2").forEach { makeReview(it, Direction.Recognition, noon + 30 * day) }
        val queue = repo.buildQueue(settings.copy(directions = StudyDirections.FrenchToEnglish, sharePhrases = false), now = noon).map { it.entryId }
        assertEquals(listOf("f3", "f4"), queue.take(2))
        assertTrue(queue[2].startsWith("w"))
        assertEquals(listOf("f5", "f6"), queue.subList(3, 5))
    }

    /** Sixty words and the core deck's twenty: one new card in four, day after day, until both end together. */
    @Test
    fun aLevelsExpressionsAreSharedOutOverIt() = runBlocking {
        installFrequent(count = 60)
        val learner = settings.copy(newPerDay = 10, directions = StudyDirections.FrenchToEnglish)
        val kinds: List<Pair<Int, Int>> = (0..7).map { d ->
            val today = noon + d * day
            val new = repo.buildQueue(learner, now = today).filter { it.state == CardState.New }
            new.forEach { repo.grade(it, Rating.Easy, learner, 1_000, today) }
            new.count { it.entryId.startsWith("w") } to new.size
        }
        assertEquals(80, kinds.sumOf { it.second })
        assertTrue("$kinds", kinds.all { it.first in 2..3 })
        // Expressions turned off leave the words alone, and nothing waits for them.
        val wordsOnly = repo.buildQueue(learner.copy(decks = setOf("frequency")), now = noon + 9 * day)
        assertTrue(wordsOnly.none { it.state == CardState.New })
    }

    /**
     * With both directions, a word comes back a day after it was met. Those cards take no turn of the words not met yet, or
     * days of expressions alone would follow days of words alone. A session left halfway goes on with the same cards.
     */
    @Test
    fun wordsThatComeBackLeaveTheExpressionsSharedOut() = runBlocking {
        installFrequent(count = 60)
        for (staggered in listOf(true, false)) {
            db.cards().upsertAll(db.cards().all().map { CardEntity(entryId = it.entryId, direction = it.direction) })
            val learner = settings.copy(newPerDay = 10, staggerDirections = staggered)
            // Words met long ago in French only, more than a day has room for.
            val before = if (staggered) (1..12).map { "f$it" } + (1..4).map { "w$it" } else emptyList()
            suspend fun start(card: CardEntity, at: Long) =
                db.cards().upsert(card.copy(state = CardState.Review, introducedAt = at, lastReview = at, due = at + 900 * day, reps = 1, stability = 60.0, difficulty = 5.0))
            for (id in before) start(card(id, Direction.Recognition), noon - 9 * day)
            val met = before.toHashSet()
            val order = StringBuilder()
            for (d in 0..20) {
                val today = noon + d * day
                suspend fun new() = repo.buildQueue(learner, now = today).filter { it.state == CardState.New }
                val all = new()
                all.take(4).forEach { start(it, today) }
                assertEquals("day $d, staggered $staggered", all.drop(4).map { it.entryId }.toSet(), new().map { it.entryId }.toSet())
                all.drop(4).forEach { start(it, today) }
                all.filter { met.add(it.entryId) }.forEach { order.append(it.entryId.first()) }
            }
            assertEquals(80 - before.size, order.length)
            assertEquals("staggered $staggered", "fffw".repeat(12), order.take(48).toString())
        }
    }

    @Test
    fun anEasierLevelsExpressionsComeBeforeAHarderLevelsWords() = runBlocking {
        installFrequent(Level.B1)
        val queue = repo.buildQueue(settings, now = noon).map { it.entryId }
        assertTrue(queue.all { it.startsWith("w") })
    }

    @Test
    fun randomOrderStaysWithinTheLevel() = runBlocking {
        installFrequent(Level.B1)
        repeat(5) {
            val queue = repo.buildQueue(settings.copy(newCardOrder = NewCardOrder.Random), now = noon + it * day)
            assertTrue(queue.all { card -> card.entryId.startsWith("w") })
        }
    }

    @Test
    fun expressionsDoNotComeInAlphabeticalOrder() = runBlocking {
        val queue = repo.buildQueue(settings.copy(newPerDay = 20), now = noon).map { it.entryId }
        assertEquals(20, queue.size)
        assertTrue(queue != queue.sorted())
        assertEquals(queue, repo.buildQueue(settings.copy(newPerDay = 20), now = noon).map { it.entryId })
    }

    private suspend fun freshCount(s: Settings, now: Long = noon) = db.cards().observeFreshCount(
        s.studyDirections.map { it.name }, s.levels.map { it.name }, s.types.map { it.name },
        s.regionsToStudy.map { it.name }, s.decksToStudy, s.topics.toList(),
        staggered = s.staggerDirections && s.directions == StudyDirections.Both,
        dayStart = StudyDay(s.dayStartHour).start(now),
        dayEnd = StudyDay(s.dayStartHour).end(now),
        dueBefore = 0,
        stepsBefore = 0,
        includeMastered = s.reviewMastered,
        sentences = s.lessonCards,
        limit = Int.MAX_VALUE,
    ).first()

    @Test
    fun todaysNewCountIsWhatASessionCanIntroduce() = runBlocking {
        // Every word was started today in its recognition direction, so no production card may
        // start before tomorrow, and the session has no new card to show.
        (1..20).forEach { n ->
            db.cards().upsert(card("w$n", Direction.Recognition).copy(state = CardState.Learning, due = noon + 600_000, lastReview = noon, reps = 1, introducedAt = noon))
        }
        val plenty = settings.copy(newPerDay = 30)
        assertTrue(repo.buildQueue(plenty, now = noon + 1_000).none { it.state == CardState.New })
        assertEquals(0, freshCount(plenty, now = noon + 1_000))
        // Without staggering, a word's other direction still waits for another day.
        assertEquals(0, freshCount(plenty.copy(staggerDirections = false), now = noon + 1_000))
        assertEquals(20, freshCount(plenty, now = noon + day))
    }

    @Test
    fun easierWordsTakeOnlyTheirShareOfNewCards() = runBlocking {
        val harder = (1..20).map { Entry(id = "b$it", type = EntryType.Word, level = Level.B1, term = "b$it", en = listOf("b $it")) }
        DeckInstaller(db).install(Deck(id = "frequency", version = 1, name = "Frequency", license = "CC BY-SA 4.0", entries = harder))
        // A number the learner has set. Otherwise the share changes from day to day.
        val b1 = settings.copy(startLevel = Level.B1, easierFollowsPace = false)

        val off = repo.buildQueue(b1.copy(mixEasierWords = false))
        assertEquals(5, off.size)
        assertTrue("easier words stay out unless asked for", off.none { it.entryId.startsWith("w") })

        val on = repo.buildQueue(b1.copy(mixEasierWords = true, easierPerDay = 2))
        assertEquals(5, on.size)
        assertEquals(2, on.count { it.entryId.startsWith("w") })

        // The session says which cards are easier words, so the review screen can label them.
        val session = repo.buildSession(b1.copy(mixEasierWords = true, easierPerDay = 2))
        assertEquals(session.cards.filter { it.entryId.startsWith("w") }.map { it.entryId }.toSet(), session.easier)
    }

    /** [n] words of [level] in the frequency deck, « [prefix]1 » the commonest. */
    private fun words(prefix: String, level: Level, n: Int) =
        (1..n).map { Entry(id = "$prefix$it", type = EntryType.Word, level = level, term = "$prefix$it", en = listOf("$prefix $it"), rank = it) }

    private suspend fun installFrequency(entries: List<Entry>) =
        DeckInstaller(db).install(Deck(id = "frequency", version = 1, name = "Frequency", license = "CC BY-SA 4.0", entries = entries))

    @Test
    fun theOtherRegionsWordsComeAfterTheLearnersOwn() = runBlocking {
        fun word(id: String, region: Region, rank: Int) =
            Entry(id = id, type = EntryType.Word, level = Level.B1, term = id, en = listOf(id), region = region, rank = rank)
        installFrequency(listOf(word("char", Region.Quebec, 1), word("caisse", Region.France, 2), word("voiture", Region.All, 3)))
        fun order(region: Region) = runBlocking {
            repo.buildQueue(settings.copy(region = region, showOtherRegion = true, levels = setOf(Level.B1), types = setOf(EntryType.Word))).map { it.entryId }
        }
        assertEquals(listOf("caisse", "voiture", "char"), order(Region.France))
        assertEquals(listOf("char", "voiture", "caisse"), order(Region.Quebec))
    }

    @Test
    fun twoWordsForOneThingComeOnDifferentDays() = runBlocking {
        fun word(id: String, rank: Int, card: String? = null) = Entry(
            id = id, type = EntryType.Word, level = Level.B1, term = id, en = listOf(id), rank = rank,
            variants = listOfNotNull(card?.let { Alternative(it, card = it) }),
        )
        installFrequency(listOf(word("week-end", 1), word("fin", 2, card = "week-end"), word("jour", 3), word("nuit", 4), word("soir", 5)))
        val only = settings.copy(newPerDay = 3, levels = setOf(Level.B1), types = setOf(EntryType.Word), directions = StudyDirections.FrenchToEnglish)
        fun day(s: Settings, now: Long) = runBlocking { repo.buildQueue(s, now = now).filter { it.state == CardState.New }.map { it.entryId } }
        assertEquals("the day is still full", listOf("week-end", "jour", "nuit"), day(only, noon))
        assertEquals("nothing is held back for good", setOf("week-end", "fin", "jour", "nuit", "soir"), day(only.copy(newPerDay = 5), noon).toSet())

        // One of the pair was answered today: the other waits until tomorrow.
        val met = db.cards().forEntry("week-end").single { it.direction == Direction.Recognition }
        db.cards().upsertAll(listOf(met.copy(state = CardState.Review, introducedAt = noon, lastReview = noon, due = noon + 9 * day, stability = 9.0, difficulty = 5.0, reps = 1)))
        assertEquals(listOf("jour", "nuit"), day(only, noon + 60_000))
        assertEquals("fin", day(only, noon + day).first())

        // A word the learner asked for comes when they asked.
        repo.prioritise("fin")
        assertEquals("fin", day(only, noon + 60_000).first())
    }

    /** Only one card of a pair names the other, and either of them can come first. */
    @Test
    fun aPairIsKeptApartWhicheverCardHasTheLink() = runBlocking {
        fun word(id: String, rank: Int, same: String? = null, synonym: String? = null) = Entry(
            id = id, type = EntryType.Word, level = Level.B1, term = id, en = listOf(id), rank = rank,
            variants = listOfNotNull(same?.let { Alternative(it, card = it) }), synonyms = listOfNotNull(synonym?.let { Alternative(it, card = it) }),
        )
        installFrequency(
            listOf(
                word("char", 1, same = "voiture"), word("voiture", 2), word("ordi", 3, synonym = "ordinateur"), word("ordinateur", 4),
                word("bagnole", 6, synonym = "auto"), word("auto", 5), word("jour", 7), word("nuit", 8),
            ),
        )
        val five = settings.copy(newPerDay = 5, levels = setOf(Level.B1), types = setOf(EntryType.Word), directions = StudyDirections.FrenchToEnglish)
        assertEquals(listOf("char", "ordi", "auto", "jour", "nuit"), repo.buildQueue(five, now = noon).filter { it.state == CardState.New }.map { it.entryId })

        // « Voiture » doesn't say that « char » was answered today, but « char » does.
        repo.grade(card("char", Direction.Recognition), Rating.Easy, five, 1_000, now = noon)
        assertFalse("voiture" in repo.buildQueue(five, now = noon + 60_000).map { it.entryId })
    }

    /** As with the words of the lesson on the weekend, which teaches both. */
    @Test
    fun aPairAskedForTogetherStillTakesTwoDays() = runBlocking {
        fun word(id: String, rank: Int, card: String? = null) = Entry(
            id = id, type = EntryType.Word, level = Level.B1, term = id, en = listOf(id), rank = rank,
            variants = listOfNotNull(card?.let { Alternative(it, card = it) }),
        )
        installFrequency(listOf(word("week-end", 1), word("fin", 2, card = "week-end"), word("sport", 3), word("jour", 4), word("nuit", 5), word("soir", 6)))
        val few = settings.copy(newPerDay = 4, levels = setOf(Level.B1), types = setOf(EntryType.Word))
        fun new(now: Long) = runBlocking { repo.buildQueue(few, now = now).filter { it.state == CardState.New } }
        repo.prioritiseAll(listOf("week-end", "fin", "sport"))
        assertEquals(listOf("week-end", "sport", "jour", "nuit"), new(noon).map { it.entryId })

        // The learner stops after the first card and comes back later that day.
        repo.grade(card("week-end", Direction.Recognition), Rating.Easy, few, 1_000, now = noon)
        assertEquals(listOf("sport", "jour", "nuit"), new(noon + 60_000).map { it.entryId })

        // The other direction of the first word doesn't hold the second one back another day.
        assertTrue(new(noon + day).any { it.entryId == "fin" })
    }

    @Test
    fun easierWordsFollowTheSameRulesAsOtherNewWords() = runBlocking {
        fun word(id: String, rank: Int, region: Region = Region.All, card: String? = null) = Entry(
            id = id, type = EntryType.Word, level = Level.B1, term = id, en = listOf(id), region = region, rank = rank,
            variants = listOfNotNull(card?.let { Alternative(it, card = it) }),
        )
        installFrequency(
            listOf(word("char", 9, Region.Quebec), word("week-end", 8), word("fin", 7, card = "week-end"), word("jour", 6)) + words("c", Level.B2, 10),
        )
        val b2 = settings.copy(startLevel = Level.B2, levels = setOf(Level.B2), mixEasierWords = true, easierPerDay = 2, region = Region.France)
        assertEquals("the other region's come last in a level", listOf("week-end", "fin", "jour", "char"), repo.untriaged(b2, limit = 4))
        assertEquals("a pair on two days", setOf("week-end", "jour"), repo.buildSession(b2, now = noon).easier)
        assertEquals("the other region's first in Québec", "char", repo.untriaged(b2.copy(region = Region.Quebec), limit = 1).single())
    }

    @Test
    fun easierWordsStartJustBelowTheLearnersLevelWithTheRarest() = runBlocking {
        installFrequency(words("a", Level.A1, 5) + words("b", Level.B1, 5) + words("c", Level.B2, 5))
        val b2 = settings.copy(startLevel = Level.B2, mixEasierWords = true)
        assertEquals(listOf("b5", "b4", "b3"), repo.untriaged(b2, limit = 3))
        assertEquals("A2 comes after all of B1", "w", repo.untriaged(b2, limit = 6).last().take(1))
    }

    @Test
    fun anEasierWordNotKnownFollowsInTheOtherDirection() = runBlocking {
        installFrequency(words("b", Level.B1, 5))
        val b1 = settings.copy(startLevel = Level.B1)
        val (_, undo) = repo.grade(card("w1", Direction.Recognition), Rating.Again, b1, 1_000, now = noon)
        assertEquals(ASKED, card("w1", Direction.Production).priority)
        assertTrue(repo.undo(undo))
        assertEquals(0, card("w1", Direction.Production).priority)
        assertEquals(0, card("w1", Direction.Recognition).priority)

        // Known words, and words at the learner's own level, go on as before.
        repo.grade(card("w2", Direction.Recognition), Rating.Good, b1, 1_000, now = noon)
        repo.grade(card("b1", Direction.Recognition), Rating.Again, b1, 1_000, now = noon)
        assertEquals(0, card("w2", Direction.Production).priority)
        assertEquals(0, card("b1", Direction.Production).priority)
    }

    @Test
    fun tenEasierWordsKnownAtOnceOfferToMarkTheRest() = runBlocking {
        installFrequency(words("a", Level.A2, 20) + words("b", Level.B1, 5))
        val b1 = settings.copy(startLevel = Level.B1)
        (1..9).forEach { repo.grade(card("a$it", Direction.Recognition), Rating.Easy, b1, 1_000, now = noon + it) }
        assertNull(repo.knownLevel(b1))
        // One tap on « I know it » counts too.
        repo.setFlag("a10", Flag.Mastered, b1)
        assertEquals(KnownLevel(Level.A2, 30), repo.knownLevel(b1))
        // A card copied from a shared one has no reviews of its own, and says nothing either way.
        db.cards().upsertAll(listOf(card("w20", Direction.Recognition).copy(state = CardState.Review, stability = 20.0, difficulty = 5.0, due = noon + 9 * day, lastReview = noon + day, reps = 6)))
        assertEquals(KnownLevel(Level.A2, 29), repo.knownLevel(b1))
        repo.reset("w20")
        assertEquals(Offer.KnownWords(KnownLevel(Level.A2, 30)), repo.offer(b1))
        assertNull(repo.offer(b1.copy(declinedOffers = setOf("known-A2"))))

        repo.grade(card("a11", Direction.Recognition), Rating.Good, b1, 1_000, now = System.currentTimeMillis() + day)
        assertNull("the run is broken", repo.knownLevel(b1))
    }

    @Test
    fun theNextLevelIsOfferedOnceMostWordsAreStarted() = runBlocking {
        installFrequency(words("b", Level.B1, 5) + words("c", Level.B2, 5))
        val a2 = settings.copy(startLevel = Level.A2)
        (1..15).forEach { makeReview("w$it", Direction.Recognition, noon) }
        assertNull(repo.nextLevel(a2))
        makeReview("w16", Direction.Recognition, noon)
        assertEquals(NextLevel(Level.A2, Level.B1, percent = 80), repo.nextLevel(a2))
        // A learner far past their setting is offered the level that fits, not each one in between.
        (1..5).forEach { makeReview("b$it", Direction.Recognition, noon) }
        val next = NextLevel(Level.A2, Level.B2, percent = 80)
        assertEquals(next, repo.nextLevel(a2))
        assertEquals(Offer.HigherLevel(next), repo.offer(a2))
        // Turned down once, it doesn't come back.
        assertNull(repo.offer(a2.copy(declinedOffers = setOf("level-B2"))))
    }

    @Test
    fun newWordsAndOtherDirectionsShareTheDay() = runBlocking {
        suspend fun fresh(perDay: Int, now: Long = noon + day) = repo.buildQueue(settings.copy(newPerDay = perDay), now = now)
            .filter { it.state == CardState.New }.groupingBy { it.direction }.eachCount()
        (1..8).forEach {
            db.cards().upsert(card("w$it", Direction.Recognition).copy(state = CardState.Review, stability = 5.0, difficulty = 5.0, due = noon + 5 * day, lastReview = noon, reps = 1, introducedAt = noon))
        }
        assertEquals(mapOf(Direction.Production to 3, Direction.Recognition to 3), fresh(6))
        val oneADay = listOf(fresh(1), fresh(1, noon + 2 * day))
        assertEquals("one a day goes to each in turn", setOf(mapOf(Direction.Production to 1), mapOf(Direction.Recognition to 1)), oneADay.toSet())
        // With few words to come back, the day fills up with new ones.
        assertEquals(mapOf(Direction.Production to 8, Direction.Recognition to 12), fresh(20))
    }

    @Test
    fun aWordAskedForKeepsItsOtherDirectionWhileOthersWait() = runBlocking {
        suspend fun fresh(settings: Settings) = repo.buildQueue(settings, now = noon + day).filter { it.state == CardState.New }.map { it.entryId to it.direction }
        installFrequency(words("f", Level.A2, 20))
        // A long list ticked on the easier words page, of which two were met yesterday.
        repo.prioritiseAll((1..20).map { "f$it" })
        startYesterday("f1")
        startYesterday("f2")
        val six = fresh(settings.copy(newPerDay = 6))
        assertEquals(setOf("f1", "f2"), six.filter { it.second == Direction.Production }.map { it.first }.toSet())
        assertEquals("new words keep coming", 4, six.count { it.second == Direction.Recognition })

        // Topics to start with don't push it back either.
        val health = (1..10).map { Entry(id = "h$it", type = EntryType.Word, level = Level.A2, term = "sante$it", en = listOf("health $it")) }
        DeckInstaller(db).install(
            Deck(
                id = "topics", version = 1, name = "Topics", license = "CC BY-SA 4.0", entries = health,
                topics = listOf(Topic(id = "health", title = "Health", summary = "", entries = health.map { it.id })),
            ),
        )
        (3..20).forEach { repo.unprioritise("f$it") }
        val topics = fresh(settings.copy(newPerDay = 6, topics = setOf("health"), firstTopics = setOf("health")))
        assertEquals(setOf("f1", "f2"), topics.filter { it.second == Direction.Production }.map { it.first }.toSet())
        assertEquals(4, topics.count { it.first.startsWith("h") })
    }

    @Test
    fun aWordMetFarDownALongListComesBackToo() = runBlocking {
        installFrequency(words("f", Level.A2, 60))
        repo.prioritiseAll((1..60).map { "f$it" })
        startYesterday("f58")
        startYesterday("f59")
        for (order in NewCardOrder.entries) {
            val queue = repo.buildQueue(settings.copy(newPerDay = 6, newCardOrder = order), now = noon + day).filter { it.state == CardState.New }
            assertEquals("$order", setOf("f58", "f59"), queue.filter { it.direction == Direction.Production }.map { it.entryId }.toSet())
            assertEquals("$order", 4, queue.count { it.direction == Direction.Recognition })
        }
    }

    @Test
    fun wordsComingBackAfterMovingUpGoBetweenTheNewOnes() = runBlocking {
        installFrequency(words("b", Level.B1, 20))
        (1..20).forEach { startYesterday("w$it") }
        repo.scopeChanged(settings, settings.withStartLevel(Level.B1))
        val b1 = settings.copy(startLevel = Level.B1, newPerDay = 6, mixEasierWords = false)
        val (met, unmet) = Direction.Production to Direction.Recognition
        assertEquals(listOf(met, unmet, met, unmet, met, unmet), repo.buildQueue(b1, now = noon + day).filter { it.state == CardState.New }.map { it.direction })
        val oneADay = listOf(1, 2).map { repo.buildQueue(b1.copy(newPerDay = 1), now = noon + it * day).single { card -> card.state == CardState.New }.direction }
        assertEquals(setOf(met, unmet), oneADay.toSet())
    }

    @Test
    fun wordsStartedBeforeMovingUpKeepTheirOtherDirection() = runBlocking {
        installFrequency(words("b", Level.B1, 20))
        db.cards().upsert(card("w1", Direction.Recognition).copy(state = CardState.Review, stability = 5.0, difficulty = 5.0, due = noon + 5 * day, lastReview = noon, reps = 1, introducedAt = noon))
        repo.scopeChanged(settings, settings.withStartLevel(Level.B1))
        val b1 = settings.copy(startLevel = Level.B1, levels = setOf(Level.A2, Level.B1), mixEasierWords = false)
        val queue = repo.buildQueue(b1, now = noon + day).filter { it.state == CardState.New }
        assertEquals("w1" to Direction.Production, queue.first().let { it.entryId to it.direction })
        assertTrue("the rest are the new level's words", queue.drop(1).all { it.entryId.startsWith("b") })

        repo.scopeChanged(b1, b1.withStartLevel(Level.A2))
        assertEquals("moving down changes nothing", 0, card("w2", Direction.Production).priority)
    }

    /** Nobody asked for the card that moving up puts first, so it goes by the learner's region like any other. */
    @Test
    fun aRegionTurnedOffTakesTheOtherDirectionsOfItsWordsToo() = runBlocking {
        val ville = Entry(id = "q1", type = EntryType.Word, level = Level.A2, term = "dépanneur", en = listOf("convenience store"), region = Region.Quebec)
        val asked = ville.copy(id = "q2", term = "tuque", en = listOf("winter hat"))
        DeckInstaller(db).install(Deck(id = "frequency", version = 1, name = "Frequency", license = "CC BY-SA 4.0", entries = listOf(ville, asked)))
        startYesterday("q1")
        startYesterday("w1")
        repo.prioritise("q2")
        startYesterday("q2")
        val both = settings.copy(studyOtherRegion = true, newPerDay = 20, mixEasierWords = false)
        val b1 = both.withStartLevel(Level.B1)
        val one = b1.copy(studyOtherRegion = false)
        suspend fun first(settings: Settings) = repo.buildQueue(settings, now = noon + day).filter { it.priority > 0 }.map { it.entryId }.toSet()

        repo.scopeChanged(both, b1)
        assertEquals(setOf("q1", "q2", "w1"), first(b1))
        repo.scopeChanged(b1, one)
        assertEquals(setOf("q2", "w1"), first(one))
        assertEquals(0, card("q1", Direction.Production).priority)
        repo.scopeChanged(one, b1)
        assertEquals(setOf("q1", "q2", "w1"), first(b1))

        // Moving up with the region off leaves its words alone.
        repo.unprioritise("q1")
        repo.scopeChanged(both.copy(studyOtherRegion = false), one)
        assertEquals(0, card("q1", Direction.Production).priority)
    }

    @Test
    fun easierWordsAreOfTheCardTypesStudied() = runBlocking {
        installFrequency(listOf(EntryType.Word, EntryType.Expression).flatMap { type -> (1..10).map { Entry(id = "$type$it", type = type, level = Level.B1, term = "$type$it", en = listOf("$it")) } } + words("c", Level.B2, 20))
        val words = settings.copy(startLevel = Level.B2, newPerDay = 20, mixEasierWords = true, types = setOf(EntryType.Word))
        val easier = repo.buildSession(words, now = noon).easier
        assertTrue("$easier", easier.isNotEmpty() && easier.none { it.startsWith("Expression") })
        assertEquals(emptySet<String>(), repo.buildSession(words.copy(types = setOf(EntryType.Construction)), now = noon).easier)
        assertTrue("sorting goes through every type", repo.untriaged(words, limit = 20).any { it.startsWith("Expression") })
    }

    @Test
    fun aLevelLeftOutIsStudiedOnceItIsTheLearners() {
        val few = settings.copy(startLevel = Level.A2, levels = setOf(Level.A2))
        assertEquals(setOf(Level.A2, Level.B1), few.withStartLevel(Level.B1).levels)
        assertEquals(setOf(Level.A2), few.withStartLevel(Level.A2).levels)
    }

    private suspend fun card(id: String, direction: Direction) = db.cards().forEntry(id).first { it.direction == direction }

    /** Met on the day before `noon + day`, and not due again for a while. */
    private suspend fun startYesterday(id: String) =
        db.cards().upsert(card(id, Direction.Recognition).copy(state = CardState.Review, stability = 5.0, difficulty = 5.0, due = noon + 5 * day, lastReview = noon, reps = 1, introducedAt = noon))

    private suspend fun makeReview(id: String, direction: Direction, due: Long, state: CardState = CardState.Review) =
        db.cards().upsert(card(id, direction).copy(state = state, stability = 5.0, difficulty = 5.0, due = due, lastReview = due - 86_400_000L, reps = 3, introducedAt = 1L))

    private suspend fun logReview(stateBefore: CardState, at: Long) =
        db.reviews().insert(ReviewEntity(entryId = "w20", direction = Direction.Recognition, reviewedAt = at, rating = 3, stateBefore = stateBefore, intervalMinutes = 10, durationMs = 1_000))

    @Test
    fun cardsHalfwayThroughTheirStepsStayWhenTheReviewLimitIsReached() = runBlocking {
        val now = noon
        makeReview("w1", Direction.Recognition, now - 60_000, CardState.Relearning)
        (2..5).forEach { makeReview("w$it", Direction.Recognition, now - 86_400_000L) }
        logReview(CardState.Review, now - 1_000)
        val queue = repo.buildQueue(settings.copy(maxReviewsPerDay = 1), now = now).filter { it.state != CardState.New }
        assertEquals(listOf("w1"), queue.map { it.entryId })
    }

    @Test
    fun learningStepsDoNotUseUpTheReviewLimit() = runBlocking {
        val now = noon
        (1..3).forEach { makeReview("w$it", Direction.Recognition, now - 86_400_000L) }
        repeat(5) { logReview(CardState.Learning, now - 1_000) }
        val reviews = repo.buildQueue(settings.copy(maxReviewsPerDay = 3), now = now).filter { it.state == CardState.Review }
        assertEquals(3, reviews.size)
    }

    @Test
    fun onlyOneDirectionOfAWordPerSession() = runBlocking {
        val now = noon
        makeReview("w1", Direction.Recognition, now - 86_400_000L)
        makeReview("w1", Direction.Production, now - 86_400_000L)
        makeReview("w2", Direction.Recognition, now - 86_400_000L)
        val queue = repo.buildQueue(settings, now = now)
        assertEquals(1, queue.count { it.entryId == "w1" })
        // w2's production card is new, but its other direction is already in the session.
        assertEquals(1, queue.count { it.entryId == "w2" })
    }

    @Test
    fun aSessionHoldsAsManyReviewsAsTodaySaysWithListeningCards() = runBlocking {
        // Every word has all three directions due, the most overdue words first. The session takes
        // one direction of each word, and still fills what is left of the daily limit.
        db.cards().addListeningCards()
        val listening = settings.copy(listeningCards = true, maxReviewsPerDay = 10, pauseNewWhenBehind = false, newPerDay = 0)
        for (n in 1..20) for (d in Direction.entries) {
            db.cards().upsert(
                card("w$n", d).copy(
                    state = CardState.Review, stability = 5.0, difficulty = 5.0, due = noon - 10 * day + n * 1_000L,
                    lastReview = noon - 15 * day, reps = 3, introducedAt = 1L,
                ),
            )
        }
        assertEquals(10, repo.observeDueCount(listening, now = noon).first())
        val queue = repo.buildQueue(listening, now = noon)
        assertEquals(10, queue.size)
        assertEquals(10, queue.map { it.entryId }.toSet().size)
    }

    /** Noon on a fixed day, so a minute later is still the same study day wherever the tests run. */
    private val noon = LocalDate.of(2026, 3, 10).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val day = 86_400_000L

    /** The words due today have two more new cards each here, which wait and mustn't take the places of the day's new words. */
    @Test
    fun aSessionHoldsAllTheNewCardsOfTheDayWithListeningCards() = runBlocking {
        (1..10).forEach { makeReview("w$it", Direction.Recognition, noon - 60_000) }
        db.cards().addListeningCards()
        val all = settings.copy(newPerDay = 10, listeningCards = true, staggerDirections = false)
        assertEquals((11..20).map { "w$it" }.toSet(), repo.buildQueue(all, now = noon).filter { it.state == CardState.New }.map { it.entryId }.toSet())
    }

    @Test
    fun aListeningCardComesOnlyWhenOnAndOnceItsWordHasStarted() = runBlocking {
        val plenty = settings.copy(newPerDay = 30, directions = StudyDirections.FrenchToEnglish)
        // w1 was started on an earlier day and isn't due today.
        db.cards().upsert(
            card("w1", Direction.Recognition).copy(
                state = CardState.Review, stability = 5.0, difficulty = 5.0, due = noon + 5 * day, lastReview = noon - 3 * day, reps = 3, introducedAt = 1L,
            ),
        )
        assertTrue(repo.buildQueue(plenty, now = noon).none { it.direction == Direction.Listening })

        val on = plenty.copy(listeningCards = true)
        repo.addListeningCards()
        val queue = repo.buildQueue(on, now = noon)
        assertEquals(listOf("w1"), queue.filter { it.direction == Direction.Listening }.map { it.entryId })
        // A word is never met first by ear.
        assertTrue(queue.filter { it.entryId != "w1" }.all { it.direction == Direction.Recognition })
        assertEquals(20, freshCount(on, now = noon))

        repo.setFlag("w1", Flag.Ignored, on, now = noon)
        assertTrue(repo.buildQueue(on, now = noon).none { it.direction == Direction.Listening })
    }

    @Test
    fun listeningCardsAddedLaterKeepTheWordsFlags() = runBlocking {
        db.cards().deleteAll()
        db.cards().insertIfMissing(
            listOf(
                CardEntity("w1", Direction.Recognition, flag = Flag.Ignored),
                CardEntity("w1", Direction.Production, flag = Flag.Ignored),
                CardEntity("w2", Direction.Recognition, priority = 1),
            ),
        )
        repo.addListeningCards()
        repo.addListeningCards()
        assertEquals(Flag.Ignored, card("w1", Direction.Listening).flag)
        assertEquals(Flag.None, card("w2", Direction.Listening).flag)
        assertEquals(1, card("w2", Direction.Listening).priority)
        assertEquals(CardState.New, card("w2", Direction.Listening).state)
        assertEquals(5, db.cards().all().size)
    }

    @Test
    fun aWordSortedAsNotSureGetsItsListeningCardOnceItIsSettled() = runBlocking {
        val on = settings.copy(newPerDay = 30, directions = StudyDirections.FrenchToEnglish, listeningCards = true)
        // Sorted as Not sure three days ago, before listening cards were turned on.
        repo.setFlag("w1", Flag.Shaky, settings, now = noon - 3 * day)
        repo.addListeningCards()
        assertEquals(Flag.None, card("w1", Direction.Listening).flag)
        // While the word is still shaky, it isn't heard yet.
        assertTrue(repo.buildQueue(on, now = noon).none { it.entryId == "w1" && it.direction == Direction.Listening })

        // Reviewed until it settled: the shaky mark is gone, and the word was never "introduced".
        db.cards().upsert(card("w1", Direction.Recognition).copy(flag = Flag.None, stability = 30.0, due = noon + 20 * day, lastReview = noon - day))
        val queue = repo.buildQueue(on, now = noon)
        assertEquals(1, queue.count { it.entryId == "w1" && it.direction == Direction.Listening })
        assertEquals(20, freshCount(on, now = noon))
    }

    /** Sorted with listening cards on: a word nobody has seen isn't asked by ear in the next three days. */
    @Test
    fun sortingAsNotSureLeavesTheListeningCardForLater() = runBlocking {
        val on = settings.copy(directions = StudyDirections.FrenchToEnglish, listeningCards = true)
        repo.addListeningCards()
        repo.setFlag("w1", Flag.Shaky, on, now = noon)
        assertEquals(CardState.Review, card("w1", Direction.Recognition).state)
        assertEquals(CardEntity("w1", Direction.Listening), card("w1", Direction.Listening))
        assertTrue((1..4).none { n -> repo.buildQueue(on, now = noon + n * day).any { it.entryId == "w1" && it.direction == Direction.Listening } })
        assertEquals(listOf("w1"), repo.undoSort(listOf("w1"), Sort.Unsure))

        // One that is being studied is marked like the others.
        db.cards().upsert(card("w2", Direction.Listening).copy(state = CardState.Review, stability = 30.0, difficulty = 5.0, due = noon + 9 * day, lastReview = noon - day, reps = 3))
        repo.setFlag("w2", Flag.Shaky, on, now = noon)
        assertEquals(Flag.Shaky, card("w2", Direction.Listening).flag)
    }

    @Test
    fun aListeningCardLeftMarkedAsNotSureStillComes() = runBlocking {
        val on = settings.copy(newPerDay = 30, directions = StudyDirections.FrenchToEnglish, listeningCards = true)
        // How an earlier version left it: the word's shaky mark copied onto its new listening card.
        db.cards().upsert(
            card("w1", Direction.Recognition).copy(
                state = CardState.Review, stability = 30.0, difficulty = 5.0, due = noon + 20 * day, lastReview = noon - day, reps = 4, introducedAt = noon - 9 * day,
            ),
        )
        db.cards().upsert(CardEntity("w1", Direction.Listening, flag = Flag.Shaky))
        val listening = repo.buildQueue(on, now = noon).single { it.entryId == "w1" && it.direction == Direction.Listening }
        val (graded, _) = repo.grade(listening, Rating.Good, on, 1_000, now = noon)
        assertEquals(Flag.None, graded.flag)
    }

    @Test
    fun theOtherDirectionWaitsForAnotherDay() = runBlocking {
        makeReview("w1", Direction.Recognition, noon - day)
        makeReview("w1", Direction.Production, noon - day)
        // w2's production card is new and may be introduced once its recognition card is known.
        makeReview("w2", Direction.Recognition, noon - day)
        repo.buildQueue(settings, now = noon).filter { it.state == CardState.Review }
            .forEach { repo.grade(it, Rating.Good, settings, 1_000, now = noon) }

        // A second session the same day: the other direction of w1 and w2 would give the answer away.
        // Room for every new card, so w2's production card would be picked if it were allowed.
        val plenty = settings.copy(newPerDay = 30)
        val later = repo.buildQueue(plenty, now = noon + 60_000)
        assertTrue(later.none { it.entryId == "w1" || it.entryId == "w2" })
        assertEquals(0, repo.observeDueCount(settings, now = noon + 60_000).first())

        val tomorrow = repo.buildQueue(plenty, now = noon + day)
        assertEquals(1, tomorrow.count { it.entryId == "w1" })
        assertEquals(1, tomorrow.count { it.entryId == "w2" })
    }

    @Test
    fun aDirectionThatIsNotStudiedNeverHoldsAWordBack() = runBlocking {
        makeReview("w1", Direction.Recognition, noon - day)
        // Left halfway through its steps before the learner switched to French -> English only.
        makeReview("w1", Direction.Production, noon - day, CardState.Learning)
        val frenchFirst = settings.copy(directions = StudyDirections.FrenchToEnglish)
        assertEquals(listOf(Direction.Recognition), repo.buildQueue(frenchFirst, now = noon).filter { it.entryId == "w1" }.map { it.direction })
    }

    @Test
    fun reviewingASortedWordDoesNotUseUpANewCard() = runBlocking {
        (1..3).forEach { repo.setFlag("w$it", Flag.Shaky, settings, now = noon) }
        // Shaky words come back within three days, so by then all three are due.
        val later = noon + StudyRepository.SHAKY_SPREAD_DAYS * day
        val checks = repo.buildQueue(settings, now = later).filter { it.state == CardState.Review }
        assertEquals(3, checks.size)
        checks.forEach { repo.grade(it, Rating.Good, settings, 1_000, now = later) }
        val fresh = repo.buildQueue(settings, now = later + 60_000).filter { it.state == CardState.New }
        assertEquals(5, fresh.size)
    }

    @Test
    fun todaysCountIsWhatASessionHolds() = runBlocking {
        makeReview("w1", Direction.Recognition, noon - 60_000, CardState.Relearning)
        (2..6).forEach {
            makeReview("w$it", Direction.Recognition, noon - day)
            makeReview("w$it", Direction.Production, noon - day)
        }
        // One review already done today counts against the limit of four.
        db.reviews().insert(ReviewEntity(entryId = "w9", direction = Direction.Recognition, reviewedAt = noon - 1_000, rating = 3, stateBefore = CardState.Review, intervalMinutes = 10, durationMs = 1_000))
        val limited = settings.copy(maxReviewsPerDay = 4)
        val queue = repo.buildQueue(limited, now = noon).filter { it.state != CardState.New }
        // w1 in its steps, then three of the five words, one direction each.
        assertEquals(4, queue.size)
        assertEquals(queue.size, repo.observeDueCount(limited, now = noon).first())
        assertEquals(6, repo.observeDueCount(settings, now = noon).first())
    }

    @Test
    fun forgettingAMasteredWordTakesTheFlagOff() = runBlocking {
        repo.setFlag("w1", Flag.Mastered, settings)
        val (after, _) = repo.grade(card("w1", Direction.Recognition), Rating.Again, settings, 1_000)
        assertEquals(Flag.None, after.flag)
        val (kept, _) = repo.grade(card("w1", Direction.Production), Rating.Good, settings, 1_000)
        assertEquals(Flag.Mastered, kept.flag)
    }

    /** A level marked as known in one evening would fill every day of three weeks, half a year later. */
    @Test
    fun wordsMarkedKnownTogetherComeBackApart() = runBlocking {
        installFrequency((1..600).map { Entry(id = "k$it", type = EntryType.Word, level = Level.A1, term = "connu$it", en = listOf("known $it")) })
        makeReview("k1", Direction.Recognition, noon - day)
        repo.setFlagAll((1..600).map { "k$it" }, Flag.Mastered, settings, now = noon)

        val waits = (2..600).flatMap { db.cards().forEntry("k$it") }.map { (it.due - noon) / day }
        assertTrue("${waits.min()} to ${waits.max()} days", waits.min() >= 150 && waits.max() in 420..620)
        val busiest = waits.groupingBy { it / 30 }.eachCount().values.max()
        assertTrue("$busiest of ${waits.size} in thirty days", busiest < waits.size / 6)

        val answered = (card("k1", Direction.Recognition).due - noon) / day
        assertTrue("an answered card keeps its interval: $answered", answered in 150..220)
    }

    /** At 80% a word marked as known has an interval of 600 days already, and at 70% one of over four years. */
    @Test
    fun aLowRetentionDoesNotSendKnownWordsYearsAway() = runBlocking {
        installFrequency((1..900).map { Entry(id = "k$it", type = EntryType.Word, level = Level.A1, term = "connu$it", en = listOf("known $it")) })
        suspend fun waits(retention: Float, words: IntRange): List<Long> {
            repo.setFlagAll(words.map { "k$it" }, Flag.Mastered, settings.copy(desiredRetention = retention), now = noon)
            return words.flatMap { db.cards().forEntry("k$it") }.map { (it.due - noon) / day }
        }
        val fewer = waits(0.8f, 1..300)
        assertTrue("80%: ${fewer.min()} to ${fewer.max()} days", fewer.min() in 175..220 && fewer.max() in 540..660)
        val fewest = waits(0.7f, 301..600)
        assertTrue("70%: ${fewest.min()} to ${fewest.max()} days", fewest.min() in 175..260 && fewest.max() in 1_200..1_850)
        val more = waits(0.95f, 601..900)
        assertTrue("95%: ${more.min()} to ${more.max()} days", more.min() in 60..85 && more.max() in 180..240)
    }

    @Test
    fun hardWordsAreThoseForgottenTwiceRecently() = runBlocking {
        val now = System.currentTimeMillis()
        fun miss(id: String, at: Long, before: CardState = CardState.Review) = ReviewEntity(
            entryId = id, direction = Direction.Recognition, reviewedAt = at, rating = Rating.Again.grade,
            stateBefore = before, intervalMinutes = 10, durationMs = 1_000,
        )
        // w1: three misses; w2: two; w3: one; w4: two but long ago; w5: two but set aside;
        // w6: "Again" twice while still a new word, which is learning it, not forgetting it. A lesson's sentence is no word.
        DeckInstaller(db).install(
            Deck(
                id = "sentences", version = 1, name = "Sentences", license = "CC BY-SA 4.0",
                entries = listOf(Entry(id = "ls-1", type = EntryType.Sentence, level = Level.A2, term = "Phrase.", en = listOf("Sentence."), tags = listOf("a2-time"))),
            ),
        )
        repeat(4) { db.reviews().insert(miss("ls-1", now - 60_000)) }
        listOf("w1", "w1", "w1", "w2", "w2", "w3", "w5", "w5").forEach { db.reviews().insert(miss(it, now - 60_000)) }
        db.reviews().insert(miss("w6", now - 60_000, CardState.New))
        db.reviews().insert(miss("w6", now - 50_000, CardState.Learning))
        repeat(2) { db.reviews().insert(miss("w4", now - 90L * 86_400_000L)) }
        db.cards().setFlag("w5", Flag.Ignored)

        val hard = db.reviews().observeHardWords(since = now - 30L * 86_400_000L, regions = Region.entries.map { it.name }, limit = 8).first()
        assertEquals(listOf("w1" to 3, "w2" to 2), hard.map { it.id to it.misses })
        assertEquals("mot1", hard.first().term)
    }

    /** An update can mark a word as France's that a learner of Québec's words was forgetting. It pauses, unless they asked for it. */
    @Test
    fun aWordStudyPassesOverIsNotAmongThoseThatSlip() = runBlocking {
        installFrequency(listOf("flemme", "boum").map { Entry(id = it, type = EntryType.Word, level = Level.B2, term = it, en = listOf(it), region = Region.France) })
        val now = System.currentTimeMillis()
        for (id in listOf("w1", "flemme", "boum")) repeat(2) {
            db.reviews().insert(
                ReviewEntity(
                    entryId = id, direction = Direction.Recognition, reviewedAt = now - 60_000, rating = Rating.Again.grade,
                    stateBefore = CardState.Review, intervalMinutes = 10, durationMs = 1_000,
                ),
            )
        }
        repo.prioritise("boum")
        suspend fun slipping(s: Settings) = db.reviews().observeHardWords(now - 86_400_000L, StudyScope(s).regions, limit = 8).first().map { it.id }.toSet()
        val quebec = settings.copy(region = Region.Quebec, studyOtherRegion = false)
        assertEquals(setOf("w1", "boum"), slipping(quebec))
        assertEquals(setOf("w1", "flemme", "boum"), slipping(quebec.copy(studyOtherRegion = true)))
    }

    @Test
    fun studyModesSliceTheSingleQueue() = runBlocking {
        makeReview("w1", Direction.Recognition, noon - day)
        makeReview("w2", Direction.Recognition, noon - day)
        val s = settings.copy(newPerDay = 3, maxReviewsPerDay = 10)

        val reviewsOnly = repo.buildQueue(s, mode = StudyMode.ReviewsOnly, now = noon)
        assertEquals(2, reviewsOnly.size)
        assertTrue(reviewsOnly.all { it.state != CardState.New })

        val newOnly = repo.buildQueue(s, mode = StudyMode.NewOnly, now = noon)
        assertEquals(3, newOnly.size)
        assertTrue(newOnly.all { it.state == CardState.New })

        val all = repo.buildQueue(s, mode = StudyMode.All, now = noon)
        assertEquals(5, all.size)
    }

    @Test
    fun studyingAnIgnoredWordOnPurposeBringsItBack() = runBlocking {
        repo.setFlag("w20", Flag.Ignored, settings)
        repo.setFlag("w19", Flag.Shaky, settings)
        assertTrue("an ignored word isn't in the study queue", "w20" !in repo.observeInQueue().first())
        assertTrue("w19" in repo.observeInQueue().first())
        repo.prioritise("w20")
        repo.prioritiseAll(listOf("w19"))
        assertTrue(db.cards().forEntry("w20").all { it.flag == Flag.None && it.priority == ASKED })
        assertEquals("w20", repo.buildQueue(settings).first { it.state == app.ouilearn.core.srs.CardState.New }.entryId)
        assertTrue("other marks stay", db.cards().forEntry("w19").all { it.flag == Flag.Shaky })
        assertTrue("w20" in repo.observeInQueue().first())
    }

    /** A page that asks as it is drawn would otherwise go through all the cards each time. */
    @Test
    fun everyPageFollowsTheSameQueue() = assertSame(repo.observeInQueue(), repo.observeInQueue())

    @Test
    fun prioritisingManyAtOnceMatchesOneByOne() = runBlocking {
        repo.prioritiseAll(listOf("w18", "w19", "w20"))
        val first = repo.buildQueue(settings).take(3).map { it.entryId }.toSet()
        assertEquals(setOf("w18", "w19", "w20"), first)
        assertTrue(db.cards().forEntry("w17").all { it.priority == 0 })
        repo.prioritiseAll(emptyList())
    }

    @Test
    fun flaggingManyAtOnceMatchesOneByOne() = runBlocking {
        val at = 1_700_000_000_000L
        for (flag in listOf(Flag.Mastered, Flag.Shaky, Flag.Ignored)) {
            db.cards().deleteAll()
            DeckInstaller(db).install(
                Deck(
                    id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0",
                    entries = (1..20).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A2, term = "mot$it", en = listOf("word $it")) },
                ),
            )
            repo.setFlag("w1", flag, settings, now = at)
            repo.setFlagAll(listOf("w2", "w3"), flag, settings, now = at)
            // Each word's due date is spread on its own, so only the rest has to match.
            val byWord = listOf("w1", "w2", "w3").map { id -> db.cards().forEntry(id).sortedBy { it.direction }.map { it.copy(entryId = "", due = 0L) } }
            assertEquals(flag.name, byWord[0], byWord[1])
            assertEquals(flag.name, byWord[0], byWord[2])
            assertTrue(flag.name, byWord[1].all { it.flag == flag })
        }
        repo.setFlagAll(emptyList(), Flag.Mastered, settings)
    }

    @Test
    fun sortedWordsAreSpreadOverSeveralDays() = runBlocking {
        val ids = (1..20).map { "w$it" }
        repo.setFlagAll(ids.take(10), Flag.Shaky, settings, now = noon)
        repo.setFlagAll(ids.drop(10), Flag.Mastered, settings, now = noon)
        val shaky = ids.take(10).flatMap { db.cards().forEntry(it) }.map { (it.due - noon) / day }
        assertTrue(shaky.toString(), shaky.all { it in 1..StudyRepository.SHAKY_SPREAD_DAYS.toLong() })
        assertTrue(shaky.toString(), shaky.toSet().size > 1)
        val mastered = ids.drop(10).flatMap { db.cards().forEntry(it) }.map { (it.due - noon) / day }
        assertTrue(mastered.toString(), mastered.all { it > 150 })
        assertTrue(mastered.toString(), mastered.toSet().size > 1)
        // The same word sorted again lands on the same day, so sorting is repeatable.
        val again = db.cards().forEntry("w1").map { it.due }
        repo.setFlag("w1", Flag.Shaky, settings, now = noon)
        assertEquals(again, db.cards().forEntry("w1").map { it.due })
    }

    @Test
    fun newCardsWaitWhileReviewsPileUp() = runBlocking {
        (1..5).forEach { makeReview("w$it", Direction.Recognition, noon - day) }
        val behind = settings.copy(maxReviewsPerDay = 3)
        assertTrue(repo.observeBehind(behind, now = noon).first())
        val queue = repo.buildQueue(behind, now = noon)
        assertEquals(3, queue.size)
        assertTrue(queue.none { it.state == CardState.New })
        // New-only sessions are paused too, so the count on Today and the session agree.
        assertEquals("asked for alone", 5, repo.buildQueue(behind, mode = StudyMode.NewOnly, now = noon).size)

        val off = behind.copy(pauseNewWhenBehind = false)
        assertEquals(false, repo.observeBehind(off, now = noon).first())
        assertEquals(5, repo.buildQueue(off, now = noon).count { it.state == CardState.New })

        val roomy = settings.copy(maxReviewsPerDay = 5)
        assertEquals(false, repo.observeBehind(roomy, now = noon).first())
        assertEquals(5, repo.buildQueue(roomy, now = noon).count { it.state == CardState.New })
    }

    @Test
    fun todayShowsNewCardsAsPausedWhileReviewsPileUp() = runBlocking {
        val now = System.currentTimeMillis()
        (1..5).forEach { makeReview("w$it", Direction.Recognition, now - day) }
        val store = SettingsRepository(testSettingsStore())
        store.update { it.copy(newPerDay = 5, maxReviewsPerDay = 3) }
        val stats = StatsRepository(db, store)
        val paused = stats.today().first()
        assertEquals(3, paused.dueNow)
        assertEquals(0, paused.newAvailable)
        assertTrue(paused.newPaused)
        assertEquals("a session of new cards alone", 5, paused.newAlone)
        assertEquals(0, paused.newMore)
        store.update { it.copy(pauseNewWhenBehind = false) }
        val open = stats.today().first()
        assertEquals(5, open.newAvailable)
        assertEquals(false, open.newPaused)
    }

    @Test
    fun theButtonsShowWhatTheCardThenGets() = runBlocking {
        makeReview("w1", Direction.Recognition, noon - day)
        val card = card("w1", Direction.Recognition)
        val preview = repo.preview(card, settings, now = noon)
        for (rating in Rating.entries) {
            val (after, _) = repo.grade(card, rating, settings, 1_000, now = noon)
            assertEquals(rating.name, preview.getValue(rating).memory.due, after.due)
            db.cards().upsert(card)
        }
    }

    @Test
    fun aRightAnswerIsNeverFollowedByAShorterWait() = runBlocking {
        for (retention in listOf(0.9f, 0.95f)) {
            val chosen = settings.copy(desiredRetention = retention)
            for (n in 1..20) {
                makeReview("w$n", Direction.Recognition, noon)
                var card = card("w$n", Direction.Recognition)
                var last = 1L
                repeat(8) { round ->
                    // On the day, or some days late.
                    val at = card.due + (round % 3) * day
                    val rating = if ((n + round) % 4 == 0) Rating.Hard else Rating.Good
                    val shown = repo.preview(card, chosen, now = at).getValue(rating)
                    card = repo.grade(card, rating, chosen, 1_000, now = at).first
                    assertEquals(shown.memory.due, card.due)
                    val given = shown.interval.inWholeDays
                    assertTrue("w$n, $rating at $retention: $given days after $last", given >= last)
                    last = given
                }
            }
        }
    }

    @Test
    fun studyDaysCountALateReviewAndTheNextMorningAsADayApart() = runBlocking {
        val evening = LocalDate.of(2026, 3, 9).atTime(22, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val morning = LocalDate.of(2026, 3, 10).atTime(8, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val card = card("w1", Direction.Recognition).copy(state = CardState.Review, stability = 5.0, difficulty = 5.0, due = morning, lastReview = evening, reps = 3)
        val days = repo.scheduler(settings).review(card.memory(), Rating.Good, morning, fuzz = false).memory.stability
        val hours = repo.scheduler(settings.copy(studyDayIntervals = false)).review(card.memory(), Rating.Good, morning, fuzz = false).memory.stability
        val dayLater = repo.scheduler(settings.copy(studyDayIntervals = false))
            .review(card.memory(), Rating.Good, evening + day, fuzz = false).memory.stability
        assertTrue("$days > $hours", days > hours)
        assertEquals(dayLater, days, 1e-9)
    }

    @Test
    fun topicPracticeTakesTheTopicsWordsWhateverTheirState() = runBlocking {
        val health = (1..30).map { Entry(id = "h$it", type = EntryType.Word, level = Level.B1, term = "santé$it", en = listOf("health $it")) }
        DeckInstaller(db).install(
            Deck(
                id = "topics", version = 1, name = "Topics", license = "CC BY-SA 4.0", entries = health,
                topics = listOf(Topic(id = "health", title = "Health", summary = "", entries = health.map { it.id })),
            ),
        )
        // Started words are not due yet, one is ignored: practice still offers the started ones first.
        makeReview("h1", Direction.Recognition, noon + 30 * day)
        makeReview("h2", Direction.Recognition, noon + 30 * day)
        repo.setFlag("h3", Flag.Ignored, settings)
        val cards = repo.practiceSession(settings, "health")
        assertEquals(StudyRepository.PRACTICE_WORDS, cards.size)
        assertEquals(cards.size, cards.map { it.entryId }.toSet().size)
        assertTrue(cards.all { it.entryId.startsWith("h") })
        assertTrue(cards.none { it.entryId == "h3" })
        assertEquals(setOf("h1", "h2"), cards.take(2).map { it.entryId }.toSet())
        assertTrue(cards.drop(2).all { it.state == CardState.New })
    }

    @Test
    fun cardsStudiedWhileTheClockWasAheadDontUseUpTodaysNewCards() = runBlocking {
        val ahead = noon + 3 * day
        repo.buildQueue(settings, now = ahead).forEach { repo.grade(it, Rating.Good, settings, 1_000, now = ahead) }

        // The clock is right again: those five are dated three days from now, and today has its own.
        assertEquals(5, repo.buildQueue(settings, now = noon).count { it.state == CardState.New })
        // On the day they are dated, they are that day's new cards.
        assertTrue(repo.buildQueue(settings, mode = StudyMode.NewOnly, now = ahead + 1_000).isEmpty())
    }

    @Test
    fun reviewsDoneWhileTheClockWasAheadDontUseUpTodaysReviews() = runBlocking {
        (1..6).forEach { makeReview("w$it", Direction.Recognition, noon - day) }
        val s = settings.copy(newPerDay = 0, maxReviewsPerDay = 3, pauseNewWhenBehind = false)
        val ahead = noon + 3 * day
        repo.buildQueue(s, now = ahead).forEach { repo.grade(it, Rating.Good, s, 1_000, now = ahead) }

        assertEquals(3, repo.buildQueue(s, now = noon).size)
        assertEquals(3, repo.observeDueCount(s, noon).first())
        assertTrue(repo.buildQueue(s, now = ahead + 1_000).isEmpty())
    }

    @Test
    fun todayLeavesOutReviewsDatedAfterToday() = runBlocking {
        val now = System.currentTimeMillis()
        val store = SettingsRepository(testSettingsStore())
        store.update { it.copy(newPerDay = 5, dailyGoal = 3) }
        val s = store.current()
        val ahead = now + 3 * day
        repo.buildQueue(s, now = ahead).forEach { repo.grade(it, Rating.Good, s, 1_000, now = ahead) }

        val today = StatsRepository(db, store).today().first()
        assertEquals(0, today.reviewedToday)
        assertEquals(5, today.newAvailable)
    }

    @Test
    fun notSureCanBeUndoneAfterListeningCardsWereAdded() = runBlocking {
        repo.setFlagAll(listOf("w1", "w2"), Flag.Shaky, settings)
        // Turning Listening cards on gives each word a new card without the mark.
        repo.addListeningCards()
        repo.grade(db.cards().forEntry("w2").first { it.direction == Direction.Recognition }, Rating.Good, settings, 1_000)

        assertEquals(listOf("w1"), repo.undoSort(listOf("w1", "w2", "w3"), Sort.Unsure))
        assertTrue(db.cards().forEntry("w1").all { it.state == CardState.New && it.flag == Flag.None })
        assertTrue(db.cards().forEntry("w2").any { it.flag == Flag.Shaky })
    }

    @Test
    fun askingForMoreGoesPastTheDaysNewCards() = runBlocking {
        val s = settings.copy(newPerDay = 3)
        repo.buildQueue(s, now = noon).forEach { repo.grade(it, Rating.Good, s, 1_000, now = noon) }
        val later = noon + 1_000
        assertTrue(repo.buildQueue(s, mode = StudyMode.NewOnly, now = later).isEmpty())

        val more = repo.buildQueue(s, mode = StudyMode.NewOnly, now = later, extra = Extra(fresh = 5))
        assertEquals(5, more.size)
        assertTrue(more.all { it.state == CardState.New })
        // The same queue, further along: what a larger allowance would have brought, in that order.
        assertEquals(repo.buildQueue(s.copy(newPerDay = 8), mode = StudyMode.NewOnly, now = later).map { it.entryId }, more.map { it.entryId })
        // Nothing is stored: the next session is back to the day's allowance.
        assertTrue(repo.buildQueue(s, mode = StudyMode.NewOnly, now = later).isEmpty())
    }

    @Test
    fun askingForMoreReviewsGoesPastTheDailyMaximum() = runBlocking {
        (1..6).forEach { makeReview("w$it", Direction.Recognition, noon - day) }
        val s = settings.copy(maxReviewsPerDay = 2)
        assertEquals(4, repo.observeReviewsHeld(s, now = noon).first())
        assertEquals(2, repo.buildQueue(s, mode = StudyMode.ReviewsOnly, now = noon).size)
        assertEquals(5, repo.buildQueue(s, mode = StudyMode.ReviewsOnly, now = noon, extra = Extra(reviews = 3)).size)
        // New cards stay paused while reviews are held back, even in a batch that asks for them.
        assertTrue(repo.buildQueue(s, now = noon, extra = Extra(fresh = 5)).none { it.state == CardState.New })
        assertEquals(0, repo.observeReviewsHeld(s.copy(maxReviewsPerDay = 10), now = noon).first())
    }

    @Test
    fun cardsStillInAStepAreToldApartFromThoseReady() = runBlocking {
        val minute = 60_000L
        makeReview("w1", Direction.Recognition, noon - minute, CardState.Learning)
        makeReview("w2", Direction.Recognition, noon + 9 * minute, CardState.Relearning)
        makeReview("w3", Direction.Recognition, noon + 5 * minute, CardState.Learning)
        assertEquals(3, repo.observeDueCount(settings, now = noon).first())
        assertEquals(StepsWaiting(2, noon + 5 * minute), repo.observeStepsWaiting(settings, now = noon, clock = { noon }).first())
        assertEquals(StepsWaiting(1, noon + 9 * minute), repo.observeStepsWaiting(settings, now = noon, clock = { noon + 6 * minute }).first())
        assertEquals(StepsWaiting(), repo.observeStepsWaiting(settings, now = noon, clock = { noon + 10 * minute }).first())
    }

    @Test
    fun moreOffersTheReviewsHeldBackFirstThenNewCards() {
        val done = TodayProgress(reviewedToday = 30, dueNow = 0, newAvailable = 0, newToday = 5, streak = Streak(1, 1, true))
        assertTrue(done.more().none)
        assertEquals(Extra(fresh = StudyRepository.MORE_NEW), done.copy(newBeyond = 40).more())
        assertEquals(Extra(fresh = 2), done.copy(newBeyond = 2).more())
        assertEquals(Extra(reviews = StudyRepository.MORE_REVIEWS), done.copy(reviewsHeld = 50, newBeyond = 40).more())
        assertEquals(Extra(reviews = 7), done.copy(reviewsHeld = 7).more(StudyMode.ReviewsOnly))
        assertEquals(Extra(fresh = StudyRepository.MORE_NEW), done.copy(reviewsHeld = 50, newMore = 5).more(StudyMode.NewOnly))
        assertEquals(Extra(fresh = 5), done.copy(dueNow = 3, newMore = 5).more(StudyMode.NewOnly))
        assertTrue(done.copy(newBeyond = 40).more(StudyMode.ReviewsOnly).none)
        // The day's own cards come before anything extra. A card still in a step doesn't hold it up.
        assertTrue(done.copy(dueNow = 3, newBeyond = 40).more().none)
        assertEquals(Extra(fresh = StudyRepository.MORE_NEW), done.copy(dueNow = 3, waiting = 3, newBeyond = 40).more())
        assertTrue(done.copy(newAvailable = 4, newBeyond = 40).more().none)
    }

    @Test
    fun todayTellsWhatIsReadyAndWhatCouldStillBeDone() = runBlocking {
        val now = System.currentTimeMillis()
        (1..5).forEach { makeReview("w$it", Direction.Recognition, now - day) }
        makeReview("w6", Direction.Recognition, now + 60_000, CardState.Learning)
        val store = SettingsRepository(testSettingsStore())
        // The card in its step a minute ahead stays in today.
        store.update {
            it.copy(newPerDay = 0, maxReviewsPerDay = 3, pauseNewWhenBehind = false, dayStartHour = farHour())
        }
        val today = StatsRepository(db, store).today().first()
        // The widget and the reminder keep counting the card in its step; a session shows three now.
        assertEquals(4, today.dueNow)
        assertEquals(1, today.waiting)
        assertEquals(now + 60_000, today.nextStepAt)
        assertEquals(3, today.dueReady)
        assertEquals(2, today.reviewsHeld)
        // Fourteen words not started yet, and the six started ones, whose other direction is still new:
        // with no new cards a day, counted up to one batch of extra cards.
        assertEquals(StudyRepository.MORE_NEW, today.newBeyond)
        assertTrue(today.more().none)

        store.update { it.copy(pauseNewWhenBehind = true) }
        assertEquals(0, StatsRepository(db, store).today().first().newBeyond)
    }

    /** The empty battery of a device that then starts in 2020. */
    @Test
    fun aWordLearnedWhileTheClockHadLostItsDateIsNoOldWord() = runBlocking {
        val word = db.cards().forEntry("w1").first { it.direction == Direction.Recognition }
        for (byDay in listOf(true, false)) {
            val scheduler = repo.scheduler(settings.copy(studyDayIntervals = byDay))
            fun learned(at: Long) = listOf(0L, 600_000L).fold(word.memory()) { memory, later -> scheduler.review(memory, Rating.Good, at + later, fuzz = false).memory }
            val inOrder = scheduler.review(learned(noon - day - 600_000), Rating.Good, noon, fuzz = false).memory
            val lost = scheduler.review(learned(noon - 2_250 * day), Rating.Good, noon, fuzz = false).memory
            assertEquals(inOrder.stability, lost.stability, 0.05)
        }
    }

    /** The sentences of an A2 lesson are no easier words, so they don't use up the places of these. */
    @Test
    fun easierWordsComeAsOftenInSeveralSittings() = runBlocking {
        installFrequency(words("f", Level.B1, 60))
        val sentences = (1..20).map {
            Entry(id = "ls-$it", type = EntryType.Sentence, level = Level.A2, term = "Phrase $it.", en = listOf("Sentence $it."), tags = listOf("a2-time"), unlisted = true)
        }
        DeckInstaller(db).install(Deck(id = "sentences", version = 1, name = "Sentences", license = "CC BY-SA 4.0", entries = sentences))
        repo.addLessonSentences(listOf("a2-time"))
        val b1 = settings.copy(startLevel = Level.B1, levels = setOf(Level.B1), newPerDay = 9, mixEasierWords = true, easierPerDay = 5, easierFollowsPace = false)
        val atOnce = repo.buildQueue(b1, now = noon).map { it.entryId }
        assertEquals(5, atOnce.count { it.startsWith("w") })
        val sat = ArrayList<String>()
        repeat(9) {
            // The sentences first, which is where the count went wrong.
            val next = repo.buildQueue(b1, now = noon).filter { it.state == CardState.New }.maxBy { it.entryId.startsWith("ls-") }
            sat += next.entryId
            db.cards().upsert(next.copy(state = CardState.Review, introducedAt = noon, lastReview = noon, due = noon + 9 * day, reps = 1))
        }
        fun kinds(ids: List<String>) = ids.groupingBy { it.first() }.eachCount()
        assertEquals(kinds(atOnce), kinds(sat))
    }
}
