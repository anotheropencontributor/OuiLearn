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

package app.ouilearn.core.smallwords

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.near
import app.ouilearn.core.lessons.Exercise
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.places.Place
import app.ouilearn.core.places.PlaceQuestion
import app.ouilearn.core.places.PlaceTrainer
import app.ouilearn.core.places.PlaceWord
import app.ouilearn.core.practice.LevelMix
import app.ouilearn.core.practice.Mixed
import kotlin.random.Random
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the groups of Small words are sorted by, in the order the page shows them. */
enum class WordKind { Prepositions, BeforeNoun, Pronouns, Joining, Quality }

/**
 * What Small words can ask about, easiest first. [level] is where a learner meets the
 * group. The [id] is stored and is in routines people have shared.
 */
enum class WordGroup(val id: String, val level: Level, val kind: WordKind) {
    CountriesIn("countries-in", Level.A1, WordKind.Prepositions),
    CountriesFrom("countries-from", Level.A1, WordKind.Prepositions),
    DuDe("du-de", Level.A1, WordKind.BeforeNoun),
    MeTeSe("me-te-se", Level.A1, WordKind.Pronouns),
    CeCet("ce-cet", Level.A1, WordKind.BeforeNoun),
    Quel("quel", Level.A1, WordKind.BeforeNoun),
    LeLui("le-lui", Level.A2, WordKind.Pronouns),
    YEn("y-en", Level.A2, WordKind.Pronouns),
    ADe("a-de", Level.A2, WordKind.Prepositions),
    QuiQue("qui-que", Level.A2, WordKind.Joining),
    Order("order", Level.A2, WordKind.Pronouns),
    BonBien("bon-bien", Level.A2, WordKind.Quality),
    Tout("tout", Level.A2, WordKind.BeforeNoun),
    DansEn("dans-en", Level.A2, WordKind.Prepositions),
    Lequel("lequel", Level.B1, WordKind.Joining),
    CeQui("ce-qui", Level.B1, WordKind.Joining),
    ;

    /** A few words that show what it asks, and what they mean. */
    val example: Pair<String, String>
        get() = when (this) {
            CountriesIn -> "au Canada" to "in Canada"
            CountriesFrom -> "du Canada" to "from Canada"
            DuDe -> "du pain" to "some bread"
            MeTeSe -> "je me lève" to "I get up"
            CeCet -> "cet homme" to "this man"
            Quel -> "quelle heure" to "what time"
            LeLui -> "je lui parle" to "I talk to her"
            YEn -> "j’y vais" to "I’m going there"
            ADe -> "j’apprends à lire" to "I’m learning to read"
            QuiQue -> "l’ami qui rit" to "the friend who laughs"
            Order -> "donne-le-moi" to "give it to me"
            BonBien -> "il va mieux" to "he’s better"
            Tout -> "tous les jours" to "every day"
            DansEn -> "dans une heure" to "in an hour"
            Lequel -> "lequel ?" to "which one?"
            CeQui -> "ce qui compte" to "what matters"
        }

    /** Its questions are made from the countries, and not written one by one. */
    val countries: Boolean get() = this == CountriesIn || this == CountriesFrom

    companion object {
        fun of(id: String?): WordGroup? = entries.firstOrNull { it.id == id }

        /**
         * The groups that are ticked for a learner at [level] who hasn't ticked any by hand: the few that matter
         * most there. All of them at once would ask for one of each, and nobody learns a rule from one question.
         */
        fun startingAt(level: Level): Set<WordGroup> = when (level) {
            Level.A1 -> setOf(CountriesIn, DuDe, MeTeSe, CeCet)
            Level.A2 -> setOf(LeLui, YEn, QuiQue, DansEn)
            else -> setOf(ADe, Order, Lequel, CeQui)
        }

        /** Every group, those a learner at [level] starts with first, for the ones shown before the rest is asked for. */
        fun order(level: Level): List<WordGroup> = entries.sortedBy { it !in startingAt(level) }

        /** The groups a learner at [level] has met. */
        fun upTo(level: Level): Set<WordGroup> = entries.filterTo(LinkedHashSet()) { it.level <= level }
    }
}

/**
 * One group to practise, or [only] the part of it that a lesson teaches: some of its answers, or some of its
 * reasons by their names or what they start with. It is written `y-en`, `qui-que/qui/que/où`, or `order/command`.
 */
data class WordChoice(val group: WordGroup, val only: Set<String> = emptySet()) {
    override fun toString(): String = (listOf(group.id) + only).joinToString("/")

    /** Whether the part is these reasons, and not these answers. */
    internal fun hasReason(row: WordSentence): Boolean {
        val reason = row.reason.substringAfter(':')
        return only.any { reason == it || reason.startsWith("${it}_") }
    }

    companion object {
        /** The choices of [text], with commas between them. A group of a later version is left out. */
        fun parse(text: String?): List<WordChoice> = text.orEmpty().split(',').mapNotNull { part ->
            val names = part.trim().split('/')
            WordGroup.of(names.first())?.let { WordChoice(it, names.drop(1).toSet()) }
        }

        fun write(choices: List<WordChoice>): String = choices.joinToString(",")
    }
}

/** Why an answer is right. {x} and {y} stand for what a question is about, and {a} for its answer. */
@Serializable
data class WordReason(val en: String, val fr: String)

/** A row of deck/small_words.json, which tools/build_small_words.py writes. A sentence to put together has a wrong tile in [extra] and no gap. */
@Serializable
data class WordSentence(
    val group: String,
    val level: Level,
    val fr: String,
    val en: String,
    val reason: String,
    /** The grammar point that has the rule. */
    val point: String? = null,
    val about: List<String> = emptyList(),
    val answer: String? = null,
    /** Right too: other words for the gap, or other orders of the sentence. */
    val also: List<String> = emptyList(),
    val choices: List<String> = emptyList(),
    /** Words beside the [choices] that could be right as well, so a learner who types one tries again. */
    val open: List<String> = emptyList(),
    val extra: String? = null,
)

/**
 * Why [word] is wrong in [group], for a learner who picked it, or put it in a sentence as the wrong tile. [only] names what it is
 * said for: whole sentences, what they are about, their reasons, or their answers, and any when there are none. With no text, the
 * reason of the question says it already.
 */
@Serializable
data class PickedWord(val group: String, val word: String, @SerialName("for") val only: List<String> = emptyList(), val en: String = "", val fr: String = "")

@Serializable
data class SmallWordsFile(val version: Int, val reasons: Map<String, WordReason>, val questions: List<WordSentence>, val picked: List<PickedWord> = emptyList())

/** A question of Small words. [key] is what a round is kept by while its page is open. */
sealed interface SmallWordQuestion {
    val group: WordGroup
    val key: String

    /** The whole sentence, with the usual answer. */
    val sentence: String

    /** A sentence with a gap, and small words to choose from, always in the same order. */
    sealed interface Gap : SmallWordQuestion {
        /** The sentence with [Lessons.GAP] in it. */
        val text: String
        val choices: List<String>
        val answer: String

        /** What is right too, beside the usual [answer]. */
        val also: List<String>

        fun accepts(word: String): Boolean = word == answer || word in also

        /** Whether the answer can be typed. When no word at all may be right, there is nothing to type. */
        val typable: Boolean get() = NO_WORD !in choices

        /**
         * What a typed answer is worth, or null for one that isn't among the [choices]. [SmallWords.check] says
         * which of those are wrong.
         */
        fun check(typed: String, strictAccents: Boolean = false): DrillResult? {
            fun against(right: String, others: List<String>) =
                Lessons.checkTyped(Exercise(ExerciseType.Gap, en = "", answer = right, accept = others, choices = choices - (also.toSet() - right)), typed, strictAccents)
            val result = against(answer, also)
            if (result != DrillResult.Wrong) return result
            val known = choices.flatMap { listOfNotNull(it, SmallWords.whole(it), SmallWords.elided(it)) }.distinct()
            val letters = AnswerChecker.normalize(typed, accents = false)
            return result.takeIf { known.any { AnswerChecker.normalize(it, accents = false) == letters } }
        }

        /** The one of the [choices] that was [typed], as it is written there, or null for another word. « Me » is « m' » where only that is offered, and the other way round. */
        fun choice(typed: String): String? {
            fun letters(text: String, accents: Boolean) = AnswerChecker.normalize(text, accents = accents)
            return choices.firstOrNull { letters(it, true) == letters(typed, true) } ?: choices.firstOrNull { letters(it, false) == letters(typed, false) }
                ?: choices.firstOrNull { letters(SmallWords.whole(it), true) == letters(typed, true) }
                // « L' » can be « le » or « la ».
                ?: choices.filter { word -> SmallWords.elided(word)?.let { letters(it, true) } == letters(typed, true) }.let { those -> those.firstOrNull(::accepts) ?: those.firstOrNull() }
        }

        /** The right answer that [typed] stands for, as it is written in the sentence: « du » for "Du ", « où » for "ou". */
        fun meant(typed: String): String {
            fun letters(text: String, accents: Boolean) = AnswerChecker.normalize(text, accents = accents)
            val right = listOf(answer) + also
            return right.firstOrNull { letters(it, true) == letters(typed, true) } ?: right.firstOrNull { letters(it, false) == letters(typed, false) } ?: answer
        }

        /** The sentence with [word] in its gap. */
        fun with(word: String): String = if (word == NO_WORD) text.replace("${Lessons.GAP} ", "") else Lessons.fill(text, word)

        override val sentence: String get() = with(answer)
    }

    data class OfCountry(val place: PlaceQuestion) : Gap {
        override val group get() = if (place.going) WordGroup.CountriesIn else WordGroup.CountriesFrom
        override val key get() = "${group.id}:${place.key}"
        override val text get() = "${place.sentence.french} ${Lessons.GAP} ${place.place.name}."
        override val choices get() = PlaceTrainer.words(place.going).map { it.text }
        override val answer get() = place.answer.text
        override val also get() = place.place.also(place.going).map { it.text }
    }

    data class OfSentence(override val group: WordGroup, val row: WordSentence, override val answer: String) : Gap {
        override val key get() = "${group.id}:${row.fr}"
        override val text get() = row.fr
        override val choices get() = row.choices
        override val also get() = row.also
    }

    /** Pronouns to put in their place among the other words of a sentence. */
    data class ToOrder(val row: WordSentence, val exercise: Exercise) : SmallWordQuestion {
        override val group get() = WordGroup.Order
        override val key get() = "${group.id}:${row.fr}"
        override val sentence get() = row.fr
    }

    companion object {
        /** The answer when nothing goes in the gap: « je veux dormir ». */
        const val NO_WORD = "-"
    }
}

/** Picks the questions of Small words. It knows nothing of the page. */
class SmallWords(private val file: SmallWordsFile, private val places: List<Place>) {
    /** The questions with a gap or an order, by group. Those on countries are made from [places] for each round. */
    private val written: Map<WordGroup, List<SmallWordQuestion>> =
        file.questions.mapNotNull(::question).groupBy { it.group }

    /** The letters with an accent that an answer can have, for the keys that type them. */
    val accents: List<String> = (file.questions.filter { it.answer != null }.flatMap { listOfNotNull(it.answer) + it.also } + PlaceWord.entries.map { it.text })
        .flatMap { word -> word.filter { it.isLetter() && it > 'z' }.map(Char::toString) }.distinct().sorted()

    private fun question(row: WordSentence): SmallWordQuestion? {
        val group = WordGroup.of(row.group) ?: return null
        if (group == WordGroup.Order) {
            // « Ne me le donne pas » has no hyphen, which is half of what there is to know. So one is offered.
            return SmallWordQuestion.ToOrder(row, Exercise(ExerciseType.Build, en = row.en, answer = row.fr, accept = row.also, extra = listOfNotNull(row.extra, "-".takeIf { "not_command" in row.reason }), apart = true))
        }
        return SmallWordQuestion.OfSentence(group, row, row.answer ?: return null)
    }

    /** Why the answer of [row] is right, in English and in French. */
    fun reason(row: WordSentence): WordReason? = file.reasons[row.reason]?.let { filled(it.en, it.fr, row) }

    private fun filled(en: String, fr: String, row: WordSentence?): WordReason {
        fun put(text: String) = text.replace("{x}", row?.about?.getOrNull(0).orEmpty()).replace("{y}", row?.about?.getOrNull(1).orEmpty()).replace("{a}", row?.answer.orEmpty())
        return WordReason(put(en), put(fr))
    }

    /**
     * The note on [word] that says most: the one for the sentence, or else for what it is about, for its reason, for its answer, or
     * for any question. An elided word has that of the whole one, unless it has its own. tools/build_small_words.py checks that each
     * wrong choice has one.
     */
    private fun note(group: WordGroup, word: String, names: List<String?>): PickedWord? {
        val those = file.picked.filter { it.group == group.id && (it.word == word || it.word == whole(word)) }
        val tiers = names.map { name -> those.filter { name != null && name in it.only } } + listOf(those.filter { it.only.isEmpty() })
        return tiers.firstOrNull { it.isNotEmpty() }?.let { notes -> notes.firstOrNull { it.word == word } ?: notes.first() }
    }

    /** Why [word] is wrong in [question]. Null where the reason says it already, and for a word that is right. */
    fun aboutPicked(question: SmallWordQuestion.Gap, word: String): WordReason? {
        if (question.accepts(word)) return null
        val row = (question as? SmallWordQuestion.OfSentence)?.row
        val reason = row?.reason?.substringAfter(':') ?: (question as? SmallWordQuestion.OfCountry)?.let { PlaceTrainer.reason(it.place.place).name }
        val names = listOf(row?.fr, row?.about?.firstOrNull(), reason, question.answer, whole(question.answer).takeIf { it != question.answer })
        return note(question.group, word.replace('’', '\''), names)?.takeIf { it.en.isNotEmpty() }?.let { filled(it.en, it.fr, row) }
    }

    /**
     * What a typed answer is worth, or null for a word that isn't counted. One outside the choices is wrong when there is a note
     * that says why, unless it could be right in this sentence. For the rest nothing here knows whether they are good French:
     * the learner sees the choices and tries again.
     */
    fun check(question: SmallWordQuestion.Gap, typed: String, strictAccents: Boolean = false): DrillResult? {
        question.check(typed, strictAccents)?.let { return it }
        val letters = AnswerChecker.normalize(typed, accents = true)
        val open = (question as? SmallWordQuestion.OfSentence)?.row?.open.orEmpty()
        return DrillResult.Wrong.takeIf { open.none { AnswerChecker.normalize(it, accents = true) == letters } && aboutTyped(question, typed) != null }
    }

    /** Why the word that was [typed] for [question] and isn't among its choices doesn't go there, for the usual ones. */
    fun aboutTyped(question: SmallWordQuestion.Gap, typed: String): WordReason? {
        val letters = AnswerChecker.normalize(typed, accents = true)
        val words = file.picked.filter { it.group == question.group.id }.map { it.word }
        val word = words.firstOrNull { AnswerChecker.normalize(it, accents = true) == letters }
            ?: words.firstOrNull { word -> elided(word)?.let { AnswerChecker.normalize(it, accents = true) } == letters }
        return word?.let { aboutPicked(question, it) }
    }

    /** Why the [answer] picked or typed for [question] is wrong. « Ou » for « où » is another word, with a note of its own. */
    fun aboutAnswer(question: SmallWordQuestion.Gap, answer: String): WordReason? {
        val word = question.choice(answer) ?: return aboutTyped(question, answer)
        if (!question.accepts(word)) return aboutPicked(question, word)
        val accentOnly = AnswerChecker.normalize(word, accents = false) == AnswerChecker.normalize(answer, accents = false)
        return if (accentOnly) aboutTyped(question, answer) else null
    }

    /** Why the wrong tile of [question] doesn't belong in it, for a learner who used it. Null where the reason says it already. */
    fun aboutExtra(question: SmallWordQuestion.ToOrder): WordReason? {
        val row = question.row
        return note(question.group, row.extra ?: return null, listOf(row.fr, row.about.firstOrNull(), row.reason.substringAfter(':')))?.takeIf { it.en.isNotEmpty() }?.let { filled(it.en, it.fr, row) }
    }

    /** Whether [choice] asks [question]. */
    fun asks(choice: WordChoice, question: SmallWordQuestion): Boolean = choice.group == question.group && narrowed(question, choice) != null

    /** The written questions of [choice] for a learner at [level]: those up to that level, or up to the group's own when it is higher. */
    fun pool(choice: WordChoice, level: Level): List<SmallWordQuestion> =
        written[choice.group].orEmpty().filter { levelOf(it) <= maxOf(level, choice.group.level) }.mapNotNull { narrowed(it, choice) }

    /** [question] as [choice] asks it, or null when it doesn't. */
    private fun narrowed(question: SmallWordQuestion, choice: WordChoice): SmallWordQuestion? = when {
        choice.only.isEmpty() || question is SmallWordQuestion.OfCountry -> question
        question is SmallWordQuestion.ToOrder -> question.takeIf { choice.hasReason(it.row) }
        question !is SmallWordQuestion.OfSentence -> null
        choice.hasReason(question.row) -> question
        whole(question.answer) !in choice.only -> null
        // The other answers haven't been taught yet, so they aren't offered either.
        else -> question.copy(row = question.row.copy(choices = question.row.choices.filter { whole(it) in choice.only }))
    }

    /**
     * A round of [size] questions, spread evenly over [choices]. In each group every answer gets its turn,
     * so that a common one doesn't crowd out the rest. Its first question is of the learner's own [level], or of
     * the hardest there is below it, and an answer with none of those comes in between. So a round of several
     * groups is mostly of their level, and one group alone goes over easier ones too. The questions in [asked],
     * those of the rounds before with the latest at the end, wait until there are no others, and come again in that order.
     * They come sooner where one answer would otherwise fill more than half of a group's questions.
     */
    fun round(choices: List<WordChoice>, level: Level, size: Int, random: Random, asked: List<String> = emptyList()): List<SmallWordQuestion> =
        round(choices, level, size, random, asked, alone = false)

    /**
     * A round of the learner's own [level] alone but for a question now and then from the one below or above it
     * ([LevelMix]). [done] is whether they have done what their level has.
     */
    fun mixed(choices: List<WordChoice>, level: Level, size: Int, random: Random, asked: List<String>, done: Boolean): List<Mixed<SmallWordQuestion>> {
        fun at(level: Level) = round(choices, level, size, random, asked, alone = true)
        return LevelMix.round(at(level), at(LevelMix.easier(level)), at(LevelMix.harder(level)), level, size, done, random)
    }

    /** Whether every question of [choices] at [level] is among those [asked], or for a country, one about it. */
    fun hasAskedAll(choices: List<WordChoice>, level: Level, asked: Collection<String>): Boolean {
        val keys = asked.toHashSet()
        // A round takes the countries in turn whichever way they are asked, so one way is enough here too.
        val places = asked.filter { WordGroup.of(it.substringBefore(':'))?.countries == true }.mapTo(HashSet()) { it.split(':')[1] }
        return choices.all { choice ->
            if (choice.group.countries) this.places.none { it.level == level && it.id !in places }
            else pool(choice, level).none { levelOf(it) == level && it.key !in keys }
        }
    }

    private fun round(choices: List<WordChoice>, level: Level, size: Int, random: Random, asked: List<String>, alone: Boolean): List<SmallWordQuestion> {
        val groups = choices.distinctBy { it.group }.shuffled(random)
        if (groups.isEmpty()) return emptyList()
        val picked = groups.map { choice -> pick(choice, level, size, random, asked, alone) }
        // One from each group in turn, which also fills a round where a group has fewer than its share.
        // « Je vais en Italie » and « Mon cousin vient d’Italie » don't stand in one round.
        return (0 until size).flatMap { i -> picked.mapNotNull { it.getOrNull(i) } }
            .distinctBy { (it as? SmallWordQuestion.OfCountry)?.place?.place?.id ?: it.key }
            .take(size).shuffled(random)
    }

    /** Up to [size] questions of one group, the ones to ask first at the front. [alone] leaves out every other level. */
    private fun pick(choice: WordChoice, level: Level, size: Int, random: Random, asked: List<String>, alone: Boolean): List<SmallWordQuestion> {
        if (choice.group.countries) {
            val before = asked.filter { WordGroup.of(it.substringBefore(':'))?.countries == true }.map { it.split(':')[1] }
            return PlaceTrainer.round(if (alone) places.filter { it.level == level } else places, level, choice.group == WordGroup.CountriesIn, size, random, before).map(SmallWordQuestion::OfCountry)
        }
        // A lesson above the learner's level can teach a part that has little or nothing to ask up to it.
        val pool = if (alone) pool(choice, level).filter { levelOf(it) == level } else Level.entries.asSequence().filter { it >= level }.map { pool(choice, it) }.firstOrNull { choice.only.isEmpty() || it.size >= size } ?: pool(choice, Level.entries.last())
        val own = minOf(level, pool.maxOfOrNull(::levelOf) ?: level)
        // Where each question stands among those asked, and -1 for one that hasn't been.
        val turns = asked.withIndex().associate { (at, key) -> key to at }
        fun wait(question: SmallWordQuestion) = turns[question.key] ?: -1
        val (atLevel, below) = pool.groupBy(::turnOf).values.shuffled(random).map { same ->
            val (hard, others) = same.shuffled(random).partition { levelOf(it) == own }
            alternate(hard, others).sortedBy(::wait)
        }.partition { same -> same.any { levelOf(it) == own } }
        val answers = alternate(atLevel, below)
        val inTurn = (0 until (answers.maxOfOrNull { it.size } ?: 0)).flatMap { i -> answers.mapNotNull { it.getOrNull(i) } }
        // Once the rarer answers have all been asked, only the common one is left to ask, and a round of ten « de »
        // needs no thought. So beyond half of a round, the others come again first.
        val times = HashMap<String, Int>()
        val (even, tooMany) = inTurn.sortedBy(::wait).partition { question ->
            val nth = (times[turnOf(question)] ?: 0) + 1
            times[turnOf(question)] = nth
            nth <= (size + 1) / 2
        }
        return (even + tooMany).take(size)
    }

    private fun <T> alternate(first: List<T>, second: List<T>): List<T> =
        (0 until maxOf(first.size, second.size)).flatMap { i -> listOfNotNull(first.getOrNull(i), second.getOrNull(i)) }

    /** What takes turns in a group: the answers, or for the order of pronouns the rules. */
    private fun turnOf(question: SmallWordQuestion): String = when (question) {
        is SmallWordQuestion.OfSentence -> whole(question.answer)
        is SmallWordQuestion.ToOrder -> question.row.reason
        is SmallWordQuestion.OfCountry -> question.answer
    }

    private fun levelOf(question: SmallWordQuestion): Level = when (question) {
        is SmallWordQuestion.OfSentence -> question.row.level
        is SmallWordQuestion.ToOrder -> question.row.level
        is SmallWordQuestion.OfCountry -> question.place.place.level
    }

    /** The questions kept by their [SmallWordQuestion.key], with the choices that [choices] leaves them. */
    fun questions(keys: List<String>, choices: List<WordChoice> = emptyList()): List<SmallWordQuestion> {
        val byKey = written.values.flatten().associateBy { it.key }
        return keys.mapNotNull { key ->
            val group = WordGroup.of(key.substringBefore(':')) ?: return@mapNotNull null
            if (group.countries) {
                PlaceTrainer.questions(places, listOf(key.substringAfter(':'))).singleOrNull()?.let(SmallWordQuestion::OfCountry)?.takeIf { it.group == group }
            } else {
                val question = byKey[key] ?: return@mapNotNull null
                choices.firstOrNull { it.group == group }?.let { narrowed(question, it) } ?: question
            }
        }
    }

    /** A few sentences that show what [group] is about, one for each answer, easiest first. */
    fun examples(group: WordGroup, most: Int): List<SmallWordQuestion> = written[group].orEmpty().sortedBy(::levelOf).distinctBy(::turnOf).take(most)

    /** The groups that ask for [word], for its page to lead to them. */
    fun groupsWith(word: String): List<WordGroup> = WordGroup.entries.filter { group ->
        if (group.countries) PlaceTrainer.words(group == WordGroup.CountriesIn).any { it.text == word }
        else written[group].orEmpty().count { it is SmallWordQuestion.OfSentence && whole(it.answer) == word } >= ENOUGH
    }

    /** The sentences of [day] for a learner at [level], from one of the groups up to that level and each with another word: « du beurre », « de l’ail ». */
    fun ofTheDay(level: Level, day: Long, count: Int = 1): List<SmallWordQuestion> {
        val random = Random(day)
        // A round has some easier questions, and a page with one or two sentences has no room for those.
        val several = round(WordGroup.upTo(level).map(::WordChoice), level, SENTENCES, random)
        val first = several.firstOrNull { levelOf(it) in level.near } ?: several.firstOrNull() ?: return emptyList()
        val others = round(listOf(WordChoice(first.group)), level, SENTENCES, random).filter { it.sentence != first.sentence }
        fun word(question: SmallWordQuestion) = (question as? SmallWordQuestion.Gap)?.let { whole(it.answer) }
        return (listOf(first) + others.sortedWith(compareBy({ word(it) == word(first) }, { levelOf(it) !in level.near }))).distinctBy { it.sentence }.take(count)
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): SmallWordsFile = json.decodeFromString(SmallWordsFile.serializer(), text)

        /** Enough sentences of a group for one of them to have another word. */
        private const val SENTENCES = 12

        /** How often a group asks for a word before the word's page names it. */
        private const val ENOUGH = 3

        private val WHOLE = mapOf("m'" to "me", "t'" to "te", "s'" to "se", "d'" to "de", "l'" to "le", "qu'" to "que", "ce qu'" to "ce que", "qu'est-ce qu'" to "qu'est-ce que")
        private val ELIDED = WHOLE.entries.associate { (short, long) -> long to short } + ("la" to "l'")

        /** The word as it is before a consonant: « qu' » is « que ». */
        fun whole(word: String): String = WHOLE[word] ?: word

        /** The word as it is before a vowel, or null for one that doesn't change: « que » is « qu' ». */
        internal fun elided(word: String): String? = ELIDED[word]
    }
}
