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
import app.ouilearn.core.deck.Level
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.text.EnglishVerbGloss
import app.ouilearn.core.text.FrenchConjugator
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
        private val OTHER_VERB = Regex("""\((se |s'|s’|être )""")

        /**
         * The first meaning that belongs to the verb as written. « to hurry (se dépêcher) » on the card
         * for dépêcher is the meaning of se dépêcher, and « je dépêche » doesn't mean "I hurry", so
         * senses marked as another verb are skipped. Null when every sense is one of those.
         */
        fun glossFor(senses: List<String>): String? =
            senses.map { it.trim() }.firstOrNull { it.isNotEmpty() && !OTHER_VERB.containsMatchIn(it) }
    }
}

/**
 * One question. [person] is the line in the tense's table (0 to 5, 0 to 2 in the imperative, 0 for
 * an impersonal verb). [subject] is the French subject to use, shown with the question; [french] is
 * the whole answer with its subject, and [english] the translation, with " / " between equal choices.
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
) {
    val key: String get() = "$verbId|${tense.name}|$person"
}

enum class ConjugationResult { Correct, AccentSlip, Wrong }

/**
 * Builds questions for the endless conjugation practice from the learner's verbs and the tenses they
 * picked, and checks answers. Nothing here is saved: the drill is practice beside FSRS, not a second
 * review queue.
 */
class ConjugationDrill(
    verbs: List<ConjugationVerb>,
    tenses: Set<VerbTense>,
    private val mode: ConjugationMode,
    private val direction: TranslationDirection = TranslationDirection.ToEnglish,
    private val commonVerbsFirst: Boolean = false,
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
     * verbs, and the others come from verbs up to [COMMON_UP_TO]. A handful of irregular verbs make up
     * most of what people say, so they are worth far more practice than the thousands of rare ones.
     */
    fun next(random: Random, recent: Set<String> = emptySet()): ConjugationQuestion? {
        val topTurn = commonVerbsFirst && picks % COMMON_EVERY == 0
        picks++
        repeat(MAX_TRIES) {
            if (pool.isEmpty()) return null
            val candidates = when {
                !commonVerbsFirst -> pool
                topTurn -> pool.take(COMMON_TOP)
                else -> pool.filter { it.level <= COMMON_UP_TO }.ifEmpty { pool }
            }
            val index = minOf(random.nextInt(candidates.size), random.nextInt(candidates.size))
            val verb = candidates[index]
            if (verb.id in recent && candidates.size > recent.size) return@repeat
            val table = tables.getOrPut(verb.id) { FrenchConjugator.conjugate(verb.infinitive) }
            if (table == null || (mode == ConjugationMode.Translate && englishFor(verb, VerbTense.Present, 0, table) == null)) {
                pool.remove(verb)
                return@repeat
            }
            val available = tenses.filter { !table.tenses[it].isNullOrEmpty() }
            if (available.isEmpty()) return@repeat
            val tense = available[random.nextInt(available.size)]
            val lines = table.tenses.getValue(tense)
            val person = random.nextInt(lines.size)
            val english = englishFor(verb, tense, person, table) ?: return@repeat
            val inEnglish = mode == ConjugationMode.Translate && when (direction) {
                TranslationDirection.ToEnglish -> true
                TranslationDirection.ToFrench -> false
                TranslationDirection.Both -> random.nextBoolean()
            }
            return ConjugationQuestion(
                verbId = verb.id,
                infinitive = table.infinitive,
                gloss = verb.gloss,
                tense = tense,
                person = person,
                subject = subjectLabel(lines[person].pronoun),
                french = lines[person].spoken,
                english = english,
                answerInEnglish = inEnglish,
            )
        }
        return null
    }

    private fun englishFor(verb: ConjugationVerb, tense: VerbTense, person: Int, table: VerbConjugation): String? =
        EnglishVerbGloss.translate(verb.gloss, tense, person, impersonal = isImpersonal(table))?.replace(SPACES, " ")?.trim()

    companion object {
        val DEFAULT_TENSES = setOf(VerbTense.Present, VerbTense.PasseCompose, VerbTense.Imparfait, VerbTense.FuturSimple)

        /**
         * The tenses ticked at first for a learner at [level]: what that level is working on, not
         * what it already knows, so B2 starts past the present. The learner can tick any others.
         */
        fun defaultTenses(level: Level): Set<VerbTense> = when (level) {
            Level.A1 -> setOf(VerbTense.Present, VerbTense.PasseCompose, VerbTense.FuturProche)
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

        /** With common verbs first: how often a question uses one of the most frequent verbs. */
        const val COMMON_EVERY = 5

        /** With common verbs first: how many of the most frequent verbs count as the top ones. */
        const val COMMON_TOP = 50

        /** With common verbs first: the highest level the other questions draw from. */
        val COMMON_UP_TO = Level.B1

        /** Common verbs first is on by default for learners whose level is at most this one. */
        val COMMON_BY_DEFAULT_UP_TO = Level.B1
        private val SPACES = Regex("\\s+")
        private val END_MARKS = Regex("[!?.]")
        private val COMPOUND = setOf(
            VerbTense.PasseCompose, VerbTense.PlusQueParfait, VerbTense.ConditionnelPasse,
            VerbTense.FuturAnterieur, VerbTense.SubjonctifPasse,
        )
        private val ENGLISH_SUBJECTS = listOf(listOf("i"), listOf("you"), listOf("he", "she", "one"), listOf("we"), listOf("you"), listOf("they"))
        /** Past forms that differ between Englishes, read as one so "I burnt" and "I burned" both count. */
        private val PAST_VARIANTS = mapOf(
            "burnt" to "burned", "dreamt" to "dreamed", "smelt" to "smelled", "leant" to "leaned",
            "leapt" to "leaped", "spelt" to "spelled", "learnt" to "learned", "spoilt" to "spoiled",
            "spilt" to "spilled", "gotten" to "got",
        )
        private val CONTRACTIONS = listOf(
            "won't" to "will not", "can't" to "cannot", "n't" to " not", "let's" to "let us",
            "i'm" to "i am", "'re" to " are", "'ll" to " will", "'ve" to " have",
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

        private fun checkFrench(question: ConjugationQuestion, typed: String, strictAccents: Boolean): ConjugationResult {
            val accepted = frenchAnswers(question)
            val strict = AnswerChecker.normalize(typed, accents = true)
            if (accepted.any { ReformSpelling.same(strict, AnswerChecker.normalize(it, accents = true), question.infinitive) }) return ConjugationResult.Correct
            val loose = AnswerChecker.normalize(typed, accents = false)
            if (accepted.any { AnswerChecker.normalize(it, accents = false) == loose }) {
                return if (strictAccents) ConjugationResult.Wrong else ConjugationResult.AccentSlip
            }
            return ConjugationResult.Wrong
        }

        /**
         * Every French answer that counts: with or without the subject, with elle, on or iel for il
         * (elles or iels for ils), and, where être makes the participle agree, the feminine and plural
         * forms the subject allows. « vous » can be one person, so it takes all four.
         */
        fun frenchAnswers(question: ConjugationQuestion): List<String> {
            val table = FrenchConjugator.conjugate(question.infinitive) ?: return listOf(question.french)
            val line = table.tenses[question.tense]?.getOrNull(question.person) ?: return listOf(question.french)
            if (question.tense == VerbTense.Imperatif) return listOf(line.form)
            val impersonal = isImpersonal(table)
            val agrees = question.tense in COMPOUND && table.participleAgrees && !impersonal
            val pp = table.pastParticiple
            val masculinePlural = if (pp.endsWith("s") || pp.endsWith("x")) pp else pp + "s"
            val forms = listOf(pp, pp + "e", masculinePlural, pp + "es")
            val (singular, plural) = forms.take(2) to forms.drop(2)
            val head = if (agrees) line.form.substringBeforeLast(' ') else line.form

            fun withParticiples(allowed: List<String>): List<String> =
                if (agrees) allowed.distinct().map { "$head $it" } else listOf(line.form)

            val subjunctive = question.tense == VerbTense.Subjonctif || question.tense == VerbTense.SubjonctifPasse
            val subjects: List<Pair<String, List<String>>> = if (impersonal) {
                listOf("il" to listOf(line.form))
            } else when (question.person) {
                0 -> listOf("je" to withParticiples(singular))
                1 -> listOf("tu" to withParticiples(singular))
                2 -> listOf(
                    "il" to withParticiples(listOf(pp)),
                    "elle" to withParticiples(listOf(pp + "e")),
                    "on" to withParticiples(forms),
                    "iel" to withParticiples(singular),
                )
                3 -> listOf("nous" to withParticiples(plural))
                4 -> listOf("vous" to withParticiples(forms))
                else -> listOf(
                    "ils" to withParticiples(listOf(masculinePlural)),
                    "elles" to withParticiples(listOf(pp + "es")),
                    "iels" to withParticiples(plural),
                )
            }
            val elidedJe = line.spoken.startsWith("j’") || line.spoken.startsWith("que j’")
            return buildList {
                add(question.french)
                subjects.forEach { (subject, verbForms) ->
                    verbForms.forEach { form ->
                        add(form)
                        val joined = if (subject == "je" && elidedJe) "j’$form" else "$subject $form"
                        add(joined)
                        if (subjunctive) add(if (joined.first() in VOWELS) "qu’$joined" else "que $joined")
                    }
                }
            }.distinct()
        }

        private const val VOWELS = "aeiouy"

        /** Every English answer that counts: each subject and each " / " choice, with or without « that ». */
        fun englishAnswers(question: ConjugationQuestion): List<String> {
            val text = question.english.lowercase().replace('’', '\'')
            if (question.tense == VerbTense.Imperatif) return listOf(text)
            val subjunctive = text.startsWith("(that) ")
            val body = text.removePrefix("(that) ")
            val subjectText = if (body.startsWith("it ")) "it" else ENGLISH_SUBJECTS[question.person.coerceIn(0, 5)].joinToString(" / ")
            val predicate = body.removePrefix("$subjectText ")
            val subjects = if (subjectText == "it") listOf("it") else ENGLISH_SUBJECTS[question.person.coerceIn(0, 5)]
            return buildList {
                predicate.split(" / ").forEach { choice ->
                    add(choice)
                    subjects.forEach { subject ->
                        add("$subject $choice")
                        if (subjunctive) add("that $subject $choice")
                    }
                }
            }.distinct()
        }

        private fun checkEnglish(question: ConjugationQuestion, typed: String): ConjugationResult {
            val accepted = englishAnswers(question).flatMap { englishReadings(it) }.toSet()
            return if (englishReadings(typed).any { it in accepted }) ConjugationResult.Correct else ConjugationResult.Wrong
        }

        /** The ways an English answer can be read: contractions spelled out, and 's or 'd both ways. */
        private fun englishReadings(text: String): Set<String> {
            var s = AnswerChecker.normalize(text, accents = false).replace(END_MARKS, "")
            CONTRACTIONS.forEach { (short, long) -> s = s.replace(short, long) }
            s = EnglishSpelling.canonical(s.replace(SPACES, " ").trim())
            s = s.split(' ').joinToString(" ") { PAST_VARIANTS[it] ?: it }
            val readings = mutableSetOf(s)
            listOf("'s" to listOf(" is", " has"), "'d" to listOf(" would", " had")).forEach { (short, longs) ->
                if (short in s) readings += longs.map { s.replace(short, it) }
            }
            return readings
        }
    }
}

/** A question in a session. [firstTry] is false when it comes back after a miss. */
data class SessionQuestion(val question: ConjugationQuestion, val firstTry: Boolean)

/**
 * The run of one practice session: questions answered wrong come back a few questions later, once,
 * and a verb is not asked twice in a row. Kept in memory only.
 */
class ConjugationSession(private val drill: ConjugationDrill, private val random: Random = Random.Default) {
    var answered = 0
        private set
    var right = 0
        private set
    private val comeBack = ArrayDeque<Pair<Int, ConjugationQuestion>>()
    private val recentVerbs = ArrayDeque<String>()

    fun next(): SessionQuestion? {
        comeBack.firstOrNull()?.takeIf { it.first <= answered }?.let {
            comeBack.removeFirst()
            return SessionQuestion(it.second, firstTry = false)
        }
        return drill.next(random, recentVerbs.toSet())?.let { SessionQuestion(it, firstTry = true) }
    }

    /** A question that came back counts as answered but adds no point, and doesn't come back again. */
    fun record(question: SessionQuestion, correct: Boolean) {
        answered++
        if (correct && question.firstTry) right++
        if (!correct && question.firstTry) comeBack.addLast(answered + COME_BACK_AFTER to question.question)
        recentVerbs.addLast(question.question.verbId)
        while (recentVerbs.size > RECENT) recentVerbs.removeFirst()
    }

    /** The learner says a wrong answer was right after all: it counts, and doesn't come back. */
    fun overrule(question: SessionQuestion) {
        if (!question.firstTry) return
        if (comeBack.removeAll { it.second == question.question }) right++
    }

    private companion object {
        const val COME_BACK_AFTER = 3
        const val RECENT = 4
    }
}
