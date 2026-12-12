/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.data

import android.app.Application
import androidx.room.Room
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class StudyRepositoryTest {
    private lateinit var db: OuiDatabase
    private lateinit var repo: StudyRepository
    private val settings = Settings(newPerDay = 5)

    @Before
    fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), OuiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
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
        assertEquals(20, db.cards().observeLevelProgress(regions).first().single { it.level == "A2" }.total)

        repo.prioritise("s1")
        assertEquals("s1", repo.buildQueue(plenty).first().entryId)
        assertEquals(21, db.cards().observeLevelProgress(regions).first().single { it.level == "A2" }.total)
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

    private suspend fun freshCount(s: Settings, now: Long = noon) = db.cards().observeFreshCount(
        s.directions.directions.map { it.name }, s.levels.map { it.name }, s.types.map { it.name },
        s.regionsToStudy.map { it.name }, s.decksToStudy, s.topics.toList(),
        staggered = s.staggerDirections && s.directions == StudyDirections.Both,
        dayStart = StudyDay(s.dayStartHour).start(now),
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
        val b1 = settings.copy(startLevel = Level.B1)

        val off = repo.buildQueue(b1.copy(mixEasierWords = false))
        assertEquals(5, off.size)
        assertTrue("easier words stay out unless asked for", off.none { it.entryId.startsWith("w") })

        val on = repo.buildQueue(b1.copy(mixEasierWords = true, easierPerDay = 2))
        assertEquals(5, on.size)
        assertEquals(2, on.count { it.entryId.startsWith("w") })
    }

    private suspend fun card(id: String, direction: Direction) = db.cards().forEntry(id).first { it.direction == direction }

    private suspend fun makeReview(id: String, direction: Direction, due: Long, state: CardState = CardState.Review) =
        db.cards().upsert(card(id, direction).copy(state = state, stability = 5.0, difficulty = 5.0, due = due, lastReview = due - 86_400_000L, reps = 3, introducedAt = 1L))

    private suspend fun logReview(stateBefore: CardState, at: Long) =
        db.reviews().insert(ReviewEntity(entryId = "w20", direction = Direction.Recognition, reviewedAt = at, rating = 3, stateBefore = stateBefore, intervalMinutes = 10, durationMs = 1_000))

    @Test
    fun cardsHalfwayThroughTheirStepsStayWhenTheReviewLimitIsReached() = runBlocking {
        val now = System.currentTimeMillis()
        makeReview("w1", Direction.Recognition, now - 60_000, CardState.Relearning)
        (2..5).forEach { makeReview("w$it", Direction.Recognition, now - 86_400_000L) }
        logReview(CardState.Review, now - 1_000)
        val queue = repo.buildQueue(settings.copy(maxReviewsPerDay = 1), now = now).filter { it.state != CardState.New }
        assertEquals(listOf("w1"), queue.map { it.entryId })
    }

    @Test
    fun learningStepsDoNotUseUpTheReviewLimit() = runBlocking {
        val now = System.currentTimeMillis()
        (1..3).forEach { makeReview("w$it", Direction.Recognition, now - 86_400_000L) }
        repeat(5) { logReview(CardState.Learning, now - 1_000) }
        val reviews = repo.buildQueue(settings.copy(maxReviewsPerDay = 3), now = now).filter { it.state == CardState.Review }
        assertEquals(3, reviews.size)
    }

    @Test
    fun onlyOneDirectionOfAWordPerSession() = runBlocking {
        val now = System.currentTimeMillis()
        makeReview("w1", Direction.Recognition, now - 86_400_000L)
        makeReview("w1", Direction.Production, now - 86_400_000L)
        makeReview("w2", Direction.Recognition, now - 86_400_000L)
        val queue = repo.buildQueue(settings, now = now)
        assertEquals(1, queue.count { it.entryId == "w1" })
        // w2's production card is new, but its other direction is already in the session.
        assertEquals(1, queue.count { it.entryId == "w2" })
    }

    /** Noon on a fixed day, so a minute later is still the same study day wherever the tests run. */
    private val noon = LocalDate.of(2026, 3, 10).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val day = 86_400_000L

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
        val tomorrow = noon + day
        val checks = repo.buildQueue(settings, now = tomorrow).filter { it.state == CardState.Review }
        assertEquals(3, checks.size)
        checks.forEach { repo.grade(it, Rating.Good, settings, 1_000, now = tomorrow) }
        val fresh = repo.buildQueue(settings, now = tomorrow + 60_000).filter { it.state == CardState.New }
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

    @Test
    fun hardWordsAreThoseForgottenTwiceRecently() = runBlocking {
        val now = System.currentTimeMillis()
        fun miss(id: String, at: Long, before: CardState = CardState.Review) = ReviewEntity(
            entryId = id, direction = Direction.Recognition, reviewedAt = at, rating = Rating.Again.grade,
            stateBefore = before, intervalMinutes = 10, durationMs = 1_000,
        )
        // w1: three misses; w2: two; w3: one; w4: two but long ago; w5: two but set aside;
        // w6: "Again" twice while still a new word, which is learning it, not forgetting it.
        listOf("w1", "w1", "w1", "w2", "w2", "w3", "w5", "w5").forEach { db.reviews().insert(miss(it, now - 60_000)) }
        db.reviews().insert(miss("w6", now - 60_000, CardState.New))
        db.reviews().insert(miss("w6", now - 50_000, CardState.Learning))
        repeat(2) { db.reviews().insert(miss("w4", now - 90L * 86_400_000L)) }
        db.cards().setFlag("w5", Flag.Ignored)

        val hard = db.reviews().observeHardWords(since = now - 30L * 86_400_000L, limit = 8).first()
        assertEquals(listOf("w1" to 3, "w2" to 2), hard.map { it.id to it.misses })
        assertEquals("mot1", hard.first().term)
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
}
