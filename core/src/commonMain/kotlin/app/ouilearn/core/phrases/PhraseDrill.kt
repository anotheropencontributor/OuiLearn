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

package app.ouilearn.core.phrases

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.ReformSpelling
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.practice.LevelMix
import app.ouilearn.core.practice.Mixed
import kotlin.math.abs
import kotlin.random.Random

/** The three phrase trainers, and the card types each one draws from. */
enum class PhraseKind(val types: Set<EntryType>) {
    Expressions(setOf(EntryType.Expression, EntryType.Idiom)),
    Constructions(setOf(EntryType.Construction)),
    LinkingWords(setOf(EntryType.Connector)),
}

/**
 * What a linking word does, read from the situations its card is used in (`uses` in the deck).
 * Conceding and contrasting share one: « pourtant » and « néanmoins » can stand in for each other,
 * so they are never offered as each other's wrong answer.
 */
enum class LinkFunction(internal val uses: Set<String>) {
    Addition(setOf("add")),
    Contrast(setOf("contrast", "concede")),
    Cause(setOf("cause")),
    Consequence(setOf("consequence")),
    Condition(setOf("condition")),
    Purpose(setOf("purpose")),
    Time(setOf("sequence")),
    Conclusion(setOf("conclude")),
    Rephrasing(setOf("rephrase")),
    Topic(setOf("topic")),
    Choice(setOf("alternative")),
    ;

    companion object {
        fun of(uses: Collection<String>): Set<LinkFunction> = entries.filter { f -> uses.any { it in f.uses } }.toSet()
    }
}

/** The kinds of question a trainer asks. [Function] is for linking words only. */
enum class PhraseExercise {
    /** The French phrase, and four meanings to pick from. */
    Meaning,

    /** An English meaning, and four French phrases to pick from. */
    InFrench,

    /** An example with the phrase taken out, to pick or type back in. */
    Gap,

    /** A linking word, and what it does: add an idea, contrast, give a cause… */
    Function,
}

/**
 * An example sentence. [gapStart] until [gapEnd] is where the phrase is in [fr], as it is written
 * there (« ai beau » for avoir beau), or -1 when it couldn't be found.
 */
data class PhraseExample(val fr: String, val en: String, val gapStart: Int = -1, val gapEnd: Int = -1) {
    val hasGap: Boolean get() = gapStart in 0 until gapEnd && gapEnd <= fr.length

    /** The words the gap takes out. */
    val missing: String get() = if (hasGap) fr.substring(gapStart, gapEnd) else ""

    /** True when the gap stops on an elided word, so the next word follows with no space. */
    val elided: Boolean get() = missing.endsWith('\'') || missing.endsWith('’')

    companion object {
        /**
         * The example with its gap at [start] until [end]. A gap that stops on an elided word (« qu' »,
         * « d' ») takes the apostrophe too, so the sentence doesn't show a stray one after the blank.
         */
        fun at(fr: String, en: String, start: Int, end: Int): PhraseExample {
            val stop = if (end < fr.length && (fr[end] == '\'' || fr[end] == '’')) end + 1 else end
            return PhraseExample(fr, en, start, stop)
        }
    }
}

/**
 * One phrase a trainer can ask about. [term] is the form the learner's region uses, [others] the
 * other ways to say it (variants and synonyms), which are never offered as a wrong answer. [card] is
 * false for a grammar word, which has a meaning but no card to study.
 */
data class PhraseItem(
    val id: String,
    val term: String,
    val meanings: List<String>,
    val level: Level,
    val functions: Set<LinkFunction> = emptySet(),
    val examples: List<PhraseExample> = emptyList(),
    val others: Set<String> = emptySet(),
    val card: Boolean = true,
    val shape: PhraseShape = PhraseShape.Other,
    /** The card's note on how the phrase is used, shown once the learner has answered. */
    val note: String? = null,
    /** Those of [others] that belong to the other region, which a typed gap doesn't take as right. */
    val elsewhere: Set<String> = emptySet(),
    val families: Set<PhraseFamily> = emptySet(),
    /** [meaning] as a question shows it, without the phrase itself: "(acheter, vendre …) in bulk" for « en gros ». */
    val asked: String = meanings.take(SHOWN).joinToString("; "),
) {
    /** The meaning shown with the answer: the first two, which is what the card leads with. */
    val meaning: String get() = meanings.take(SHOWN).joinToString("; ")

    companion object {
        internal const val SHOWN = 2
    }
}

/**
 * How a phrase fits into a sentence, read from its part of speech or its shape. Wrong choices of
 * the same shape as the answer come first.
 */
enum class PhraseShape {
    /** Starts a clause: « parce que », « bien que + subjonctif ». */
    Clause,

    /** Goes before a noun or an infinitive: « malgré », « au lieu de ». */
    BeforeNoun,

    /** Joins two words or clauses: « et », « mais ». */
    Joiner,

    /** Stands on its own in the sentence: « cependant », « au fait ». */
    Adverb,

    /** A verb phrase: « avoir le cafard », « finir par + infinitif ». */
    Verb,

    /** Something said on its own: « bonjour », « mon œil ! ». */
    Utterance,

    Other,
    ;

    companion object {
        fun of(term: String, pos: String?, kind: PhraseKind): PhraseShape {
            val plain = term.replace(NOTES, "").replace(NOTATION, "").replace("…", " ").trim().lowercase().replace('’', '\'')
            val p = pos?.lowercase().orEmpty()
            when {
                // « or » and « ou bien » are conjunctions that join, like « mais » and « ou ».
                "conj" in p -> return if (kind == PhraseKind.LinkingWords && plain in JOINERS) Joiner else Clause
                "prép" in p -> return BeforeNoun
                "adverb" in p -> return Adverb
                p.startsWith("verbe") || "verbale" in p -> return Verb
            }
            if (kind == PhraseKind.LinkingWords) {
                val last = plain.split(' ').last()
                return when {
                    plain in JOINERS -> Joiner
                    last in CLAUSE_ENDINGS || plain in CLAUSE_WORDS -> Clause
                    last == "de" || last == "à" || plain in BEFORE_NOUN -> BeforeNoun
                    else -> Adverb
                }
            }
            if (term.trimEnd().endsWith("!") || term.trimEnd().endsWith("?")) return Utterance
            val words = plain.split(' ', '\'').filter { it.isNotBlank() }
            val head = words.firstOrNull { it !in LEADING } ?: return Other
            return if (VERB_ENDING.containsMatchIn(head) && head !in NOT_VERBS) Verb else Other
        }

        private val NOTES = Regex("""\([^)]*\)""")
        private val NOTATION = Regex("""\s*\+.*$""")
        private val VERB_ENDING = Regex("(er|ir|re|oir)$")
        private val LEADING = setOf("se", "s", "ne", "n", "en", "y", "pas", "bien")
        private val NOT_VERBS = setOf("chair", "pierre", "hier", "super", "cher", "mer", "fer", "enfer", "hiver", "notre", "votre", "autre", "entre", "contre", "comme", "plutôt", "noir", "soir", "espoir", "plaisir", "désir", "avenir", "loisir", "premier", "dernier", "entier", "bonsoir", "fier", "genre", "arrière", "pire", "guère", "encore", "ordre", "désordre")
        private val JOINERS = setOf("et", "mais", "ou", "ou bien", "or", "ni", "car", "donc", "puis")
        private val CLAUSE_ENDINGS = setOf("que", "qu'", "si", "où")
        private val CLAUSE_WORDS = setOf("si", "quand", "lorsque", "comme", "puisque", "où", "dès que", "pendant que", "parce que")
        private val BEFORE_NOUN = setOf("malgré", "pendant", "avant", "après", "sans", "selon", "dès", "depuis", "lors de", "grâce à", "à cause de", "au lieu de", "quant à")
    }
}

/**
 * One question. [choices] are what the learner picks from, in order, and empty when they type the
 * answer. [right] holds every answer that counts: one of the choices, or the words a typed gap needs.
 * [alsoRight] are the card's own synonyms a typed gap accepts too, as « pour autant que » for
 * « pour peu que ».
 */
data class PhraseQuestion(
    val item: PhraseItem,
    val exercise: PhraseExercise,
    val example: PhraseExample?,
    val choices: List<String>,
    val right: Set<String>,
    val alsoRight: Set<String> = emptySet(),
    /** For each choice, what it is in the other language, so a wrong pick can say what it means. */
    val glosses: Map<String, String> = emptyMap(),
) {
    val typed: Boolean get() = choices.isEmpty()

    /** The same question with its choices in a new order, so a second try isn't about where the button was. */
    fun reshuffled(random: Random): PhraseQuestion {
        if (choices.toSet().size < 2) return this
        var order: List<String>
        do order = choices.shuffled(random) while (order == choices)
        return copy(choices = order)
    }
}

/** [AlsoRight] is a typed synonym of the phrase the sentence used: right, and the feedback shows both. */
enum class PhraseResult { Correct, AccentSlip, AlsoRight, Wrong }

/**
 * What a round draws on: the phrases at [levels] and those in [extra], for its questions and their wrong
 * choices. With a [family], it asks only about that one's phrases ([asked]) and takes its wrong choices
 * from them first.
 */
class PhrasePool(all: List<PhraseItem>, levels: Set<Level>, family: PhraseFamily? = null, extra: Set<String> = emptySet()) {
    private val ofFamily: List<PhraseItem>? = family?.let { ofFamily(all, it, levels) }

    /** The ids a round on a family asks about, or null when it asks about every phrase. */
    val asked: Set<String>? = ofFamily?.map { it.id }?.toSet()

    /** The levels the questions come from. */
    val levels: Set<Level> = ofFamily?.map { it.level }?.toSet() ?: levels

    private val items = all.filter { it.level in levels || it.id in extra || asked != null && it.id in asked }

    /**
     * A round of the learner's own [level] alone but for a phrase now and then from the one below or above it
     * ([LevelMix]). This pool has all three, and [drill] is made from it. [done] is whether the learner has done what
     * their level has.
     */
    fun mixed(drill: PhraseDrill, level: Level, size: Int, done: Boolean, random: Random): List<Mixed<PhraseQuestion>> {
        fun at(level: Level) = drill.round(size, random, only = items.filter { it.level == level }.mapTo(HashSet()) { it.id })
        return LevelMix.round(at(level), at(LevelMix.easier(level)), at(LevelMix.harder(level)), level, size, done, random)
    }

    fun drill(exercises: Set<PhraseExercise>, typeGaps: Boolean, typeUpTo: Level = Level.entries.last()) =
        PhraseDrill(items, exercises, typeGaps, near = asked.orEmpty(), typeUpTo)

    companion object {
        /**
         * The phrases of [family] at [levels]. Where those are too few for the shortest round, the levels
         * nearest to them join in, one at a time.
         */
        fun ofFamily(all: List<PhraseItem>, family: PhraseFamily, levels: Set<Level>): List<PhraseItem> {
            val byLevel = all.filter { family in it.families }.groupBy { it.level }
            val taken = byLevel.keys.intersect(levels).toMutableSet()
            fun distance(level: Level) = levels.minOfOrNull { abs(it.ordinal - level.ordinal) } ?: 0
            for (level in (byLevel.keys - taken).sortedWith(compareBy({ distance(it) }, { it }))) {
                if (taken.sumOf { byLevel.getValue(it).size } >= PhraseDrill.ROUND_SIZES.first()) break
                taken += level
            }
            return all.filter { family in it.families && it.level in taken }
        }
    }
}

/**
 * Builds rounds of questions for one trainer from the learner's phrases. Wrong choices come from the
 * same trainer, near the same level, and never from a phrase that could also be right: same words,
 * a listed synonym, a meaning in common, or, for linking words, the same job in the sentence.
 * Nothing here is saved: the trainers are practice beside FSRS, like Conjugation.
 *
 * Phrases in [near] come first as wrong choices. In a round on one family they are the rest of it:
 * a single animal among four choices would give the answer away. With [typeGaps], the gap of a phrase above
 * [typeUpTo] is still chosen.
 */
class PhraseDrill(
    items: List<PhraseItem>,
    exercises: Set<PhraseExercise>,
    private val typeGaps: Boolean = false,
    private val near: Set<String> = emptySet(),
    private val typeUpTo: Level = Level.entries.last(),
) {
    private val pool: List<PhraseItem> = items.distinctBy { key(it.term) }
    private val exercises: List<PhraseExercise> = PhraseExercise.entries.filter { it in exercises }.ifEmpty { listOf(PhraseExercise.Meaning) }

    /**
     * True when no question can be asked with these choices: too few phrases for three wrong
     * answers, or none that the ticked kinds of question can ask about (gaps only, say, and no
     * example with the phrase in it).
     */
    val isEmpty: Boolean by lazy { pool.size < CHOICES || pool.none { item -> exercises.any { canAsk(item, it) } } }

    /**
     * How many phrases can be asked about, of those in [only] if there is one. It stops at [atMost]: finding
     * wrong choices for every phrase of the decks takes long enough to hold up a page.
     */
    fun askable(only: Set<String>? = null, atMost: Int): Int =
        if (isEmpty) 0 else pool.asSequence().filter { item -> (only == null || item.id in only) && exercises.any { canAsk(item, it) } }.take(atMost).count()

    /**
     * Up to [size] questions, each about a different phrase, the kinds of question taking turns.
     * With [only], just those phrases are asked about; wrong answers still come from all of them.
     * Phrases in [first], such as a lesson's own, are asked before the others.
     */
    fun round(size: Int, random: Random, only: Set<String>? = null, first: Set<String> = emptySet()): List<PhraseQuestion> {
        val used = HashMap<PhraseExercise, Int>()
        return pool.shuffled(random).sortedBy { it.id !in first }.asSequence()
            .filter { only == null || it.id in only }
            .mapNotNull { item ->
                val possible = exercises.filter { canAsk(item, it) }
                val pick = possible.shuffled(random).minByOrNull { used[it] ?: 0 } ?: return@mapNotNull null
                used[pick] = (used[pick] ?: 0) + 1
                question(item, pick, random)
            }
            .take(size)
            .toList()
    }

    private fun types(item: PhraseItem) = typeGaps && item.level <= typeUpTo

    /** A question about [item] of the kind [exercise], or null when it can't be asked that way. */
    fun question(item: PhraseItem, exercise: PhraseExercise, random: Random): PhraseQuestion? {
        if (!canAsk(item, exercise)) return null
        return when (exercise) {
            PhraseExercise.Function -> {
                val answer = item.functions.random(random)
                val wrong = LinkFunction.entries.filter { it !in item.functions }.shuffled(random).take(CHOICES - 1)
                // An example that shows the word where it is, for the prompt to show with one job.
                val example = item.examples.firstOrNull { it.hasGap } ?: item.examples.firstOrNull()
                PhraseQuestion(
                    item, exercise, example, (wrong + answer).shuffled(random).map { it.name }, item.functions.map { it.name }.toSet(),
                    glosses = wrong.mapNotNull { f -> typical(f, item)?.let { f.name to it } }.toMap(),
                )
            }
            PhraseExercise.Gap -> {
                val example = item.examples.filter { it.hasGap }.random(random)
                if (types(item)) {
                    PhraseQuestion(item, exercise, example, emptyList(), setOf(example.missing), typedSynonyms(item, example))
                } else {
                    val wrong = distractors(item, random, byShape = true)
                    PhraseQuestion(item, exercise, example, (wrong.map { it.term } + item.term).shuffled(random), setOf(item.term), glosses = (wrong + item).associate { it.term to it.meaning })
                }
            }
            PhraseExercise.Meaning -> {
                val wrong = distractors(item, random)
                PhraseQuestion(item, exercise, null, (wrong.map { it.asked } + item.asked).shuffled(random), setOf(item.asked), glosses = (wrong + item).associate { it.asked to it.term })
            }
            PhraseExercise.InFrench -> {
                val wrong = distractors(item, random, byShape = true)
                PhraseQuestion(item, exercise, null, (wrong.map { it.term } + item.term).shuffled(random), setOf(item.term), glosses = (wrong + item).associate { it.term to it.meaning })
            }
        }
    }

    /**
     * The card's synonyms and variants a typed gap accepts too. Only where the sentence has the
     * phrase as it is written (« Pour peu qu' », not « en ai marre », since synonyms are listed in the
     * infinitive), only fixed words (no qqn or … in the middle), only those the learner's region uses
     * (not Québec's « anyway » for France), and only those that take the same mood (« pour autant que +
     * subjonctif », not « si jamais »). Before a vowel the synonym is elided as the sentence needs it.
     * [SYNONYM_MISFITS] lists the sentences where a synonym or variant on the card doesn't fit.
     */
    private fun typedSynonyms(item: PhraseItem, example: PhraseExample): Set<String> {
        val elided = example.elided
        val written = key(if (elided) example.missing.dropLast(1) else example.missing)
        // A card for two phrases, « moi aussi / moi non plus », has one of them in the sentence.
        val sides = item.term.split(" / ")
        val side = sides.firstOrNull { written == key(bare(it)).let { k -> if (elided) k.dropLast(1) else k } } ?: return emptySet()
        val otherSides = sides.map { key(bare(it)) }.toSet() - key(bare(side))
        val sameSides = if (item.term in SAME_SIDES) otherSides else emptySet()
        // « de manière à / de façon à + infinitif »: what follows is written once, at the end.
        val needs = notation(side) ?: notation(sides.last())
        val misfits = SYNONYM_MISFITS[example.fr].orEmpty()
        // « à propos (de) » where the sentence says « au sujet de ».
        val preposition = " (${bare(side).substringAfterLast(' ')})"
        val next = example.fr.substring(example.gapEnd).trimStart().lowercase()
        // « comment allez-vous ? / comment vas-tu ? » is two ways to say « comment ça va ? ». On a card for two
        // phrases, « je crois que oui / je crois que non », only one of the synonym's may fit.
        val splits = sides.size == 1 || item.term in SAME_SIDES
        return item.others.asSequence()
            .filter { it !in item.elsewhere }
            .flatMap { other -> if (splits && other.none { it in "…+" }) other.split(" / ") else listOf(other) }
            .filter { (notation(it) == needs || key(bare(it)) in sameSides) && it !in misfits }
            .map { bare(if (it.endsWith(preposition)) it.dropLast(preposition.length) + " " + bare(side).substringAfterLast(' ') else it) }
            .filter { it.isNotEmpty() && it.none { c -> c in "…/+" } && SLOTS.none { slot -> slot in it.split(' ') } }
            .filter { key(it).let { k -> k in sameSides || (k != key(bare(side)) && k !in otherSides) } }
            .map { if (elides(it, next, elided)) it.dropLast(1) + "'" else it }
            .toSet()
    }

    /** « je te conseille de » before « aller », « même si » before « il ». [elided] is the sentence's own phrase, which knows a silent h. */
    private fun elides(phrase: String, next: String, elided: Boolean): Boolean = when (phrase.substringAfterLast(' ')) {
        in ELIDABLE -> elided || next.firstOrNull()?.let { it in "aeiouyàâéèêîïôûœ" } == true
        "si" -> next.startsWith("il ") || next.startsWith("ils ")
        else -> false
    }

    /**
     * Two of the easiest words that do only the job [function], as « donc, c'est pourquoi » for a
     * result, so a job the learner didn't pick has something concrete to compare with.
     */
    private fun typical(function: LinkFunction, item: PhraseItem): String? =
        pool.filter { it.functions == setOf(function) && it.id != item.id }
            .sortedWith(compareBy({ it.level }, { it.term.length }))
            .take(2)
            .takeIf { it.isNotEmpty() }
            ?.joinToString(", ") { it.term }

    /** « j'aimerais… » as « j'aimerais »; the … of « ça te dit de… ? » stays, since the phrase goes on after it. */
    private fun bare(term: String) =
        term.replace(BRACKETS, "").substringBefore(" + ").replace(MULTI_SPACE, " ").trim().removeSuffix("…").trimEnd(' ', ',')

    /**
     * What a phrase asks for after it, « subjonctif » in « bien que + subjonctif », or null. The
     * indicative is what a clause has anyway, and a noun what a preposition has, so « lorsque » and
     * « au moment où + indicatif » agree, like « à défaut de » and « faute de + nom ».
     */
    private fun notation(term: String) =
        NOTATION.find(term.replace("(ne) ", ""))?.groupValues?.get(1)?.trim()?.lowercase()?.takeIf { it != "indicatif" && it != "nom" }

    private fun canAsk(item: PhraseItem, exercise: PhraseExercise): Boolean = when (exercise) {
        PhraseExercise.Function -> item.functions.isNotEmpty() && LinkFunction.entries.size - item.functions.size >= CHOICES - 1
        PhraseExercise.Gap -> item.examples.any { it.hasGap } && (types(item) || enoughDistractors(item))
        PhraseExercise.Meaning, PhraseExercise.InFrench -> item.meanings.isNotEmpty() && enoughDistractors(item)
    }

    /** Stops at the third: this is asked of every phrase and kind of question tried for a round. */
    private fun enoughDistractors(item: PhraseItem) =
        pool.asSequence().filter { !clashes(item, it) }.take(CHOICES - 1).count() == CHOICES - 1

    /**
     * Three phrases that can't also be right, those in [near] and then the closest in level first. Where the choices are
     * French, [byShape] puts the same kind of phrase first, so grammar alone doesn't rule a choice out
     * (« bref » can't go before a noun); English meanings don't give that away.
     */
    private fun distractors(item: PhraseItem, random: Random, byShape: Boolean = false): List<PhraseItem> {
        val order = compareBy<PhraseItem>({ it.id !in near }, { if (!byShape || it.shape == item.shape) 0 else 1 }, { minOf(abs(it.level.ordinal - item.level.ordinal), 2) })
        val chosen = mutableListOf<PhraseItem>()
        for (candidate in pool.shuffled(random).sortedWith(order)) {
            if (clashes(item, candidate) || chosen.any { clashes(it, candidate) }) continue
            chosen += candidate
            if (chosen.size == CHOICES - 1) return chosen
        }
        // Linking words of one family often do the same job. Two wrong choices alike are better than a missing one.
        for (candidate in pool.shuffled(random).sortedWith(order)) {
            if (chosen.size == CHOICES - 1) break
            if (!clashes(item, candidate) && chosen.none { it.id == candidate.id || it.asked == candidate.asked }) chosen += candidate
        }
        return chosen
    }

    companion object {
        /** Choices per question: the answer and three wrong ones. */
        const val CHOICES = 4

        /** Questions in a round. */
        val ROUND_SIZES = listOf(10, 20)

        /** The fewest questions worth a round of their own, when a round asks one kind only. */
        const val LEAST_OF_ONE_KIND = 5

        /**
         * The levels ticked at first for a learner at [level]: theirs and the one below, so a B2
         * learner isn't asked « bonjour ». A level with nothing to ask at is skipped for the nearest
         * ones that have something, so the trainer never starts empty.
         * With [mixed], a B1 or B2 learner has their own level alone, since [LevelMix] brings in the others.
         */
        fun defaultLevels(level: Level, available: Set<Level>, mixed: Boolean = false): Set<Level> {
            if (mixed && LevelMix.appliesTo(level) && level in available) return setOf(level)
            val wanted = setOfNotNull(level, Level.entries.getOrNull(level.ordinal - 1))
            val found = wanted intersect available
            if (found.isNotEmpty() || available.isEmpty()) return found.ifEmpty { wanted }
            val nearest = available.minOf { abs(it.ordinal - level.ordinal) }
            return available.filter { abs(it.ordinal - level.ordinal) <= nearest + 1 }.toSet()
        }

        /** Two phrases clash when both could be the right answer to a question about either. */
        fun clashes(a: PhraseItem, b: PhraseItem): Boolean {
            if (a.id == b.id || key(a.term) == key(b.term)) return true
            if (a.others.any { key(it) == key(b.term) } || b.others.any { key(it) == key(a.term) }) return true
            if (a.meaning == b.meaning || glosses(a).any { it in glosses(b) }) return true
            if (Interchangeable.together(a.term, b.term)) return true
            return a.functions.isNotEmpty() && b.functions.isNotEmpty() && a.functions.any { it in b.functions }
        }

        private fun glosses(item: PhraseItem): Set<String> =
            item.meanings.flatMap { it.split(';', ',') }
                .map { it.replace(BRACKETS, "").lowercase().trim().removePrefix("to ").removePrefix("be ").trim() }
                .filter { it.length > 1 }
                .toSet()

        internal fun key(term: String): String = AnswerChecker.normalize(term.replace(BRACKETS, ""), accents = false)
            .replace("…", " ").replace("...", " ").replace(MULTI_SPACE, " ").trim()

        /**
         * [written] as it is before a consonant, « pour peu que » for « Pour peu qu' », or null when
         * it stops on no elided word. The word is read from [term] (« si » in « se demander si »), and
         * is otherwise one that ends in e.
         */
        internal fun unelided(written: String, term: String): String? {
            if (!written.endsWith('\'') && !written.endsWith('’')) return null
            val stem = written.dropLast(1)
            val start = stem.substringAfterLast(' ').lowercase()
            val word = term.lowercase().split(NOT_A_LETTER).lastOrNull { it.length == start.length + 1 && it.startsWith(start) }
                ?: "${start}e".takeIf { it in ELIDABLE }
                ?: return null
            return stem + word.last()
        }

        /**
         * Checks a choice, or a typed gap: the gap's words must be right, accents apart. Where the
         * sentence elides the phrase, the phrase typed in full is right too: the question is which
         * phrase, not how it meets the next word.
         */
        fun check(question: PhraseQuestion, input: String, strictAccents: Boolean = false): PhraseResult {
            if (!question.typed) return if (input in question.right) PhraseResult.Correct else PhraseResult.Wrong
            if (input.isBlank()) return PhraseResult.Wrong
            val answer = AnswerChecker.tidy(input)
            AnswerChecker.withCapitalAccent(answer, question.right + question.alsoRight)?.takeUnless { strictAccents }?.let { accented ->
                return check(question, accented).let { if (it == PhraseResult.Correct) PhraseResult.AccentSlip else it }
            }
            fun clean(s: String, accents: Boolean) = AnswerChecker.normalize(s, accents).trimEnd('\'').trim()
            fun forms(written: Set<String>, term: (String) -> String) = written.flatMap { listOfNotNull(it, unelided(it, term(it))) }
            val right = forms(question.right) { question.item.term }
            val alsoRight = forms(question.alsoRight) { it }
            // Accents count as in study: « oe » for « œ » passes even with strict accents, « ou » for « où » never does.
            fun verdict(forms: List<String>): Verdict? {
                if (forms.any { ReformSpelling.same(clean(answer, true), clean(it, true)) }) return Verdict.Correct
                val verdicts = forms.filter { clean(it, false) == clean(answer, false) }
                    .map { AnswerChecker.accentVerdict(clean(answer, true), clean(it, true), strictAccents) }
                return verdicts.minByOrNull { it.ordinal }
            }
            fun result(verdict: Verdict) = when (verdict) {
                Verdict.Correct -> PhraseResult.Correct
                Verdict.CorrectWithAccentSlip -> PhraseResult.AccentSlip
                else -> PhraseResult.Wrong
            }
            verdict(right)?.let { return result(it) }
            // « vaut le coup » for the gap « vaut vraiment le coup »: the adverb is the sentence's, not the phrase's.
            verdict(right.flatMap { withoutAddedAdverb(it, question.item.term) })?.let { return result(it) }
            val other = verdict(alsoRight.toList())
            return if (other == Verdict.Correct || other == Verdict.CorrectWithAccentSlip) PhraseResult.AlsoRight else PhraseResult.Wrong
        }

        /** [gap] without each adverb in it that [term] doesn't have: « ai le cafard » for « ai souvent le cafard ». */
        private fun withoutAddedAdverb(gap: String, term: String): List<String> {
            val words = gap.trim().split(' ')
            val own = key(term).split(' ').toSet()
            return words.indices.filter { words[it].lowercase() in ADDED_ADVERBS && key(words[it]) !in own }
                .map { i -> words.filterIndexed { n, _ -> n != i }.joinToString(" ") }
        }

        private val ADDED_ADVERBS = setOf(
            "souvent", "toujours", "vraiment", "trop", "enfin", "déjà", "bien", "encore", "aussi", "très",
            "tellement", "beaucoup", "parfois", "vite",
        )
        private val BRACKETS = Regex("""\([^)]*\)""")
        private val MULTI_SPACE = Regex("\\s+")
        private val NOT_A_LETTER = Regex("[^\\p{L}]+")
        /**
         * Example sentences where one of the card's other phrases can't go in the gap: the sentence
         * uses a sense the synonym doesn't have (« il y a deux jours », ago), the synonym doesn't fit
         * the words around the gap (« on a beaucoup temps »), or the variant is a whole sentence of its
         * own (« tu viens ce soir ? » for est-ce que).
         */
        internal val SYNONYM_MISFITS: Map<String, Set<String>> = mapOf(
            "Je suis arrivé il y a deux jours." to setOf("il existe"),
            "Pourvu qu'il fasse beau demain !" to setOf("à condition que + subjonctif"),
            "Est-ce que tu viens ce soir ?" to setOf("tu viens ce soir ?", "viens-tu ce soir ?", "tu viens-tu ce soir ?"),
            "Est-ce que vous avez une réservation ?" to setOf("tu viens ce soir ?", "viens-tu ce soir ?", "tu viens-tu ce soir ?"),
            // A noun follows here, and these go before a verb.
            "Il faut du temps pour apprendre." to setOf("on doit + infinitif"),
            "Il suffit d'un peu de patience." to setOf("il n'y a qu'à + infinitif"),
            // The adjective is singular after « on ne peut plus » and plural after « des plus ».
            "Sa réponse est des plus claires." to setOf("on ne peut plus + adjectif"),
            "Il a été on ne peut plus aimable." to setOf("des plus + adjectif"),
            // It says what something is here, not what it is about.
            "Il s'agit d'une erreur." to setOf("il est question de", "ça parle de"),
            // « Unless » here, which « quitte à » never means.
            "On ne peut pas refuser, sauf à payer une amende." to setOf("quitte à + infinitif"),
            "Il y a lieu de croire que le train sera en retard." to setOf("il y a de quoi + infinitif"),
            // « Quoique… » on its own takes back what was said; « bien que » needs a clause after it.
            "C'était bien. Quoique… un peu long." to setOf("bien que + subjonctif"),
            // « beaucoup » needs « de » before a noun, and only « en masse » goes after it.
            "Inquiète-toi pas, on a du temps en masse." to setOf("beaucoup", "plein de", "des tonnes de"),
            "Merci infiniment pour votre aide." to setOf("c'est super gentil", "t'es fin(e) !"),
            // The sentence has its « était » already.
            "Ce film était trop bien !" to setOf("c'est trop bien"),
            // Someone called « madame » isn't greeted with « salut ».
            "Bonjour madame, comment allez-vous ?" to setOf("salut"),
            // The rest of the sentence says tu.
            "Tu devrais en parler à ton médecin." to setOf("vous devriez + infinitif"),
            "Tu as trois examens demain ? Bon courage !" to setOf("lâchez pas !"),
            "Je suis désolé, je ne voulais pas te vexer." to setOf("excusez-moi"),
            "Tu ne dis rien. Qu'est-ce qu'il y a ?" to setOf("qu'est-ce que vous avez ?"),
            "Tu es tout pâle. Ça va ?" to setOf("vous allez bien ?"),
            "Range ton portefeuille, c'est moi qui invite !" to setOf("je vous invite"),
            // An invitation to come in, not an answer to thanks, and « entrez » is for vous.
            "Je vous en prie, entrez." to setOf("de rien", "il n'y a pas de quoi", "avec plaisir", "bienvenue", "pas de souci", "je t'en prie"),
            // The card teaches the polite way to order, and « je veux » isn't one.
            "Je voudrais une baguette, s'il vous plaît." to setOf("je veux…"),
            // The words around the gap are already a whole clause, or start with « le ».
            "À mon avis, il ne viendra pas." to setOf("il me semble que", "j'estime que", "je trouve que"),
            "En ce qui concerne le prix, on en reparlera demain." to setOf("quant à", "pour ce qui est de"),
            "Pour en revenir à ta question, je pense que oui." to setOf("revenons à nos moutons", "pour reprendre ce que je disais"),
            "Bon, revenons à nos moutons : qui s'occupe du budget ?" to setOf("pour en revenir à…"),
            "Il a présenté ses excuses. Il n'empêche qu'il a eu tort." to setOf("n'empêche", "quand même"),
            "On ne peut pas partir maintenant, sans compter qu'il pleut à verse." to setOf("sans parler de + nom"),
            "Ce travail est mal payé, sans compter que les horaires sont épuisants." to setOf("sans parler de + nom"),
            "Faute de mieux, on a mangé des pâtes." to setOf("par manque de"),
            "C'est… comment dire… original." to setOf("disons que…"),
            // « Il suffit que » needs « pour que » in the second half.
            "Pour peu qu'il fasse beau, on ira à la plage." to setOf("il suffit que + subjonctif"),
            "Pour peu qu'on le contredise, il se met en colère." to setOf("il suffit que + subjonctif"),
            // « À l'inverse » compares two cases, and here the first is denied.
            "Il n'est pas timide ; au contraire, il parle à tout le monde." to setOf("à l'inverse"),
            "Il dort alors qu'il devrait travailler." to setOf("même si"),
            "Au fait, tu as rappelé ta mère ?" to setOf("soit dit en passant"),
            "Tu t'y prends mal." to setOf("faire"),
            "Il a fait un pas en arrière." to setOf("derrière"),
            // Another sense of the phrase.
            "On a réparé la voiture tant bien que mal." to setOf("comme on peut"),
            "Il s'agit de ne pas se tromper." to setOf("il est question de", "ça parle de"),
            "Quitte à y aller, autant y aller ensemble." to setOf("au risque de + infinitif"),
            "Dès lors, il n'a plus jamais menti." to setOf("par conséquent"),
            "On part en vacances à la fin du mois." to setOf("finalement"),
            "Elle est entrée, une lettre à la main." to setOf("manuellement"),
            "Le parc est juste en arrière de l'école." to setOf("derrière"),
            "Vous pouvez me mettre la sauce à part ?" to setOf("sauf", "mis à part"),
            "Il est temps de mettre en route ce projet." to setOf("allumer"),
            "Tu as froid, toi aussi ?" to setOf("pareillement"),
            "— Le train part à midi. — Pardon ? — À midi !" to setOf("je suis désolé(e)"),
            "En août, la rivière est presque à sec." to setOf("fauché"),
            "Le restaurant achète son riz en gros." to setOf("en résumé", "grosso modo"),
            "Mettez la date entre parenthèses." to setOf("soit dit en passant"),
            "Il a freiné à mort pour éviter le chien." to setOf("mortellement"),
            "Goûte cette soupe, c'est bon !" to setOf("c'est beau", "c'est correct"),
            "Quoi qu'il en soit, la décision est prise." to setOf("toujours est-il que"),
            "Certes, c'est cher, mais la qualité est excellente." to setOf("il est vrai que"),
            "J'ai des tonnes de choses à faire cette semaine." to setOf("en masse"),
            "Salut Marc, ça va ?" to setOf("ciao"),
            "Voyons, où sont mes lunettes ?" to setOf("voyons donc !"),
            "Voyons donc, c'est pas si compliqué !" to setOf("c'est pas vrai !"),
            "C'est pas vrai ! J'ai encore perdu mes clés." to setOf("sans blague ?"),
            // The card gives the adjective in the masculine singular, and the sentence needs another form.
            "On a passé des vacances de rêve en Corse." to setOf("idéal", "rêvé"),
            "Quand elle a vu la rayure sur sa voiture, elle était folle de rage." to setOf("furieux"),
            "Heureusement, tous les passagers sont en vie." to setOf("vivant"),
            "Elle a monté l'armoire toute seule." to setOf("seul"),
            "Cette association aide les familles dans le besoin." to setOf("démuni"),
            "Elle est arrivée hors d'haleine, juste avant le départ du train." to setOf("essoufflé"),
            "Elle est arrivée à bout de souffle au cinquième étage." to setOf("essoufflé"),
            "Plusieurs factures sont encore en souffrance." to setOf("impayé"),
            "Avec son petit bonnet rouge, elle est à croquer." to setOf("craquant"),
            "Il porte une chemise à carreaux." to setOf("carreauté"),
            // They need « te » or « t' » after « arrête de ».
            "Arrête de niaiser avec la puck et décide-toi !" to setOf("se tâter"),
            "Arrête de couper les cheveux en quatre, ton texte est très bon." to setOf("s'enfarger dans les fleurs du tapis"),
        )

        /** Cards for two phrases that mean the same, so either fills the gap. */
        internal val SAME_SIDES: Set<String> = setOf(
            "cela dit / ceci dit", "il n'empêche que / n'empêche que", "de manière à / de façon à + infinitif",
            "de peur que / de crainte que + (ne) subjonctif", "s'il vous plaît / s'il te plaît",
            "je vous en prie / je t'en prie", "à tes souhaits ! / à vos souhaits !", "à plus / A+",
            "tire-toi une bûche / tirez-vous une bûche", "vous n'avez pas tort, mais… / tu n'as pas tort, mais…",
            "ne t'en fais pas / ne vous en faites pas", "tu devrais / vous devriez + infinitif",
            "à ta place, je / à votre place, je + conditionnel", "tu aurais pu / vous auriez pu + infinitif",
            "je vous tiendrai au courant / je te tiendrai au courant", "excusez-moi / excuse-moi", "ça te dit ? / ça vous dit ?",
            "c'est à toi de / c'est à vous de + infinitif", "tu ferais mieux de / vous feriez mieux de + infinitif",
            "ne quittez pas / ne quitte pas", "appelez la police ! / appelle la police !", "vous faites quelle taille ? / tu fais quelle taille ?",
        )
        private val SLOTS = setOf("qqn", "qqch", "quelqu'un", "quelque", "infinitif", "nom", "subjonctif")
        private val NOTATION = Regex("""\+\s*([^)]*)""")
        private val ELIDABLE = setOf("que", "de", "ne", "le", "je", "se", "me", "te", "lorsque", "puisque", "quoique")
    }
}
