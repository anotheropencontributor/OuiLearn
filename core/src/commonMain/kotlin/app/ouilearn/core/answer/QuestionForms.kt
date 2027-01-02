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

package app.ouilearn.core.answer

import app.ouilearn.core.answer.AnswerChecker.Companion.normalize
import app.ouilearn.core.answer.QuestionWords.ASKING
import app.ouilearn.core.answer.QuestionWords.BEING
import app.ouilearn.core.answer.QuestionWords.DETERMINERS
import app.ouilearn.core.answer.QuestionWords.LEADS
import app.ouilearn.core.answer.QuestionWords.LONG_PREPOSITIONS
import app.ouilearn.core.answer.QuestionWords.NEGATIONS
import app.ouilearn.core.answer.QuestionWords.PLURAL_DETERMINERS
import app.ouilearn.core.answer.QuestionWords.PREPOSITIONS
import app.ouilearn.core.answer.QuestionWords.SOMEONE
import app.ouilearn.core.answer.QuestionWords.SUBJECTS
import app.ouilearn.core.answer.QuestionWords.WHICH
import app.ouilearn.core.answer.QuestionWords.WHICH_ONE
import app.ouilearn.core.answer.QuestionWords.isClitic
import app.ouilearn.core.answer.QuestionWords.isMeasure
import app.ouilearn.core.answer.QuestionWords.isTime
import app.ouilearn.core.answer.QuestionWords.isVerbal
import app.ouilearn.core.answer.QuestionWords.opensComplement
import app.ouilearn.core.answer.QuestionWords.startsWithPronoun
import app.ouilearn.core.deck.Gender

/**
 * The ways French asks one question: « Tu as des enfants ? », « Est-ce que tu as des enfants ? » and
 * « As-tu des enfants ? », or « Où tu vas ? », « Tu vas où ? » and « Où vas-tu ? ». Each is read back
 * to a statement and the words that ask. An order French doesn't have, « Tu où vas ? » or « Est-ce
 * que tu vas où ? », has no reading.
 *
 * The card's question is read strictly and the typed one loosely: « où habite Paul » may have either
 * word for its verb, and only the reading that the card has too can match.
 */
internal object QuestionForms {
    /**
     * A question as a [statement] and what it asks for, « tu vas » and « où ». [asked] is empty in a
     * yes-or-no question, and where the question has no other order. [before] says that the question word
     * comes before a verb whose participle agrees with it, « quelle robe as-tu choisie ».
     */
    private class Reading(val statement: List<String>, val asked: List<String> = emptyList(), val before: Boolean = false)

    /**
     * The words of [typed] and the same words with their accents, where they ask what [question] asks, a
     * sentence or an expression of the decks. Null where they don't. [genderOf] gives a noun's gender
     * where it is known, for « les clés sont-elles ».
     */
    fun alike(typed: String, question: String, genderOf: (String) -> Gender? = { null }): Pair<String, String>? {
        if ('/' in question) return null
        // « Comment dit-on… en français ? » is one question with a gap.
        val clauses = CLAUSE.findAll(question.replace(GAP, " ")).filter { it.value.any(Char::isLetterOrDigit) }.toList()
        val marked = clauses.indexOfLast { '?' in it.groupValues[2] }
        if (marked < 0) return null
        val last = clauses[marked].groupValues[1]
        val lastWords = words(last)
        val asking = when {
            // « Pouvez-vous répéter, s'il vous plaît ? » asks in its first part.
            marked > 0 && lastWords.joinToString(" ") in POLITE -> listOf(marked - 1)
            // « Tu viens, n'est-ce pas ? » is a statement, and has no other order.
            lastWords.joinToString(" ") in TAGS -> emptyList()
            // « Ça veut dire quoi, « bouchon » ? » names what it asks about at the end.
            marked > 0 && ('«' in last || lastWords.first() in DETERMINERS) -> listOf(marked, marked - 1)
            else -> listOf(marked)
        }
        val answer = words(typed)
        return asking.firstNotNullOfOrNull { at -> alike(answer, clauses.map { it.groupValues[1] }, at, genderOf) }
    }

    private fun alike(answer: List<String>, clauses: List<String>, at: Int, genderOf: (String) -> Gender?): Pair<String, String>? {
        val whole = words(clauses[at])
        val own = whole.dropWhile { it in LEADS }
        val before = clauses.take(at).flatMap(::words) + whole.take(whole.size - own.size)
        val after = clauses.drop(at + 1).flatMap(::words)
        if (own.isEmpty() || answer.size <= before.size + after.size) return null
        val accented = accented(answer, before + own + after)
        if (plain(accented.take(before.size)) != plain(before) || plain(accented.takeLast(after.size)) != plain(after)) return null
        // A capital inside the question is a name's: « où habite Paul ? ».
        val names = clauses[at].trim().split(' ').drop(1).filter { it.firstOrNull()?.isUpperCase() == true }.flatMapTo(HashSet(), ::words)
        val asked = accented.drop(before.size).dropLast(after.size)
        // « T'habites où ? » is right only for a card that says « t'habites » itself.
        val theirs = Reader(typed = true, names, genderOf).read(if (written(own) != own) written(asked) else asked)
        val ours = Reader(typed = false, names, genderOf).read(written(own))
        for (a in theirs) for (b in ours) {
            if (plain(a.asked) != plain(b.asked)) continue
            val (statement, expected) = if (a.before == b.before) a.statement to b.statement else unagreed(a) to unagreed(b)
            if (plain(statement) == plain(expected)) return answer.joinToString(" ") to accented.joinToString(" ")
        }
        return null
    }

    /**
     * [typed] with one slip in its writing put right, each way it could be meant: « est ce que »,
     * « as tu », « a t'il », « y a il », « que il ».
     */
    fun mended(typed: String): List<String> {
        val base = typed.replace(LOOSE_EST_CE, "est-ce ").replace(UNELIDED, "qu'").replace(LOOSE_T, "$1-t-$2").replace(EXTRA_T, "$1-$2")
        val hyphened = UNHYPHENED.findAll(base).filter { it.groupValues[1].lowercase().let { word -> word !in NO_VERB && !isClitic(word) && word !in DETERMINERS && word !in WHICH } }
            .map { base.replaceRange(it.range, "${it.groupValues[1]}-${it.groupValues[2]}").replace(LOOSE_T, "$1-t-$2") }
        val isThat = LOOSE_IS_IT.find(base)?.let { base.replaceRange(it.range, "est-ce") }
        return (sequenceOf(base) + hyphened + listOfNotNull(isThat)).filter { it != typed }.distinct().toList()
    }

    /** [answer] with the accents of the card's [words], so that « ou etes-vous » reads as « où êtes-vous ». « A quelle heure » has a preposition, also where the card has « a » too. */
    private fun accented(answer: List<String>, words: List<String>): List<String> {
        val pieces = words.flatMap { it.split('\'', '-') }.toSet()
        val written = pieces.associateBy { normalize(it, accents = false) }
        return answer.mapIndexed { i, word ->
            if (word == "a" && "à" in pieces && answer.getOrNull(i + 1).let { it in ASKING || it in WHICH }) return@mapIndexed "à"
            word.replace(PIECE) { piece -> if (piece.value in pieces) piece.value else written[normalize(piece.value, accents = false)] ?: piece.value }
        }
    }

    private fun plain(words: List<String>) = words.map { normalize(it, accents = false) }

    private fun words(text: String): List<String> =
        normalize(text.replace(MARKS, " "), accents = true).split(' ').filter { it.isNotEmpty() }

    /** [question] with « t'as vu » in full. */
    private fun written(question: List<String>): List<String> = question.flatMapIndexed { i, word ->
        if (QuestionWords.isSpokenTu(word) && question.getOrNull(i - 1) != "tu") listOf("tu", word.removePrefix("t'")) else listOf(word)
    }

    /** The statement of [reading] with its participle as it is before the noun: « tu as choisi » for « quelle robe tu as choisie ». */
    private fun unagreed(reading: Reading): List<String> {
        val at = if (reading.before) participle(reading.statement) else return reading.statement
        val word = reading.statement.getOrNull(at) ?: return reading.statement
        return reading.statement.toMutableList().also { it[at] = agreements(word, reading.asked).firstOrNull() ?: word }
    }

    private fun participle(statement: List<String>): Int {
        val having = statement.indexOfFirst(QuestionWords::isHaving)
        if (having < 0) return -1
        return (having + 1..minOf(having + 3, statement.lastIndex)).firstOrNull { isVerbal(statement[it]) } ?: -1
    }

    /** The masculine singular of a [participle] that agrees with [asked], or nothing where it doesn't: « choisi » for « choisie » after « quelle robe ». */
    private fun agreements(participle: String, asked: List<String>): List<String> {
        val ending = when (asked.first()) {
            "quelle", "laquelle" -> listOf("e")
            "quelles", "lesquelles" -> listOf("es")
            "quels", "lesquels" -> listOf("s")
            "combien" -> if (asked.last().last() in "sx") listOf("es", "s") else listOf("e", "")
            else -> listOf("")
        }.firstOrNull(participle::endsWith) ?: return emptyList()
        return listOf(if (ending == "s" && ENDS_IN_S.containsMatchIn(participle)) participle else participle.dropLast(ending.length))
    }

    /** Reads the words of one question: strictly the card's, and the [typed] ones each way they could be meant, but for what is no French. */
    private class Reader(private val typed: Boolean, private val names: Set<String>, private val genderOf: (String) -> Gender?) {

        fun read(question: List<String>): List<Reading> {
            if (question.isEmpty()) return emptyList()
            // « Qui est-ce qui vient ? » is « qui vient ? ».
            if (question.size > 3 && question[0] == "qui" && question[1] == "est-ce" && question[2] == "qui") return listOf(Reading(listOf("qui") + question.drop(3)))
            val asking = question.indexOfFirst { it == "est-ce" || it == "qu'est-ce" }
            val next = question.getOrNull(asking + 1).orEmpty()
            if (asking >= 0 && (next == "que" || next.startsWith("qu'"))) return withEstCeQue(question, asking)
            if (question[0] == "que" || question[0].startsWith("qu'")) return withQue(question)
            val from = question.indices.firstOrNull { asks(question, it) } ?: return listOfNotNull(uninverted(question)?.let(::Reading))
            return if (startOf(question, from) == 0) questionWordFirst(question, from) else questionWordAfter(question, from)
        }

        private fun withEstCeQue(question: List<String>, asking: Int): List<Reading> {
            val next = question[asking + 1]
            val rest = if (next == "que") question.drop(asking + 2) else listOf(next.removePrefix("qu'")) + question.drop(asking + 2)
            val first = rest.firstOrNull()?.takeIf { it.isNotEmpty() } ?: return emptyList()
            // Nobody says « est-ce que pourquoi tu ris ? », « est-ce que tu vas où ? », « est-ce que il », or « qu'est-ce que tu parles de ? ».
            val unsaid = rest.any(::isInverted) || rest.indices.any { asks(rest, it) } || (next == "que" && first.first() in VOWELS) || rest.last() in PREPOSITIONS
            if (typed && unsaid) return emptyList()
            val word = question.take(asking)
            // « Qu'est-ce que c'est que ce truc ? » has one order.
            if (question[asking] == "qu'est-ce" && rest.getOrNull(1) == "que") return if (typed) emptyList() else listOf(Reading(question))
            if (question[asking] == "qu'est-ce") return if (asking == 0) (subjectFirst(rest) + verbFirst(rest)).map { Reading(it, WHAT) } else emptyList()
            if (word.isEmpty()) return if (typed && !isWhole(rest)) emptyList() else listOf(Reading(rest))
            // « Demain est-ce que tu viens ? »
            if (opensComplement(word, 0) && word.indices.none { asks(word, it) }) return if (startsWithPronoun(rest)) listOf(Reading(word + rest)) else emptyList()
            val from = word.indices.firstOrNull { asks(word, it) } ?: return emptyList()
            if (startOf(word, from) != 0 || word == WHAT || word.last() in WHICH || word.lastIndex !in endsOf(question, from)) return emptyList()
            // « Pourquoi est-ce que ferme le magasin ? » and « qui est-ce qu'est ton prof ? »
            val turned = if (word == WHY || (word == WHO && first in BEING)) emptyList() else verbFirst(rest)
            return (subjectFirst(rest) + turned).flatMap { stated(it, word) }
        }

        /** « Et toi ? », « sans blague ? » and « hein ? » have no verb, so « est-ce que » can't go before them. */
        private fun isWhole(rest: List<String>) = rest.size > 1 && (startsWithPronoun(rest) || rest[0] !in PREPOSITIONS && rest[0] !in NO_SUBJECT)

        /** « Que fais-tu ? » and « que fait Paul ? »: the verb comes right after « que », so « que tu fais ? » and « que Paul fait-il ? » ask nothing. */
        private fun withQue(question: List<String>): List<Reading> {
            val rest = if (question[0] == "que") question.drop(1) else listOf(question[0].removePrefix("qu'")) + question.drop(1)
            val first = rest.firstOrNull()?.takeIf { it.isNotEmpty() } ?: return emptyList()
            if (question[0] == "que" && first.first() in VOWELS) return emptyList()
            val inverted = rest.indexOfFirst(::isInverted)
            if (typed && rest.last() in PREPOSITIONS) return emptyList()
            if (inverted < 0) return verbFirst(rest).map { Reading(it, WHAT) }
            return if (rest.take(inverted).all(::isClitic)) listOfNotNull(uninverted(rest)?.let { Reading(it, WHAT) }) else emptyList()
        }

        /** « Où vas-tu ? », « où tu vas ? », « où habite Paul ? », and « qui vient ? », whose question word is the subject. */
        private fun questionWordFirst(question: List<String>, from: Int): List<Reading> = endsOf(question, from).flatMap { end ->
            val word = question.take(end + 1)
            val rest = question.drop(end + 1)
            val same = listOf(Reading(question))
            // « Quel est le loyer ? » and « quoi de neuf ? » have one order.
            if (rest.isEmpty() || word == WHAT || word.last() in WHICH) return@flatMap if (typed) emptyList() else same
            val statement = uninverted(rest) ?: return@flatMap emptyList()
            if (statement != rest) return@flatMap stated(statement, word)
            val adverb = word[0] !in NOUN_LIKE || isMeasure(word.last()) || word == HOW_MANY
            // « Où la gare est ? » is no French, but « combien ce livre coûte ? » is.
            val straight = if (typed && !startsWithPronoun(rest) && rest.last() in BEING) emptyList() else subjectFirst(rest)
            val turned = if (adverb && word != WHY) verbFirst(rest) else emptyList()
            // « Qui est ton prof ? » and « ton prof est qui ? » say the same, « qui aime Paul ? » and « Paul aime qui ? » don't.
            val named = if (word == WHO && rest[0] in BEING && rest.getOrNull(1) in DETERMINERS) listOf(rest.drop(1) + rest[0]) else emptyList()
            val readings = (straight + turned + named).flatMap { stated(it, word) }
            // « Qui les connaît ? » asks for its subject, though « les » could start one.
            val subject = !adverb && (typed || readings.isEmpty() || rest[0] in EITHER || rest[0].startsWith("l'") || named.isNotEmpty())
            when {
                !subject -> readings.ifEmpty { same }
                typed || named.isNotEmpty() -> readings + same
                else -> same
            }
        }

        /** « Tu vas où ? » and « tu fais quoi ce soir ? »: right after the verb or later. */
        private fun questionWordAfter(question: List<String>, from: Int): List<Reading> {
            val start = startOf(question, from)
            val before = question.take(start)
            val ends = endsOf(question, from)
            if (typed) {
                val after = question.drop(ends.first() + 1)
                // « Vas-tu où ? », « ta date est quelle ? », « tu as quoi fait ? » and « ça veut quoi dire ? » are no French.
                if (question.any(::isInverted) || question[ends.first()] in WHICH || before.last() in DETERMINERS || before.last() in PREPOSITIONS || before.last() == "que") return emptyList()
                // « On peut quand le visiter ? »
                if (before.last() in QuestionWords.HELPING && after.firstOrNull { !isClitic(it) }?.let(::isVerbal) == true) return emptyList()
                if (after.firstOrNull()?.let { isVerbal(it) || it in NEGATIONS || it == "que" || it.startsWith("qu'") } == true || after.lastOrNull() in PREPOSITIONS) return emptyList()
                // « Tu n'essaies pas pourquoi le yoga ? », « tu es pourquoi là ? »
                val being = before.last() in BEING || before.last() in setOf("es", "êtes")
                if (question[from] == "pourquoi" && after.isNotEmpty() && (being || !opensComplement(after, 0))) return emptyList()
                // « Tu as de quoi besoin ? »
                if (after.firstOrNull() in QuestionWords.HAD) return emptyList()
                // « Tu ferais si tu gagnais quoi ? », « vous faites dimanche quoi ? », « tu penses de mon idée quoi ? », « tu as envie quoi de faire ? »
                val late = isTime(before.last()) || before.last() in DAYS || before.last() in QuestionWords.HAD || (startsWithPronoun(before) && before.getOrNull(before.size - 2).let { it in DETERMINERS && it !in EITHER })
                if (before.drop(1).any { it == "si" || it == "quand" } || (question[from] == "quoi" && start == from && late)) return emptyList()
            }
            return ends.filter { !typed || isAfterVerb(before, question, it) }.map { end -> Reading(before + question.drop(end + 1), question.subList(start, end + 1)) }
        }

        /**
         * Whether [before], what stands before the words that ask, has its verb. After a noun the verb can't be
         * told, so only the end of the sentence or a time or place may follow [end] there: « le prochain train
         * part à quelle heure ? », not « le prochain train à quelle heure part ? ».
         */
        private fun isAfterVerb(before: List<String>, question: List<String>, end: Int): Boolean {
            if (startsWithPronoun(before)) return ('\'' in before[0] && !isClitic(before[0].substringAfter('\''))) || before.drop(1).any { !isClitic(it) }
            if (before.size <= (if (before[0] in DETERMINERS) 2 else 1)) return false
            return end == question.lastIndex || opensComplement(question, end + 1)
        }

        /** [statement] and the words that ask, and « combien as-tu d'enfants ? » as « combien d'enfants as-tu ? ». */
        private fun stated(statement: List<String>, word: List<String>): List<Reading> {
            // « Qui viens-tu avec ? »
            if (typed && statement.last() in PREPOSITIONS) return emptyList()
            if (word == HOW_MANY) {
                val from = statement.indexOfFirst { it == "de" || it.startsWith("d'") }
                // « Combien coûte un kilo de pommes ? » keeps its « de ».
                if (from > 1 && !isClitic(statement[from - 1]) && statement[from - 2] !in DETERMINERS) {
                    val until = minOf(from + if (statement[from] == "de") 2 else 1, statement.size)
                    if (typed && statement.getOrNull(until)?.let(::isVerbal) == true) return emptyList()
                    return listOf(Reading(statement.take(from) + statement.drop(until), word + statement.subList(from, until)))
                }
            }
            val agrees = (word[0] in WHICH || word[0] in WHICH_ONE || (word[0] == "combien" && word.size > 1)) && !isMeasure(word.last()) && participle(statement) >= 0
            // « Quelle robe as-tu choisi ? » lacks its agreement.
            if (agrees && typed && agreements(statement[participle(statement)], word).isEmpty()) return emptyList()
            return listOf(Reading(statement, word, before = agrees))
        }

        /** [rest] as it is, where it can start with its subject: « la gare est ». */
        private fun subjectFirst(rest: List<String>): List<List<String>> {
            val first = rest[0]
            val named = first in DETERMINERS || first in names || first in SOMEONE || first.startsWith("l'")
            // Without a capital to tell a name by, « Paul gagne » reads like any two words.
            val could = typed && first !in SUBJECTS && !isClitic(first) && first !in NEGATIONS
            return if (startsWithPronoun(rest) || (named && rest.size > 1) || could) listOf(rest) else emptyList()
        }

        /** The verb of [rest] after its subject, each way it can be read: « est parti le train ce soir » as « le train est parti ce soir ». */
        private fun verbFirst(rest: List<String>): List<List<String>> {
            var verb = 0
            while (verb < rest.size && isClitic(rest[verb])) verb++
            if (verb >= rest.lastIndex || startsWithPronoun(rest) || rest[verb] in names || isTime(rest[verb])) return emptyList()
            if (listOf(DETERMINERS, PREPOSITIONS, NEGATIONS, SUBJECTS).any { rest[verb] in it }) return emptyList()
            val found = ArrayList<List<String>>()
            var from = verb + 1
            while (from < rest.size) {
                val first = rest[from]
                if (first.startsWith("c'") || first.startsWith("j'")) break
                val noun = first in DETERMINERS || first in names || first in SOMEONE || first.startsWith("l'")
                if (noun || (first !in SUBJECTS && !isClitic(first) && first !in NEGATIONS && !opensComplement(rest, from) && !isVerbal(first) && (typed || names.isEmpty()))) {
                    val shortest = from + if (first in DETERMINERS) 2 else 1
                    for (until in shortest..rest.size) if (endsNoun(rest, from, until)) found += rest.subList(from, until) + rest.take(from) + rest.drop(until)
                }
                if (!isVerbal(first)) break
                from++
            }
            return found
        }

        /** Whether a noun and what belongs to it can go [from] here to before [until]: not « un kilo » in « un kilo de pommes », nor as far as a pronoun or a verb. */
        private fun endsNoun(words: List<String>, from: Int, until: Int): Boolean {
            val next = words.getOrNull(until)
            val last = words[until - 1]
            if (last in PRONOUNS || last in PREPOSITIONS || last in DETERMINERS || last in QuestionWords.HELPING || hasAuxiliary(words.subList(from, until))) return false
            return next == null || (next != "de" && opensComplement(words, until))
        }

        /** Where the words that ask can end, with the question word at [from]: « à quelle heure », « combien d'enfants », « quel type de musique », « lequel des deux ». The shortest comes first. */
        private fun endsOf(question: List<String>, from: Int): List<Int> {
            val word = question[from]
            val after = question.getOrNull(from + 1).orEmpty()
            val end = minOf(
                question.lastIndex,
                from + when {
                    word in WHICH && after !in BEING && after.isNotEmpty() -> 1
                    // « Combien de fois par semaine »
                    word == "combien" && question.getOrNull(from + 2) == "fois" && question.getOrNull(from + 3) == "par" -> 4
                    (word == "combien" || word in WHICH_ONE) && after == "de" -> if (question.getOrNull(from + 2) in DETERMINERS) 3 else 2
                    word in WHICH_ONE && after == "des" -> 2
                    word == "combien" && after.startsWith("d'") -> 1
                    else -> 0
                },
            )
            if (end == from || word in WHICH_ONE) return listOf(end)
            val ends = arrayListOf(end)
            // What a pronoun follows belongs to the question word, as « de musique » and « rouge » do in « quelle robe rouge as-tu ».
            val clause = (end + 1..question.lastIndex).firstOrNull { i ->
                val opens = question[i].let { it in SUBJECTS || it in DETERMINERS || it == "est-ce" || isInverted(it) || (isClitic(it) && it != "en") }
                opens || startsWithPronoun(question.drop(i))
            } ?: question.size
            for (i in end + 1 until clause) {
                val belongs = question[i] == "de" || question[i].startsWith("d'") || question[i - 1] == "de" || !opensComplement(question, i)
                if (!belongs || isVerbal(question[i])) break
                if (question[i] == "de") continue
                // In front, a verb can't be told from an adjective unless its subject follows.
                if (startOf(question, from) > 0 || clause < question.size && !(question[clause] in DETERMINERS && question[i - 1] != "de" && !question[i].startsWith("d'"))) ends += i
            }
            return ends
        }

        /** Where the words that ask start, with the question word at [from]: at its preposition, « avec qui » or « de la part de qui ». */
        private fun startOf(question: List<String>, from: Int): Int {
            LONG_PREPOSITIONS.firstOrNull { from >= it.size && plain(question.subList(from - it.size, from)) == plain(it) }?.let { return from - it.size }
            val before = question.getOrNull(from - 1) ?: return from
            return if (before in PREPOSITIONS) from - 1 else from
        }

        /** Whether the word at [i] asks the question, and not another inside it, as in « tu sais où il habite ? », nor a relative or « quand il pleut ». */
        private fun asks(question: List<String>, i: Int): Boolean {
            val word = question[i]
            if (word !in ASKING) return false
            val start = startOf(question, i)
            if (start == 0) return true
            val before = question.take(start)
            val end = i + if (word in WHICH && question.getOrNull(i + 1) !in BEING) 1 else 0
            val after = question.drop(end + 1)
            val knowing = before.any { it.substringBefore('-') in QuestionWords.KNOWING }
            // « Tu vas le dire à qui ? » asks, « tu peux me dire où ? » doesn't.
            if (knowing && word != "quoi" && !(word == "qui" && start < i && after.isEmpty())) return false
            if (after.isEmpty() || opensComplement(question, end + 1)) return true
            if (word == "qui" && start == i) return false
            val clause = startsWithPronoun(after) || after[0].startsWith("qu'") || (after[0] in names && after.size > 1 && word == "quand")
            val antecedent = before.last().startsWith("l'") || before.getOrNull(before.size - 2) in DETERMINERS
            // « Le restaurant où travaille Paul »
            if (word == "où" && antecedent) return false
            val nounClause = after[0] in DETERMINERS && after.size > 2 && (word == "quand" || antecedent)
            return !clause && !nounClause && (word == "quoi" || before.none { QuestionWords.LEARNING.matches(it.substringBefore('-')) })
        }

        private fun isInverted(word: String) = word != "rendez-vous" && INVERTED.matches(word)

        /** [words] with the subject before its verb: « as-tu fini » as « tu as fini », « Paul vient-il » as « Paul vient ». Null where that is no French. */
        private fun uninverted(words: List<String>): List<String>? {
            val at = words.indexOfFirst(::isInverted)
            if (at < 0) return words
            val (stem, pronoun) = INVERTED.matchEntire(words[at])!!.destructured
            val spoken = stem.length > 2 && stem.endsWith("-t")
            val written = if (spoken) stem.dropLast(2) else stem
            if (typed && (spoken != (written.last() in "aeé" && pronoun in THIRD) || (pronoun == "je" && !QuestionWords.takesJe(written)))) return null
            if (typed && !QuestionWords.agrees(written, pronoun)) return null
            val verb = if (written == "puis") "peux" else written
            val rest = words.drop(at + 1)
            var from = at
            while (from > 0 && isClitic(words[from - 1])) from--
            val group = words.subList(from, at) + verb
            val before = words.take(from)
            // The « tu » of « tu viens-tu ? », « le train part-tu ? » or « c'est-tu loin ? » in Québec only marks the question.
            val marks = before.any { it in SUBJECTS } || verb.startsWith("c'") || (before.firstOrNull() in DETERMINERS && verb.last() !in "sx")
            if (pronoun == "tu" && marks) return if (typed) null else before + group + rest
            val elided = (pronoun == "je" || pronoun == "ce") && group.first().first() in VOWELS
            // « On sert-vous ? » has its subject already, and « les-ils dorment ? » is no « les enfants dorment-ils ? ».
            if (typed && (pronoun in YOU_AND_I && before.any { it in SUBJECTS } || before.size == 1 && before[0] in DETERMINERS)) return null
            if (typed && hasVerbOrClause(before)) return null
            return when {
                before.isNotEmpty() && pronoun in YOU_AND_I -> before + (if (elided) listOf("j'" + group.first()) + group.drop(1) else listOf(pronoun) + group) + rest
                before.isNotEmpty() -> if (typed && !agrees(before, pronoun)) null else before + group + rest
                elided -> listOf(pronoun.first() + "'" + group.first()) + group.drop(1) + rest
                else -> listOf(pronoun) + group + rest
            }
        }

        /**
         * Whether [before] has the verb of the question already, or opens a clause inside it: a pronoun goes neither
         * after a participle nor into that clause, as in « la lettre est arrivée-t-elle ? » or « ta mère sait où es-tu ? ».
         */
        private fun hasVerbOrClause(before: List<String>) =
            hasAuxiliary(before) || before.any { it in ASKING || it == "que" || it.startsWith("qu'") || it == "si" || it == "dont" }

        /** Whether « être » or « avoir » is among [words]. « Les avions » are no form of « avoir ». */
        private fun hasAuxiliary(words: List<String>) = words.indices.any { i ->
            (QuestionWords.isHaving(words[i]) || words[i].substringAfterLast('\'') in BEING) && words.getOrNull(i - 1) !in DETERMINERS
        }

        /** Whether [pronoun] can repeat [subject], as « elle » does « la gare ». Not « il part-il », nor « la gare est-il ». */
        private fun agrees(subject: List<String>, pronoun: String): Boolean {
            val first = subject[0]
            if (pronoun == "ce" || (first in SUBJECTS && first != "ce")) return first == "cela" && pronoun == "il"
            val plural = first in PLURAL_DETERMINERS || first == "tous" || first == "toutes" || first == "plusieurs" || first == "quelques" || "et" in subject
            if (plural != (pronoun == "ils" || pronoun == "elles")) return false
            val feminine = when (first) {
                "le", "un", "ce", "cet", "quelqu'un", "personne", "chacun", "tout", "tous" -> false
                "la", "une", "ma", "ta", "sa", "cette", "toute", "toutes" -> true
                else -> if ("et" in subject) null else subject.firstNotNullOfOrNull { genderOf(it.removePrefix("l'")) }?.let { gender ->
                    when (gender) {
                        Gender.Feminine, Gender.FemininePlural -> true
                        Gender.Masculine, Gender.MasculinePlural -> false
                        else -> null
                    }
                }
            }
            return feminine == null || feminine == pronoun.startsWith("elle")
        }
    }

    /** The marks end where a word or a « follows. An iPhone passes over the « in `[^\p{L}\p{N}«]`, and a repeated group would go one call deeper there for each mark. */
    private val CLAUSE = Regex("([^,.;:!?—]+)([\\s\\S]*?)(?=[\\p{L}\\p{N}«]|\\z)")
    private val GAP = Regex("…|\\.{3}")
    private val MARKS = Regex("[,.;:!?…—«»\"“”„]")
    private val POLITE = setOf("s'il vous plaît", "s'il vous plait", "s'il te plaît", "s'il te plait", "merci")
    private val TAGS = setOf("n'est-ce pas", "hein", "non", "pas vrai", "d'accord", "ok", "c'est ça")
    private val PIECE = Regex("[^'-]+")
    /** The « -t » of « a-t-il » has no group of its own: an iPhone gives it for « as-tu » too, where the group was tried and given up. */
    private val INVERTED = Regex("(.+)-(je|tu|il|elle|on|nous|vous|ils|elles|ce)")
    private val THIRD = setOf("il", "elle", "on")
    private val YOU_AND_I = setOf("je", "tu", "on", "nous", "vous")
    private val WHAT = listOf("quoi")
    private val WHO = listOf("qui")
    private val WHY = listOf("pourquoi")
    private val HOW_MANY = listOf("combien")
    private val NOUN_LIKE = WHICH + WHICH_ONE + "qui" + "combien"

    /** A determiner that is a pronoun before a verb. */
    private val EITHER = setOf("le", "la", "les", "leur")
    private val PRONOUNS = setOf("me", "te", "se", "lui", "y", "en", "ne")
    private val NO_SUBJECT = setOf("ah", "oh", "sans", "vraiment", "pardon", "pas", "même", "aussi", "toi", "moi")
    private val DAYS = setOf("demain", "aujourd'hui", "hier")
    private val ENDS_IN_S = Regex("(?:pr|m|ass|cqu|cl)[iu]s$")
    private const val VOWELS = "aeiouyéèêâîôû"

    private val LOOSE_EST_CE = Regex("(?<!\\p{L})est[ -]ce[ -](?=qu)", RegexOption.IGNORE_CASE)
    private val LOOSE_IS_IT = Regex("(?<!\\p{L})est ce(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val UNELIDED = Regex("(?<!\\p{L})que (?=(?:il|elle|on|ils|elles|un|une|y|en|as|avez|a|est[ -]ce)(?!\\p{L}))", RegexOption.IGNORE_CASE)
    private val LOOSE_T = Regex("(?<=\\p{L}|^|\\s)([aeé])(?:[ -]t[ '-]|-)(il|elle|on)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val EXTRA_T = Regex("([dt])-t-(il|elle|on)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val UNHYPHENED = Regex("(?<!\\p{L})(\\p{L}+) (je|tu|vous|il|elle|on|nous|ils|elles)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val NO_VERB = ASKING + SUBJECTS + setOf("que", "ou", "avec", "chez", "pour")
}
