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
import app.ouilearn.core.placement.FirstWords
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LISTED
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Which cards a session holds and in what order, one rule at a time. */
class SessionRulesTest {
    private lateinit var db: OuiDatabase
    private lateinit var repo: StudyRepository

    private val day = 86_400_000L

    /** The number of this study day can be divided by six, so new words open it when there are fewer than directions. */
    private val noon = noonOf(LocalDate.ofEpochDay(20_520))
    private val settings = Settings(newPerDay = 5, startLevel = Level.A2, mixEasierWords = false)

    @Before
    fun setUp() {
        db = memoryDatabase()
        repo = StudyRepository(db)
    }

    @After
    fun tearDown() = db.close()

    private fun noonOf(date: LocalDate) = date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun entry(id: String, level: Level, rank: Int? = null, type: EntryType = EntryType.Word, same: String? = null, region: Region = Region.All) = Entry(
        id = id, type = type, level = level, term = id, en = listOf("the $id"), rank = rank, region = region,
        variants = listOfNotNull(same?.let { Alternative(it, card = it) }),
    )

    /** [n] words of [level], « [prefix]1 » the commonest. */
    private fun words(prefix: String, level: Level, n: Int) = (1..n).map { entry("$prefix$it", level, rank = it) }

    private fun phrases(prefix: String, level: Level, n: Int) = (1..n).map { entry("$prefix$it", level, rank = it, type = EntryType.Expression) }

    private suspend fun install(deck: String, entries: List<Entry>, topics: Map<String, List<String>> = emptyMap()) {
        DeckInstaller(db).install(
            Deck(id = deck, version = 1, name = deck, license = "CC BY-SA 4.0", entries = entries, topics = topics.map { (id, ids) -> Topic(id = id, title = id, summary = "", entries = ids) }),
        )
    }

    /** [n] sentences of a lesson the learner has passed. */
    private suspend fun passLesson(n: Int) {
        install("sentences", (1..n).map { entry("ls-$it", Level.A2, type = EntryType.Sentence).copy(tags = listOf("a2-time"), unlisted = true) })
        repo.addLessonSentences(listOf("a2-time"))
    }

    private suspend fun card(id: String, direction: Direction = Direction.Recognition) = db.cards().forEntry(id).first { it.direction == direction }

    /** Started at [at], by default yesterday, and due again at [due]. */
    private suspend fun start(id: String, at: Long = noon - day, due: Long = at + 60 * day, direction: Direction = Direction.Recognition, state: CardState = CardState.Review) =
        db.cards().upsert(card(id, direction).copy(state = state, stability = 5.0, difficulty = 5.0, due = due, lastReview = at, reps = 1, introducedAt = at))

    private suspend fun session(s: Settings = settings, now: Long = noon, topic: String? = null, mode: StudyMode = StudyMode.All, extra: Extra = Extra()) =
        repo.buildSession(s, topic, mode, now, extra)

    private fun List<CardEntity>.fresh() = filter { it.state == CardState.New }

    private fun List<CardEntity>.ids() = map { it.entryId }

    private suspend fun fresh(s: Settings = settings, now: Long = noon, topic: String? = null) = session(s, now, topic).cards.fresh().ids()

    // Topics

    @Test
    fun aTopicSessionHoldsCardsOfThatTopicAlone() = runBlocking {
        install("frequency", words("f", Level.A2, 20) + words("e", Level.A1, 5))
        install("topics", words("h", Level.A2, 20), mapOf("health" to (1..20).map { "h$it" }))
        for (id in listOf("f1", "h1")) start(id, at = noon - 9 * day, due = noon - day)
        for (id in listOf("f2", "h2")) start(id, at = noon - 9 * day, due = noon - day, state = CardState.Relearning)
        val easier = settings.copy(mixEasierWords = true)
        val health = session(easier, topic = "health")
        assertEquals(setOf("h1", "h2"), health.cards.filter { it.state != CardState.New }.ids().toSet())
        assertTrue(health.cards.fresh().ids().all { it.startsWith("h") })
        assertEquals("no easier words come with it", emptySet<String>(), health.easier)
        assertEquals(setOf("f1", "h1", "f2", "h2"), session(easier).cards.filter { it.state != CardState.New }.ids().toSet())
    }

    @Test
    fun aTopicSessionHasTheDaysNewCardsAndTenAtLeast() = runBlocking {
        install("frequency", words("f", Level.A2, 20))
        install("topics", words("h", Level.A2, 40), mapOf("health" to (1..40).map { "h$it" }))
        suspend fun count(perDay: Int) = fresh(settings.copy(newPerDay = perDay), topic = "health").size
        assertEquals(10, count(5))
        assertEquals(15, count(15))
        for (n in 1..3) start("f$n", at = noon)
        assertEquals("three were started today", 12, count(15))
        assertEquals(10, count(11))
    }

    @Test
    fun aTopicSessionHasNewCardsWhileTheyArePaused() = runBlocking {
        install("frequency", words("f", Level.A2, 20))
        install("topics", words("h", Level.A2, 20), mapOf("health" to (1..20).map { "h$it" }))
        for (n in 1..9) start("f$n", at = noon - 9 * day, due = noon - day)
        val behind = settings.copy(maxReviewsPerDay = 4)
        assertEquals(emptyList<String>(), fresh(behind))
        assertEquals(10, fresh(behind, topic = "health").size)
    }

    /** The learner chose the topic, and does all of it that is due, however large the pile is elsewhere. */
    @Test
    fun aTopicSessionKnowsNoBreak() = runBlocking {
        install("frequency", words("f", Level.A2, 60))
        install("topics", words("h", Level.A2, 30), mapOf("health" to (1..30).map { "h$it" }))
        for (n in 1..60) start("f$n", at = noon - 40 * day, due = noon - 9 * day)
        for (n in 1..20) start("h$n", at = noon - 40 * day, due = noon - 9 * day)
        db.reviews().insert(ReviewEntity(entryId = "f1", direction = Direction.Recognition, reviewedAt = noon - 40 * day, rating = 3, stateBefore = CardState.Learning, intervalMinutes = 10, durationMs = 1_000))
        val away = settings.copy(dailyGoal = 5)
        assertTrue(session(away).inBatches)
        val spread = Spread.choose(away, noon - 40 * day, perDay = 10, now = noon)
        assertEquals(10, session(spread).cards.size)
        for (s in listOf(away, spread)) {
            val health = session(s, topic = "health")
            assertFalse(health.inBatches)
            assertEquals(20, health.cards.count { it.state == CardState.Review })
            assertEquals(10, health.cards.fresh().size)
        }
    }

    @Test
    fun topicsPutFirstTakeTurnsByName() = runBlocking {
        install("frequency", words("f", Level.A2, 20))
        install("topics", words("k", Level.A2, 9) + words("h", Level.B1, 9), mapOf("work" to (1..9).map { "k$it" }, "health" to (1..9).map { "h$it" }))
        val both = settings.copy(topics = setOf("work", "health"), firstTopics = setOf("work", "health"))
        assertEquals(listOf("h1", "k1", "h2", "k2", "h3"), fresh(both))
    }

    /** Its words are of a harder level, so none of them would come if the topic weren't put first. */
    @Test
    fun aTopicPutFirstFillsTheDayAroundWordsAlreadyIn() = runBlocking {
        install("frequency", words("f", Level.B1, 20))
        install(
            "topics", listOf("both", "h1", "h2", "k1", "k2").mapIndexed { n, id -> entry(id, Level.C1, rank = n + 1) } + words("e", Level.A2, 6),
            mapOf("health" to listOf("both", "h1", "h2"), "work" to listOf("both", "k1", "k2"), "easy" to (1..6).map { "e$it" }),
        )
        val b1 = settings.copy(startLevel = Level.B1)
        val two = b1.copy(topics = setOf("health", "work"), firstTopics = setOf("health", "work"))
        assertEquals("a word of both topics takes one place", setOf("both", "h1", "k1", "h2", "k2"), fresh(two).toSet())

        // Two of its words come as easier ones already, and the places of the topic go to two others.
        val easy = b1.copy(newPerDay = 4, topics = setOf("easy"), firstTopics = setOf("easy"), mixEasierWords = true, easierPerDay = 2, easierFollowsPace = false)
        repeat(10) { d -> assertTrue(fresh(easy.copy(newCardOrder = NewCardOrder.Random), noon + d * day).all { it.startsWith("e") }) }

        repo.prioritise("h1")
        val health = b1.copy(newPerDay = 3, topics = setOf("health"), firstTopics = setOf("health"))
        assertEquals("nor does one asked for take a place of the topic", listOf("h1", "both", "h2"), fresh(health))
    }

    @Test
    fun wordsOfATopicPutFirstComeBackInTurnWithItsNewOnes() = runBlocking {
        install("frequency", words("f", Level.A2, 20))
        install("topics", words("h", Level.A2, 20), mapOf("health" to (1..20).map { "h$it" }))
        for (n in 1..10) start("h$n")
        val s = settings.copy(newPerDay = 4, topics = setOf("health"), firstTopics = setOf("health"))
        assertEquals(listOf("h1", "h11", "h2", "h12"), fresh(s))
    }

    /** The turns of new words and those that come back are for the words asked for, not for a topic put before the rest. */
    @Test
    fun aTopicPutFirstStaysBeforeTheOtherWords() = runBlocking {
        install("frequency", words("f", Level.A2, 20))
        install("topics", words("h", Level.A2, 3), mapOf("health" to listOf("h1", "h2", "h3")))
        for (n in 1..10) start("f$n")
        val s = settings.copy(newPerDay = 6, topics = setOf("health"), firstTopics = setOf("health"))
        assertEquals(listOf("h1", "h2", "h3"), fresh(s).take(3))
    }

    // How many

    @Test
    fun cardsAskedForOnTopComeAfterADayThatWentPastItsNumbers() = runBlocking {
        install("frequency", words("f", Level.A2, 40))
        for (n in 1..9) start("f$n", at = noon - 9 * day, due = noon - day)
        // More than the settings allow now, as when the learner has lowered them since.
        for (n in 11..14) {
            start("f$n", at = noon)
            db.reviews().insert(ReviewEntity(entryId = "f$n", direction = Direction.Recognition, reviewedAt = noon, rating = 3, stateBefore = CardState.Review, intervalMinutes = 10, durationMs = 1_000))
        }
        val lower = settings.copy(newPerDay = 2, maxReviewsPerDay = 2, pauseNewWhenBehind = false)
        assertEquals(emptyList<String>(), session(lower).cards.ids())
        assertEquals(3, session(lower, mode = StudyMode.ReviewsOnly, extra = Extra(reviews = 3)).cards.size)
        assertEquals(3, session(lower, mode = StudyMode.NewOnly, extra = Extra(fresh = 3)).cards.size)
    }

    /** With 50 cards a day as the goal, four new ones a day come back at the learner's word. */
    @Test
    fun theFewNewCardsAfterABreakCountThoseOfEarlierToday() = runBlocking {
        install("frequency", words("f", Level.A2, 120))
        for (n in 1..60) start("f$n", at = noon - 30 * day, due = noon - 9 * day)
        for (n in 61..80) start("f$n", at = noon - 30 * day, due = noon - day, state = CardState.Relearning)
        suspend fun answered(at: Long) = db.reviews().insert(
            ReviewEntity(entryId = "f100", direction = Direction.Recognition, reviewedAt = at, rating = 3, stateBefore = CardState.Learning, intervalMinutes = 10, durationMs = 1_000),
        )
        answered(noon - 30 * day)
        answered(noon - day)
        val back = settings.copy(newPerDay = 10, dailyGoal = 50, afterBreak = noon - 30 * day, newWordsBack = noon - 30 * day)
        val all = session(back)
        assertTrue(all.inBatches)
        assertEquals(4, all.cards.fresh().size)
        assertEquals("within the first cards, those in their steps counted", 4, all.cards.take(50).fresh().size)

        start("f100", at = noon)
        assertEquals(3, fresh(back).size)
        assertEquals("more on top", 5, session(back, extra = Extra(fresh = 2)).cards.fresh().size)
        assertEquals("the usual number in a session of new cards", 9, session(back, mode = StudyMode.NewOnly).cards.size)
    }

    /** The likeliest to be remembered can be the last to have come due. */
    @Test
    fun afterABreakTheReviewsArePickedFromAllThatWait() = runBlocking {
        install("frequency", words("f", Level.A2, 40))
        for (n in 1..30) start("f$n", at = noon - 40 * day, due = noon - (31 - n) * day)
        for (n in 28..30) db.cards().upsert(card("f$n").copy(stability = 200.0))
        db.reviews().insert(ReviewEntity(entryId = "f1", direction = Direction.Recognition, reviewedAt = noon - 40 * day, rating = 3, stateBefore = CardState.Learning, intervalMinutes = 10, durationMs = 1_000))
        val s = settings.copy(dailyGoal = 5, maxReviewsPerDay = 3, directions = StudyDirections.FrenchToEnglish)
        assertEquals(setOf("f28", "f29", "f30"), session(s).cards.ids().toSet())
    }

    // Easier words

    @Test
    fun easierWordsOfEarlierTodayCount() = runBlocking {
        install("frequency", words("f", Level.B1, 40) + words("e", Level.A2, 20))
        passLesson(20)
        val s = settings.copy(startLevel = Level.B1, newPerDay = 9, mixEasierWords = true, easierPerDay = 3, easierFollowsPace = false)
        val atOnce = session(s)
        assertEquals(3, atOnce.easier.size)
        assertEquals("a third of the six that are left", 2, atOnce.cards.count { it.entryId.startsWith("ls-") })
        for (id in atOnce.easier) start(id, at = noon)
        val later = session(s)
        assertEquals(emptySet<String>(), later.easier)
        assertEquals(6, later.cards.fresh().size)
        assertEquals(2, later.cards.count { it.entryId.startsWith("ls-") })
    }

    @Test
    fun easierWordsAndSentencesKeepToThePlacesLeft() = runBlocking {
        install("frequency", words("f", Level.B1, 40) + words("e", Level.A2, 20))
        for (n in 1..8) start("f$n", at = noon)
        val s = settings.copy(startLevel = Level.B1, newPerDay = 9, mixEasierWords = true, easierPerDay = 5, easierFollowsPace = false)
        assertEquals(1, fresh(s).size)
        assertEquals(1, session(s).easier.size)
        passLesson(20)
        assertEquals(1, fresh(s.copy(mixEasierWords = false)).size)
    }

    @Test
    fun anEasierWordComesOnceInADirectionStudiedAndNeverByEar() = runBlocking {
        install("frequency", words("f", Level.B1, 2) + words("e", Level.A2, 12))
        repo.addListeningCards()
        val s = settings.copy(startLevel = Level.B1, newPerDay = 8, mixEasierWords = true, easierPerDay = 5, easierFollowsPace = false, listeningCards = true)
        for (directions in StudyDirections.entries) {
            val session = session(s.copy(directions = directions))
            assertEquals("$directions", 5, session.easier.size)
            val expected = if (directions == StudyDirections.EnglishToFrench) Direction.Production else Direction.Recognition
            assertEquals("$directions", setOf(expected), session.cards.filter { it.entryId in session.easier }.map { it.direction }.toSet())
            assertEquals("$directions", 8, session.cards.ids().toSet().size)
            assertEquals("$directions", 8, session.cards.size)
        }
    }

    /** With no words of their level left, the easier words are also the next ones in the usual order. */
    @Test
    fun aLevelThatIsDoneStillFillsTheDay() = runBlocking {
        install("frequency", words("e", Level.A2, 8))
        val s = settings.copy(startLevel = Level.B1, newPerDay = 8, mixEasierWords = true, easierPerDay = 5, easierFollowsPace = false)
        for (order in NewCardOrder.entries) repeat(10) { assertEquals("$order", 8, fresh(s.copy(newCardOrder = order)).toSet().size) }
    }

    @Test
    fun easierWordsStandBetweenTheOthers() = runBlocking {
        install("frequency", words("f", Level.B1, 40) + words("e", Level.A2, 20))
        val s = settings.copy(startLevel = Level.B1, newPerDay = 9, mixEasierWords = true, easierPerDay = 3, easierFollowsPace = false)
        assertEquals("fefefefff", fresh(s).joinToString("") { it.take(1) })
    }

    /** Easier words have the places that words asked for leave, and one gives way to a word asked for that says the same. */
    @Test
    fun easierWordsGiveWayToWordsAskedFor() = runBlocking {
        install("frequency", words("f", Level.B1, 9) + entry("fin", Level.B1, rank = 10, same = "week-end") + entry("week-end", Level.A2, rank = 2) + entry("jour", Level.A2, rank = 1))
        repo.prioritiseAll((1..5).map { "f$it" } + "fin")
        val s = settings.copy(startLevel = Level.B1, newPerDay = 4, mixEasierWords = true, easierPerDay = 2)
        val full = session(s)
        assertEquals(emptySet<String>(), full.easier)
        assertEquals(listOf("f1", "f2", "f3", "f4"), full.cards.ids().sorted())

        val more = s.copy(newPerDay = 8, easierPerDay = 1)
        val roomy = session(more)
        assertEquals(setOf("jour"), roomy.easier)
        assertEquals(listOf("f1", "f2", "f3", "f4", "f5", "f6", "fin", "jour"), roomy.cards.ids().sorted())
        assertEquals(8, repo.sessionSize(more, only = null, now = noon))
    }

    /** Moving up a level asks for the other direction of many words at once, which is no reason to stop easier ones. */
    @Test
    fun easierWordsStayBesideAskedWordsThatOnlyComeBack() = runBlocking {
        install("frequency", words("f", Level.B1, 20) + words("e", Level.A2, 20))
        for (n in 1..12) start("f$n")
        repo.prioritiseAll((1..12).map { "f$it" })
        val s = settings.copy(startLevel = Level.B1, newPerDay = 6, mixEasierWords = true, easierPerDay = 2, easierFollowsPace = false)
        assertEquals(2, session(s).easier.size)
        repo.prioritiseAll((13..18).map { "f$it" })
        assertEquals(0, session(s).easier.size)
    }

    // Words for one thing

    @Test
    fun aNewWordWaitsWhileItsPairStartsOrComesAsAnEasierWord() = runBlocking {
        install("frequency", listOf(entry("fin", Level.B1, rank = 0, same = "week-end"), entry("week-end", Level.A2, rank = 1)) + words("f", Level.B1, 9))
        val s = settings.copy(startLevel = Level.B1, newPerDay = 3)
        assertEquals("fin", fresh(s).first())
        val easier = session(s.copy(mixEasierWords = true, easierPerDay = 1))
        assertEquals(setOf("week-end"), easier.easier)
        assertEquals(setOf("week-end", "f1", "f2"), easier.cards.ids().toSet())

        start("week-end", at = noon - 9 * day, due = noon - day)
        val reviewed = session(s)
        assertTrue(reviewed.cards.any { it.entryId == "week-end" && it.state == CardState.Review })
        assertEquals("a review keeps nothing back", listOf("fin", "f1", "f2"), reviewed.cards.fresh().ids())

        for ((from, waits) in listOf(noon - day to true, noon - 9 * day to false)) {
            db.cards().upsert(card("week-end").copy(state = CardState.Learning, introducedAt = from, lastReview = from, due = noon - day))
            assertEquals("in its first steps since $from", waits, "fin" !in fresh(s))
        }
    }

    /** « salut » is linked to « bonjour », « au revoir », and « ciao », and one of them has a review on most days. */
    @Test
    fun aWordWithManyPartnersComesWhileTheyAreReviewed() = runBlocking {
        val partners = listOf("bonjour", "au revoir", "ciao")
        install(
            "frequency",
            partners.mapIndexed { n, id -> entry(id, Level.A2, rank = n) } + words("f", Level.A2, 9) +
                Entry(id = "salut", type = EntryType.Word, level = Level.A2, term = "salut", en = listOf("hi"), rank = 0, variants = partners.map { Alternative(it, card = it) }),
        )
        for (id in partners) start(id, at = noon - 9 * day, due = noon - day)
        assertTrue("salut" in fresh(settings))
        db.cards().upsert(card("ciao").copy(lastReview = noon, due = noon + 9 * day))
        assertTrue("and once one was answered today", "salut" in fresh(now = noon + 60_000))
    }

    // Directions

    @Test
    fun wordsThatComeBackHaveTheOddPlace() = runBlocking {
        install("frequency", words("f", Level.A2, 40))
        for (n in 1..20) start("f$n")
        // On a day that new words would open if there were fewer.
        assertEquals(listOf("f1", "f21", "f2", "f22", "f3"), fresh())

        repo.prioritiseAll((1..40).map { "f$it" })
        assertEquals("among the words asked for as well", listOf("f1", "f21", "f2", "f22", "f3"), fresh())
    }

    @Test
    fun withListeningCardsTwoWordsComeBackForEachNewOne() = runBlocking {
        install("frequency", words("f", Level.A2, 40))
        repo.addListeningCards()
        for (n in 1..20) start("f$n")
        val s = settings.copy(newPerDay = 6, listeningCards = true)
        assertEquals(listOf("f1", "f2", "f21", "f3", "f4", "f22"), fresh(s))
    }

    /** As after listening cards were turned on: each word met has two cards to come, and all stand before a harder level. */
    @Test
    fun aLevelOfWordsToComeBackLeavesRoomForNewOnes() = runBlocking {
        install("frequency", words("f", Level.A2, 60) + words("h", Level.B1, 20))
        repo.addListeningCards()
        for (n in 1..60) start("f$n")
        val s = settings.copy(newPerDay = 6, listeningCards = true)
        assertEquals(listOf("h1", "h2"), fresh(s).filter { it.startsWith("h") })
        assertEquals(6, fresh(s).size)
    }

    /** With both directions of a word new at once, in any order. */
    @Test
    fun aWordComesOnceWhenItsDirectionsDontWait() = runBlocking {
        install("frequency", words("f", Level.A2, 20))
        install("core", phrases("p", Level.A2, 5))
        install("topics", words("h", Level.A2, 4), mapOf("health" to (1..4).map { "h$it" }))
        passLesson(4)
        val s = settings.copy(newPerDay = 12, staggerDirections = false)
        repeat(10) {
            val random = fresh(s.copy(newCardOrder = NewCardOrder.Random, topics = setOf("health"), firstTopics = setOf("health")), noon + it * day)
            assertEquals(12, random.size)
            assertEquals(random.distinct(), random)
        }
        val inOrder = fresh(s)
        assertEquals(inOrder.distinct(), inOrder)
        assertEquals(4, inOrder.count { it.startsWith("ls-") })
        assertEquals("one in five is an expression", listOf("f1", "f2", "f3", "f4", "p1"), inOrder.filterNot { it.startsWith("ls-") }.take(5))
    }

    // Sentences

    @Test
    fun sentencesStandBetweenTheWords() = runBlocking {
        install("frequency", words("f", Level.A2, 40))
        passLesson(20)
        assertEquals("flflflfff", fresh(settings.copy(newPerDay = 9)).joinToString("") { it.take(1) })
    }

    /** Listening cards have just been turned on, so there is one for every word already met. */
    @Test
    fun sentencesThatWaitLeaveRoomForWordsNotMetYet() = runBlocking {
        install("frequency", words("f", Level.A2, 200))
        passLesson(40)
        repo.addListeningCards()
        for (n in 1..100) start("f$n", due = noon + 300 * day)
        val new = session(settings.copy(newPerDay = 15, listeningCards = true)).cards.fresh()
        assertEquals(15, new.size)
        assertEquals("a third are sentences", 5, new.count { it.entryId.startsWith("ls-") })
        assertEquals("and one other card in three is a word not met yet", 3, new.count { it.entryId.startsWith("f") && it.direction == Direction.Recognition })
    }

    /** Here words asked for and met already fill the first rows, and the sentences come behind them. */
    @Test
    fun sentencesBehindWordsThatComeBackLeaveRoomForWordsNotMetYet() = runBlocking {
        install("frequency", words("f", Level.A2, 60))
        passLesson(20)
        for (n in 1..20) {
            repo.prioritise("f$n")
            start("f$n")
        }
        val new = session().cards.fresh()
        assertEquals("a third are sentences", 1, new.count { it.entryId.startsWith("ls-") })
        assertEquals("words that come back", 2, new.count { it.direction == Direction.Production })
        assertEquals("words not met yet", 2, new.count { it.entryId.startsWith("f") && it.direction == Direction.Recognition })
    }

    /** A list from a text, of which the harder words were met first: they wait behind the easier ones, and the sentences ahead of all. */
    @Test
    fun sentencesThatWaitLeaveRoomForWordsThatComeBack() = runBlocking {
        install("frequency", words("f", Level.A2, 60) + words("g", Level.B1, 5))
        passLesson(10)
        for (n in 1..60) db.cards().prioritise("f$n", LISTED)
        for (n in 1..5) db.cards().prioritise("g$n", LISTED)
        for (n in 1..5) start("g$n")
        suspend fun back() = session().cards.fresh().count { it.entryId.startsWith("g") }
        assertEquals("sentences not met yet", 2, back())
        for (n in 1..10) start("ls-$n")
        assertEquals("sentences that come back", 2, back())
    }

    /** Sixty words asked for come before the sentences at the same level, and before ordinary words. */
    @Test
    fun sentencesGetTheirThirdBesideManyWordsAskedFor() = runBlocking {
        install("frequency", words("f", Level.A2, 60) + words("e", Level.A1, 60))
        for (n in 1..60) repo.prioritise("f$n")
        val nine = settings.copy(newPerDay = 9)
        val without = fresh(nine)
        passLesson(20)
        val new = fresh(nine)
        assertEquals("flflflfff", new.joinToString("") { it.take(1) })
        assertEquals("the words are the first of those that came before", without.take(6), new.filter { it.startsWith("f") })
        assertEquals("the setting is off", without, fresh(nine.copy(lessonCards = false)))
        for (id in new.filter { it.startsWith("ls-") }) start(id, at = noon)
        assertTrue("their third came earlier today", fresh(nine).none { it.startsWith("ls-") })
    }

    /** Listening cards are on, and every word of the list was met, so three cards of each kind may stand before a sentence. */
    @Test
    fun sentencesGetTheirThirdBesideManyWordsThatComeBack() = runBlocking {
        install("frequency", words("f", Level.A2, 80))
        repo.addListeningCards()
        for (n in 1..60) repo.prioritise("f$n")
        for (n in 1..60) start("f$n")
        passLesson(20)
        for (order in NewCardOrder.entries) {
            val new = fresh(settings.copy(newPerDay = 9, listeningCards = true, newCardOrder = order))
            assertEquals("$order", 9, new.size)
            assertEquals("$order", 3, new.count { it.startsWith("ls-") })
        }
    }

    /** The first words of the list are reviewed today, so their other direction waits. The last ones were met out of order. */
    @Test
    fun wordsReviewedTodayDoNotStandForThoseThatComeBack() = runBlocking {
        install("frequency", words("f", Level.A2, 60))
        for (n in 1..60) db.cards().prioritise("f$n", LISTED)
        for (n in 1..6) start("f$n", at = noon - 9 * day, due = noon - day)
        for (n in 56..60) start("f$n")
        assertEquals(listOf("f56", "f7", "f57", "f8", "f58"), fresh())
    }

    /** With listening cards, a word met has two cards to come and takes one place. */
    @Test
    fun aWordThatComesBackCountsOnce() = runBlocking {
        install("frequency", words("f", Level.A2, 60))
        repo.addListeningCards()
        for (n in 1..60) db.cards().prioritise("f$n", LISTED)
        for (n in (1..3) + (56..60)) start("f$n")
        assertEquals(listOf("f1", "f2", "f4", "f3", "f56", "f5", "f57", "f58", "f6"), fresh(settings.copy(newPerDay = 9, listeningCards = true)))
    }

    /** With three directions, a sentence and a word not met yet both come every third day. Not on the same one, or the word never would. */
    @Test
    fun theDayOfASentenceMovesPastTheDayOfANewWord() = runBlocking {
        install("frequency", words("f", Level.A2, 60))
        passLesson(20)
        repo.addListeningCards()
        for (n in 1..40) start("f$n", due = noon + 300 * day)
        val one = settings.copy(newPerDay = 1, listeningCards = true)
        val met = (0 until 18).map { n ->
            val now = noon + n * day
            session(one, now).cards.fresh().single().also { start(it.entryId, at = now, due = now + 300 * day, direction = it.direction) }
        }
        val (sentences, words) = met.partition { it.entryId.startsWith("ls-") }
        assertEquals(6, sentences.size)
        assertTrue("$words", words.count { it.direction == Direction.Recognition } >= 3)
    }

    // The order of words

    @Test
    fun wordsAskedForComeFirstThenAListThenTheLearnersOwnThenTheirLevel() = runBlocking {
        install("frequency", words("a", Level.A1, 3) + words("f", Level.B1, 2) + words("g", Level.B2, 2) + entry("asked", Level.C2, rank = 99))
        install("core", phrases("p", Level.B1, 1) + phrases("listed", Level.C2, 1) + phrases("q", Level.A1, 1))
        db.entries().upsert(listOf(entry("user-1", Level.C1).toEntity(DeckRepository.CUSTOM_DECK, custom = true, now = 1)))
        db.cards().insertIfMissing(DeckInstaller.newCards("user-1"))
        repo.prioritise("asked")
        db.cards().prioritise("listed1", LISTED)
        val order = fresh(settings.copy(startLevel = Level.B1, newPerDay = 40))
        assertEquals(listOf("asked", "listed1", "user-1"), order.take(3))
        assertEquals("their level", setOf("f1", "f2", "p1"), order.subList(3, 6).toSet())
        assertEquals("the next", setOf("g1", "g2"), order.subList(6, 8).toSet())
        assertEquals("and the easier ones last", setOf("a1", "a2", "a3", "q1"), order.drop(8).toSet())
    }

    @Test
    fun whatTheLearnerPutAwayOrLeftOutNeverComes() = runBlocking {
        install("frequency", words("f", Level.A2, 6) + words("h", Level.C1, 3) + entry("char", Level.A2, rank = 9, region = Region.Quebec))
        install("core", phrases("p", Level.A2, 3))
        start("f1", at = noon - 9 * day, due = noon - day)
        start("f2", at = noon - 9 * day, due = noon - day, state = CardState.Relearning)
        start("f3", at = noon - 9 * day, due = noon - day)
        for (id in listOf("f1", "f2", "f4")) repo.setFlag(id, Flag.Ignored, settings, now = noon - day)
        val s = settings.copy(newPerDay = 40, levels = setOf(Level.A2), types = setOf(EntryType.Word), region = Region.France, studyOtherRegion = false)
        assertEquals(setOf("f3", "f5", "f6"), session(s).cards.ids().toSet())
    }

    // A beginner's first cards

    /** « Bonjour » takes turns with a topic in focus, put first or mixed in, instead of waiting for all its words. */
    @Test
    fun aTopicDoesNotHoldBackTheFirstWords() = runBlocking {
        val said = NewCardReader.FIRST_WORDS
        install("frequency", words("f", Level.A1, 40) + said.filter { it.startsWith("lx-") }.map { entry(it, Level.A1, rank = 500) })
        install("core", phrases("p", Level.A1, 40) + said.filter { !it.startsWith("lx-") }.map { entry(it, Level.A1, type = EntryType.Expression) })
        install("topics", words("h", Level.A1, 40), mapOf("health" to (1..40).map { "h$it" }))
        val a1 = settings.copy(newPerDay = 6, startLevel = Level.A1)
        val first = a1.copy(topics = setOf("health"), firstTopics = setOf("health"))
        assertEquals(listOf("bonjour", "h1", "lx-oui-adv", "h2", "merci", "h3"), fresh(first))
        for (order in listOf(NewCardOrder.ByLevel, NewCardOrder.ByFrequency)) {
            val mixed = fresh(a1.copy(topics = setOf("health"), newCardOrder = order))
            assertEquals("$order", said.take(3), mixed.filterIndexed { i, _ -> i % 2 == 0 })
            assertTrue("$order", mixed.filterIndexed { i, _ -> i % 2 == 1 }.none { it in said })
        }

        assertTrue("above A1", fresh(first.copy(startLevel = Level.A2)).none { it in said })
        assertTrue("without A1", fresh(first.copy(levels = setOf(Level.A2))).none { it in said })
        assertEquals("without expressions", listOf("lx-oui-adv", "h1", "lx-non-adv", "h2", "h3", "h4"), fresh(first.copy(types = setOf(EntryType.Word))))
        assertTrue("without a topic", fresh(a1).none { it == "lx-oui-adv" })
        assertTrue("in a topic's own session", fresh(first, topic = "health").all { it.startsWith("h") })

        start("bonjour")
        repo.setFlag("lx-oui-adv", Flag.Ignored, settings, now = noon)
        repo.prioritise("f9")
        assertEquals("met, left out, or after a word asked for", listOf("f9", "merci", "h1", "lx-non-adv", "h2", "s-il-vous-plait"), fresh(first.copy(directions = StudyDirections.FrenchToEnglish)))
        db.entries().upsert(listOf(entry("user-1", Level.C1).toEntity(DeckRepository.CUSTOM_DECK, custom = true, now = 1)))
        db.cards().insertIfMissing(DeckInstaller.newCards("user-1"))
        assertEquals("after the learner's own", listOf("f9", "user-1", "merci"), fresh(a1.copy(topics = setOf("health"), directions = StudyDirections.FrenchToEnglish)).take(3))
    }

    /** With a topic put first, « bonjour » in English comes once the other first words are met, and not after the whole topic. */
    @Test
    fun aFirstWordComesBackInEnglishBeforeALongTopicEnds() = runBlocking {
        val said = NewCardReader.FIRST_WORDS
        install("core", said.map { entry(it, Level.A1, type = EntryType.Expression) })
        install("topics", words("h", Level.A1, 90), mapOf("health" to (1..90).map { "h$it" }))
        val first = settings.copy(newPerDay = 6, startLevel = Level.A1, topics = setOf("health"), firstTopics = setOf("health"))
        suspend fun greetings(s: Settings = first) = session(s).cards.fresh().filter { it.entryId in said }.map { it.entryId to it.direction }
        for (id in said.dropLast(1)) start(id)
        assertEquals(listOf(said.last() to Direction.Recognition, said[0] to Direction.Production, said[1] to Direction.Production), greetings())
        assertEquals("without English to French", listOf(said.last() to Direction.Recognition), greetings(first.copy(directions = StudyDirections.FrenchToEnglish)))
        start(said.last(), at = noon)
        start(said[0], at = noon)
        assertEquals("met today", listOf(said[1], said[2]), greetings().map { it.first })
    }

    /** Setup teaches « oui », which is then started. A learner who skipped it has it right after « bonjour ». */
    @Test
    fun ouiComesAfterBonjourUnlessSetupTaughtIt() = runBlocking {
        fun deck(id: String) = DeckParser.parse(SourceAssets().read("deck/$id.json"))
        DeckInstaller(db).install(deck("core"))
        DeckInstaller(db).install(deck("frequency"))
        val a1 = settings.copy(newPerDay = 20, startLevel = Level.A1)
        val orders = listOf(NewCardOrder.ByLevel, NewCardOrder.ByFrequency)
        for (region in listOf(Region.France, Region.Quebec)) for (order in orders) {
            val skipped = fresh(a1.copy(region = region, newCardOrder = order))
            assertEquals("$region $order", listOf("bonjour", "lx-oui-adv"), skipped.take(2))
            assertEquals("$region $order", 1, skipped.count { it == "lx-oui-adv" })
            if (order == NewCardOrder.ByLevel) assertTrue("$region: $skipped", "bienvenue-chez-nous" in skipped)
        }
        val usual = fresh(a1)
        val oneInFive = fresh(a1.withPhraseEvery(5))
        assertEquals(listOf("bonjour", "lx-oui-adv"), oneInFive.take(2))

        val card = db.cards().forEntry(FirstWords.id(Level.A1)).first { it.direction == Direction.Recognition }
        repo.grade(card, Rating.Good, a1, durationMs = 1_000, now = noon)
        for (order in orders) {
            val after = fresh(a1.copy(newCardOrder = order))
            assertEquals("$order", "bonjour", after.first())
            assertTrue("$order", "lx-oui-adv" !in after)
        }
        assertEquals("the rest stays as it was", usual.filter { it != "lx-oui-adv" }.take(15), fresh(a1).take(15))
    }

    private val opening = NewCardReader.OPENING_WORDS

    /** The opening words far down by frequency, behind thirty others. */
    private suspend fun installOpening() =
        install("frequency", words("f", Level.A1, 200) + opening.mapIndexed { n, id -> entry(id, Level.A1, rank = 1_000 - n) } + words("g", Level.A2, 30))

    @Test
    fun theOpeningWordsAreForABeginnerWhoLeftNothingOut() = runBlocking {
        installOpening()
        install("core", phrases("p", Level.A2, 30))
        install("topics", emptyList(), mapOf("few" to (1..20).map { "f$it" }))
        val a1 = settings.copy(startLevel = Level.A1, newCardOrder = NewCardOrder.ByFrequency)
        suspend fun among(s: Settings, topic: String? = null) = fresh(s, topic = topic).count { it in opening }
        assertEquals(5, among(a1))
        assertEquals("without the level", 0, among(a1.copy(levels = setOf(Level.A2))))
        assertEquals("without words", 0, among(a1.copy(types = setOf(EntryType.Expression))))
        assertEquals("without the deck", 0, among(a1.copy(decks = setOf("core"))))
        assertEquals("only « oui » and « non » with a topic in focus", setOf("lx-oui-adv", "lx-non-adv"), fresh(a1.copy(topics = setOf("few"))).filter { it in opening }.toSet())
        assertEquals("in a topic", 0, among(a1, topic = "few"))
        assertEquals("in the recommended order", 0, among(a1.copy(newCardOrder = NewCardOrder.ByLevel)))
    }

    @Test
    fun theOpeningWordsAreNewOnesInADirectionStudied() = runBlocking {
        installOpening()
        repo.addListeningCards()
        start(opening[0])
        repo.setFlag(opening[1], Flag.Ignored, settings, now = noon)
        // Answered today in its other direction alone, as a word with that card copied from a shared one.
        start(opening[2], at = noon, direction = Direction.Production)
        val a1 = settings.copy(startLevel = Level.A1, newPerDay = 6, newCardOrder = NewCardOrder.ByFrequency)
        for (directions in StudyDirections.entries) {
            val cards = session(a1.copy(directions = directions, listeningCards = true, staggerDirections = false)).cards
            assertTrue("$directions", cards.all { it.state == CardState.New })
            assertEquals("$directions", opening.subList(3, 6), cards.ids().filter { it in opening.drop(1) }.take(3))
            val expected = if (directions == StudyDirections.EnglishToFrench) setOf(Direction.Production) else directions.directions.toSet()
            assertTrue("$directions", cards.filter { it.entryId in opening.drop(3) }.all { it.direction in expected })
        }
    }

    @Test
    fun wordsAskedForAndTheLearnersOwnComeBeforeTheOpeningWords() = runBlocking {
        installOpening()
        db.entries().upsert(listOf(entry("user-1", Level.C1).toEntity(DeckRepository.CUSTOM_DECK, custom = true, now = 1)))
        db.cards().insertIfMissing(DeckInstaller.newCards("user-1"))
        repo.prioritise("g9")
        assertEquals(listOf("g9", "user-1") + opening.take(3), fresh(settings.copy(startLevel = Level.A1, newCardOrder = NewCardOrder.ByFrequency)))
    }

    /** Eight expressions are lent from the mix of one in five, so the ninth comes after 36 words. */
    @Test
    fun aBeginnerOpensWithExpressions() = runBlocking {
        installOpening()
        install("core", phrases("p", Level.A1, 30))
        val first = fresh(settings.copy(startLevel = Level.A1, newPerDay = 45, sharePhrases = false))
        assertEquals((1..8).map { "p$it" }, first.take(8))
        assertEquals("p9", first[44])
        assertTrue(first.subList(8, 44).none { it.startsWith("p") })
        assertEquals("A2", listOf("g1", "g2", "g3", "g4"), fresh(settings).take(4))
    }

    /** « Oui » is one of them. Then every other card is one until card 150, and what is left is shared out over the rest of the level. */
    @Test
    fun aBeginnersFirstCardsHaveAnExpressionInEveryTwo() = runBlocking {
        installOpening()
        install("core", phrases("p", Level.A1, 130))
        val first = fresh(settings.copy(startLevel = Level.A1, newPerDay = 180)).map { it.startsWith("p") || it == "lx-oui-adv" }
        assertEquals(8 + 71, first.take(150).count { it })
        assertTrue(first.take(8).all { it })
        assertTrue(first.subList(8, 150).chunked(2).all { it.count { p -> p } == 1 })
        assertTrue("$first", first.drop(150).count { it } in 5..6)
    }

    /**
     * The places run apart from the frequency, and a word of the other region or of an easier level still waits.
     * An entry with no place, as before an update's decks are in, comes after those with one, by frequency.
     */
    @Test
    fun theRecommendedOrderGoesByPlace() = runBlocking {
        fun placed(id: String, rank: Int, place: Int?, region: Region = Region.All, level: Level = Level.B1) =
            entry(id, level, rank = rank, region = region).copy(place = place)
        install(
            "frequency",
            listOf(
                placed("third", 1, 3), placed("first", 900, 1), placed("second", 50, 2), placed("later", 7, null), placed("last", 8, null),
                placed("quebec", 2, 1, Region.Quebec), placed("easy", 1, 1, level = Level.A2),
            ),
        )
        install("core", listOf("d", "c", "b", "a").mapIndexed { n, id -> entry(id, Level.B1, type = EntryType.Expression).copy(place = 4 - n) })
        val b1 = settings.copy(startLevel = Level.B1, phraseEvery = 2, newPerDay = 20)
        val words = setOf("first", "second", "third", "later", "last", "quebec", "easy")
        assertEquals(listOf("first", "second", "third", "later", "last", "quebec", "easy"), fresh(b1).filter { it in words })
        assertEquals(listOf("a", "b", "c", "d"), fresh(b1).filter { it !in words })
        assertEquals(
            listOf("third", "later", "last", "second", "first", "quebec", "easy"),
            fresh(b1.copy(newCardOrder = NewCardOrder.ByFrequency)).filter { it in words },
        )
    }

    /** At C1 a word without a rank is rare, so it waits for the level's expressions. At B1 it's an everyday one and comes among them. */
    @Test
    fun rareWordsWaitForTheExpressionsOfTheirLevel() = runBlocking {
        fun core(level: Level) = (1..10).flatMap { listOf(entry("$level-w$it", level), entry("$level-x$it", level, type = EntryType.Expression)) }
        install("frequency", words("c", Level.C1, 60) + words("b", Level.B1, 60))
        install("core", core(Level.C1) + core(Level.B1))
        suspend fun fromCore(level: Level) = fresh(settings.copy(startLevel = level, newPerDay = 50)).filter { it.startsWith("$level-") }.map { it[3] }
        assertEquals(List(10) { 'x' }, fromCore(Level.C1).take(10))
        assertTrue('w' in fromCore(Level.B1).take(10))
    }
}
