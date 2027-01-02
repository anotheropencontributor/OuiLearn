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

package app.ouilearn.core.lessons

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.Level
import app.ouilearn.core.mistakes.Drill
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.text.VerbTense
import kotlin.random.Random
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class LessonFile(val version: Int, val lessons: List<Lesson>)

/**
 * A lesson is built around one thing a learner wants to be able to say. It explains the point in
 * English, shows it in examples and a short dialogue, then practises it. [words] are deck entry ids
 * the lesson uses, so the app can tell how many of them the learner already knows.
 */
@Serializable
data class Lesson(
    val id: String,
    val level: Level,
    val title: String,
    @SerialName("title_fr") val titleFr: String? = null,
    val goal: String,
    @SerialName("goal_fr") val goalFr: String? = null,
    val tip: String,
    val words: List<String> = emptyList(),
    val phrases: List<LessonLine> = emptyList(),
    val sections: List<LessonSection> = emptyList(),
    val dialogue: List<DialogueLine> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    /** Say it situations that go with this lesson. */
    val situations: List<String> = emptyList(),
    /** Common mistakes that go with this lesson. */
    val mistakes: List<String> = emptyList(),
    /** Families of expressions or constructions (their tags) the lesson teaches some of. */
    val families: List<String> = emptyList(),
    /** Lessons that teach what this one builds on. Suggestions prefer a lesson once these are done. */
    val after: List<String> = emptyList(),
    /** Trainers and topics that practise what the lesson teaches. */
    val practice: Practice = Practice(),
    /** Grammar words (terms in grammar.json) the lesson is about, for their pages to point back here. */
    val teaches: List<String> = emptyList(),
) {
    fun title(french: Boolean): String = if (french) titleFr ?: title else title
    fun goal(french: Boolean): String = if (french) goalFr ?: goal else goal

    /** Every French example in the lesson, in the order it is shown. */
    val examples: List<LessonLine>
        get() = phrases + sections.flatMap { it.examples } + dialogue.map { LessonLine(it.fr, it.en, accept = it.accept) }
}

@Serializable
data class LessonLine(
    val fr: String,
    val en: String,
    val note: String? = null,
    /** Other right orders of the same words, for when the line is rebuilt from tiles. */
    val accept: List<String> = emptyList(),
)

@Serializable
data class LessonSection(
    val title: String,
    @SerialName("title_fr") val titleFr: String? = null,
    val text: String,
    val examples: List<LessonLine> = emptyList(),
) {
    fun title(french: Boolean): String = if (french) titleFr ?: title else title
}

@Serializable
data class DialogueLine(val speaker: String, val fr: String, val en: String, val accept: List<String> = emptyList())

@Serializable
enum class ExerciseType {
    /** Pick the word that fills the gap (___) in [Exercise.fr]. */
    @SerialName("gap") Gap,

    /** Someone says [Exercise.line]; pick the best answer. */
    @SerialName("reply") Reply,

    /** Put the words of [Exercise.answer] in order. */
    @SerialName("build") Build,

    /** Type the French for [Exercise.en]. */
    @SerialName("translate") Translate,
}

@Serializable
data class Exercise(
    val type: ExerciseType,
    /** The English meaning of the whole answer sentence. */
    val en: String,
    val answer: String,
    val fr: String? = null,
    val line: String? = null,
    @SerialName("line_en") val lineEn: String? = null,
    val choices: List<String> = emptyList(),
    /** Other right answers: whole sentences, other orders of the tiles, or other words for a gap that is typed. */
    val accept: List<String> = emptyList(),
    val extra: List<String> = emptyList(),
    val why: String? = null,
    /**
     * For an exercise on the order of small words: words joined by a hyphen or an apostrophe are tiles of their own, and so is the
     * hyphen. The first has a small letter, or it would give its place away: « donne », « - », « le », « - », « moi ». So
     * the sentence can't start with a name.
     * A comma isn't asked for: « Demain, je vais lui parler » has the same tiles as « Je vais lui parler demain ».
     */
    val apart: Boolean = false,
) {
    val isChoice: Boolean get() = type == ExerciseType.Gap || type == ExerciseType.Reply

    /** The finished French sentence: the gap filled in, or the answer itself. */
    val sentence: String
        get() = if (type == ExerciseType.Gap && fr != null) Lessons.fill(fr, answer) else answer
}

/** How well a run through a lesson went. */
data class LessonScore(val correct: Int, val total: Int) {
    val stars: Int
        get() = when {
            total <= 0 -> 0
            correct >= total -> 3
            correct * 5 >= total * 4 -> 2
            else -> 1
        }

    /** Ten points a right answer, and twenty more for a perfect run. */
    val points: Int get() = (correct * 10L + if (total > 0 && correct >= total) 20 else 0).coerceAtMost(Lessons.MOST_POINTS.toLong()).toInt()

    /**
     * A better run than [other]: a higher share of right answers. The same share is not better, so a
     * perfect run of the longer "more practice" round doesn't earn more than a perfect short one.
     */
    fun beats(other: LessonScore): Boolean {
        if (total <= 0) return false
        if (other.total <= 0) return true
        return correct.toLong() * other.total > other.correct.toLong() * total
    }
}

/**
 * What the app has recorded for a lesson: the best run so far. [kept] is the points of an earlier best run
 * that was longer and gave more, so that a better run never costs any. It is 0 without one.
 */
data class LessonRecord(
    val best: LessonScore,
    val runs: Int,
    val lastRun: Long,
    /** When the first run that [passed] ended. Null without one, or when it was before the app kept the date. */
    val doneAt: Long? = null,
    val kept: Int = 0,
) {
    val stars: Int get() = best.stars
    val points: Int get() = maxOf(best.points, kept)

    /** Good enough to count the lesson as done. A run with most answers wrong doesn't. */
    val passed: Boolean get() = stars >= Lessons.DONE_STARS
}

object Lessons {
    /** The [lessons] that practise the phrase whose card is [cardId], easiest first. */
    fun practising(cardId: String, lessons: List<Lesson>): List<Lesson> =
        lessons.filter { lesson -> PhraseKind.entries.any { cardId in lesson.practice.phrases(it) } }.sortedBy { it.level }

    /** The [lessons] that teach phrases of [family], easiest first. */
    fun teaching(family: PhraseFamily, lessons: List<Lesson>): List<Lesson> =
        lessons.filter { family.tag in it.families }.sortedBy { it.level }

    /** The lesson that teaches [tense]: the first one that practises it with the fewest others, or null when none does. */
    fun teaching(tense: VerbTense, lessons: List<Lesson>): Lesson? =
        lessons.filter { tense.name in it.practice.tenses }.minByOrNull { it.practice.tenses.size }

    const val GAP = "___"

    /** [sentence] with [answer] in its [gap]. After an elided word (« d' ») the next one follows with no space. */
    fun fill(sentence: String, answer: String, gap: String = GAP): String =
        (if (answer.endsWith('\'') || answer.endsWith('’')) sentence.replace("$gap ", answer) else sentence).replace(gap, answer)

    /** The stars a run needs for the lesson to count as done. */
    const val DONE_STARS = 2

    /** More points than any round gives. A backup that says more is damaged. */
    const val MOST_POINTS = 1_000

    /** How many sentences made from the lesson's own examples a "more practice" round adds. */
    const val EXTRA_PRACTICE = 10

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): LessonFile = json.decodeFromString(LessonFile.serializer(), text)

    fun check(exercise: Exercise, given: String, strictAccents: Boolean = false): DrillResult =
        if (exercise.isChoice) {
            if (given == exercise.answer) DrillResult.Correct else DrillResult.Wrong
        } else {
            Mistakes.check(Drill(prompt = exercise.en, answer = exercise.answer, accept = exercise.accept), given, strictAccents)
        }

    /** From B1, a learner can type the missing word of a gap instead of picking it (setting "Type the gaps"). */
    val TYPED_GAPS_FROM = Level.B1

    fun typesGap(exercise: Exercise, level: Level, typedGaps: Boolean): Boolean =
        typedGaps && exercise.type == ExerciseType.Gap && level >= TYPED_GAPS_FROM

    /**
     * A typed gap: case, spacing and punctuation don't count; a missing accent is a slip unless [strictAccents].
     * One that makes a wrong choice of the exercise, « fut » for « fût » or « dit il » for « dit-il », is as wrong as picking it.
     * [Exercise.accept] lists the other words that fit, « manqué » for « raté ».
     */
    fun checkTyped(exercise: Exercise, given: String, strictAccents: Boolean = false): DrillResult {
        val result = Mistakes.check(Drill(prompt = exercise.en, answer = exercise.answer, accept = exercise.accept), given, strictAccents)
        return when {
            result == DrillResult.AccentSlip && isWrongChoice(exercise, given) -> DrillResult.Wrong
            // Hyphens don't count either, except where the choices differ by one.
            result == DrillResult.Correct && '-' in exercise.answer && exercise.choices.any { it != exercise.answer && asWritten(it) == asWritten(given) } -> DrillResult.Wrong
            else -> result
        }
    }

    private fun asWritten(text: String) = AnswerChecker.tidy(text).lowercase().replace(whitespace, " ")

    /** Whether a wrong typed answer has the letters of a right one and only its accents are off: « a bientôt » for « à bientôt ». Where the hyphen is a tile, one that is missing or misplaced is a mistake of its own. */
    fun accentsOnly(exercise: Exercise, given: String): Boolean = !exercise.apart && Mistakes.sameLetters(listOf(exercise.answer) + exercise.accept, given)

    /** Whether [given] is one of the exercise's own wrong choices. */
    fun isWrongChoice(exercise: Exercise, given: String): Boolean =
        exercise.choices.any { it != exercise.answer && Mistakes.check(Drill(prompt = exercise.en, answer = it), given, strictAccents = true) == DrillResult.Correct }

    private val closing = Regex("""\s*([?!.…]+)$""")
    private val whitespace = Regex("""\s+""")
    private val JOINED = Regex("(?<=['-])(?<!aujourd')|(?=-)")

    private val BY_HYPHEN = Regex(" ?- ?")

    /** The punctuation that ends [sentence], shown after the tiles rather than as a tile of its own. */
    fun ending(sentence: String): String = closing.find(sentence.trim())?.groupValues?.get(1).orEmpty()

    /**
     * The tiles of a sentence to rebuild: its words, with signs that stand alone (a French colon, a
     * closing quotation mark with its comma, « % ») joined to the word before them, an opening quotation
     * mark or a dash to the one after, and the final ?, ! or full stop left out.
     */
    fun tiles(sentence: String): List<String> {
        val words = sentence.trim().replace(closing, "").split(whitespace).filter { it.isNotEmpty() }
        val out = mutableListOf<String>()
        var opening = ""
        for (w in words) when {
            w == "«" || w == "—" || w == "–" -> opening += "$w "
            opening.isEmpty() && out.isNotEmpty() && w.none { it.isLetterOrDigit() } -> out[out.lastIndex] = out.last() + " " + w
            else -> {
                out += opening + w
                opening = ""
            }
        }
        return out
    }

    /** The tiles in a random order that is never a right one, plus any distractors. */
    fun shuffledTiles(exercise: Exercise, random: Random): List<String> {
        val tiles = tiles(exercise)
        val all = tiles + exercise.extra
        if (tiles.isEmpty() || all.toSet().size < 2) return all
        var shuffled: List<String>
        var tries = 0
        do shuffled = all.shuffled(random) while (shuffled.take(tiles.size) == tiles || (checkTiles(exercise, shuffled.take(tiles.size)) && ++tries < 20))
        return shuffled
    }

    fun checkTiles(exercise: Exercise, picked: List<String>): Boolean =
        (listOf(exercise.answer) + exercise.accept).any { picked == tiles(it, exercise.apart) }

    /** The tiles that put [exercise] together again. */
    fun tiles(exercise: Exercise): List<String> = tiles(exercise.answer, exercise.apart)

    private fun tiles(sentence: String, apart: Boolean): List<String> =
        if (apart) tiles(sentence.replace(",", "").replaceFirstChar(Char::lowercase)).flatMap { it.split(JOINED) } else tiles(sentence)

    /** The [tiles] picked for [exercise] as a sentence, with the ones that are [Exercise.apart] joined again. */
    fun joined(exercise: Exercise, tiles: List<String>): String {
        val sentence = tiles.joinToString(" ")
        return if (exercise.apart) sentence.replace("' ", "'").replace(BY_HYPHEN, "-").replaceFirstChar(Char::uppercase) else sentence
    }

    /**
     * A practice round: the lesson's own exercises in their written order, which goes from
     * recognising to producing. With [more], up to [EXTRA_PRACTICE] exercises made from the
     * lesson's examples are added, each a sentence to rebuild from tiles, so a lesson can
     * be practised again without repeating the same questions.
     */
    fun round(lesson: Lesson, more: Boolean, random: Random): List<Exercise> {
        if (!more) return lesson.exercises
        val asked = lesson.exercises.map { it.sentence }.toSet()
        val made = lesson.examples
            .filter { it.fr !in asked && tiles(it.fr).size in 3..14 && !it.fr.endsWith(",") && GAP !in it.fr }
            .distinctBy { it.fr }
            .shuffled(random)
            .take(EXTRA_PRACTICE)
            // Rebuilt from tiles, not typed: an example lists only other orders of its own words, so a
            // typed translation would mark correct French wrong.
            .map { line -> Exercise(ExerciseType.Build, en = line.en, answer = line.fr, accept = line.accept) }
        // A lesson can ask about one sentence in two ways, which is once too often in a round this short.
        return (lesson.exercises.shuffled(random).distinctBy { it.sentence }.take(4) + made).shuffled(random)
    }

    /**
     * The lessons a learner gets the most from next, best first: those of their level, then what they left behind one
     * level below, then the level above. After those come the higher levels, and at the end the lower ones.
     * Someone who has done less than a quarter of the level below started above it, so it isn't offered between
     * their own level and the next.
     * A level goes in the order of the library. From A2 on, a lesson moves up a little when more of its words are
     * started. A lesson waits for the ones it builds on, except those below the learner's level: someone who starts
     * at A2 would otherwise get the passé composé after everything else, for want of the A1 lessons.
     */
    fun suggest(
        lessons: List<Lesson>,
        learner: Level,
        done: Set<String>,
        knownShare: (Lesson) -> Float,
        limit: Int = 3,
    ): List<Lesson> {
        val cap = limit.coerceAtLeast(0)
        if (cap == 0) return emptyList()
        // A learner above the highest level the library has gets that level's lessons.
        val top = lessons.maxOfOrNull { it.level.ordinal } ?: return emptyList()
        val target = minOf(learner.ordinal, top)
        val open = lessons.filter { it.id !in done }
        val levels = lessons.associate { it.id to it.level.ordinal }
        val places = lessons.groupBy { it.level }.values
            .flatMap { level -> level.mapIndexed { i, l -> l.id to i / level.size.toFloat() } }.toMap()
        // The commonest words come first in the cards, and most are verbs. Counted at A1, they would put the
        // imperative before the articles and ordering a coffee two weeks later. Above it, a lesson with all of its
        // words started passes about a third of its level at most, or the grammar would crowd together at the front.
        val shareWeight = if (target == Level.A1.ordinal) 0f else 0.3f
        val below = lessons.filter { it.level.ordinal == target - 1 }.let { all -> all.any() && 4 * all.count { it.id in done } >= all.size }
        val near = open.filter { it.level.ordinal - target in (if (below) -1 else 0)..1 }
        val candidates = near.ifEmpty {
            val next = open.filter { it.level.ordinal > target }.minOfOrNull { it.level } ?: open.maxOfOrNull { it.level }
            open.filter { it.level == next }
        }
        fun score(l: Lesson): Float {
            val turn = when (l.level.ordinal - target) {
                0 -> 0
                -1 -> 1
                else -> 2
            }
            val share = knownShare(l).let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
            // A lesson whose groundwork isn't done waits behind the ones that lay it. One from below the
            // learner's level, offered to catch up, still waits for others of its own level.
            val from = minOf(target, l.level.ordinal)
            val missing = l.after.count { it !in done && levels.getOrElse(it) { -1 } >= from }
            // The words and the place differ by less than 2 between any two lessons, so a level stays together.
            // Missing groundwork weighs more than the turn of a level.
            return shareWeight * share - places.getValue(l.id) - 2f * turn - 6f * missing
        }
        val best = candidates.sortedByDescending(::score).take(cap)
        // The last lessons of a level aren't always enough to fill the list. What comes after them does.
        if (best.isEmpty() || best.size == cap) return best
        return best + suggest(lessons, learner, done + best.map { it.id }, knownShare, cap - best.size)
    }

    /**
     * What to do after [lesson]: the best suggestion, the same as on Today, while the learner works near their own
     * level or where the suggestions have led them. Anywhere else they are following an order of their own, a
     * course's or a teacher's, so it is the next lesson in the library.
     */
    fun follow(lessons: List<Lesson>, lesson: Lesson, learner: Level, done: Set<String>, knownShare: (Lesson) -> Float): Lesson? {
        fun best(done: Set<String>) = suggest(lessons, learner, done, knownShare, limit = 1).firstOrNull()
        val near = lesson.level.ordinal - learner.ordinal in -1..1
        val suggested = if (near || best(done - lesson.id)?.level == lesson.level) best(done + lesson.id) else null
        return suggested ?: next(lessons, lesson.id, done)
    }

    /** The lesson after [id] in the library, at any level, that isn't in [done]. */
    fun next(lessons: List<Lesson>, id: String, done: Set<String>): Lesson? {
        val i = lessons.indexOfFirst { it.id == id }
        if (i < 0) return null
        return (lessons.drop(i + 1) + lessons.take(i)).firstOrNull { it.id !in done }
    }
}
