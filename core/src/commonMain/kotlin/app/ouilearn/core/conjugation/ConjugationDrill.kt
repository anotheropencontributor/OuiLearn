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

package app.ouilearn.core.conjugation

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.ReformSpelling
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.english.EnglishVariant
import app.ouilearn.core.practice.Aside
import app.ouilearn.core.practice.LevelMix
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.core.text.EnglishVerbGloss
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.OtherAuxiliary
import app.ouilearn.core.text.VerbAuxiliary
import app.ouilearn.core.text.VerbConjugation
import app.ouilearn.core.text.VerbTense
import kotlin.random.Random

/** Conjugate: give the French form. Translate: turn a conjugated form into the other language. */
enum class ConjugationMode { Conjugate, Translate }

/** In [ConjugationMode.Translate], the language the learner answers in. */
enum class TranslationDirection { ToEnglish, ToFrench, Both }

/** A verb the drill can ask about: a card's ID, its infinitive, the first English meaning and its level. */
data class ConjugationVerb(val id: String, val infinitive: String, val gloss: String, val level: Level = Level.A1) {
    companion object {
        /** The first of [senses] that is what [infinitive] itself means, see [VerbSenses.gloss]. */
        fun glossFor(senses: List<String>, infinitive: String = "", region: Region = Region.All): String? =
            VerbSenses.gloss(senses, infinitive, region)

        /**
         * The verb a card with these [senses] is asked as, or null when it has none to ask. A card whose
         * verb only means something with « se » is asked with it, as « se gorger » for gorger.
         */
        fun of(id: String, senses: List<String>, infinitive: String, level: Level, region: Region = Region.All): ConjugationVerb? {
            // « il s'ensuit que » is all there is of s'ensuivre.
            if (FrenchConjugator.thirdPersonOnly(infinitive) && VerbSenses.isReflexive(VerbSenses.conjugated(senses, infinitive))) return null
            glossFor(senses, infinitive, region)?.let { return ConjugationVerb(id, infinitive, it, level) }
            val reflexive = VerbSenses.reflexiveOnly(senses, infinitive) ?: return null
            return glossFor(senses, reflexive, region)?.let { ConjugationVerb(id, reflexive, it, level) }
        }

        /** The one of [verbs] typed whole, with or without accents. « réfugier » finds « se réfugier », unless a verb is asked without « se ». */
        fun typed(verbs: List<ConjugationVerb>, query: String): ConjugationVerb? {
            val wanted = BrowseSearch.normalize(query, strictAccents = false).trim()
            val names = verbs.map { BrowseSearch.normalize(it.infinitive, strictAccents = false) }
            val at = names.indexOf(wanted).takeIf { it >= 0 } ?: names.indexOfFirst { it == "se $wanted" || it == "s'$wanted" }
            return verbs.getOrNull(at)
        }
    }
}

/**
 * One question. [person] is the line in the tense's table (0 to 5, 0 to 2 in the imperative, 0 for
 * an impersonal verb). [subject] is the French subject to use, shown with the question; [french] is
 * the whole answer with its subject, and [english] the translation, with " / " between equal choices.
 *
 * [otherGlosses] are the verb's other meanings, any of which translates the French, and [sameMeaning]
 * the other verbs that translate the English. They are right too, and only the first one is shown.
 */
data class ConjugationQuestion(
    val verbId: String,
    val infinitive: String,
    val gloss: String,
    val tense: VerbTense,
    val person: Int,
    val subject: String,
    val french: String,
    val english: String,
    val answerInEnglish: Boolean,
    val otherGlosses: List<String> = emptyList(),
    val sameMeaning: List<String> = emptyList(),
) {
    val key: String get() = "$verbId|${tense.name}|$person"

    /** The question as text, for [ConjugationDrill.question] to ask it again after the app was closed. */
    val saved: String get() = "$key|$answerInEnglish"
}

enum class ConjugationResult { Correct, AccentSlip, Wrong }

/** What a wrong French answer got wrong, where the drill can tell. Shown under the answer. */
sealed interface ConjugationSlip {
    /**
     * The verb takes the other auxiliary: « j'ai allé » for « je suis allé ». [otherwise] says when the
     * one given is right: with an object (« j'ai monté les valises »), or for a movement (« je suis
     * repassé », though "to iron" takes avoir).
     */
    data class Auxiliary(val needed: VerbAuxiliary, val otherwise: OtherAuxiliary? = null) : ConjugationSlip

    /** The form belongs to other subjects in the tense asked: « mangeons » for « vous … ». */
    data class OtherSubject(val subjects: List<String>) : ConjugationSlip

    /** The form is the right person in another tense: « je mangeais » for the futur simple. */
    data class OtherTense(val tense: VerbTense) : ConjugationSlip
}

/**
 * The tenses of the levels below and above a learner at [level], for a question now and then ([LevelMix]). It goes by
 * the tense and not by the verb, since the tense is what a level adds here. [done] is whether the learner has done
 * what their level has.
 */
data class TensesBeside(val level: Level, val done: Boolean) {
    private val own = ConjugationDrill.defaultTenses(level)
    val easier: Set<VerbTense> = ConjugationDrill.defaultTenses(LevelMix.easier(level)) - own
    val harder: Set<VerbTense> = ConjugationDrill.defaultTenses(LevelMix.harder(level)) - own

    /** The mark of a question in [tense], or null for one of the learner's own level. */
    fun aside(tense: VerbTense): Aside? = when (tense) {
        in easier -> Aside(false, LevelMix.easier(level))
        in harder -> Aside(true, LevelMix.harder(level))
        else -> null
    }
}

/**
 * Builds questions for conjugation practice from the learner's verbs and the tenses they
 * picked, and checks answers. Nothing here is saved: the drill is practice beside FSRS, not a second
 * review queue.
 */
class ConjugationDrill(
    verbs: List<ConjugationVerb>,
    tenses: Set<VerbTense>,
    private val mode: ConjugationMode,
    private val direction: TranslationDirection = TranslationDirection.ToEnglish,
    private val commonVerbsFirst: Boolean = false,
    private val english: EnglishVariant = EnglishVariant.UK,
    private val meanings: VerbMeanings = VerbMeanings.NONE,
    /** The tenses of the levels beside the learner's, which come up now and then. Null for a drill without them. */
    val beside: TensesBeside? = null,
    /** With [commonVerbsFirst], the highest level of the verbs that aren't among the most frequent, see [commonUpTo]. */
    private val upTo: Level = COMMON_UP_TO,
) {
    private val tenses = (tenses.ifEmpty { DEFAULT_TENSES }).let { chosen -> VerbTense.entries.filter { it in chosen } }
    private val pool = verbs.distinctBy { it.id }.toMutableList()
    private val tables = HashMap<String, VerbConjugation?>()
    private var picks = 0

    /** False once every verb has turned out to be one the conjugator can't do. */
    val isEmpty: Boolean get() = pool.isEmpty()

    /**
     * A question about a verb not in [recent]. Common verbs come up more often: the pool is expected
     * most frequent first, and the lower of two random positions is used.
     *
     * With [commonVerbsFirst], one question in [COMMON_EVERY] uses one of the [COMMON_TOP] most frequent
     * verbs, and the others come from verbs up to [upTo]. A handful of irregular verbs make up
     * most of what people say, so they are worth far more practice than the thousands of rare ones.
     *
     * A question whose [ConjugationQuestion.key] is in [asked] is only asked again when others are hard to find.
     * [among] asks in other tenses than the drill's own.
     */
    fun next(random: Random, recent: Set<String> = emptySet(), asked: Set<String> = emptySet(), among: Collection<VerbTense> = tenses): ConjugationQuestion? {
        val topTurn = commonVerbsFirst && picks % COMMON_EVERY == 0
        picks++
        repeat(MAX_TRIES) { tries ->
            if (pool.isEmpty()) return null
            val candidates = when {
                !commonVerbsFirst -> pool
                topTurn -> pool.take(COMMON_TOP)
                else -> pool.filter { it.level <= upTo }.ifEmpty { pool }
            }
            val index = minOf(random.nextInt(candidates.size), random.nextInt(candidates.size))
            val verb = candidates[index]
            if (verb.id in recent && candidates.size > recent.size && tries < TRIES_FOR_ANOTHER_VERB) return@repeat
            val table = tables.getOrPut(verb.id) { FrenchConjugator.conjugate(verb.infinitive) }
            if (table == null || (mode == ConjugationMode.Translate && englishFor(verb, VerbTense.Present, 0, table) == null)) {
                pool.remove(verb)
                return@repeat
            }
            val available = tensesOf(verb, table, among)
            if (available.isEmpty()) return@repeat
            val tense = available[random.nextInt(available.size)]
            val lines = table.tenses.getValue(tense)
            val persons = personsOf(verb, lines.size)
            val person = persons[random.nextInt(persons.size)]
            // A person the verb doesn't have, such as « nous » of « frire ».
            if (lines[person].form.isBlank()) return@repeat
            val inEnglish = mode == ConjugationMode.Translate && when (direction) {
                TranslationDirection.ToEnglish -> true
                TranslationDirection.ToFrench -> false
                TranslationDirection.Both -> random.nextBoolean()
            }
            val question = ask(verb, table, tense, person, inEnglish) ?: return@repeat
            if (question.key in asked && tries < TRIES_FOR_NEW) return@repeat
            return question
        }
        return null
    }

    /** How many different forms there are to ask about, for a drill with few verbs: one verb can have only one. */
    fun forms(): Int = pool.sumOf { verb ->
        val table = tables.getOrPut(verb.id) { FrenchConjugator.conjugate(verb.infinitive) } ?: return@sumOf 0
        tensesOf(verb, table).sumOf { tense ->
            val lines = table.tenses.getValue(tense)
            personsOf(verb, lines.size).count { lines[it].form.isNotBlank() }
        }
    }

    /** Those of [among], the tenses ticked, that [verb] has. */
    private fun tensesOf(verb: ConjugationVerb, table: VerbConjugation, among: Collection<VerbTense> = tenses): List<VerbTense> {
        // « advenir » and « résulter » have no je, tu, nous or vous, and no imperative.
        val thirdOnly = thirdPersonOnly(verb)
        // « je suis rené » is hardly used any more.
        val noCompound = FrenchConjugator.compoundTensesUnused(verb.infinitive)
        val noRecent = verb.infinitive in HARDLY_JUST_DONE
        return among.filter {
            !table.tenses[it].isNullOrEmpty() && !(thirdOnly && it == VerbTense.Imperatif) && !(noCompound && it in COMPOUND) &&
                !(noRecent && it == VerbTense.PasseRecent)
        }
    }

    /** The lines of a tense with [size] of them that [verb] is asked in. */
    private fun personsOf(verb: ConjugationVerb, size: Int): List<Int> =
        if (size == 6 && thirdPersonOnly(verb)) THIRD_PERSONS else (0 until size).toList()

    /** « peu importe », « ces détails importent »: importer has every person only as "to import". */
    private fun thirdPersonOnly(verb: ConjugationVerb): Boolean =
        FrenchConjugator.thirdPersonOnly(verb.infinitive) || THINGS_ONLY[verb.infinitive]?.let { verb.gloss.startsWith(it) } == true

    /**
     * Three forms to choose from for a [question] of this drill that is answered in French, the right one among
     * them, or null when its verb has too few others.
     */
    fun options(question: ConjugationQuestion, random: Random): List<String>? {
        if (question.answerInEnglish) return null
        val verb = pool.firstOrNull { it.id == question.verbId } ?: return null
        return ConjugationOptions.of(question, tenses.toSet(), thirdPersonOnly(verb), random)
    }

    /** The question kept as [saved] ([ConjugationQuestion.saved]), or null when its verb isn't among this drill's any more. */
    fun question(saved: String): ConjugationQuestion? {
        val parts = saved.split('|').takeIf { it.size == 4 } ?: return null
        val verb = pool.firstOrNull { it.id == parts[0] } ?: return null
        val table = tables.getOrPut(verb.id) { FrenchConjugator.conjugate(verb.infinitive) } ?: return null
        val tense = VerbTense.entries.firstOrNull { it.name == parts[1] } ?: return null
        val person = parts[2].toIntOrNull()?.takeIf { table.tenses[tense]?.getOrNull(it)?.form?.isNotBlank() == true } ?: return null
        return ask(verb, table, tense, person, inEnglish = parts[3].toBoolean())
    }

    private fun ask(verb: ConjugationVerb, table: VerbConjugation, tense: VerbTense, person: Int, inEnglish: Boolean): ConjugationQuestion? {
        val line = table.tenses.getValue(tense)[person]
        return ConjugationQuestion(
            verbId = verb.id,
            infinitive = table.infinitive,
            gloss = verb.gloss,
            tense = tense,
            person = person,
            subject = subjectLabel(line.pronoun),
            french = line.spoken,
            english = englishFor(verb, tense, person, table) ?: return null,
            answerInEnglish = inEnglish,
            otherGlosses = if (inEnglish) otherGlosses(table.infinitive, tense, person, line.form) else emptyList(),
            sameMeaning = if (mode == ConjugationMode.Translate && !inEnglish) meanings.sharing(verb.gloss, table.infinitive) else emptyList(),
        )
    }

    /** What else [form] can mean: the verb's other senses, and those of a verb with the same form, « je suis ». */
    private fun otherGlosses(infinitive: String, tense: VerbTense, person: Int, form: String): List<String> {
        val twin = VerbMeanings.SAME_FORMS[infinitive]?.takeIf {
            FrenchConjugator.conjugate(it)?.tenses?.get(tense)?.getOrNull(person)?.form == form
        }
        return meanings.of(infinitive) + twin?.let { meanings.of(it) }.orEmpty()
    }

    private fun englishFor(verb: ConjugationVerb, tense: VerbTense, person: Int, table: VerbConjugation): String? =
        EnglishVerbGloss.translate(verb.gloss, tense, person, impersonal = isImpersonal(table), variant = english)?.replace(SPACES, " ")?.trim()

    companion object {
        val DEFAULT_TENSES = setOf(VerbTense.Present, VerbTense.PasseCompose, VerbTense.Imparfait, VerbTense.FuturSimple)

        /**
         * The tenses ticked at first for a learner at [level]: what that level is working on, not
         * what it already knows, so B2 starts past the present. The learner can tick any others.
         * [beginning] is for someone who hasn't seen a verb's forms yet, and starts A1 with the present.
         */
        fun defaultTenses(level: Level, beginning: Boolean = false): Set<VerbTense> = when (level) {
            Level.A1 -> if (beginning) setOf(VerbTense.Present) else setOf(VerbTense.Present, VerbTense.FuturProche, VerbTense.PasseRecent)
            Level.A2 -> setOf(
                VerbTense.Present, VerbTense.PasseCompose, VerbTense.Imparfait, VerbTense.FuturProche,
                VerbTense.FuturSimple, VerbTense.PasseRecent, VerbTense.Imperatif,
            )
            Level.B1 -> setOf(
                VerbTense.PasseCompose, VerbTense.Imparfait, VerbTense.FuturSimple, VerbTense.PlusQueParfait,
                VerbTense.Conditionnel, VerbTense.Subjonctif,
            )
            Level.B2 -> ADVANCED
            Level.C1, Level.C2 -> ADVANCED + VerbTense.PasseSimple
        }

        private val ADVANCED = setOf(
            VerbTense.PlusQueParfait, VerbTense.Conditionnel, VerbTense.ConditionnelPasse,
            VerbTense.FuturAnterieur, VerbTense.Subjonctif, VerbTense.SubjonctifPasse,
        )
        private const val MAX_TRIES = 60

        /** How many of them go to a verb not asked lately, and to a question not asked at all, before any will do. */
        private const val TRIES_FOR_ANOTHER_VERB = 30
        private const val TRIES_FOR_NEW = 50
        internal val THIRD_PERSONS = listOf(2, 5)

        /** « Je viens de pouvoir » is correct and next to never said, so only the table has it. */
        private val HARDLY_JUST_DONE = setOf("pouvoir", "devoir", "vouloir", "savoir")
        private val THINGS_ONLY = mapOf("importer" to "to matter")

        /** With common verbs first: how often a question uses one of the most frequent verbs. */
        const val COMMON_EVERY = 5

        /** With common verbs first: how many of the most frequent verbs count as the top ones. */
        const val COMMON_TOP = 50

        /** With common verbs first: the highest level the other questions draw from, whatever the learner's. */
        val COMMON_UP_TO = Level.B1

        /** The same for a learner at [level]: one level above it, as in Le or la, so that a beginner isn't asked for « exciter » or « vomir ». */
        fun commonUpTo(level: Level): Level = if (level < COMMON_UP_TO) LevelMix.harder(level) else COMMON_UP_TO

        /** Common verbs first is on by default for learners whose level is at most this one. */
        val COMMON_BY_DEFAULT_UP_TO = Level.B1
        private val SPACES = Regex("\\s+")
        /** The marks at the end, and the brackets of "(that) I go", which the drill itself shows. */
        private val LEFT_OUT = Regex("[!?.()]")
        private val SUBJUNCTIVE = setOf(
            VerbTense.Subjonctif, VerbTense.SubjonctifPasse, VerbTense.SubjonctifImparfait, VerbTense.SubjonctifPlusQueParfait,
        )
        private val COMPOUND = setOf(
            VerbTense.PasseCompose, VerbTense.PlusQueParfait, VerbTense.ConditionnelPasse,
            VerbTense.FuturAnterieur, VerbTense.SubjonctifPasse, VerbTense.PasseAnterieur, VerbTense.SubjonctifPlusQueParfait,
        )
        private val ENGLISH_SUBJECTS = listOf(listOf("i"), listOf("you"), listOf("he", "she", "one"), listOf("we"), listOf("you"), listOf("they"))

        /** Words that differ between Englishes, read as one so "I burnt" and "I burned" both count. */
        private val PAST_VARIANTS = mapOf(
            "burnt" to "burned", "dreamt" to "dreamed", "smelt" to "smelled", "leant" to "leaned",
            "leapt" to "leaped", "spelt" to "spelled", "learnt" to "learned", "spoilt" to "spoiled",
            "spilt" to "spilled", "gotten" to "got", "somebody" to "someone",
            "swelled" to "swollen", "sawed" to "sawn", "sheared" to "shorn", "shoed" to "shod", "shitted" to "shat",
            "broadcasted" to "broadcast", "strove" to "strived", "striven" to "strived", "kidnaped" to "kidnapped",
            "programed" to "programmed",
        )

        private fun isImpersonal(table: VerbConjugation) = table.tenses[VerbTense.Present]?.size == 1

        /** "j’" and "que j’" are shown in full; the table's long « il / elle / on / iel » is kept. */
        private fun subjectLabel(pronoun: String): String = when (pronoun) {
            "j’" -> "je"
            "que j’" -> "que je"
            else -> pronoun
        }

        /** Checks [typed] against [question]. Endings are what the drill trains, so a near miss is wrong. */
        fun check(question: ConjugationQuestion, typed: String, strictAccents: Boolean = false): ConjugationResult {
            if (typed.isBlank()) return ConjugationResult.Wrong
            return if (question.answerInEnglish) checkEnglish(question, typed) else checkFrench(question, typed, strictAccents)
        }

        private fun checkFrench(question: ConjugationQuestion, input: String, strictAccents: Boolean): ConjugationResult {
            val accepted = frenchAnswers(question)
            // « j' aime », « j‘aime »: the apostrophe as any keyboard types it.
            val typed = read(input)
            val strict = AnswerChecker.normalize(typed, accents = true)
            if (accepted.any { ReformSpelling.same(strict, AnswerChecker.normalize(it, accents = true), question.infinitive) }) return ConjugationResult.Correct
            val loose = AnswerChecker.normalize(typed, accents = false)
            // As in study: « oe » for « œ » passes even with strict accents, « j'ai du » for « j'ai dû » never does.
            val verdicts = accepted.filter { AnswerChecker.normalize(it, accents = false) == loose }
                .map { AnswerChecker.accentVerdict(strict, AnswerChecker.normalize(it, accents = true), strictAccents) }
            return when {
                Verdict.Correct in verdicts -> ConjugationResult.Correct
                Verdict.CorrectWithAccentSlip in verdicts -> ConjugationResult.AccentSlip
                else -> ConjugationResult.Wrong
            }
        }

        /**
         * A typed form with each character written one way, and its subject as one word: the page asks
         * for « il / elle / on » and some type them all, so « il/elle mange » is « il mange ».
         */
        private fun read(input: String): String = AnswerChecker.tidy(input).replace(SEVERAL_SUBJECTS, "$1")

        /**
         * Every French answer that counts: with or without the subject, with elle, on or iel for il
         * (elles or iels for ils), and, where être makes the participle agree, the feminine and plural
         * forms the subject allows. « vous » can be one person, so it takes all four.
         */
        fun frenchAnswers(question: ConjugationQuestion): List<String> = frenchAnswers(question, otherForms = true)

        private fun frenchAnswers(question: ConjugationQuestion, otherForms: Boolean): List<String> {
            val table = FrenchConjugator.conjugate(question.infinitive) ?: return listOf(question.french)
            if (!otherForms) return frenchAnswers(question, table, otherForms = false)
            val otherAuxiliary = if (question.tense in COMPOUND) FrenchConjugator.withOtherAuxiliary(question.infinitive) else null
            return buildList {
                addAll(frenchAnswers(question, table, otherForms = true))
                // « il est apparu » and « il a apparu », « elle est disparue » and « elle a disparu ».
                otherAuxiliary?.let { other ->
                    val line = other.tenses[question.tense]?.getOrNull(question.person) ?: return@let
                    addAll(frenchAnswers(question.copy(french = line.spoken), other, otherForms = true))
                }
                for (infinitive in question.sameMeaning) {
                    val other = FrenchConjugator.conjugate(infinitive) ?: continue
                    val lines = other.tenses[question.tense].orEmpty()
                    val line = lines.getOrNull(question.person)?.takeIf { it.form.isNotBlank() } ?: continue
                    // « il faut » has one line, for il, and so has nothing to say for "I".
                    if (lines.size != table.tenses[question.tense]?.size) continue
                    addAll(frenchAnswers(question.copy(infinitive = infinitive, french = line.spoken, sameMeaning = emptyList())))
                }
            }.distinct()
        }

        private fun frenchAnswers(question: ConjugationQuestion, table: VerbConjugation, otherForms: Boolean): List<String> {
            val line = table.tenses[question.tense]?.getOrNull(question.person) ?: return listOf(question.french)
            // Also right: « je paye » for « je paie », « j'assois », « je puis » (see FrenchConjugator.alternatives).
            val others = if (otherForms) FrenchConjugator.alternatives(question.infinitive, question.tense, question.person) else emptyList()
            if (question.tense == VerbTense.Imperatif) return listOf(line.form) + others
            val impersonal = isImpersonal(table)
            val agrees = question.tense in COMPOUND && table.participleAgrees && !impersonal
            val pp = table.pastParticiple
            val forms = FrenchConjugator.agreedParticiples(pp)
            val (_, feminine, masculinePlural, femininePlural) = forms
            val (singular, plural) = forms.take(2) to forms.drop(2)
            val head = if (agrees) line.form.substringBeforeLast(' ') else line.form

            fun withParticiples(allowed: List<String>): List<String> =
                if (agrees) allowed.distinct().map { "$head $it" } else listOf(line.form)

            val subjunctive = question.tense in SUBJUNCTIVE
            val subjects: List<Pair<String, List<String>>> = if (impersonal) {
                listOf("il" to listOf(line.form))
            } else when (question.person) {
                0 -> listOf("je" to withParticiples(singular))
                1 -> listOf("tu" to withParticiples(singular))
                2 -> listOf(
                    "il" to withParticiples(listOf(pp)),
                    "elle" to withParticiples(listOf(feminine)),
                    "on" to withParticiples(forms),
                    "iel" to withParticiples(singular),
                )
                3 -> listOf("nous" to withParticiples(plural))
                4 -> listOf("vous" to withParticiples(forms))
                else -> listOf(
                    "ils" to withParticiples(listOf(masculinePlural)),
                    "elles" to withParticiples(listOf(femininePlural)),
                    "iels" to withParticiples(plural),
                )
            }
            val elidedJe = line.spoken.startsWith("j’") || line.spoken.startsWith("que j’")
            return buildList {
                add(question.french)
                subjects.forEach { (subject, verbForms) ->
                    val all = verbForms.map { it to elidedJe } + others.map { it to (it.first() in VOWELS) }
                    all.forEach { (form, elided) ->
                        add(form)
                        val joined = if (subject == "je" && elided) "j’$form" else "$subject $form"
                        add(joined)
                        if (subjunctive) add(if (joined.first() in VOWELS) "qu’$joined" else "que $joined")
                    }
                }
            }.distinct()
        }

        // With its accents: « j'égaye » and « j'étaye » are the second spellings of égayer and étayer.
        private const val VOWELS = "aeiouyéèê"

        /**
         * What the wrong French answer [typed] got wrong, or null when the drill can't tell: the other
         * auxiliary, a form that goes with other subjects in the tense asked, or the right person of
         * another tense. Accents are not held against the learner here. Only the verb the drill had in
         * mind is looked at, not the others that share its meaning.
         */
        fun diagnose(question: ConjugationQuestion, typed: String): ConjugationSlip? {
            if (question.answerInEnglish || typed.isBlank()) return null
            val table = FrenchConjugator.conjugate(question.infinitive) ?: return null
            val lines = table.tenses[question.tense] ?: return null
            val loose = AnswerChecker.normalize(read(typed), accents = false)

            fun fits(tense: VerbTense, person: Int): Boolean {
                val line = table.tenses[tense]?.getOrNull(person) ?: return false
                val other = question.copy(tense = tense, person = person, subject = subjectLabel(line.pronoun), french = line.spoken, sameMeaning = emptyList())
                return frenchAnswers(other).any { AnswerChecker.normalize(it, accents = false) == loose }
            }
            if (check(question, typed) != ConjugationResult.Wrong || fits(question.tense, question.person)) return null

            val words = loose.split(' ', '\'').filter { it.isNotEmpty() }
            if (question.tense in COMPOUND && words.size >= 2) {
                val participle = AnswerChecker.normalize(table.pastParticiple, accents = false)
                val wrong = if (table.auxiliary == VerbAuxiliary.Etre) "avoir" else "être"
                if (words.last().startsWith(participle) && words.dropLast(1).any { it in auxiliaryForms(wrong, question.tense) }) {
                    return ConjugationSlip.Auxiliary(table.auxiliary, FrenchConjugator.otherAuxiliary(question.infinitive))
                }
            }
            val subjects = lines.indices.filter { it != question.person && fits(question.tense, it) }
                .map { subjectLabel(lines[it].pronoun).removePrefix("que ").removePrefix("qu’") }
            if (subjects.isNotEmpty()) return ConjugationSlip.OtherSubject(subjects)
            return table.tenses.keys.firstOrNull { tense ->
                tense != question.tense && samePerson(question.tense, question.person, tense, lines.size)?.let { fits(tense, it) } == true
            }?.let { ConjugationSlip.OtherTense(it) }
        }

        /** The line of [tense] for the subject of line [person] in [asked]: the imperative has only tu, nous and vous. */
        internal fun samePerson(asked: VerbTense, person: Int, tense: VerbTense, size: Int): Int? = when {
            size == 1 || (asked == VerbTense.Imperatif) == (tense == VerbTense.Imperatif) -> person
            tense == VerbTense.Imperatif -> IMPERATIVE_PERSONS.indexOf(person).takeIf { it >= 0 }
            else -> IMPERATIVE_PERSONS.getOrNull(person)
        }

        /** The forms of « avoir » or « être » that build [tense], without accents. */
        private fun auxiliaryForms(auxiliary: String, tense: VerbTense): Set<String> =
            FrenchConjugator.conjugate(auxiliary)?.tenses?.get(AUXILIARY_TENSE[tense])
                ?.map { AnswerChecker.normalize(it.form, accents = false) }.orEmpty().toSet()

        /** The lines of the other tenses that the imperative's tu, nous and vous stand for. */
        private val IMPERATIVE_PERSONS = listOf(1, 3, 4)
        private val AUXILIARY_TENSE = mapOf(
            VerbTense.PasseCompose to VerbTense.Present,
            VerbTense.PlusQueParfait to VerbTense.Imparfait,
            VerbTense.FuturAnterieur to VerbTense.FuturSimple,
            VerbTense.ConditionnelPasse to VerbTense.Conditionnel,
            VerbTense.SubjonctifPasse to VerbTense.Subjonctif,
            VerbTense.PasseAnterieur to VerbTense.PasseSimple,
            VerbTense.SubjonctifPlusQueParfait to VerbTense.SubjonctifImparfait,
        )

        /** Every English answer that counts: each subject and each " / " choice, with or without « that ». */
        fun englishAnswers(question: ConjugationQuestion): List<String> = englishAnswers(question, otherForms = true)

        private fun englishAnswers(question: ConjugationQuestion, otherForms: Boolean): List<String> {
            val shown = question.english.lowercase().replace('’', '\'')
            val impersonal = shown.removePrefix("(that) ").startsWith("it ")
            val wordings = if (otherForms) listOfNotNull(EnglishVerbGloss.withoutObjects(question.gloss)) + question.otherGlosses else emptyList()
            return buildList {
                addAll(readings(shown, question, alsoAccepted(question.gloss, question, impersonal, otherForms)))
                for (wording in wordings) {
                    val text = EnglishVerbGloss.translateNegative(wording, question.tense, question.person)
                        ?: EnglishVerbGloss.translate(wording, question.tense, question.person, impersonal)
                        ?: continue
                    addAll(readings(text.lowercase().replace('’', '\''), question, alsoAccepted(wording, question, impersonal, otherForms = true)))
                }
            }.distinct()
        }

        /** « je mange » is also "I am eating", « je savais » also "I knew". */
        private fun alsoAccepted(gloss: String, question: ConjugationQuestion, impersonal: Boolean, otherForms: Boolean): List<String> =
            if (otherForms) EnglishVerbGloss.alsoAccepted(gloss, question.tense, question.person, impersonal) else emptyList()

        /** One translation, "he / she / one ate / has eaten", as each answer it stands for. */
        private fun readings(text: String, question: ConjugationQuestion, others: List<String>): List<String> {
            if (question.tense == VerbTense.Imperatif) return listOf(text)
            val subjunctive = text.startsWith("(that) ")
            val body = text.removePrefix("(that) ")
            val shown = ENGLISH_SUBJECTS[question.person.coerceIn(0, 5)]
            val subjectText = if (body.startsWith("it ")) "it" else shown.joinToString(" / ")
            val predicate = body.removePrefix("$subjectText ")
            // « il mange » is "it eats" when il is the dog.
            val subjects = if (subjectText == "it") listOf("it") else if (question.person == 2) shown + "it" else shown
            return buildList {
                (predicate.split(" / ") + others.map { it.lowercase().replace('’', '\'') }).forEach { choice ->
                    add(choice)
                    subjects.forEach { subject ->
                        add("$subject $choice")
                        if (subjunctive) add("that $subject $choice")
                    }
                }
            }
        }

        private fun checkEnglish(question: ConjugationQuestion, typed: String): ConjugationResult {
            val accepted = englishAnswers(question).flatMap { englishReadings(it, question) }.toSet()
            return if (englishReadings(typed, question).any { it in accepted }) ConjugationResult.Correct else ConjugationResult.Wrong
        }

        /**
         * True when the right answer [typed] is a correct form other than the one the drill shows:
         * « je paye » for « je paie », "I was eating" for "I used to eat". The screen then says both are right, so the form it shows doesn't read as a correction.
         */
        fun isOtherForm(question: ConjugationQuestion, typed: String): Boolean {
            if (typed.isBlank() || check(question, typed) == ConjugationResult.Wrong) return false
            if (question.answerInEnglish) {
                val shown = englishAnswers(question, otherForms = false).flatMap { englishReadings(it, question) }.toSet()
                return englishReadings(typed, question).none { it in shown }
            }
            val loose = AnswerChecker.normalize(read(typed), accents = false)
            return frenchAnswers(question, otherForms = false).none { AnswerChecker.normalize(it, accents = false) == loose }
        }

        /**
         * The ways an English answer can be read: contractions spelled out, and 's or 'd both ways.
         * The words for "oneself" that fit the subject count as one: "he washes himself", "she washes
         * herself", and "yourself" or "yourselves" for « vous ».
         */
        private fun englishReadings(text: String, question: ConjugationQuestion): Set<String> {
            val words = AnswerChecker.normalize(text, accents = false).replace(SEVERAL_ENGLISH_SUBJECTS, "$1").replace(LEFT_OUT, "").replace(SPACES, " ").trim()
            val vous = if (question.tense == VerbTense.Imperatif) 2 else 4
            val same = if (question.person == vous) YOURSELVES else if (question.person == 2) THEMSELVES else emptyMap()
            return EnglishSpelling.spelledOut(words).mapTo(mutableSetOf()) { reading ->
                EnglishSpelling.canonical(reading).split(' ').joinToString(" ") { word -> PAST_VARIANTS[word] ?: same[word] ?: word }
            }
        }

        private val SEVERAL_SUBJECTS = Regex("\\b(ils?|elles?|on)(?:(?: ?/ ?| ou )(?:ils?|elles?|iels?|on)\\b)+", RegexOption.IGNORE_CASE)
        private val SEVERAL_ENGLISH_SUBJECTS = Regex("\\b(he|she|one|it)(?:(?: ?/ ?| or )(?:he|she|one|it)\\b)+")
        private val YOURSELVES = mapOf("yourself" to "yourselves")
        private val THEMSELVES = listOf("himself", "herself", "itself", "oneself", "themself").associateWith { "themselves" } +
            listOf("his", "her", "its", "one's").associateWith { "their" }
    }
}

/** A question in a session. [firstTry] is false when it comes back after a miss. */
data class SessionQuestion(val question: ConjugationQuestion, val firstTry: Boolean)

/**
 * The run of one practice session: questions answered wrong come back a few questions later, once,
 * and a verb is not asked twice in a row. With a [length], that many different questions are asked,
 * and those still to come back are asked before the end. Without one it never ends. With questions
 * [given], the round is those, in their order.
 *
 * [saved] keeps it as text while the app is closed, and [restore] goes on from there.
 */
class ConjugationSession(
    private val drill: ConjugationDrill,
    private val random: Random = Random.Default,
    length: Int? = null,
    val given: List<ConjugationQuestion> = emptyList(),
) {
    val length: Int? = if (given.isEmpty()) length else given.size

    /** Questions answered, those that came back included. */
    var answered = 0
        private set
    var right = 0
        private set

    /** Different questions asked so far, the one on screen included. */
    var asked = 0
        private set

    /** The question on screen. */
    var current: SessionQuestion? = null
        private set

    /** The questions still to come from another level, by their place among the new ones, and whether each is a harder one ([LevelMix]). */
    private val fromBeside = mutableMapOf<Int, Boolean>()
    private var lastMissed = false

    /** The questions answered wrong the first time, in order. */
    val missed: List<ConjugationQuestion> get() = misses
    private val misses = mutableListOf<ConjugationQuestion>()
    private val comeBack = ArrayDeque<Pair<Int, ConjugationQuestion>>()
    private val recentVerbs = ArrayDeque<String>()

    /** What a round with a [length] has asked so far, by [ConjugationQuestion.key]. */
    private val askedKeys = mutableSetOf<String>()

    /** Every question of a round with a [length] has been asked: null from [next] is then its end, and not a lack of verbs. */
    val complete: Boolean get() = length != null && asked >= length

    fun next(): SessionQuestion? {
        val waiting = comeBack.firstOrNull()?.takeIf { it.first <= answered || complete }
        current = when {
            waiting != null -> {
                comeBack.removeFirst()
                SessionQuestion(waiting.second, firstTry = false)
            }
            complete -> null
            given.isNotEmpty() -> SessionQuestion(given[asked], firstTry = true)
            else -> fresh()?.let { SessionQuestion(it, firstTry = true) }
        }
        current?.takeIf { it.firstTry }?.let {
            asked++
            if (length != null) askedKeys += it.question.key
        }
        return current
    }

    /** A new question, now and then in a tense of the level below or above. A harder one that would follow a miss waits for the next place that isn't beside another. */
    private fun fresh(): ConjugationQuestion? {
        fun ask(among: Collection<VerbTense>?) =
            if (among == null) drill.next(random, recentVerbs.toSet(), askedKeys) else drill.next(random, recentVerbs.toSet(), askedKeys, among)
        val beside = drill.beside ?: return ask(null)
        fun free(place: Int) = (place - 1..place + 1).none { it in fromBeside }
        if (asked % BLOCK == 0) {
            LevelMix.places(minOf(BLOCK, (length ?: Int.MAX_VALUE) - asked), beside.done, random)
                .forEach { (place, harder) -> if (free(asked + place)) fromBeside[asked + place] = harder }
        }
        val harder = fromBeside.remove(asked) ?: return ask(null)
        if (harder && lastMissed) {
            val later = generateSequence(asked + 1) { it + 1 }.first(::free)
            if (length == null || later < length - 1) fromBeside[later] = true
            return ask(null)
        }
        return ask(if (harder) beside.harder else beside.easier) ?: ask(null)
    }

    /** A question that came back counts as answered but adds no point, and doesn't come back again. */
    fun record(question: SessionQuestion, correct: Boolean) {
        answered++
        lastMissed = !correct
        if (correct && question.firstTry) right++
        if (!correct && question.firstTry) {
            misses += question.question
            comeBack.addLast(answered + COME_BACK_AFTER to question.question)
        }
        recentVerbs.addLast(question.question.verbId)
        while (recentVerbs.size > RECENT) recentVerbs.removeFirst()
    }

    /** The learner says a wrong answer was right after all: it counts, and doesn't come back. */
    fun overrule(question: SessionQuestion) {
        if (!question.firstTry) return
        // The last one: a drill with very few forms can have asked the same question before.
        val at = comeBack.indexOfLast { it.second == question.question }
        if (at < 0) return
        comeBack.removeAt(at)
        misses.removeAt(misses.lastIndexOf(question.question))
        right++
        lastMissed = false
    }

    fun saved(): List<String> = listOf(
        listOf(answered, right, asked, length ?: 0).joinToString(","),
        current?.let { "${it.firstTry}|${it.question.saved}" }.orEmpty(),
        comeBack.joinToString("\n") { (due, question) -> "$due|${question.saved}" },
        misses.joinToString("\n") { it.saved },
        recentVerbs.joinToString("\n"),
        askedKeys.joinToString("\n"),
        given.joinToString("\n") { it.saved },
        "$lastMissed," + fromBeside.entries.joinToString(",") { (place, harder) -> if (harder) "+$place" else "-$place" },
    )

    companion object {
        private const val COME_BACK_AFTER = 3
        private const val RECENT = 4

        /** Over how many new questions the share of [LevelMix] is kept, also in a round without an end. */
        private const val BLOCK = 10

        /** The session [saved] kept, or null when [drill] can't ask its question any more. */
        fun restore(drill: ConjugationDrill, saved: List<String>, random: Random = Random.Default): ConjugationSession? {
            // A round kept by a version before 2.1.0 has no list of given questions, and before 2.3.0 none from another level.
            if (saved.size !in 6..8) return null
            val counts = saved[0].split(',').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 4 } ?: return null
            fun lines(text: String) = text.split('\n').filter { it.isNotEmpty() }
            val asGiven = lines(saved.getOrElse(6) { "" })
            val given = asGiven.mapNotNull(drill::question)
            if (given.size != asGiven.size) return null
            return ConjugationSession(drill, random, counts[3].takeIf { it > 0 }, given).apply {
                answered = counts[0]
                right = counts[1]
                asked = counts[2]
                if (saved[1].isNotEmpty()) {
                    val question = drill.question(saved[1].substringAfter('|')) ?: return null
                    current = SessionQuestion(question, firstTry = saved[1].substringBefore('|').toBoolean())
                }
                lines(saved[2]).forEach { line ->
                    drill.question(line.substringAfter('|'))?.let { comeBack.addLast((line.substringBefore('|').toIntOrNull() ?: 0) to it) }
                }
                lines(saved[3]).mapNotNullTo(misses) { drill.question(it) }
                recentVerbs.addAll(lines(saved[4]))
                askedKeys.addAll(lines(saved[5]))
                saved.getOrNull(7)?.split(',')?.let { beside ->
                    lastMissed = beside.first().toBoolean()
                    beside.drop(1).forEach { one -> one.drop(1).toIntOrNull()?.let { fromBeside[it] = one.startsWith('+') } }
                }
            }
        }
    }
}
