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

import app.ouilearn.core.answer.WordKind
import app.ouilearn.core.backup.BackupActivity
import app.ouilearn.core.backup.BackupLesson
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Register
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SharedProgressTest {
    private lateinit var db: OuiDatabase
    private val progress by lazy { testProgress(db) }

    @Before
    fun setUp() {
        db = memoryDatabase()
    }

    // Progress is written in the background; closing the database under a write crashes SQLite.
    @After
    fun tearDown() = runBlocking {
        progress.flush()
        db.close()
    }

    // A Tuesday.
    private val today = LocalDate(2026, 12, 22)

    private fun day(month: Int, day: Int, year: Int = 2026) = LocalDate(year, month, day)

    private fun history(
        learned: List<Pair<String, LocalDate>> = emptyList(),
        studied: Set<LocalDate> = emptySet(),
        lessons: Map<String, LocalDate?> = emptyMap(),
        texts: Map<String, LocalDate?> = emptyMap(),
        weekStart: DayOfWeek = DayOfWeek.MONDAY,
    ) = ProgressHistory(today, learned.map { (id, day) -> LearnedWord(id, day) }, studied, lessons, texts, weekStart)

    private fun List<SharePeriod>.days() = map { it.from to it.to }

    @Test
    fun weeksBeginWhereTheCalendarHasThemAndTheOneUnderWayEndsToday() {
        val studied = setOf(day(12, 13), day(12, 14), day(12, 20), day(12, 22))
        fun weeks(start: DayOfWeek) = history(studied = studied, weekStart = start).periods(ShareSpan.Week).days()
        assertEquals(listOf(day(12, 7) to day(12, 13), day(12, 14) to day(12, 20), day(12, 21) to today), weeks(DayOfWeek.MONDAY))
        assertEquals(listOf(day(12, 13) to day(12, 19), day(12, 20) to today), weeks(DayOfWeek.SUNDAY))
    }

    @Test
    fun aPeriodWithNothingInItIsSkipped() {
        val h = history(studied = setOf(day(3, 2), day(12, 1)), lessons = mapOf("a" to day(7, 9, 2025)))
        assertEquals(listOf(day(7, 1, 2025) to day(7, 31, 2025), day(3, 1) to day(3, 31), day(12, 1) to today), h.periods(ShareSpan.Month).days())
        assertEquals(listOf(2025, 2026), h.periods(ShareSpan.Year).map { it.from.year })
    }

    @Test
    fun opensOnTheLastWholeWeekOrOnTheFirstOne() {
        fun open(h: ProgressHistory, span: ShareSpan) = h.periods(span).let { it.getOrNull(h.opening(it))?.from }
        assertEquals(day(12, 14), open(history(studied = setOf(day(12, 15), today)), ShareSpan.Week))
        assertEquals("a first week", day(12, 21), open(history(studied = setOf(today)), ShareSpan.Week))
        assertEquals("after a break", day(10, 5), open(history(studied = setOf(day(10, 6))), ShareSpan.Week))
        assertNull(open(history(), ShareSpan.Week))
        // December once it has enough words for the picture, November until then.
        val november = (1..9).map { "n$it" to day(11, it) }
        assertEquals(day(11, 1), open(history(november + ("d" to today)), ShareSpan.Month))
        assertEquals(day(12, 1), open(history(november + (1..5).map { "d$it" to today }), ShareSpan.Month))
    }

    @Test
    fun whatHasNoDateCountsOnlySoFar() {
        val h = history(lessons = mapOf("dated" to day(12, 15), "old" to null), texts = mapOf("old" to null))
        val week = h.periods(ShareSpan.Week).single()
        assertEquals(listOf("dated"), h.lessonsIn(week))
        assertEquals(emptyList<String>(), h.textsIn(week))
        val soFar = h.periods(ShareSpan.SoFar).single()
        assertEquals(setOf("dated", "old"), h.lessonsIn(soFar).toSet())
        assertEquals(listOf("old"), h.textsIn(soFar))
        // Someone who comes from 1.2.0 with nothing dated has only that to share.
        val before = history(lessons = mapOf("old" to null))
        assertEquals(listOf(ShareSpan.SoFar), ShareSpan.entries.filter { before.periods(it).isNotEmpty() })
    }

    @Test
    fun lessonsAndTextsOfAnOlderBackupHaveNoDate() = runBlocking {
        val content = ContentRepository(SourceAssets())
        val lessons = content.lessons().lessons
        val text = content.reading().texts.first().id
        progress.replacing {
            progress.lessons.replace(listOf(BackupLesson(lessons[0].id, 10, 10, lastRun = 1_790_000_000_000)), mapOf(lessons[1].id to true))
            progress.activity.replace(BackupActivity(readingsDone = listOf(text)))
        }
        val settings = SettingsRepository(testSettingsStore())
        val share = ShareRepository(StatsRepository(db, settings), settings, progress.lessons, progress.activity, content)
        val old = share.history()
        assertEquals(mapOf(lessons[0].id to null, lessons[1].id to null), old.lessons)
        assertEquals(mapOf(text to null), old.texts)
        // Done from here on, one by its exercises and one by hand, each has its day.
        progress.lessons.record(lessons[2].id, LessonScore(10, 10))
        progress.lessons.mark(lessons[3].id, true)
        val now = share.history()
        assertEquals(now.today, now.lessons[lessons[2].id])
        assertEquals(now.today, now.lessons[lessons[3].id])
    }

    private fun word(id: String, term: String = id, en: String = "a thing", change: Entry.() -> Entry = { this }) =
        Entry(id = id, type = EntryType.Word, level = Level.A1, term = term, en = listOf(en)).change()

    @Test
    fun aWordThatDoesNotFitThePictureIsNeverOffered() {
        fun shown(entry: Entry) = SharedWords.of(entry)?.french
        assertEquals("bonsoir", shown(word("bonsoir")))
        assertEquals("le voisin", shown(word("voisin") { copy(gender = Gender.Masculine) }))
        assertEquals("la neige", shown(word("neige") { copy(gender = Gender.Feminine) }))
        assertEquals("une étincelle", shown(word("étincelle") { copy(gender = Gender.Feminine) }))
        assertEquals("le beurre", shown(word("lx-beurre-noun", "beurre") { copy(gender = Gender.Masculine) }))
        assertEquals("la confiture", shown(word("lx-confiture-noun", "confiture") { copy(gender = Gender.Feminine) }))
        assertEquals("l'eau", shown(word("lx-eau-noun", "eau") { copy(gender = Gender.Feminine) }))
        assertEquals("août", shown(word("lx-aout-noun", "août") { copy(gender = Gender.Masculine) }))
        assertNull("too long", shown(word("anticonstitutionnel")))
        assertNull(shown(word("mot") { copy(register = Register.Vulgar) }))
        assertNull(shown(word("mot") { copy(register = Register.Slang) }))
        assertNull(shown(word("mot") { copy(explicit = listOf("a rude meaning"), explicitWarning = true) }))
        assertEquals("mot", shown(word("mot") { copy(explicit = listOf("a rude meaning")) }))
        assertNull(shown(word("mot") { copy(unlisted = true) }))
        assertNull(shown(word("mot") { copy(type = EntryType.Expression) }))
    }

    @Test
    fun noWordOfTheDeckOnAPictureIsCrudeOrTooLong() = runBlocking {
        val deck = DeckRepository(db, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
        deck.installBundledDecks()
        val entries = deck.getAll(db.entries().observeRows().first().map { it.id })
        val words = entries.values.mapNotNull { SharedWords.of(it) }
        assertTrue("only ${words.size}", words.size > 10_000)
        for (w in words) {
            val entry = entries.getValue(w.id)
            assertTrue(w.french, w.french.length <= SharedWords.LONGEST)
            assertFalse(w.french, entry.unlisted || entry.explicitWarning || entry.register == Register.Vulgar)
        }
    }

    private fun shared(id: String, kind: WordKind, own: Boolean = false) = SharedWord(id, id, "", kind, own)

    @Test
    fun nounsAndVerbsAreMixedAndOwnCardsLeftOut() {
        val own = shared("mine", WordKind.Noun, own = true)
        val nouns = (1..9).map { shared("n$it", WordKind.Noun) }
        val verbs = (1..2).map { shared("v$it", WordKind.Verb) }
        assertEquals(listOf("n1", "v1", "n2", "v2", "n3"), SharedWords.choose(listOf(own) + nouns + verbs, 5).map { it.id })
        assertEquals(listOf("v1", "v2"), SharedWords.choose(verbs + own, 5).map { it.id })
        assertEquals(emptyList<SharedWord>(), SharedWords.choose(listOf(own), 5))
    }

    @Test
    fun aHeavyWordOrOneThatNeedsItsPluralWaitsForTheOthers() {
        fun spare(id: String, en: String) = SharedWords.of(word(id, en = en), heavy = setOf("maladie"))!!.spare
        assertTrue(spare("maladie", "illness"))
        for (en in listOf("(les lunettes) glasses, spectacles", "holidays, vacation (les vacances)", "nonsense, twaddle (usually plural)")) assertTrue(en, spare("mot", en))
        for (en in listOf("arch, archway (les arcades: the arcade)", "(informal) kid", "plural", "to go")) assertFalse(en, spare("mot", en))
        for (en in listOf("to kill", "suicide", "Nazi", "to rape", "corpse", "drunkenness", "prison")) assertTrue(en, spare("mot", en))
        for (en in listOf("skill", "Sussex", "warm", "grapes", "to diet", "scrap")) assertFalse(en, spare("mot", en))
        val heavy = (1..5).map { shared("h$it", WordKind.Noun).copy(spare = true) }
        val usual = (1..5).map { shared("n$it", WordKind.Noun) }
        assertEquals(usual, SharedWords.choose(heavy + usual, 5))
        assertEquals(listOf("n1", "n2", "h1", "h2", "h3"), SharedWords.choose(heavy + usual.take(2), 5).map { it.id })
    }

    @Test
    fun aYearKeepsWordsOfEverySeason() {
        val summer = (1..3_000).map { LearnedWord("s$it", day(7, 1 + it % 30)) }
        val others = listOf(LearnedWord("winter", day(1, 5)), LearnedWord("spring", day(3, 1)), LearnedWord("autumn", day(11, 30)))
        val year = history(studied = setOf(today)).periods(ShareSpan.Year).single()
        val pool = SharedWords.pool(summer + others, year)
        assertTrue(pool.size <= SharedWords.POOL)
        assertEquals(setOf(0, 1, 2, 3), pool.mapTo(HashSet()) { SharedWords.season(it.day) })
        assertEquals("the same picture each time", pool, SharedWords.pool(summer + others, year))
    }

    @Test
    fun theLearnersOwnCardsCanAllBeChosen() {
        val deck = (1..3_000).map { LearnedWord("w$it", day(12, 21)) }
        val own = (1..30).map { LearnedWord("${DeckRepository.CUSTOM_PREFIX}$it", day(12, 21)) }
        val all = history(learned = (deck + own).map { it.id to it.day }, studied = setOf(today))
        for (span in listOf(ShareSpan.Week, ShareSpan.Year)) {
            val pool = SharedWords.pool(deck + own, all.periods(span).last())
            assertTrue("$span", pool.containsAll(own))
            assertTrue("$span", pool.size - own.size in 1..SharedWords.POOL)
        }
    }

    @Test
    fun aQuietWeekShowsKnownWordsReviewedWithoutAMiss() = runBlocking {
        val settings = SettingsRepository(testSettingsStore())
        val stats = StatsRepository(db, settings)
        val study = StudyRepository(db)
        val s = settings.current()
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf("kept", "missed", "started", "marked", "ignored").map { word(it) }))
        val first = day(12, 1)
        val studyDay = StudyDay(s.dayStartHour)
        val hour = 3_600_000L
        suspend fun answer(id: String, rating: Rating, date: LocalDate, after: Long = hour) =
            study.grade(study.cards(id).single { it.direction == Direction.Recognition }, rating, s, 1_000, studyDay.startOf(date) + after)
        for (id in listOf("kept", "missed", "ignored")) answer(id, Rating.Easy, first)
        study.setFlag("marked", Flag.Mastered, s)
        study.setFlag("ignored", Flag.Ignored, s)
        assertEquals(setOf(first), stats.studiedDays())
        assertEquals(3, stats.wordsKnown())
        assertEquals(stats.overview().first().wordsKnown, stats.wordsKnown())
        assertEquals(stats.wordsKnown(), db.entries().observeRows().first().count { it.known })

        val week = day(12, 14) to day(12, 20)
        answer("kept", Rating.Good, day(12, 15))
        answer("missed", Rating.Again, day(12, 15))
        answer("missed", Rating.Good, day(12, 15), after = 2 * hour)
        answer("started", Rating.Again, day(12, 16))
        assertEquals(listOf("kept"), stats.keptWords(week.first, week.second))
    }
}
