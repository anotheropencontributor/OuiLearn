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

package app.ouilearn.core.wordlist

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.ReformSpelling
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PartOfSpeech
import app.ouilearn.core.deck.TypedNoun
import app.ouilearn.core.text.Figures
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.REFLEXIVE
import app.ouilearn.core.text.WordMarker
import app.ouilearn.core.text.dictionaryForms
import app.ouilearn.core.text.foldAccents
import app.ouilearn.core.text.key
import kotlin.math.abs

/** The cards there are for a word on a list. */
sealed interface ListMatch {
    /** One card. With [differs], the list gives it a meaning the card doesn't have. */
    data class One(val entry: Entry, val differs: Boolean) : ListMatch

    /** Several cards are written this way, and nothing on the line says which one is meant. */
    data class Several(val entries: List<Entry>) : ListMatch

    /** None is written this way, but the word looks like a form of these, or one of them without its accents. */
    data class Near(val entries: List<Entry>) : ListMatch

    data object None : ListMatch
}

/** A word or expression of a list, from the [lines] that have it. */
data class ListItem(val lines: List<Int>, val french: ListedFrench, val english: List<String>, val match: ListMatch) {
    /** What the learner's answer about it is kept by, also when another line of the list is corrected. */
    val key: String get() = french.text.lowercase() + "\t" + french.gender?.name.orEmpty() + "\t" + (english.joinToString(";"))

    /** Whether a card made of it should ask for its gender: it may be a noun, and nothing says which one. */
    fun asksGender(english: String): Boolean = french.gender == null && (french.noun || ' ' !in french.text) && TypedNoun.mayBe(french.text, english)

    /**
     * The card of the learner's own that this makes with [english] and [gender]. As with a card made on
     * its form, a noun is kept without its article. Its id is for whoever saves it.
     */
    fun card(english: String, gender: Gender?, level: Level): Entry = Entry(
        id = "",
        type = if (gender != null || ' ' !in TypedNoun.read(french.text).word) EntryType.Word else EntryType.Expression,
        level = level,
        term = if (gender != null) french.word else french.text,
        en = english.split(';').map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        gender = french.kept(gender),
        tags = listOf("custom"),
    )
}

/** Finds the cards for the words of a list, among the decks and the learner's own that [marker] knows. */
class ListMatcher(private val marker: WordMarker) {
    private val checker = AnswerChecker()
    private val exact = HashMap<String, MutableList<MarkWord>>()
    private val loose = HashMap<String, MutableList<MarkWord>>()

    init {
        for (word in marker.deckWords) {
            val forms = dictionaryForms(word.term)
            val other = word.otherForms.flatMap(::dictionaryForms)
            // A card is also found without its « se » or its article, but then the learner is asked.
            val written = if (word.term in forms) listOf(word.term) else forms + word.term
            for (key in (written + other).map(::spelling).distinct()) exact.getOrPut(key) { ArrayList(1) } += word
            for (key in (forms + word.term + other).map(::looseSpelling).distinct()) loose.getOrPut(key) { ArrayList(1) } += word
        }
    }

    /** The cards that [items] needs to compare a list with. */
    fun wanted(list: WordList, englishFirst: Boolean): Set<String> =
        list.lines.flatMapTo(HashSet()) { line -> french(line, englishFirst).let { f -> written(f).ifEmpty { near(f) }.ifEmpty { close(f) }.map { it.id } } }

    /** Whether the English comes first on the lines of [list], going by all of them. */
    fun englishFirst(list: WordList): Boolean {
        list.englishFirst?.let { return it }
        val pairs = list.lines.mapNotNull { line -> line.second?.let { line.first to it } }
        fun count(frenchOf: (Pair<String, String>) -> String, englishOf: (Pair<String, String>) -> String) =
            pairs.count {
                val french = frenchOf(it)
                val english = englishOf(it)
                // « Four » is an oven, but not beside a 4.
                !isEnglishFor(french, figures = english) && (isEnglishFor(english, figures = french) || ENGLISH_START.containsMatchIn(english) || looksFrench(french))
            }
        return count({ it.second }, { it.first }) > count({ it.first }, { it.second })
    }

    private fun looksFrench(text: String): Boolean = ListedFrench.read(text).let { TypedNoun.read(it.text).article || written(it).isNotEmpty() }

    /** Whether [text] is the English for the number in [figures], and not the French too, as « six » and « second » are. */
    private fun isEnglishFor(text: String, figures: String): Boolean {
        val cards = numberCards(figures)
        return cards.any { id -> marker.word(id)?.gloss.orEmpty().split(',', ';').any { it.trim().equals(text.trim(), ignoreCase = true) } } &&
            written(ListedFrench.read(text)).none { it.id in cards }
    }

    /** The words of [list] in its order, each once, with [entries] of those [wanted]. */
    fun items(list: WordList, englishFirst: Boolean, entries: Map<String, Entry>): List<ListItem> {
        val items = LinkedHashMap<String, ListItem>()
        for (line in list.lines) {
            val french = french(line, englishFirst)
            val english = (if (englishFirst && line.second != null) line.first else line.second).orEmpty()
                .split(';').map { it.trim() }.filter { part -> part.any { it.isLetterOrDigit() } }
            val item = ListItem(listOf(line.number), french, english, match(french, english, entries))
            val same = (item.match as? ListMatch.One)?.takeIf { !it.differs }?.entry?.id ?: (spelling(french.text) + "\t" + french.gender + if (item.match is ListMatch.One) "\t" else "")
            val before = items[same]
            items[same] = before?.copy(lines = before.lines + line.number, english = (before.english + english).distinct()) ?: item
        }
        return items.values.toList()
    }

    private fun french(line: ListLine, englishFirst: Boolean) =
        ListedFrench.read(if (englishFirst && line.second != null) line.second else line.first, line.mark)

    private fun match(french: ListedFrench, english: List<String>, entries: Map<String, Entry>): ListMatch {
        val written = written(french).mapNotNull { entries[it.id] }.filter { it.type != EntryType.Sentence }.distinct()
        if (written.isEmpty()) {
            val number = numberCards(french.text)
            // « 4 = four » is « quatre ». "1 = chien" only counts its line.
            val near = near(french).mapNotNull { entries[it.id] }.distinct().filter { it.id !in number || english.isEmpty() || agrees(english, it) }
            if (english.isNotEmpty()) near.firstOrNull { it.id in number }?.let { return ListMatch.One(it, differs = false) }
            // « une actrice = actress » is on the card « acteur / actrice », which only says "actor".
            near.singleOrNull { e -> e.feminine.any { spelling(it) == spelling(french.word) } }?.let { return ListMatch.One(it, differs = false) }
            // « se tromper = to be wrong » is one of the meanings of « tromper ».
            val verb = REFLEXIVE.replace(french.text, "")
            if (verb != french.text && english.isNotEmpty()) {
                near.singleOrNull { it.term.equals(verb, ignoreCase = true) && agrees(english, it) }?.let { return ListMatch.One(it, differs = false) }
            }
            // A slip of one letter, unless the English shows that another word is meant.
            val offered = near.ifEmpty { close(french).mapNotNull { entries[it.id] }.distinct().filter { english.isEmpty() || agrees(english, it) } }
            return if (offered.isEmpty()) ListMatch.None else ListMatch.Near(offered.take(MOST_NEAR))
        }
        val fits = fitting(french, written)
        // « une problème »: the gender on the list is wrong, or it is another word. The learner sees the card's.
        if (fits.isEmpty()) return ListMatch.Near(written)
        val left = narrowed(fits, french, english)
        return left.singleOrNull()?.let { one(it, english) } ?: ListMatch.Several(left)
    }

    private fun one(entry: Entry, english: List<String>) = ListMatch.One(entry, differs = english.isNotEmpty() && !agrees(english, entry))

    /** Those of [entries] the line can only mean, by its English, its capitals, and its punctuation, and the learner's own card first. */
    private fun narrowed(entries: List<Entry>, french: ListedFrench, english: List<String>): List<Entry> {
        var left = entries
        fun keep(test: (Entry) -> Boolean) {
            if (left.size > 1) left = left.filter(test).ifEmpty { left }
        }
        if (english.isNotEmpty()) keep { agrees(english, it) }
        keep { it.term == french.text || it.term == french.word }
        keep { "custom" in it.tags }
        return left
    }

    private fun agrees(english: List<String>, entry: Entry): Boolean =
        (english + english.flatMap { it.split(',', '/') }).any {
            it.isNotBlank() && (entry.id in numberCards(it) || checker.checkEnglish(it, entry).verdict !in setOf(Verdict.Wrong, Verdict.Close))
        }

    /** The IDs of the cards of a number in figures: « quatre » for 4, on either side of a line. */
    private fun numberCards(text: String): List<String> = Figures.typed(text)?.cards.orEmpty()

    /** Those of [entries] that go with the article or the gender on the line. « beau (m.) » is no noun, and stays. */
    private fun fitting(french: ListedFrench, entries: List<Entry>): List<Entry> {
        if (!french.noun) return entries
        val nouns = entries.filter { it.pos == null || it.pos in NOUNS }.ifEmpty { return entries }
        return nouns.filter {
            when (it.gender) {
                null, Gender.Both -> true
                Gender.Masculine, Gender.MasculinePlural -> french.gender != Gender.Feminine
                Gender.Feminine, Gender.FemininePlural -> french.gender != Gender.Masculine
            }
        }
    }

    /** The cards written as [french] is, with or without its article, its feminine, and what stands in brackets. */
    private fun written(french: ListedFrench): List<MarkWord> {
        for (text in listOf(french.text, french.word)) {
            val found = exact[spelling(text)].orEmpty()
            if (found.isNotEmpty()) return found
            if (' ' !in text) ReformSpelling.spellings(text.lowercase()).firstNotNullOfOrNull { exact[spelling(it)] }?.let { return it }
        }
        val short = BRACKET.replace(french.word, "").trim()
        if (short != french.word && short.isNotEmpty()) exact[spelling(short)]?.let { return it }
        // « beau, belle » and « acteur/actrice »: the other forms must be forms of the first one's card.
        val forms = short.split('/', ',').map { it.trim() }.filter { it.isNotEmpty() }
        if (forms.size > 1) {
            val rest = forms.drop(1).map { TypedNoun.read(it).word }.filterNot { it.startsWith('-') }
            return exact[spelling(forms[0])].orEmpty().filter { word -> rest.all { form -> isForm(form, forms[0], word) } }
        }
        return emptyList()
    }

    /** Whether [form] is a form of [term], the one on the card of [word]: « présidente de la République » goes word by word. */
    private fun isForm(form: String, term: String, word: MarkWord): Boolean {
        fun ids(text: String) = marker.lookup(text, suggestions = false).entries.mapTo(HashSet()) { it.id }
        if (word.id in ids(form)) return true
        val words = form.split(' ')
        val own = term.split(' ')
        return words.size > 1 && words.size == own.size && words.zip(own).all { (a, b) -> a == b || ids(a).any(ids(b)::contains) }
    }

    /** The cards [french] may be a form of, or be meant for. */
    private fun near(french: ListedFrench): List<MarkWord> {
        val found = LinkedHashMap<String, MarkWord>()
        loose[looseSpelling(french.word)].orEmpty().forEach { found[it.id] = it }
        loose[looseSpelling(french.text)].orEmpty().forEach { found[it.id] = it }
        loose[looseSpelling(REFLEXIVE.replace(french.text, ""))].orEmpty().forEach { found[it.id] = it }
        // « se souvenir de » and « demander qqch à qqn » are on the card of the verb.
        var verb = french.text
        while (true) verb = AFTER_VERB.find(verb)?.let { verb.take(it.range.first) } ?: break
        if (found.isEmpty() && verb != french.text) {
            for (text in listOf(verb, REFLEXIVE.replace(verb, ""))) loose[looseSpelling(text)].orEmpty().forEach { found[it.id] = it }
        }
        if (french.word.none { it == ' ' || it == '\'' || it == '’' }) {
            marker.lookup(french.word, suggestions = false).entries.forEach { if (it.id !in found) found[it.id] = it }
        }
        numberCards(french.text).mapNotNull(marker::word).forEach { found[it.id] = it }
        // « avoir chaud / avoir froid » on one line has a card for each, and was one card in an earlier export.
        if (found.isEmpty()) {
            val sides = french.text.split('/').map { exact[spelling(it.trim())].orEmpty() }
            if (sides.size > 1 && sides.all { it.isNotEmpty() }) sides.flatten().forEach { found[it.id] = it }
        }
        return found.values.toList()
    }

    /** The cards written as [french] is but for one letter: « jusqu'a se que », « gramaire ». Too many short words are a letter apart. */
    private fun close(french: ListedFrench): List<MarkWord> {
        val typed = looseSpelling(french.word)
        if (typed.length < SHORTEST_CLOSE) return emptyList()
        return loose.entries.filter { (key, _) -> key.startsWith(typed[0]) && aLetterApart(key, typed) }.flatMap { it.value }.distinctBy { it.id }
    }

    private fun spelling(text: String): String =
        (key(text, keepElided = true) ?: text.trim().lowercase()).replace("œ", "oe").replace("æ", "ae")

    /** [spelling] without accents, hyphens, and the plural of each word. */
    private fun looseSpelling(text: String): String =
        foldAccents(spelling(text)).replace('-', ' ').split(' ').joinToString(" ") { if (it.length > 3) it.trimEnd('s', 'x') else it }

    private companion object {
        const val MOST_NEAR = 4
        const val SHORTEST_CLOSE = 6

        /** Whether one letter added, left out, or changed, or two that changed places, make [a] of [b]. */
        fun aLetterApart(a: String, b: String): Boolean {
            if (abs(a.length - b.length) > 1) return false
            val start = a.commonPrefixWith(b).length
            val end = a.drop(start).commonSuffixWith(b.drop(start)).length
            val restA = a.substring(start, a.length - end)
            val restB = b.substring(start, b.length - end)
            return maxOf(restA.length, restB.length) == 1 || (restA.length == 2 && restB == restA.reversed())
        }

        val NOUNS = setOf(PartOfSpeech.Noun.french, PartOfSpeech.Abbreviation.french)
        val ENGLISH_START = Regex("^(?:to|the|an?) ", RegexOption.IGNORE_CASE)
        val AFTER_VERB = Regex(""" (?:de|d['’]|à|qqch|qqn|qch|qn|quelque chose|quelqu['’]un)\.?$""", RegexOption.IGNORE_CASE)
        val BRACKET = Regex("""\([^()]*\)""")
    }
}
