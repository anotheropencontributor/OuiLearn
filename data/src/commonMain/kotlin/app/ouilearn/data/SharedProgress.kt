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
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Register
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.data.DeckRepository.Companion.CUSTOM_PREFIX
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

/** How long a time a picture of the learner's progress covers. */
enum class ShareSpan { Week, Month, Year, SoFar }

/** The days [from] to [to], both included. One under way ends today. */
data class SharePeriod(val span: ShareSpan, val from: LocalDate, val to: LocalDate) {
    operator fun contains(day: LocalDate): Boolean = day in from..to

    companion object {
        /** The [span] that [day] falls in. A week begins on [weekStart], as on Progress. */
        fun around(day: LocalDate, span: ShareSpan, today: LocalDate, first: LocalDate, weekStart: DayOfWeek): SharePeriod {
            val from = when (span) {
                ShareSpan.Week -> day.minus((day.dayOfWeek.isoDayNumber - weekStart.isoDayNumber + 7) % 7, DateTimeUnit.DAY)
                ShareSpan.Month -> LocalDate(day.year, day.month, 1)
                ShareSpan.Year -> LocalDate(day.year, 1, 1)
                ShareSpan.SoFar -> first
            }
            val next = when (span) {
                ShareSpan.Week -> from.plus(7, DateTimeUnit.DAY)
                ShareSpan.Month -> from.plus(1, DateTimeUnit.MONTH)
                ShareSpan.Year -> from.plus(1, DateTimeUnit.YEAR)
                ShareSpan.SoFar -> return SharePeriod(span, from, today)
            }
            return SharePeriod(span, from, minOf(next.minus(1, DateTimeUnit.DAY), today))
        }
    }
}

/**
 * What the learner did and when, for the picture they can share. Lessons and texts done before the
 * app kept the date have none, and count only in [ShareSpan.SoFar].
 */
class ProgressHistory(
    val today: LocalDate,
    /** Every word learned by study, in the order they became known. */
    val learned: List<LearnedWord>,
    val studied: Set<LocalDate>,
    val lessons: Map<String, LocalDate?>,
    val texts: Map<String, LocalDate?>,
    private val weekStart: DayOfWeek,
) {
    private val days: Set<LocalDate> = learned.mapTo(HashSet()) { it.day } + studied + lessons.values.filterNotNull() + texts.values.filterNotNull()

    fun learnedIn(period: SharePeriod): List<LearnedWord> =
        if (period.span == ShareSpan.SoFar) learned else learned.filter { it.day in period }

    fun lessonsIn(period: SharePeriod): List<String> = lessons.within(period)

    fun textsIn(period: SharePeriod): List<String> = texts.within(period)

    private fun Map<String, LocalDate?>.within(period: SharePeriod): List<String> =
        if (period.span == ShareSpan.SoFar) keys.toList() else filterValues { it != null && it in period }.keys.toList()

    /** The periods of this [span] with something in them, oldest first. The arrows go through these. */
    fun periods(span: ShareSpan): List<SharePeriod> {
        val past = days.filter { it <= today }
        if (span == ShareSpan.SoFar) {
            if (past.isEmpty() && lessons.isEmpty() && texts.isEmpty()) return emptyList()
            return listOf(SharePeriod(span, past.minOrNull() ?: today, today))
        }
        return past.map { SharePeriod.around(it, span, today, today, weekStart) }.distinct().sortedBy { it.from }
    }

    /**
     * Where the page opens, as a place in [periods]. A week that is over comes before the one under
     * way. The month or the year under way comes first once it has enough new words for the picture.
     */
    fun opening(periods: List<SharePeriod>): Int {
        val last = periods.lastOrNull() ?: return -1
        if (today !in last || periods.size == 1) return periods.lastIndex
        val enough = last.span != ShareSpan.Week && learnedIn(last).size >= SharedWords.SHOWN
        return if (enough) periods.lastIndex else periods.lastIndex - 1
    }
}

/** A word as the picture shows it, with its article. */
data class SharedWord(
    val id: String,
    val french: String,
    val meaning: String,
    val kind: WordKind,
    val own: Boolean,
    /** Whether the app picks it only when there are no others: see [SharedWords.of]. */
    val spare: Boolean = false,
)

/** Chooses the words of a picture among those of its time. */
object SharedWords {
    /** With fewer new words than this, the picture shows words the learner is keeping. */
    const val SHOWN = 5

    /** The longest word a card holds, its article and spaces included. */
    const val LONGEST = 14

    /** How many of the deck's words are read for one picture, enough to choose from. A year can have thousands. */
    const val POOL = 400

    /** A meaning this short stands beside its word on the note. */
    private const val SHORT_MEANING = 18

    /** Topics with illnesses, crimes, and wars in them, and the countries, so that a picture never seems to speak for one. */
    val HEAVY_TOPICS = setOf("health", "law", "politics", "news", "countries", "places")

    /**
     * First meanings that say violence, death, drugs, sex, or an insult. Most such words are in none of
     * the topics above: « tuer », « le suicide », « le nazi ». A word that matches by accident only waits.
     */
    private val HEAVY_MEANING = Regex(
        """\b(abortion|abus(e|ive)|alcoholic|assassin\w*|assault\w*|behead\w*|bomb\w*|breasts?|brothel|burial|buttocks|""" +
            """cannabis|cemetery|cocaine|coffin|condom|corpse|crim(e|inal)|dead(ly)?|death|die|dope|drug(s|ged)?|drunk\w*|dying|""" +
            """erection|erotic\w*|execut(e|ion)|fart|fool(ish)?|funeral|gang(ster)?|genitals?|genocid\w*|grave|gun(s|man|fire)?|""" +
            """hang(ed|ing)?|hell|heroin|hostage|idiot\w*|imbecile|incest\w*|jail|junkie|kidnap\w*|kill\w*|loser|marijuana|""" +
            """massacr\w*|moron\w*|murder\w*|naked|nazi\w*|nude|orgasm|penis|perish|pervert\w*|pimp|pistol|poison\w*|porn\w*|""" +
            """prison(er)?|prostitut\w*|racis\w*|rape[ds]?|rapist|rifle|sadis\w*|sex\w*|shoot(ing)?|slaughter\w*|slave\w*|stab|""" +
            """strangl\w*|stupid\w*|suicid\w*|terroris\w*|testicles?|thug|tortur\w*|ugly|vagina|violen\w*|virgin|vomit|war|weapons?|willy)\b""",
        RegexOption.IGNORE_CASE,
    )

    private val HIDDEN = setOf(Register.Slang, Register.Vulgar)

    /** "(les données) data" or "escapade (usually plural)": a first meaning that belongs to the plural of a singular title. */
    private val IN_THE_PLURAL = Regex("""^\([^)]*\b[ld]es |\([ld]es [^):]*\)$|usually plural\)$""")

    /**
     * [entry] as the picture shows it, or null when it can't go there: a sentence or an expression, a
     * word too long for its card, or one with an explicit or a vulgar meaning. A word of the [heavy]
     * topics or with a meaning like theirs, or one that means something else without its plural, is a spare one.
     */
    fun of(entry: Entry, heavy: Set<String> = emptySet()): SharedWord? {
        if (entry.type != EntryType.Word || entry.unlisted || entry.explicitWarning || entry.register in HIDDEN) return null
        val french = withArticle(entry)
        if (french.length > LONGEST || french.any { it == '/' || it == '(' || it == '-' && entry.term.startsWith('-') }) return null
        val meaning = entry.en.firstOrNull().orEmpty()
        val spare = entry.id in heavy || HEAVY_MEANING.containsMatchIn(meaning) || IN_THE_PLURAL.containsMatchIn(meaning)
        return SharedWord(entry.id, french, meaning, WordKind.of(entry), own = entry.id.startsWith(CUSTOM_PREFIX), spare)
    }

    /**
     * « le voisin », « la neige », « une étincelle »: the article that shows the gender and that almost any noun can take.
     * « Le beurre » and « l'eau » too, since « de la » would leave no room for a word such as « confiture ».
     */
    private fun withArticle(entry: Entry): String {
        val term = entry.term
        if (Articles.takesDefinite(entry)) return Articles.withArticle(entry) ?: term
        if (Articles.takesPartitive(entry)) return Articles.withArticle(entry)?.let { if (it.startsWith("du ")) "le $term" else it.removePrefix("de ") } ?: term
        if (WordKind.of(entry) != WordKind.Noun || Articles.takesNone(entry)) return term
        return when (entry.gender) {
            Gender.Masculine -> GenderTrainer.withArticle(term, NounGender.Masculine)
            Gender.Feminine -> GenderTrainer.withArticle(term, NounGender.Feminine)
            Gender.MasculinePlural, Gender.FemininePlural -> "les $term"
            // « un voisin / une voisine » has no room, so the word stands as the dictionary has it.
            Gender.Both -> if (entry.feminine.isNotEmpty()) GenderTrainer.withArticle(term, NounGender.Masculine) else term
            null -> term
        }
    }

    /**
     * [ids] shuffled in a way that stays the same for the [period], so the picture is the same each
     * time, and cut to [POOL]. A year keeps some from each of its seasons. The learner's own cards are
     * all kept, as nothing else offers them.
     */
    fun pool(words: List<LearnedWord>, period: SharePeriod): List<LearnedWord> {
        val (own, deck) = words.partition { it.id.startsWith(CUSTOM_PREFIX) }
        val mixed = deck.shuffled(Random(period.from.toEpochDays()))
        val kept = if (period.span != ShareSpan.Year) mixed.take(POOL) else mixed.groupBy { season(it.day) }.values.flatMap { it.take(POOL / 4) }
        return kept + own
    }

    /** 0 for winter (December to February) to 3 for autumn. */
    fun season(day: LocalDate): Int = day.month.number % 12 / 3

    /**
     * The first [count] words to show from [from], nouns and verbs mixed: every other one is a verb
     * while there are both. The learner's own cards are left out, and so are the spare words while
     * there are enough others. The learner can still choose any of them.
     */
    fun choose(from: List<SharedWord>, count: Int): List<SharedWord> {
        val (spare, usual) = from.filterNot { it.own }.distinctBy { it.french }.partition { it.spare }
        return mix(usual, count).let { if (it.size < count) it + mix(spare, count - it.size) else it }
    }

    /**
     * Up to [count] words of a routine in weeks. [known] ones come before the [others] that its lessons
     * teach, and the spare ones of both wait, as in [choose].
     */
    fun choose(known: List<SharedWord>, others: List<SharedWord>, count: Int): List<SharedWord> {
        val groups = listOf(known.filterNot { it.spare }, others.filterNot { it.spare }, known.filter { it.spare }, others.filter { it.spare })
        return groups.fold(emptyList()) { chosen, group -> chosen + choose(group.filter { word -> chosen.none { it.french == word.french } }, count - chosen.size) }
    }

    /** The word for the yellow note, among the [left] ones that no card has. One with a short meaning fits best. */
    fun keep(left: List<SharedWord>, shown: List<SharedWord>): SharedWord? =
        left.firstOrNull { !it.spare && it.meaning.length <= SHORT_MEANING } ?: left.firstOrNull { !it.spare } ?: shown.lastOrNull()

    private fun mix(words: List<SharedWord>, count: Int): List<SharedWord> {
        val verbs = ArrayDeque(words.filter { it.kind == WordKind.Verb })
        val nouns = ArrayDeque(words.filter { it.kind == WordKind.Noun })
        val rest = ArrayDeque(words.filter { it.kind == WordKind.Other })
        return buildList {
            while (size < count) {
                val order = if (size % 2 == 1) listOf(verbs, nouns, rest) else listOf(nouns, verbs, rest)
                add(order.firstOrNull { it.isNotEmpty() }?.removeFirst() ?: break)
            }
        }
    }
}

/** Reads what the picture of progress is made of. Nothing about sharing is kept. */
class ShareRepository(
    private val stats: StatsRepository,
    private val settings: SettingsRepository,
    private val lessons: LessonProgress,
    private val activity: ActivityProgress,
    private val content: ContentRepository,
) {
    suspend fun history(now: Long = nowMillis()): ProgressHistory {
        val day = StudyDay(settings.current().dayStartHour)
        val today = day.date(now)
        val marks = lessons.marks.value
        val records = lessons.records.value
        val lessonIds = content.lessons().lessons.mapTo(HashSet()) { it.id }
        val textIds = content.reading().texts.mapTo(HashSet()) { it.id }
        val totals = activity.totals.first()
        return ProgressHistory(
            today = today,
            learned = stats.learned(EARLIEST, today).first(),
            studied = stats.studiedDays(),
            lessons = LessonProgress.done(records, marks).filter { it in lessonIds }.associateWith { id ->
                (if (marks[id] == true) lessons.markDates[id] else records[id]?.doneAt)?.let(day::date)
            },
            texts = totals.readingsDone.filter { it in textIds }.associateWith { id -> totals.readingDates[id]?.let(day::date) },
            weekStart = firstDayOfWeek(),
        )
    }

    /** The study day it is now. */
    suspend fun today(now: Long = nowMillis()): LocalDate = StudyDay(settings.current().dayStartHour).date(now)

    /** The lessons passed and the texts read, the learner's own texts too. */
    suspend fun done(): Set<RoutineStep> =
        LessonProgress.done(lessons.records.value, lessons.marks.value).mapTo(HashSet()) { RoutineStep(RoutineKind.NamedLesson, it) } +
            activity.totals.first().readingsDone.map { RoutineStep(RoutineKind.NamedText, it) }

    private companion object {
        /** Before anyone could have used the app. */
        val EARLIEST = LocalDate(2000, 1, 1)
    }
}
