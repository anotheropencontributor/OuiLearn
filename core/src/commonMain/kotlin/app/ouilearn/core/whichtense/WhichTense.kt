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

package app.ouilearn.core.whichtense

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.ReformSpelling
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.practice.LevelMix
import app.ouilearn.core.practice.Mixed
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbTense
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the contrasts of Which tense? are sorted by, in the order the page shows them. */
enum class TenseKind { Past, Future, If, Subjunctive }

/**
 * The contrasts that Which tense? can ask about. [level] is where a learner meets the contrast. The [id] is
 * stored and is in routines people have shared.
 */
enum class TenseGroup(val id: String, val level: Level, val kind: TenseKind) {
    JustDone("passe-recent", Level.A1, TenseKind.Past),
    ImparfaitPasseCompose("imparfait-passe-compose", Level.A2, TenseKind.Past),
    Depuis("depuis", Level.A2, TenseKind.Past),
    EtreAvoir("etre-avoir", Level.A2, TenseKind.Past),
    PlusQueParfait("plus-que-parfait", Level.B1, TenseKind.Past),
    PasseSimple("passe-simple", Level.B2, TenseKind.Past),
    ProcheSimple("futur-proche-simple", Level.A2, TenseKind.Future),
    QuandFutur("quand-futur", Level.B1, TenseKind.Future),
    FuturConditionnel("futur-conditionnel", Level.B1, TenseKind.Future),
    FuturAnterieur("futur-anterieur", Level.B2, TenseKind.Future),
    Si("si", Level.B1, TenseKind.If),
    ConditionnelPasse("conditionnel-passe", Level.B2, TenseKind.If),
    SubjonctifIndicatif("subjonctif-indicatif", Level.B1, TenseKind.Subjunctive),
    SubjonctifInfinitif("subjonctif-infinitif", Level.B1, TenseKind.Subjunctive),
    SubjonctifSens("subjonctif-sens", Level.B2, TenseKind.Subjunctive),
    SubjonctifPasse("subjonctif-passe", Level.B2, TenseKind.Subjunctive),
    ;

    /** A few words that show what it asks, and what they mean. */
    val example: Pair<String, String>
        get() = when (this) {
            JustDone -> "je viens de manger" to "I’ve just eaten"
            ImparfaitPasseCompose -> "il dormait, elle est entrée" to "he was asleep, she came in"
            Depuis -> "je vis ici depuis un an" to "I’ve lived here for a year"
            EtreAvoir -> "elle a sorti le chien" to "she took the dog out"
            PlusQueParfait -> "elle était déjà partie" to "she’d already left"
            PasseSimple -> "elle ouvrit la porte" to "she opened the door"
            ProcheSimple -> "je vais partir, je partirai" to "I’m going to leave, I’ll leave"
            QuandFutur -> "quand tu arriveras" to "when you get here"
            FuturConditionnel -> "il a dit qu’il viendrait" to "he said he’d come"
            FuturAnterieur -> "quand j’aurai fini" to "when I’ve finished"
            Si -> "si j’avais le temps" to "if I had the time"
            ConditionnelPasse -> "j’aurais dû venir" to "I should have come"
            SubjonctifIndicatif -> "je veux qu’il vienne" to "I want him to come"
            SubjonctifInfinitif -> "avant de partir" to "before leaving"
            SubjonctifSens -> "quelqu’un qui sache" to "someone who’d know"
            SubjonctifPasse -> "content qu’il soit venu" to "glad he came"
        }

    companion object {
        fun of(id: String?): TenseGroup? = entries.firstOrNull { it.id == id }

        /** The contrasts of [text], with commas between them. One of a later version is left out. */
        fun parse(text: String?): List<TenseGroup> = text.orEmpty().split(',').mapNotNull { of(it.trim()) }

        fun write(groups: Collection<TenseGroup>): String = groups.joinToString(",") { it.id }

        /**
         * The contrasts that are ticked for a learner at [level] who hasn't ticked any by hand. The conditionnel
         * passé and the subjonctif passé never are: they wait for those who want them.
         */
        fun startingAt(level: Level): Set<TenseGroup> = when (level) {
            Level.A1 -> setOf(JustDone)
            Level.A2 -> setOf(ImparfaitPasseCompose, Depuis, ProcheSimple)
            Level.B1 -> setOf(ImparfaitPasseCompose, Depuis, PlusQueParfait, QuandFutur, Si, SubjonctifIndicatif)
            Level.B2 -> setOf(ImparfaitPasseCompose, PlusQueParfait, FuturConditionnel, FuturAnterieur, Si, SubjonctifIndicatif, SubjonctifSens)
            else -> setOf(ImparfaitPasseCompose, PlusQueParfait, PasseSimple, FuturAnterieur, Si, SubjonctifIndicatif, SubjonctifSens)
        }

        /** Every contrast, those a learner at [level] starts with first, for the ones shown before the rest is asked for. */
        fun order(level: Level): List<TenseGroup> = entries.sortedBy { it !in startingAt(level) }

        /** The contrasts a learner at [level] has met. */
        fun upTo(level: Level): Set<TenseGroup> = entries.filterTo(LinkedHashSet()) { it.level <= level }
    }
}

/** A tense as a choice names it. The [verb] table of Conjugation has it, but for the infinitif. */
@Serializable
enum class StoryTense(val verb: VerbTense?) {
    PasseRecent(VerbTense.PasseRecent),
    Present(VerbTense.Present),
    PasseCompose(VerbTense.PasseCompose),

    /** The passé composé with one auxiliary or the other, where that is the question. */
    PasseComposeEtre(VerbTense.PasseCompose),
    PasseComposeAvoir(VerbTense.PasseCompose),
    Imparfait(VerbTense.Imparfait),
    PlusQueParfait(VerbTense.PlusQueParfait),
    PasseSimple(VerbTense.PasseSimple),
    PasseAnterieur(VerbTense.PasseAnterieur),
    FuturProche(VerbTense.FuturProche),
    FuturSimple(VerbTense.FuturSimple),
    FuturAnterieur(VerbTense.FuturAnterieur),
    Conditionnel(VerbTense.Conditionnel),
    ConditionnelPasse(VerbTense.ConditionnelPasse),
    Subjonctif(VerbTense.Subjonctif),
    SubjonctifPasse(VerbTense.SubjonctifPasse),
    SubjonctifImparfait(VerbTense.SubjonctifImparfait),
    SubjonctifPlusQueParfait(VerbTense.SubjonctifPlusQueParfait),
    Infinitif(null),
    InfinitifPasse(null),
}

/** What the page says of an answer, in English and in French. {x} stands for the hint word. */
@Serializable
data class TenseText(val en: String, val fr: String)

/** A form for a gap. One that is right [also] has a [note] on what it means, and a wrong one on what it would say. The usual answer has none. */
@Serializable
data class TenseChoice(val tense: StoryTense, val form: String, val also: Boolean = false, val note: String? = null)

/**
 * A gap in a story. The [subject] is there when it is « je », since the verb can make it « j’ ». [infinitive] is the [verb] without
 * the pronouns and the negative around it. The [hint] is a word of the story, and [about] says which tenses it usually goes with.
 */
@Serializable
data class TenseGap(
    val verb: String,
    val infinitive: String,
    val reason: String,
    /** The usual answer comes first here, and never on the page: see [TenseQuestion.InStory.choices]. */
    val choices: List<TenseChoice>,
    val subject: String = "",
    val hint: String? = null,
    val about: String? = null,
)

/** One of several sentences that are all right, and what it says: [en] in English, and [means] in French. */
@Serializable
data class TenseMeaning(val tense: StoryTense, val fr: String, val en: String, val means: String)

/** A row of deck/which_tense.json, which tools/build_which_tense.py writes: a story with [gaps], or sentences to tell apart in [which]. */
@Serializable
data class TenseStory(
    val id: String,
    val group: String,
    val level: Level,
    val fr: String = "",
    val en: String = "",
    val gaps: List<TenseGap> = emptyList(),
    val which: List<TenseMeaning> = emptyList(),
) {
    /** How many questions it holds. */
    val size: Int get() = if (which.isEmpty()) gaps.size else 1
}

/** A tense on the page Compare the tenses. [shape] is how the line of time draws it: a dot for one point, a line for what lasts, and nothing when it isn't on it. */
@Serializable
data class TenseRow(val part: String, val tense: StoryTense, val fr: String, val english: String, val en: String, val means: String, val words: List<String> = emptyList(), val shape: String? = null)

/** What Compare the tenses shows. In [fr], each verb stands between two asterisks. */
@Serializable
data class TenseComparison(val fr: String, val en: String, val rows: List<TenseRow>)

@Serializable
data class WhichTenseFile(
    val version: Int,
    /** The grammar points that have the rule of each contrast. */
    val points: Map<String, List<String>>,
    val texts: Map<String, TenseText>,
    val questions: List<TenseStory>,
    val compare: TenseComparison,
)

/** What a typed answer is worth. */
sealed interface TypedTense {
    /** One of the forms that fit, [slip] when an accent is missing. */
    data class Right(val choice: TenseChoice, val slip: Boolean) : TypedTense

    /** The form of a tense that doesn't fit. */
    data class OtherTense(val choice: TenseChoice) : TypedTense

    /** A form that doesn't exist, or goes with another subject, though it is closest to that of [choice], which fits. */
    data class WrongForm(val choice: TenseChoice) : TypedTense

    /** Good French perhaps, but a [tense] that isn't among the choices, so it isn't called wrong. */
    data class NotAmong(val tense: VerbTense) : TypedTense

    data object Wrong : TypedTense
}

/** A question of Which tense?. [key] is what a round is kept by while its page is open. */
sealed interface TenseQuestion {
    val story: TenseStory
    val key: String
    val group: TenseGroup

    /** The gap [at] of a story. The ones before it are filled in. */
    data class InStory(override val group: TenseGroup, override val story: TenseStory, val at: Int) : TenseQuestion {
        override val key get() = "${story.id}:$at"
        val gap: TenseGap get() = story.gaps[at]
        val answer: TenseChoice get() = gap.choices.first()

        /** The forms to choose from, always in the order of the tenses, so that their place says nothing. */
        val choices: List<TenseChoice> get() = gap.choices.sortedBy { it.tense }

        /** What is right too, beside the usual [answer]. */
        val also: List<TenseChoice> get() = gap.choices.filter { it.also }

        fun accepts(choice: TenseChoice): Boolean = choice == answer || choice.also

        /** The story with [form] in this gap, and the usual form in every other. */
        fun with(form: String): String = pieces.zip(story.gaps.indices.map { if (it == at) form else story.gaps[it].choices.first().form } + "").joinToString("") { (text, word) -> text + word }

        /** The sentence of the story that this gap is in, with [form]. */
        fun sentence(form: String): String {
            val before = pieces.take(at + 1).zip(story.gaps.take(at).map { it.choices.first().form } + "").joinToString("") { (text, word) -> text + word }
            val whole = with(form)
            val start = END.findAll(before).lastOrNull()?.let { it.range.last + 1 } ?: 0
            val from = before.length + form.length
            val end = END.find(whole, from)?.let { it.range.first + it.value.trimEnd().length } ?: whole.length
            // The dash of a dialogue belongs to whoever speaks next.
            return whole.substring(start, end).trim().removePrefix("—").removeSuffix("—").trim()
        }

        /** What stands before, between, and after the gaps. */
        val pieces: List<String> get() = story.fr.split(Lessons.GAP)

        /** What a typed answer is worth: with or without the subject, and in any gender the story leaves open. */
        fun check(typed: String, strictAccents: Boolean = false): TypedTense {
            val strict = AnswerChecker.normalize(AnswerChecker.tidy(typed), accents = true)
            if (strict.isEmpty()) return TypedTense.Wrong
            matching(strict, strictAccents)?.let { return it }
            // « Il va pleuvoir » where the story has « il » already.
            val bare = withoutWhatStandsBefore(strict)
            if (bare != strict) matching(bare, strictAccents)?.let { return it }
            return closest(bare)
        }

        /** What [strict] is worth when it is one of the choices, but for its accents. */
        private fun matching(strict: String, strictAccents: Boolean): TypedTense? {
            fun worth(choice: TenseChoice, slip: Boolean) = if (accepts(choice)) TypedTense.Right(choice, slip) else TypedTense.OtherTense(choice)
            gap.choices.firstOrNull { choice -> ways(choice).any { ReformSpelling.same(strict, AnswerChecker.normalize(it, accents = true), gap.infinitive) } }?.let { return worth(it, slip = false) }
            // « Parlé » for « parle » isn't an accent that slipped.
            if (hasNoTense(strict)) return null
            val loose = AnswerChecker.normalize(strict, accents = false)
            for (choice in gap.choices) {
                val verdicts = ways(choice).filter { AnswerChecker.normalize(it, accents = false) == loose }.map { AnswerChecker.accentVerdict(strict, AnswerChecker.normalize(it, accents = true), strictAccents) }
                if (verdicts.isEmpty()) continue
                if (Verdict.Correct in verdicts || Verdict.CorrectWithAccentSlip in verdicts) return worth(choice, slip = true)
                return if (accepts(choice)) TypedTense.WrongForm(choice) else TypedTense.OtherTense(choice)
            }
            return null
        }

        /** What [strict] is worth when it is none of the choices: the form of another person or another tense, or a slip near one of them. */
        private fun closest(strict: String): TypedTense {
            if (hasNoTense(strict)) return TypedTense.Wrong
            val loose = AnswerChecker.normalize(strict, accents = false)
            val lines = FrenchConjugator.conjugate(gap.infinitive)?.tenses.orEmpty().filterKeys { it != VerbTense.Imperatif }
                .mapValues { (_, lines) -> lines.map { line -> if (line.form.isEmpty()) emptySet() else setOf(plain(line.form), plain(line.spoken)) } }
            val said = setOf(loose, withoutPronouns(loose))
            fun offered(tense: VerbTense, fits: Boolean) = gap.choices.firstOrNull { it.tense.verb == tense && accepts(it) == fits }
            val tenses = lines.filterValues { all -> all.any { line -> line.any { it in said } } }.keys
            tenses.firstNotNullOfOrNull { offered(it, fits = true) }?.let { return TypedTense.WrongForm(it) }
            val persons = gap.choices.flatMapTo(HashSet()) { choice ->
                lines[choice.tense.verb].orEmpty().withIndex().filter { (_, line) -> line.any { plain(choice.form).endsWith(it) } }.map { it.index }
            }
            val others = tenses.filter { offered(it, fits = false) == null }
            others.firstOrNull { tense -> persons.any { person -> lines.getValue(tense).getOrNull(person).orEmpty().any { it in said } } }?.let { return TypedTense.NotAmong(it) }
            tenses.firstNotNullOfOrNull { offered(it, fits = false) }?.let { return TypedTense.OtherTense(it) }
            others.firstOrNull()?.let { return TypedTense.NotAmong(it) }

            // No form of the verb, so the one it looks most like, when none of another tense is as near.
            fun away(text: String) = said.minOf { AnswerChecker.levenshtein(it, text) }
            val near = gap.choices.map { choice -> choice to ways(choice).minOf { away(plain(it)) } }.sortedBy { it.second }
            val (choice, distance) = near.first()
            val elsewhere = lines.filterKeys { it != choice.tense.verb }.values.minOfOrNull { all -> all.flatten().minOfOrNull(::away) ?: Int.MAX_VALUE } ?: Int.MAX_VALUE
            return if (accepts(choice) && distance * 2 <= loose.length && distance <= elsewhere && near.none { it.first != choice && it.second == distance }) TypedTense.WrongForm(choice) else TypedTense.Wrong
        }

        private fun plain(text: String) = AnswerChecker.normalize(text, accents = false)

        /** Whether [strict] is the infinitif or the participle alone, which say no tense. « Fait » and « faites » are forms of the présent too. */
        private fun hasNoTense(strict: String): Boolean {
            val participles = FrenchConjugator.pastParticiple(gap.infinitive)?.let(FrenchConjugator::agreedParticiples).orEmpty()
            if (strict != AnswerChecker.normalize(gap.infinitive, accents = true) && strict !in participles) return false
            return FrenchConjugator.conjugate(gap.infinitive)?.tenses.orEmpty().values.none { lines -> lines.any { it.form == strict } }
        }

        /** [strict] without the words that the story has just before the gap. */
        private fun withoutWhatStandsBefore(strict: String): String {
            val before = AnswerChecker.normalize(pieces[at], accents = true)
            fun starts(at: Int, text: String) = at == 0 || text[at - 1] == ' ' || text[at - 1] == '\''
            return strict.indices.filter { it > 0 && starts(it, strict) }.lastOrNull { end ->
                val again = strict.take(end).trimEnd()
                before.endsWith(again) && starts(before.length - again.length, before)
            }?.let(strict::drop) ?: strict
        }

        /** The table has no « ne » and no object, so those before the verb go. A verb with « se » keeps it. */
        private fun withoutPronouns(loose: String): String = if (gap.infinitive.startsWith("se ") || gap.infinitive.startsWith("s’")) loose.replace(NEGATIVE, "") else loose.replace(PRONOUNS, "")

        /** Every way to write [choice]: with « je » or not, and with the participle of a man, a woman, or several people where the story doesn't say. */
        private fun ways(choice: TenseChoice): List<String> {
            val open = gap.subject.isNotEmpty() || OPEN_BEFORE.containsMatchIn(pieces[at]) || OPEN_INSIDE.containsMatchIn(choice.form)
            val participle = if (open) FrenchConjugator.pastParticiple(gap.infinitive) else null
            val agreed = participle?.let(FrenchConjugator::agreedParticiples).orEmpty()
            val words = choice.form.split(' ')
            val last = words.indexOfLast { it in agreed }
            // One person is never several, and several are never one.
            val forms = if (last < 1) listOf(choice.form) else {
                val plural = agreed.indexOf(words[last]) >= 2
                val several = OPEN_NUMBER.containsMatchIn(pieces[at])
                agreed.filterIndexed { i, _ -> several || (i >= 2) == plural }.map { word -> words.toMutableList().also { it[last] = word }.joinToString(" ") }
            }
            return if (gap.subject.isEmpty()) forms else forms.flatMap { listOf(it, it.replace(JE, "")) }
        }
    }

    /** Sentences that are all right. The question gives a meaning, and the learner finds the sentence that has it. */
    data class WhichOne(override val group: TenseGroup, override val story: TenseStory, val at: Int) : TenseQuestion {
        override val key get() = "${story.id}:$at"
        val answer: TenseMeaning get() = story.which[at]
    }

    private companion object {
        val JE = Regex("^(je |j’)", RegexOption.IGNORE_CASE)
        val NEGATIVE = Regex("^(je |j')?(ne |n')?")
        val PRONOUNS = Regex("^(je |j')?(ne |n')?((me|te|se|nous|vous|le|la|les|lui|leur|y|en) |[mtsl]')*")

        /** The end of a sentence, with the quotation marks after it. */
        val END = Regex("[.!?…](\\u00A0»)?(\\s+(—\\u00A0)?|$)")
        val OPEN_BEFORE = Regex("(?:^|[\\s’«\\u00A0])(tu|vous|on|nous)\\s$", RegexOption.IGNORE_CASE)
        val OPEN_NUMBER = Regex("(?:^|[\\s’«\\u00A0])(vous|on)\\s$", RegexOption.IGNORE_CASE)
        val OPEN_INSIDE = Regex("\\b(m’|t’|nous |vous )")
    }
}

/** How often a contrast was missed lately, from 0 to 1, for a round to come back to it. */
typealias Misses = Map<TenseGroup, Double>

/** Picks the questions of Which tense?. It knows nothing of the page. */
class WhichTense(private val file: WhichTenseFile) {
    private val byGroup: Map<TenseGroup, List<TenseStory>> =
        file.questions.mapNotNull { story -> TenseGroup.of(story.group)?.let { it to story } }.groupBy({ it.first }, { it.second })
    private val byId: Map<String, TenseStory> = file.questions.associateBy { it.id }

    val compare: TenseComparison get() = file.compare

    /** The letters with an accent that an answer can have, for the keys that type them. */
    val accents: List<String> = file.questions.asSequence().flatMap { it.gaps }.flatMap { it.choices }.flatMap { choice -> choice.form.lowercase().filter { it.isLetter() && it > 'z' }.map(Char::toString) }.toSet().sorted()

    /** The grammar points on [group], the main one first. */
    fun points(group: TenseGroup): List<String> = file.points[group.id].orEmpty()

    /** Why the usual answer of [gap] is right. */
    fun reason(gap: TenseGap): TenseText? = file.texts[gap.reason]

    /** What the hint word of [gap] usually goes with. */
    fun hint(gap: TenseGap): TenseText? {
        val word = gap.hint ?: return null
        return file.texts[gap.about]?.let { TenseText(it.en.replace("{x}", word), it.fr.replace("{x}", word)) }
    }

    /** A few answers of [group], easiest first, each with a reason of its own: how to choose there. */
    fun explained(group: TenseGroup, most: Int): List<TenseQuestion.InStory> =
        byGroup[group].orEmpty().sortedBy { it.level }.flatMap { story -> story.gaps.indices.map { TenseQuestion.InStory(group, story, it) } }
            .distinctBy { it.gap.reason }.distinctBy { it.answer.tense to it.gap.hint }.take(most)

    /** What [choice] means where it is right too, or would say where it is wrong. */
    fun note(choice: TenseChoice): TenseText? = choice.note?.let(file.texts::get)

    /** The stories of [group] at one of the [levels]. */
    fun stories(group: TenseGroup, levels: Set<Level>): List<TenseStory> = byGroup[group].orEmpty().filter { it.level in levels }

    /** The stories of [groups] for a learner at [level], as [round] asks them before any other. */
    private fun own(groups: Collection<TenseGroup>, level: Level): List<TenseStory> = groups.flatMap { stories(it, setOf(ownLevel(it, level))) }

    /** The hardest level that [group] has questions for, up to [level], or else the easiest it has. */
    private fun ownLevel(group: TenseGroup, level: Level): Level {
        val levels = byGroup[group].orEmpty().map { it.level }
        return levels.filter { it <= level }.maxOrNull() ?: levels.minOrNull() ?: level
    }

    /** Whether every story of [groups] for a learner at [level] is among those [asked], by their ids. */
    fun hasAskedAll(groups: Collection<TenseGroup>, level: Level, asked: Collection<String>): Boolean = asked.toSet().let { before -> own(groups, level).all { it.id in before } }

    /**
     * A round of about [size] questions in a few stories, each on another of the [groups] while they last. One that was missed lately,
     * by [misses], comes up more often. In each, the stories of the learner's [level] come first, then the easier ones, and those in
     * [asked], with the latest at the end, wait until there are no others. With [mix], every story is of that level, but for a few
     * from the level beside it: see [LevelMix].
     */
    fun round(groups: Collection<TenseGroup>, level: Level, size: Int, random: Random, asked: List<String> = emptyList(), misses: Misses = emptyMap(), mix: Boolean = false, done: Boolean = false): List<Mixed<TenseQuestion>> {
        val order = weighted(groups.distinct(), misses, random)
        if (order.isEmpty()) return emptyList()
        val turns = asked.withIndex().associate { (at, id) -> id to at }
        fun sorted(stories: List<TenseStory>, own: Level) = stories.shuffled(random).sortedWith(compareBy({ turns[it.id] ?: -1 }, { own.ordinal - it.level.ordinal }))
        val queues = order.associateWith { group ->
            val own = ownLevel(group, level)
            ArrayDeque(sorted(stories(group, if (mix) setOf(own) else Level.entries.filterTo(HashSet()) { it <= own }), own))
        }
        val round = ArrayList<TenseStory>()
        var count = 0
        while (count < size - SHORT && queues.values.any { it.isNotEmpty() }) {
            for (group in order) {
                if (count >= size - SHORT) break
                val queue = queues.getValue(group)
                // The first that doesn't make the round much too long, if there is one.
                val next = queue.take(LOOK_AHEAD).firstOrNull { count + it.size <= size + OVER } ?: queue.firstOrNull() ?: continue
                queue.remove(next)
                round += next
                count += next.size
            }
        }
        val places = if (mix) LevelMix.places(round.size, done, random) else emptyMap()
        val taken = HashSet<TenseStory>()
        val mixed = round.withIndex().map { (at, story) ->
            val harder = places[at] ?: return@map Mixed(story)
            val beside = if (harder) LevelMix.harder(level) else LevelMix.easier(level)
            val others = groups.flatMap { stories(it, setOf(beside)) }.filter { it !in round && it !in taken }
            fun over(other: TenseStory) = count - story.size + other.size - size
            val next = sorted(others, beside).let { all -> all.firstOrNull { over(it) in -SHORT..OVER } ?: all.minByOrNull { abs(over(it)) } } ?: return@map Mixed(story)
            count += next.size - story.size
            taken += next
            Mixed(next, LevelMix.aside(beside, level))
        }
        return mixed.flatMap { (story, aside) -> questions(story, random).map { Mixed(it, aside) } }
    }

    /** [groups] in the order a round takes them, by chance, with more of it for those missed lately. */
    private fun weighted(groups: List<TenseGroup>, misses: Misses, random: Random): List<TenseGroup> {
        val left = groups.toMutableList()
        fun weight(group: TenseGroup) = 1 + MISSED_WEIGHT * (misses[group] ?: 0.0)
        return List(groups.size) {
            var at = random.nextDouble() * left.sumOf(::weight)
            val next = left.firstOrNull { group -> at -= weight(group); at < 0 } ?: left.last()
            next.also(left::remove)
        }
    }

    /** What [story] asks: each of its gaps in turn, or one of its sentences. */
    private fun questions(story: TenseStory, random: Random): List<TenseQuestion> {
        val group = TenseGroup.of(story.group) ?: return emptyList()
        return if (story.which.isNotEmpty()) listOf(TenseQuestion.WhichOne(group, story, random.nextInt(story.which.size))) else story.gaps.indices.map { TenseQuestion.InStory(group, story, it) }
    }

    /** The questions kept by their [TenseQuestion.key]. */
    fun questions(keys: List<String>): List<TenseQuestion> = keys.mapNotNull { key ->
        val story = byId[key.substringBefore(':')] ?: return@mapNotNull null
        val group = TenseGroup.of(story.group) ?: return@mapNotNull null
        val at = key.substringAfter(':').toIntOrNull() ?: return@mapNotNull null
        when (at) {
            in story.which.indices -> TenseQuestion.WhichOne(group, story, at)
            in story.gaps.indices -> TenseQuestion.InStory(group, story, at)
            else -> null
        }
    }

    /** A few gaps that show what [group] is about, easiest first and each with another tense. */
    fun examples(group: TenseGroup, most: Int): List<TenseQuestion.InStory> =
        byGroup[group].orEmpty().sortedBy { it.level }.flatMap { story -> story.gaps.indices.map { TenseQuestion.InStory(group, story, it) } }.distinctBy { it.answer.tense }.take(most)

    /** The gap of [day] for a learner at [level], from one of the contrasts they start with. */
    fun ofTheDay(level: Level, day: Long): TenseQuestion.InStory? =
        own(TenseGroup.startingAt(level), level).filter { it.gaps.isNotEmpty() }.takeIf { it.isNotEmpty() }?.let { stories ->
            val random = Random(day)
            val story = stories.random(random)
            questions(story, random).filterIsInstance<TenseQuestion.InStory>().random(random)
        }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): WhichTenseFile = json.decodeFromString(WhichTenseFile.serializer(), text)

        /** A round may be this much shorter than asked, or longer, so that every story is told to its end. */
        private const val SHORT = 1
        private const val OVER = 2

        /** How many stories are tried for one that fits what is left of a round. */
        private const val LOOK_AHEAD = 6

        /** A contrast that was always missed lately comes up four times as often as one that never was. */
        private const val MISSED_WEIGHT = 3
    }
}

/** Where the hint [word] stands in [text], as near as it gets to [near], or null. An e at its end can be dropped before a vowel. */
fun hintIn(text: String, word: String, near: Int): IntRange? {
    val whole = Regex("(?<![\\p{L}])" + if (word.endsWith('e')) Regex.escape(word.dropLast(1)) + "(e(?![\\p{L}])|’)" else Regex.escape(word) + (if (word.last().isLetter()) "(?![\\p{L}])" else ""), RegexOption.IGNORE_CASE)
    return whole.findAll(text).map { it.range }.minByOrNull { if (near < it.first) it.first - near else (near - it.last).coerceAtLeast(0) }
}

/** What a typed answer is worth to a round. */
val TypedTense.result: DrillResult
    get() = when (this) {
        is TypedTense.Right -> if (slip) DrillResult.AccentSlip else DrillResult.Correct
        else -> DrillResult.Wrong
    }
