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

package app.ouilearn.ui.browse

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.AlsoListedAs
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.Figures
import app.ouilearn.core.text.LookupMatches
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.NearSpelling
import app.ouilearn.core.text.WordMarker
import app.ouilearn.data.AccentedSearchTexts
import app.ouilearn.data.CardPhrases
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.EnglishAnswers
import app.ouilearn.data.ExplicitMeanings
import app.ouilearn.data.SearchTexts
import app.ouilearn.data.db.EntryRow
import app.ouilearn.ui.components.FamilyChoice
import kotlin.concurrent.Volatile
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * What a change of rows costs once (sort keys, the unlisted words, the hand-written terms), so a
 * keystroke in a list of 20,000 words doesn't redo it.
 */
internal class RowsIndex(val rows: List<EntryRow>) {
    val byId: Map<String, EntryRow> = rows.associateByTo(HashMap(rows.size * 2)) { it.id }
    val sortKeys: Map<String, String> = rows.associateTo(HashMap(rows.size * 2)) { it.id to BrowseSearch.sortKey(it.term) }

    @Volatile
    private var phrases: CardPhrases? = null

    /** The phrases of [rows], asked for once and not at every letter. */
    suspend fun phrases(texts: SearchTexts): CardPhrases = phrases ?: texts.phrases(rows).also { phrases = it }

    val unlistedIds: Set<String> = rows.filterTo(ArrayList()) { it.unlisted }.mapTo(HashSet()) { it.id }

    /**
     * Terms of the hand-written and own cards. A grammar word with one of these spellings is the same
     * word as the card (« puisque », « afin de »), so it isn't listed twice. A frequency or topic card
     * that shares a spelling is another word (« car », a coach, is not « car », because), and the
     * grammar word stays. So does « en », since « en + participe présent » teaches the pattern and not the word.
     */
    val deckTerms: Set<String> = rows.filter { !it.id.startsWith(FREQUENCY_PREFIX) && !it.id.startsWith(TOPIC_PREFIX) }
        .filterNot { it.type == EntryType.Construction.name && ' ' !in it.term.substringBefore(" +") }
        .mapTo(HashSet()) { sameWord(it.term.substringBefore(" +").substringBefore(" (")) }

    /** The expressions, whose card stands for a lesson's sentence that says no more: « santé ! ». */
    val expressions: Set<String> = rows.filter { !it.isWord && it.type != EntryType.Sentence.name }.mapTo(HashSet()) { sameWord(it.term) }

    /** [term] as the grammar words and the cards both write it: « ne… guère » is « ne... guère ». */
    fun sameWord(term: String): String =
        term.lowercase().replace('’', '\'').replace("…", "...").trimEnd(' ', '.', '?', '!')
}

/** What the lists add to the rows: [terms] with their feminine, as on their cards, the [explicit] meanings while they are shown, and the [families]. */
internal class ListExtras(val terms: Map<String, String>, val explicit: Map<String, ExplicitMeanings>, val families: Map<String, Set<PhraseFamily>>, val region: Region)

/** Whether **Strict accents in search** is on, and every word's search text with its accents once read. */
internal class ListAccents(val strict: Boolean, val texts: AccentedSearchTexts?)

/** What a list is made from. */
internal class SearchInputs(
    val index: RowsIndex,
    val filter: BrowseFilter,
    val extras: ListExtras,
    val marker: WordMarker,
    val verbForms: List<BrowseItem.VerbForm>,
    val accents: ListAccents,
    val answers: EnglishAnswers?,
)

/** The rows of [input] that its filter lists, in order. */
internal suspend fun searchWords(input: SearchInputs, texts: SearchTexts): BrowseResults {
    val search = WordSearch(input)
    return search.results(if (search.isEmpty) null else input.index.phrases(texts))
}

/** One search of the words. It is made for one list and used once. */
private class WordSearch(private val input: SearchInputs) {
    private val idx = input.index
    private val rows = idx.rows
    private val f = input.filter
    private val terms = input.extras.terms
    private val explicit = input.extras.explicit
    private val marker = input.marker
    private val accented = input.accents.texts
    private val strict = input.accents.strict
    // A number in figures finds its cards and what has the same figures, not every text with a 4 in it.
    private val figures = Figures.typed(f.query)
    private val ownNumber = figures?.cards.orEmpty().filter { it in idx.byId }
    private val numbers = when {
        figures == null -> emptyList()
        ownNumber.isEmpty() -> figures.parts
        else -> ownNumber + figures.otherWay
    }
    // "Copter" is an answer that « hélico » takes, not « c'opter ».
    private val query = if (figures == null && input.answers?.of(f.query).isNullOrEmpty()) asMeant(f.query, marker, rows) else f.query
    private val search = BrowseSearch(query, strictAccents = strict)
    val isEmpty: Boolean get() = search.isEmpty
    private val lookup = if (!search.isEmpty && figures == null) marker.lookup(query, strictAccents = strict) else LookupMatches()

    // « Poser un lapin » is « poser un lapin (à qqn) », and goes before « poser » and « lapin ».
    private val byLetters = !search.isEmpty && (!lookup.singleWord || lookup.whole.isEmpty() && lookup.grammar.isEmpty())
    private val hasAccents = BrowseSearch.normalize(query, strictAccents = true) != BrowseSearch.normalize(query, strictAccents = false)
    // "Blow dryer" is an answer that « sèche-cheveux » takes, though its page says "hairdryer".
    private val answered = if (search.isEmpty || figures != null || hasAccents && lookup.singleWord) emptySet() else {
        // "To pa" is the start of "to pay", and no search for « papa », which takes "pa". "To no avail" is a whole answer.
        val asVerb = query.trim().let { it.startsWith("to ", ignoreCase = true) && ' ' !in it.substring(3).trim() }
        val withTo = if (asVerb) input.answers?.withTo(query).orEmpty() else emptySet()
        input.answers?.of(query).orEmpty().let { ids -> if (asVerb) ids.filterTo(HashSet()) { it in withTo || "to " in idx.byId[it]?.gloss.orEmpty() } else ids }
    }
    // "Flashcards" is of "flashcard". The cards with the word itself in their meanings go first, as "teachers" has « professeur » before « maître ».
    private val answeredByPlural = if (search.isEmpty || figures != null || hasAccents || answered.isNotEmpty()) emptySet() else input.answers?.ofPlural(query).orEmpty()
    private val formRank = HashMap<String, Pair<Int, String?>>(lookup.entries.size).also { ranks ->
        lookup.entries.forEachIndexed { i, w -> ranks[w.id] = i to w.surface }
    }
    // The cards of the grammar words typed, which take the place those have.
    private val small = lookup.grammar.mapNotNullTo(HashSet()) { it.card }

    // A form match counts only when the query is a whole form of the word (« chiait »), not the
    // first letters of one: « put » must not list « putain », nor « mer » « merdique ». A form that
    // is also a form of an ordinary word (« fous », crazy) is a search for that word, not for « foutre ».
    private val ordinaryForm = lookup.entries.any { it.id !in lookup.partial && it.id !in idx.unlistedIds }
    // Accents are left out of a search, but « monte », goes up, is no search for the crude « monté », nor
    // « troublé » for a crude word that means "trouble". The ordinary words of a phrase don't count: « faire ses
    // delices de » is a search for the expression.
    private val ordinaryAsTyped by lazy(LazyThreadSafetyMode.NONE) {
        val asTyped = marker.lookup(query, suggestions = false, strictAccents = true)
        asTyped.singleWord && asTyped.entries.any { it.id !in idx.unlistedIds }
    }

    private val order = f.shownSort
    // "Hair" is English as it stands, and « haïr » only without its accent, so it goes after what means "hair".
    private val english = if (hasAccents || search.isEmpty || figures != null) null else BrowseSearch(query, strictAccents = true)

    /**
     * How well the query is the first meaning of a card, as [BrowseSearch.meaningMatch] says it: 0, 1 for "have" and "to have",
     * or 2 when it is none. What it is in French without its accents goes after such a card.
     */
    private var asEnglish = 2

    /**
     * A row that is shown, with what its place in the list depends on, worked out once: for Best
     * match, its [place] (see [bestMatchPlace]) and then [tieBreak], lower first.
     */
    private class Hit(val row: EntryRow, val sortKey: String, val place: Int, val tieBreak: Int)

    /** The rows found, with how many there are in each part and family. */
    private class Found(val hits: MutableList<Hit>, val words: Int, val expressions: Int, val families: Map<FamilyChoice, Int>)

    suspend fun results(phrases: CardPhrases?): BrowseResults {
        val found = find(phrases)
        val hits = found.hits
        currentCoroutineContext().ensureActive()
        if (asEnglish < 2) putAfterEnglish(hits)
        if (order == BrowseSort.BestMatch && !search.hasArticle && hits.all { it.place != PLACE_WORD || isRare(it) } && hits.any(::isEverydayEnglish)) putRareAfterEveryday(hits)
        if (order == BrowseSort.BestMatch && lookup.singleWord && hits.any(::isPlaceMeant)) putAfterPlaces(hits)
        // Best match goes by place (see bestMatchPlace). Rows that match equally stay in the database's
        // order, by level and then frequency. The other orders are applied to the whole list below.
        if (order == BrowseSort.BestMatch) hits.sortWith(compareBy({ it.place }, { it.tieBreak }, ::isOfTheOtherRegion))
        currentCoroutineContext().ensureActive()

        val grammarWords = grammarWords(listed = hits.mapTo(HashSet(hits.size)) { it.row.id })
        // Linking words and Constructions also list the grammar words of that kind (« et », « ne… que »), which have no family.
        val grammarItems = grammarWords
            .filter { f.family == null }
            .filter { f.part != ListPart.Expressions || f.kind != null && AlsoListedAs.typeOf(it.term) == f.kind }
            .map { BrowseItem.Grammar(it) }
        val verbForms = if (f.includeVerbForms) verbForms() else emptyList()
        currentCoroutineContext().ensureActive()
        val items = inOrder(hits, grammarItems, if (f.part == ListPart.Expressions) emptyList() else verbForms)
        val counts = PartCounts(found.words + grammarWords.size + verbForms.size, found.expressions)
        return BrowseResults(items, counts, f, strict, found.families, figures?.written.takeIf { ownNumber.isEmpty() }, if (items.isEmpty() && counts.of(ListPart.All) == 0) near() else emptyList())
    }

    /**
     * The words a slip or two away from what was typed, by their French or their first meaning, the nearest first. None where
     * a filter may be what left the word out, and no word that is kept out of the lists.
     */
    private suspend fun near(): List<BrowseItem> {
        val spelling = NearSpelling(f.query)
        if (!spelling.isLongEnough || figures != null || f.leavesOut) return emptyList()
        val context = currentCoroutineContext()
        val found = ArrayList<Pair<BrowseItem, Int>>()
        // Only a word that is near is made into an item, as all of them are looked at after each letter.
        fun take(names: List<String>, gloss: String, item: () -> BrowseItem) {
            val meanings = gloss.split(',', ';').map { it.substringBefore('(').trim().removePrefix("to ") }
            val closest = (names + meanings).mapNotNull { word -> spelling.slips(word)?.let { it * 2 + if (spelling.startsAlike(word)) 0 else 1 } }.minOrNull() ?: return
            found += item() to closest
        }
        rows.forEachIndexed { i, row ->
            if (i % 1024 == 0) context.ensureActive()
            if (row.unlisted || row.type == EntryType.Sentence.name || !matchesFilters(row)) return@forEachIndexed
            val shown = terms[row.id] ?: row.term
            val names = if (shown.any { it in "/()" }) shown.split(SHOWN_PARTS) + row.term else listOf(shown, row.term)
            take(names, row.gloss) { BrowseItem.Entry(BrowseRow(row.copy(term = shown)), idx.sortKeys[row.id].orEmpty()) }
        }
        marker.allGrammarWords().filter { it.card == null && idx.sameWord(it.term) !in idx.deckTerms }.forEach { take(listOf(it.term), firstSense(it)) { BrowseItem.Grammar(it) } }
        val nearest = found.minOfOrNull { it.second / 2 }
        return found.filter { it.second / 2 == nearest }.sortedWith(compareBy({ it.second }, { it.first.levelOrdinal })).map { it.first }.distinctBy { it.displayTerm }.take(MOST_NEAR)
    }

    private suspend fun find(phrases: CardPhrases?): Found {
        val context = currentCoroutineContext()
        val named = phrases?.named(search, strict, byLetters).orEmpty()
        val found = ArrayList<Hit>()
        var words = 0
        var expressions = 0
        val families = HashMap<FamilyChoice, Int>()
        val choices = FamilyChoice.among(f.families)
        rows.forEachIndexed { i, row ->
            if (i % 1024 == 0) context.ensureActive()
            val text = textOf(row)
            val textMatch = if (figures == null) search.matches(text) else figures.isIn(text)
            val form = formRank[row.id]?.first
            val byName = named[row.id]
            val said = search.said?.takeIf { it.card == row.id }
            val number = numbers.indexOf(row.id)
            if ((textMatch || form != null || byName != null || said != null || number >= 0 || row.id in answered || row.id in answeredByPlural) && matchesFilters(row) && listed(row)) {
                if (row.isWord) words++ else expressions++
                if (!inPart(row)) return@forEachIndexed
                if (choices.isNotEmpty()) {
                    choices.forEach { if (inFamily(row, it)) families[it] = (families[it] ?: 0) + 1 }
                    if (f.family != null && !inFamily(row, f.family)) return@forEachIndexed
                }
                val term = terms[row.id]
                val shown = if (term != null) row.copy(term = term) else row
                val key = if (term != null) BrowseSearch.sortKey(term) else idx.sortKeys[row.id] ?: BrowseSearch.sortKey(row.term)
                found += if (order == BrowseSort.BestMatch) bestMatch(row, shown, key, text, textMatch, form, byName, said = said != null, number) else Hit(shown, key, 0, 0)
            }
        }
        return Found(found, words, expressions, families)
    }

    /**
     * Where [row], listed as [shown], goes in Best match: by its [text] where that has the query ([textMatch]), by the place
     * of its [form] among those typed, [byName] as a phrase named in full, as a sentence [said], or as a [number].
     */
    private fun bestMatch(row: EntryRow, shown: EntryRow, key: String, text: String, textMatch: Boolean, form: Int?, byName: Int?, said: Boolean, number: Int): Hit {
        val byText = when {
            !textMatch -> Int.MAX_VALUE
            onlyByFamily(row, text) -> PLACE_FAMILY
            else -> bestMatchPlace(text, search, row.gloss)
        }.let {
            when (row.id) {
                in answered -> minOf(it, PLACE_ANSWER)
                in answeredByPlural -> minOf(it, PLACE_LATER_FORM)
                else -> it
            }
        }
        val byForm = when {
            form == null -> Int.MAX_VALUE
            row.id in small -> if (lookup.singleWord) PLACE_GRAMMAR_WORD else PLACE_GRAMMAR_IN_PHRASE
            row.id in lookup.partial -> PLACE_FORM_START
            lookup.singleWord -> PLACE_FORM
            else -> PLACE_WORD_IN_PHRASE
        }
        return when {
            number >= 0 -> Hit(shown, key, PLACE_NUMBER, number)
            // Before a card that has only a word of it.
            said -> Hit(shown, key, PLACE_FIRST_MEANING, 0)
            // After a card written as typed.
            byName != null && byName < minOf(byText, byForm) -> Hit(shown, key, byName, if (byName == PLACE_WORD) OTHER_LETTERS else 1)
            // « Se lever » is on the card of « lever », which goes before « se lever du pied gauche ».
            row.isWord && row.gender == null && byText != PLACE_WORD && search.isReflexiveOf(row.term) -> Hit(shown, key, PLACE_WORD, OTHER_LETTERS + 1)
            // The page has all of what was typed, and the others only a word of it. « À b » is « à bientôt » before « au revoir ».
            byText in PLACE_WORD_START..<PLACE_FAMILY && byForm >= PLACE_WORD_IN_PHRASE && search.isPhraseIn(text) ->
                Hit(shown, key, PLACE_WORD_IN_PHRASE, if (byText == PLACE_WORD_START) -2 else -1)
            // « Menotte » is « menottes » before « menotter »: the card has the plural as its title.
            form != null && row.id !in lookup.partial && search.isSingularOf(row.term, strictAccents = hasAccents) ->
                Hit(shown, key, PLACE_WORD, if (search.isSingularOf(row.term, strictAccents = true)) 1 else OTHER_ACCENTS)
            // The words the query is a form of go by how common that reading is.
            form != null && byForm < byText -> Hit(shown, key, byForm, form)
            // « pâté » before « pâte » for someone who typed the accent, and a word before
            // a lesson's sentence that says the same (« Je vous en prie. »).
            byText == PLACE_WORD -> {
                val sentence = if (row.type == EntryType.Sentence.name) 1 else 0
                when {
                    search.isExactly(row.term) -> Hit(shown, key, byText, sentence)
                    // « Ferme » after « fermer » for « fermé », a form with the accent that was typed.
                    hasAccents -> Hit(shown, key, PLACE_FORM, Int.MAX_VALUE)
                    // « Café » is "café" too.
                    english?.meaningMatch(row.gloss) == 0 || search.meaningMatch(row.gloss) != 0 && search.isAMeaning(text) -> Hit(shown, key, byText, 2 + sentence)
                    else -> Hit(shown, key, byText, OTHER_ACCENTS + sentence)
                }
            }
            byText == PLACE_FIRST_MEANING || byText == PLACE_FIRST_MEANING_LEAD -> {
                val match = english?.meaningMatch(row.gloss) ?: 2
                // « A part » is « à part » before it is "a part".
                if (match == 0 || ' ' !in query.trim()) asEnglish = minOf(asEnglish, match)
                Hit(shown, key, byText, 0)
            }
            byText == PLACE_OTHER_FORM -> Hit(shown, key, byText, search.formMatch(row.gloss))
            // « La côte » is « côte » before « côté ».
            byText == PLACE_OTHER_MEANING && search.isExactly(row.term) -> Hit(shown, key, byText, -1)
            else -> Hit(shown, key, byText, 0)
        }
    }

    /** "Hair" is English: « haïr » and the other words it is only without their accents go after those that mean it. */
    private fun putAfterEnglish(found: MutableList<Hit>) {
        val asTyped = marker.lookup(query, suggestions = false, strictAccents = true).entries.mapTo(HashSet()) { it.id }
        for ((i, hit) in found.withIndex()) {
            if (hit.place == PLACE_WORD && hit.tieBreak in OTHER_ACCENTS until OTHER_LETTERS ||
                hit.place == PLACE_FORM && hit.row.id !in asTyped && (english?.meaningMatch(hit.row.gloss) ?: 2) > asEnglish && !search.isAMeaning(textOf(hit.row))
            ) {
                found[i] = Hit(hit.row, hit.sortKey, PLACE_FIRST_MEANING_LEAD, 1 + hit.place)
            }
        }
    }

    private fun isRare(hit: Hit) = hit.row.level in RARE && !hit.row.custom

    private fun isEverydayEnglish(hit: Hit) = hit.place == PLACE_FIRST_MEANING && hit.row.level in EVERYDAY && english?.meaningMatch(hit.row.gloss) == 0

    /** "House" is « maison » before the music, "book" « livre » before a model's « book », and "river" « rivière » before « river », to rivet. */
    private fun putRareAfterEveryday(found: MutableList<Hit>) {
        val hasOne = found.any { it.place == PLACE_WORD }
        for ((i, hit) in found.withIndex()) {
            if (hit.place == PLACE_WORD) found[i] = Hit(hit.row, hit.sortKey, PLACE_FIRST_MEANING, 1 + hit.tieBreak)
            // « Brider » has the form « bride » too, and stays behind it.
            else if (hasOne && hit.place == PLACE_FORM && isRare(hit)) found[i] = Hit(hit.row, hit.sortKey, PLACE_FIRST_MEANING, 3 + OTHER_LETTERS)
        }
    }

    // "China" is the country before « il china », and "USA" before « il usa ».
    private fun isPlaceMeant(hit: Hit) = Articles.isName(hit.row.term) && hit.place in PLACE_FIRST_MEANING..PLACE_ANSWER &&
        (hit.row.id in answered || search.isWhole(textOf(hit.row)))

    private fun putAfterPlaces(found: MutableList<Hit>) {
        for ((i, hit) in found.withIndex()) {
            if (hit.place == PLACE_FORM && !search.isAMeaning(textOf(hit.row))) found[i] = Hit(hit.row, hit.sortKey, PLACE_ANSWER, 1)
        }
    }

    // "Breakfast" is « déjeuner » before « petit-déjeuner » for someone who learns the French of Québec.
    private fun isOfTheOtherRegion(hit: Hit) = hit.row.region != Region.All.name && hit.row.region != input.extras.region.name

    // A card saved since the accented texts were read has its term and first meaning until they are
    // read again. So has a card of the learner's edited since: its old text no longer matches the
    // stored one. Only those are edited in the app, and a deck update reads every text again. With
    // nothing typed the text isn't searched, and the accented texts may not be read yet.
    private fun ownText(row: EntryRow): String {
        if (!strict || search.isEmpty) return row.searchText
        return accented?.of(row.id, row.searchText) ?: BrowseSearch.normalize("${row.term} | ${row.gloss}", strictAccents = true)
    }

    private fun textOf(row: EntryRow): String = ownText(row) + explicit[row.id]?.text(strict).orEmpty()

    // A Le or la ending rule made into a card (« -ence ») isn't a word: it shows only under My cards.
    private fun matchesFilters(row: EntryRow): Boolean =
        (!f.customOnly || row.custom) &&
            (f.customOnly || !DeckRepository.isEndingRule(row.custom, row.term)) &&
            (f.statuses.isEmpty() || row.status() in f.statuses) &&
            (f.levels.isEmpty() || f.levels.any { it.name == row.level }) &&
            (f.regions.isEmpty() || f.regions.any { it.name == row.region })

    // A learner's own expressions have no family.
    private fun inFamily(row: EntryRow, choice: FamilyChoice): Boolean = input.extras.families[row.id].let { families ->
        if (choice.family == null) row.custom && families == null else families != null && choice.family in families
    }

    // « à pied » is one of the "body idioms", and goes after every card that says "body" itself.
    private fun onlyByFamily(row: EntryRow, text: String): Boolean {
        val tags = input.extras.families[row.id]?.filter { it.searched }?.map { it.tag }
        return !tags.isNullOrEmpty() && !search.matches(text.split(" | ").filter { it !in tags }.joinToString(" | "))
    }

    private fun inPart(row: EntryRow): Boolean = when (f.part) {
        ListPart.All -> true
        ListPart.Words -> row.isWord
        ListPart.Expressions -> if (f.kind == null) !row.isWord else row.kind == f.kind || alsoListedAs(row) == f.kind
    }

    // Profanity and the like are listed only for someone searching for that word, or once started:
    // a child typing « p » shouldn't see them among the results.
    private fun started(row: EntryRow) = row.newCards < row.totalCards || row.flagRank > 0

    // An ordinary word that is left out for its other meaning (« baiser ») is found like any word once that is shown.
    private fun leftOut(row: EntryRow) = row.unlisted && !started(row) && (search.isEmpty || row.id !in explicit)

    private fun onlyWithoutAccents(row: EntryRow) = !search.isExactly(row.term) &&
        (hasAccents || search.isWhole(BrowseSearch.normalize(row.term, strictAccents = false))) && ordinaryAsTyped

    private fun listed(row: EntryRow) = when {
        // A lesson's or mistake's sentence isn't a word: it is found by searching for it, once started.
        row.type == EntryType.Sentence.name -> !search.isEmpty &&
            (started(row) || idx.sameWord(row.term) !in idx.expressions && textOf(row).let { search.isWhole(it) || search.isSaying(it) })
        else -> !leftOut(row) || (search.isWhole(textOf(row)) && !onlyWithoutAccents(row)) ||
            (row.id in formRank && row.id !in lookup.partial && !ordinaryForm)
    }

    private fun entry(hit: Hit): BrowseItem.Entry {
        val said = search.said?.takeIf { it.card == hit.row.id }?.french
        val surface = said ?: formRank[hit.row.id]?.second
        // « coloria » only starts with "color", which « colorier » has among its meanings.
        val showForm = surface != null && !shows(hit.row.term, surface) && !(hit.row.id in lookup.partial && search.matches(ownText(hit.row)))
        val meaning = explicit[hit.row.id]?.takeIf { !search.isEmpty && surface == null && !search.matches(ownText(hit.row)) }?.matching(search)
        return BrowseItem.Entry(BrowseRow(hit.row, if (showForm) surface else null, meaning, said), hit.sortKey)
    }

    /** The grammar words that go with the rows [listed]. */
    private fun grammarWords(listed: Set<String>): List<MarkWord> =
        when {
            f.hidesGrammarWords -> emptyList()
            figures != null -> emptyList()
            // « on » is a grammar word, and "on" the meaning of another, « sur ».
            !search.isEmpty -> (lookup.grammar + (if (byLetters) marker.grammarWordsLike(search) else emptyList()) + marker.allGrammarWords().filter { g -> search.matchesText("${g.term} ${g.gloss} ${g.note.orEmpty()}") })
                .distinctBy { it.id }
            else -> marker.allGrammarWords()
        }.filter { g ->
            (f.levels.isEmpty() || g.level in f.levels) &&
                // The card of « où » has only "where", so a search for "when" finds the word itself, whose page leads to the card.
                if (g.card != null) !search.isEmpty && g.card !in listed else idx.sameWord(g.term) !in idx.deckTerms
        }

    private suspend fun verbForms(): List<BrowseItem.VerbForm> {
        val context = currentCoroutineContext()
        val out = ArrayList<BrowseItem.VerbForm>()
        input.verbForms.forEachIndexed { i, vf ->
            if (i % 1024 == 0) context.ensureActive()
            // The forms are made once; the card behind each one is read as it is now.
            val row = idx.byId[vf.row.id] ?: return@forEachIndexed
            if (matchesFilters(row) &&
                (!leftOut(row) || (!ordinaryForm && search.isWhole(if (strict) BrowseSearch.normalize(vf.form, strictAccents = true) else vf.normalizedForm))) &&
                search.matches(if (strict) vf.accentedSearchText else vf.searchText)
            ) {
                out += if (row === vf.row) vf else vf.copy(row = row)
            }
        }
        // Closest first, as for the words: the typed form, then the forms of a verb typed whole, then
        // forms that start with what is typed, each group A to Z.
        return if (order == BrowseSort.BestMatch) out.sortedWith(compareBy({ search.rank(if (strict) it.accentedSearchText else it.searchText) }, { it.sortKey })) else out
    }

    private fun inOrder(found: List<Hit>, grammarItems: List<BrowseItem.Grammar>, verbFormItems: List<BrowseItem.VerbForm>): List<BrowseItem> {
        val entryItems = found.map(::entry)
        val all = entryItems + grammarItems + verbFormItems
        return when (order) {
            BrowseSort.BestMatch -> withGrammar(found, entryItems, grammarItems) + verbFormItems
            // The database's order within each level, after the grammar words, which are the commonest of all.
            BrowseSort.Common -> (grammarItems + entryItems + verbFormItems).sortedBy { it.levelOrdinal }
            BrowseSort.Alphabetical -> all.sortedWith(compareBy({ it.sortKey }, { it.displayTerm.lowercase() }))
            BrowseSort.Level -> all.sortedWith(compareBy({ it.levelOrdinal }, { it.sortKey }, { it.displayTerm.lowercase() }))
            BrowseSort.Status -> all.sortedWith(
                compareBy({ it.statusOrdinal }, { it.levelOrdinal }, { it.sortKey }, { it.displayTerm.lowercase() }),
            )
        }
    }

    /** Best match with the grammar words among the cards, each by its own place. */
    private fun withGrammar(found: List<Hit>, entryItems: List<BrowseItem.Entry>, grammarItems: List<BrowseItem.Grammar>): List<BrowseItem> {
        val typed = lookup.grammar.mapTo(HashSet()) { it.id }
        fun placed(word: MarkWord): Pair<Int, Int> {
            // A single word that is a grammar word or a form of one comes before every card.
            if (lookup.singleWord && word.id in typed) return PLACE_GRAMMAR_WORD to 0
            val text = listOf(word.term, word.gloss).joinToString(" | ") { BrowseSearch.normalize(it, strict) }
            val place = bestMatchPlace(text, search, firstSense(word))
            return when {
                place == PLACE_WORD -> place to if (search.isExactly(word.term)) 0 else 2
                // "On" in "come on" is « on » too: after the cards that hold the phrase.
                word.id in typed -> minOf(place, PLACE_GRAMMAR_IN_PHRASE) to 0
                else -> place to 0
            }
        }
        // « mais », "but", before « sauf », "except, but", and « parce que », "because", before « car », "because, for".
        val grammarRows = grammarItems
            .sortedWith(compareBy({ search.meaningMatch(firstSense(it.word).substringBefore(',')) }, { firstSense(it.word).count { c -> c == ',' } }))
            .map { it to placed(it.word) }
            .sortedWith(compareBy({ it.second.first }, { it.second.second }))
        val merged = ArrayList<BrowseItem>(grammarRows.size + entryItems.size)
        var next = 0
        // Among equal matches the cards go by level. A grammar word goes after those of its own level, so
        // "well" is « bien » before « bah », and before the rest, so "so" is « donc » before « tellement ».
        fun comesBefore(word: BrowseItem.Grammar, place: Pair<Int, Int>, i: Int): Boolean {
            val hit = found[i]
            return when {
                place.first != hit.place -> place.first < hit.place
                place.second != hit.tieBreak -> place.second < hit.tieBreak
                else -> word.levelOrdinal < entryItems[i].levelOrdinal || isOfTheOtherRegion(hit)
            }
        }
        for (i in entryItems.indices) {
            while (next < grammarRows.size && comesBefore(grammarRows[next].first, grammarRows[next].second, i)) merged += grammarRows[next++].first
            merged += entryItems[i]
        }
        while (next < grammarRows.size) merged += grammarRows[next++].first
        return merged
    }
}

/**
 * The cards [search] names in full, each with its place in Best match. With [byLetters], one typed
 * without its apostrophe or its hyphens is found too: « aujourdhui », « petitdejeuner ».
 */
private fun CardPhrases.named(search: BrowseSearch, strict: Boolean, byLetters: Boolean): Map<String, Int> {
    val out = HashMap<String, Int>()
    for (typed in search.phrases) {
        for (phrase in of(BrowseSearch.normalize(typed, strictAccents = false))) {
            if (!strict || phrase.accented == typed) out[phrase.id] = minOf(out[phrase.id] ?: phrase.place, phrase.place)
        }
    }
    // "Took care" is "to take care (of)".
    for ((typed, sentence) in search.otherPhrases) {
        // "To be (a certain age)" isn't what "am" is short for.
        if (search.isShort && !sentence) continue
        for (phrase in of(typed)) {
            if (phrase.kind == CardPhrases.Kind.Name || strict && phrase.accented == null) continue
            val place = if (sentence) phrase.place else if (phrase.place == PLACE_FIRST_MEANING) PLACE_OTHER_FORM else PLACE_LATER_FORM
            out[phrase.id] = minOf(out[phrase.id] ?: place, place)
        }
    }
    if (out.isNotEmpty() || !byLetters) return out
    for (typed in search.phraseLetters) {
        for (phrase in named(BrowseSearch.normalize(typed, strictAccents = false))) {
            if (!strict || phrase.accented?.let(BrowseSearch::letters) == typed) out[phrase.id] = PLACE_WORD
        }
    }
    return out
}

private val CardPhrases.Phrase.place: Int
    get() = when (kind) {
        CardPhrases.Kind.Name -> PLACE_WORD
        CardPhrases.Kind.FirstMeaning -> PLACE_FIRST_MEANING
        // "To make do" is less likely to be "to make (someone) do".
        CardPhrases.Kind.ShortenedFirstMeaning, CardPhrases.Kind.OtherMeaning -> PLACE_OTHER_MEANING
    }

/**
 * What was typed, with the apostrophes left out of it: « jaime » is « j'aime ». It stays as typed where a card has it so,
 * and so does a last word that starts one of a card, since it may be on its way: « mélan » and « le mélan » aren't « m'élan ».
 */
private fun asMeant(typed: String, marker: WordMarker, rows: List<EntryRow>): String {
    val read = marker.withApostrophes(typed) ?: return typed
    val asTyped = BrowseSearch(typed)
    if (rows.any { asTyped.matches(it.searchText) && asTyped.rank(it.searchText) < BrowseSearch.OTHER_FORM }) return typed
    val text = typed.trim()
    // « Je ne sai » is on its way to « je ne sais pas ».
    if (' ' in text && rows.any { asTyped.startsAWordOf(it.searchText) }) return typed
    val last = text.substringAfterLast(' ')
    if (last.lowercase() in WITHOUT_ITS_APOSTROPHE || read.trimEnd().endsWith(last.lowercase())) return read
    val unfinished = BrowseSearch(last)
    if (rows.none { unfinished.startsAWordOf(it.searchText) }) return read
    if (last == text) return typed
    val before = text.dropLast(last.length)
    val previous = before.trim().substringAfterLast(' ').lowercase()
    // « Dans lair » is « dans l'air » and « il maime » « il m'aime », though "lair" and "maimed" start with the same letters.
    val elided = if (last.first().lowercaseChar() in "ld") previous !in BEFORE_NO_ARTICLE else previous in BEFORE_A_PRONOUN
    val whole = BrowseSearch(read)
    if (elided || rows.any { whole.startsAWordOf(it.searchText) }) return read
    return (marker.withApostrophes(before) ?: before) + last
}

private const val FREQUENCY_PREFIX = "lx-"
private const val TOPIC_PREFIX = "tp-"

/** More than these would be a list to search in its turn. */
private const val MOST_NEAR = 3

/** The places in Best match, first to last. */
private const val PLACE_NUMBER = -2
private const val PLACE_GRAMMAR_WORD = -1
private const val PLACE_WORD = 0
private const val PLACE_FORM = 1
private const val PLACE_FIRST_MEANING = 2
private const val PLACE_FIRST_MEANING_LEAD = 3
private const val PLACE_OTHER_MEANING = 4
private const val PLACE_ANSWER = 5
private const val PLACE_OTHER_FORM = 6
private const val PLACE_LATER_FORM = 7
private const val PLACE_WORD_IN_PHRASE = 8
private const val PLACE_WORD_START = 9
private const val PLACE_FORM_START = 10
private const val PLACE_GRAMMAR_IN_PHRASE = 13
private const val PLACE_FAMILY = 14

/** The words that are meant first when what was typed is English, and the ones that are not. */
private val EVERYDAY = setOf(Level.A1.name, Level.A2.name)
private val RARE = setOf(Level.C1.name, Level.C2.name)

/** Among the words typed whole: one with other accents, then one with other apostrophes, hyphens, or brackets. */
private const val OTHER_ACCENTS = 4
private const val OTHER_LETTERS = 6

/** Typed without their apostrophe more often than as the start of « jaillir », « silence », or « quille ». */
private val WITHOUT_ITS_APOSTROPHE = setOf("jai", "cest", "sil", "quil")

/** No « l' » or « d' » comes after these, apart from « de l'eau » and the like, which cards have. */
private val BEFORE_NO_ARTICLE = setOf(
    "le", "la", "les", "un", "une", "des", "du", "de", "au", "aux", "mon", "ma", "mes", "ton", "ta", "tes", "son", "sa", "ses",
    "notre", "nos", "votre", "vos", "leur", "leurs", "ce", "cet", "cette", "ces",
)

/** What a pronoun without its « e » comes after: « il maime », « pour sasseoir », « ne ». */
private val BEFORE_A_PRONOUN = setOf(
    "je", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles", "ne", "qui", "que", "et", "si", "mais", "quand", "pour",
)

/**
 * Where a row goes in Best match from its search [text] ([BrowseSearch.rank]), first to last: the word itself;
 * a word the query is a form of; a word whose first meaning is the query ("cough", « toux »),
 * then the same once "to" or "a" is left out ("to cough", « tousser »); another meaning, a
 * variant or a tag; a word whose first meaning is the query in another form ("bought", « acheter »), then one
 * with a later meaning that is (« prendre »); a word of a phrase typed (« aller » in « elle est allée »); the start of
 * the word; the start of a form (« firent » for "fire"); the start of another field; the
 * start of a word inside one; anywhere else; only the name of its family. The form places come from the word finder,
 * and the cards of a number typed in figures come before them all.
 */
private fun bestMatchPlace(text: String, search: BrowseSearch, gloss: String): Int = when (val rank = search.rank(text)) {
    1 -> when (search.meaningMatch(gloss)) {
        0 -> PLACE_FIRST_MEANING
        1 -> PLACE_FIRST_MEANING_LEAD
        // Another field may be French, where "a" was « à »: « à sec » is no meaning "sec".
        else -> search.rank(text, leadA = false).let { if (it == 1) PLACE_OTHER_MEANING else place(it) }
    }
    BrowseSearch.OTHER_FORM -> when {
        search.formMatch(gloss) < 2 -> PLACE_OTHER_FORM
        // "Am" is more often the start of « ami » than a search for every word that can be "to be".
        search.isShort -> PLACE_FORM_START
        else -> PLACE_LATER_FORM
    }
    else -> place(rank)
}

/**
 * The first meaning of a grammar word, which is what its gloss has before a semicolon, without the notes in
 * brackets: « tout » is "all" first, so "very" lists it after « très ».
 */
private fun firstSense(word: MarkWord): String = word.gloss.replace(NOTES, "").substringBefore(';')

private val NOTES = Regex("""\s*\([^)]*\)""")

/** Whether a row with [term] already shows [form]: « amie » in « ami / amie », « casser la tête » in « se casser la tête ». */
private fun shows(term: String, form: String): Boolean {
    fun letters(text: String) = BrowseSearch.letters(AnswerChecker.normalize(text, accents = false))
    val shown = term.split(SHOWN_PARTS) + term.substringBefore(" +") + BrowseSearch.names(term)
    return letters(form).let { typed -> shown.any { letters(it) == typed } }
}

private fun place(rank: Int): Int = when (rank) {
    0 -> PLACE_WORD
    1 -> PLACE_OTHER_MEANING
    BrowseSearch.OTHER_FORM -> PLACE_LATER_FORM
    3 -> PLACE_WORD_START
    else -> PLACE_FORM_START + rank - 3
}

private val EntryRow.kind: EntryType? get() = EntryType.entries.firstOrNull { it.name == type }?.category

/** The words of a row's term with its feminine: « auteur / autrice (auteure) ». */
private val SHOWN_PARTS = Regex("\\s*[/()]\\s*")

/**
 * The other type a row is listed under in Browse. Only words without a gender: « car » the coach is
 * a noun, and only the conjunction is a linking word.
 */
private fun alsoListedAs(row: EntryRow): EntryType? = AlsoListedAs.typeOf(row.term).takeIf { row.gender == null }
