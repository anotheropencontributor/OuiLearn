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

package app.ouilearn.core.text

import app.ouilearn.core.deck.Articles

/**
 * Finds deck words and grammar words in French sentences, so the learner can tap any word for its
 * meaning and the app can underline the ones worth noticing.
 *
 * Terms are matched on whole words, case and apostrophe style ignored, longest expression first
 * (« tout à fait » before « tout »). Elided words split off (« l'école » finds « école », and « l' »
 * is the article). With [forms] from Lexique, every inflected form of the word list is known, irregular
 * ones included (« va » is « aller », « yeux » is « œil »), and a form that could belong to several words
 * goes to its most frequent reading (« suis » is « être » before « suivre »). Without them, and for
 * hand-written cards, the regular plural and feminine forms are recognised, and the common forms of
 * regular -er and -ir verbs. A word used in only one region comes after every general word, so
 * « blonde » in a French novel is the colour, not Québec's « ma blonde ». Card notation is understood:
 * « avoir la flemme (de + infinitif) » is found as « avoir la flemme » and « avoir la flemme de », and
 * « je vous en prie / je t'en prie » as either.
 *
 * Some everyday spellings are also a rarer noun (« il est » and the east, « son livre » and a sound,
 * « je ne sais pas » and a step). The noun only counts right after a determiner (« l'est », « le son »,
 * « un pas »); otherwise the verb form or the grammar word wins, because a wrong meaning is worse than none.
 */
class WordMarker(
    words: List<MarkWord>,
    forms: WordForms? = null,
    grammar: List<Pair<String, MarkWord>> = emptyList(),
    exceptions: List<TapException> = TAP_EXCEPTIONS,
    /** Whether a name spelled like a word ([isName]) is left without a meaning. A text's glossary explains such names itself. */
    private val skipNames: Boolean = true,
    /** Off for a text's glossary, which spells its words as the text does: looking for other spellings takes most of the time there. */
    otherSpellings: Boolean = true,
) {
    /**
     * The cards of grammar words, by id: « je », « avec ». A text finds the grammar word, whose meaning has
     * every use, and its sheet and page lead to the card. A search finds the card.
     */
    private val small: Map<String, MarkWord> = grammar.mapNotNullTo(HashSet()) { it.second.card }.let { cards -> words.filter { it.id in cards } }.associateBy { it.id }
    private val words = WordIndex(if (small.isEmpty()) words else words.filter { it.id !in small }, forms, grammar, otherSpellings)
    private val expressions = Expressions(this.words)
    private val senses = WordSenses(this.words, exceptions)
    private val pasted = PastedWords(this.words)
    private val lookup = WordLookup(this.words) { find(it) }

    /** The spellings of the grammar words by their letters alone. */
    private val grammarLetters by lazy { this.words.grammar.entries.groupBy { BrowseSearch.letters(BrowseSearch.normalize(it.key, strictAccents = false)) } }

    /**
     * Builds the search indexes now rather than at the first letter typed, for a screen that is about
     * to search: call it off the main thread.
     */
    fun prepareLookup() = lookup.prepare()

    /** The deck word with this [id], or null if the decks have none. */
    fun word(id: String): MarkWord? = words.byId[id] ?: small[id]

    /** Whether [surface] is a name with no card that is spelled like a word in the decks: « Martin », « Avenant ». */
    fun isName(surface: String): Boolean = surface.firstOrNull()?.isUpperCase() == true && surface.lowercase().let { word ->
        word in NAMES && words.listed(word).none { Articles.isName(it.term) }
    }

    /**
     * Whether token [i] is spelled like a place and is the last name of someone: « M. Laval », « Dr Paris », « Sophie Champagne ».
     * « L'université Laval » and « la rue Sherbrooke » have the name of a person too. A street named after a city has « de »: « la rue de Paris ».
     */
    private fun isSomeone(text: String, tokens: List<Token>, i: Int): Boolean {
        val before = tokens.getOrNull(i - 1) ?: return false
        if (!text[tokens[i].start].isUpperCase() || words.listed(tokens[i].text).none { Articles.isName(it.term) }) return false
        return when (text.substring(before.end, tokens[i].start).replace('\u00a0', ' ')) {
            " " -> before.text in TITLES || before.text in STREETS || (before.text == "université" && tokens[i].text == "laval") || isShortTitle(text, before) || (text[before.start].isUpperCase() && isFirstName(text, before))
            ". " -> isShortTitle(text, before)
            else -> false
        }
    }

    /** « La Nouvelle-Écosse », « la Nouvelle-France », « le Nouveau-Brunswick »: a place of its own, neither new nor Scotland. */
    private fun isNewPlace(text: String, token: Token): Boolean =
        NEW_PLACE.matchesAt(text.substring(token.start, token.end), 0)

    /** « M », « Dr », and « Me », but not « me » or the initials « DR ». */
    private fun isShortTitle(text: String, token: Token): Boolean =
        token.text in SHORT_TITLES && text[token.start].isUpperCase() && (token.text == "m" || text[token.end - 1].isLowerCase())

    /** « Pierre », « Sophie », and « François-Philippe ». */
    private fun isFirstName(text: String, token: Token): Boolean =
        token.text.split('-').all { it in FIRST_NAMES } || (skipNames && isName(text.substring(token.start, token.end)))

    /** Every deck word there is, for what reads their meanings. */
    internal val deckWords: Collection<MarkWord> get() = words.byId.values + small.values

    /** Every distinct grammar word known to the marker (e.g. « à », « de », « le », « ne... que »). */
    fun allGrammarWords(): List<MarkWord> =
        words.grammar.values.distinctBy { it.id }

    /** The grammar words [search] names but for an apostrophe or a hyphen: « jusqua » for « jusqu'à », a form of « jusque ». */
    fun grammarWordsLike(search: BrowseSearch): List<MarkWord> =
        search.phraseLetters.flatMap { grammarLetters[BrowseSearch.normalize(it, strictAccents = false)].orEmpty() }
            .filter { search.sameLetters(it.key) }.map { it.value }.distinctBy { it.id }

    /** Deck words found in [text] for which [keep] is true, in order, without overlaps. Grammar words are left out. */
    fun marks(text: String, keep: (MarkWord) -> Boolean = { true }): List<WordMark> {
        val out = ArrayList<WordMark>()
        for (w in find(text)) {
            val word = w.word ?: continue
            if (word.grammar || !keep(word) || out.lastOrNull()?.let { w.start < it.end } == true) continue
            out += WordMark(w.start, w.until, word)
        }
        return out
    }

    /**
     * Resolves a search or external Look up query (a conjugated verb like « a », « suis », « faisait »,
     * a stem prefix like « aboi » -> « aboyer », an inflected noun/adjective like « yeux » or « belles »,
     * an elided or multi-word phrase like « j'ai », « il a », « elle est allée », « j'ai beau », or a
     * grammar word like « du » or « dont ») to matching deck entries and grammar words in frequency order.
     * Without [suggestions], a single word that is no word by itself finds nothing rather than the words
     * it starts, and the sorted index that search needs is never built. With [strictAccents], a word is
     * found only with the accents typed: « ete » doesn't find « été », nor « etes » « être ».
     */
    fun lookup(query: String, suggestions: Boolean = true, strictAccents: Boolean = false): LookupMatches =
        // An accent apart from its letter would end the word before it.
        lookup.matches(joinedAccents(query), suggestions, strictAccents).let { found ->
            val cards = found.grammar.mapNotNull { g -> small[g.card]?.copy(surface = g.surface) }.distinctBy { it.id }
            if (cards.isEmpty()) found else found.copy(entries = if (found.singleWord) cards + found.entries else found.entries + cards)
        }

    /**
     * [query] in lower case with the apostrophes that were left out of it: « s'il vous plait » for « sil vous plait »,
     * « j'aime » for « jaime ». Only where what was typed is no word and what is left of it is one. Null if none is missing.
     */
    fun withApostrophes(query: String): String? = lookup.withApostrophes(joinedAccents(query))

    /**
     * The word that [term] is the dictionary form of, when a text's glossary writes it as one: « repartir »,
     * « se faner », « convenir de », or a past participle, « embaumé ». A glossary that lists a form as it
     * stands in the text (« fût », « trouvai ») gets null, so it never speaks for every form of être.
     */
    fun dictionaryWord(term: String): MarkWord? {
        val head = DICTIONARY_FRAME.replace(term.trim(), "")
        val found = tappable(head).singleOrNull()?.takeIf { it.start == 0 && it.end >= head.length }?.word ?: return null
        if (found.grammar) return null
        val lemma = DICTIONARY_FRAME.replace(found.term.trim(), "")
        if (head.equals(lemma, ignoreCase = true)) return found
        val participle = if (found.isVerb()) FrenchConjugator.pastParticiple(lemma) else null
        return found.takeIf { head.equals(participle, ignoreCase = true) }
    }

    /**
     * Every word in [text], in order, with what it means where OuiLearn knows: a deck entry, an
     * expression, a grammar word, or nothing (a name, a rare word). An elided word takes its
     * apostrophe (« l' », « qu' »), and a hyphenated word OuiLearn doesn't know as a whole is split
     * into the words it is made of (« pouvez-vous », « dit-elle »).
     */
    fun tappable(text: String): List<TextWord> = find(text).map { w ->
        val end = if (w.end < text.length && text[w.end] in APOSTROPHES && w.text.substringAfterLast(' ') in ELIDED) w.end + 1 else w.end
        val until = if (w.until > w.end && text.getOrNull(w.until)?.let { it in APOSTROPHES } == true) w.until + 1 else maxOf(end, w.until)
        if (end == w.end && until == w.until) w else w.copy(end = end, until = until)
    }

    /**
     * The words [text] is made of, each on its own: « tomber », « dans », « les », and « pommes » where
     * [tappable] finds one expression.
     */
    fun singleWords(text: String): List<TextWord> = find(text, whole = false)

    /** With [whole], an expression is one word. */
    private fun find(text: String, whole: Boolean = true): List<TextWord> {
        val tokens = pasted.read(text, tokens(text))
        val out = ArrayList<TextWord>(tokens.size)
        var i = 0
        while (i < tokens.size) {
            val expression = if (whole) expressions.expressionAt(text, tokens, i) else null
            if (expression != null) {
                i += add(out, text, tokens, i, expression)
                continue
            }
            val token = tokens[i]
            // « M. Martin », « M. de Lauzun », « M. et Mme Loisel »: « M. » is « monsieur », not « me ».
            if (token.text == "m" && text[token.start] == 'M' && text.getOrNull(token.end) == '.' &&
                tokens.getOrNull(i + 1)?.let { text[it.start].isUpperCase() || it.text in setOf("de", "d", "du", "et") } == true
            ) {
                out += TextWord(token.start, token.end, token.text, senses.alone("monsieur"))
                i++
                continue
            }
            // « en taille M », « deux L », « du S »: a capital letter on its own is the letter, not « me », « le » or « se ».
            if (token.text.length == 1 && token.text in LONE_LETTERS && text[token.start].isUpperCase() && text.getOrNull(token.end)?.let { it in APOSTROPHES } != true) {
                out += TextWord(token.start, token.end, token.text, null)
                i++
                continue
            }
            // « Boston », « Marc », « Mme Forestier »: a name spelled like a word in the decks.
            if (skipNames && isName(text.substring(token.start, token.end))) {
                out += TextWord(token.start, token.end, token.text, null)
                i++
                continue
            }
            // « Où vous rendez-vous ? » asks where someone goes. « Un rendez-vous » is one word.
            val goes = token.text == "rendez-vous" && i > 0 && tokens[i - 1].text == "vous" && joinable(text, tokens, i - 1, 2)
            // « Mets-en ! » agrees in Québec, but « mets-en deux dans le sac » puts some there.
            val puts = token.text == "mets-en" && i < tokens.lastIndex && joinable(text, tokens, i, 2)
            val word = if (goes || puts) null else senses.pick(text, tokens, i)?.let { senses.nameOrNot(text, tokens, i, it) }?.let { senses.withoutNames(text, token, it) }
                ?.let { senses.heroine(tokens, i, it) }?.takeUnless { skipNames && isSomeone(text, tokens, i) }
            if (word != null || '-' !in token.text) {
                out += TextWord(token.start, token.end, token.text, word, word?.let { senses.other(text, tokens, i, it) })
            } else {
                val reflImp = expressions.reflexiveImperative(token.text)
                // « tout-à-fait », as older texts write « tout à fait ». « Par-ci, par-là » is here and there, not « par là ».
                val hereAndThere = token.text == "par-là" && tokens.getOrNull(i - 1)?.text?.endsWith("ci") == true
                val joined = if (hereAndThere) null else words.lookupExpression(token.text.replace('-', ' '))
                if (joined == null && isNewPlace(text, token)) {
                    out += TextWord(token.start, token.end, token.text, null)
                } else if (reflImp != null) {
                    out += TextWord(token.start, token.end, token.text, reflImp)
                } else if (joined != null) {
                    out += TextWord(token.start, token.end, token.text, joined)
                } else {
                    // « pouvez-vous », « dit-elle », « va-t-on »: the parts. The « t » added for sound has no
                    // meaning of its own, so it is tapped with the verb before it (« a-t » in « a-t-il »).
                    var at = token.start
                    val first = out.size
                    val parts = token.text.split('-')
                    for ((p, part) in parts.withIndex()) {
                        if (part == "t" && out.size > first) {
                            out[out.lastIndex] = out.last().copy(end = at + 1, until = at + 1)
                        } else if (part.isNotEmpty()) {
                            val meaning = when {
                                // « à mi-chemin », « lèse-majesté »: a prefix (half, an offence against), not the note E or « léser ».
                                p == 0 && part in HYPHEN_PREFIXES -> null
                                // « Le lac Saint-Jean », « le boulevard Saint-Laurent »: the name, not jeans or « laurer ».
                                skipNames && isName(text.substring(at, at + part.length)) -> null
                                // « toi-même », « eux-mêmes »: the adjective (-self), not the adverb « even ».
                                p > 0 && part in MEME -> words.candidates(part).firstOrNull { it.isAdjective() } ?: senses.alone(part)
                                // « aide-moi », « prête-moi », « visite-t-on »: before a pronoun, the verb of an order or a question.
                                p == 0 && parts.getOrNull(1) in HYPHEN_PRONOUNS ->
                                    words.candidates(part).firstOrNull { it.isVerb() && !it.isInfinitive(part) } ?: senses.alone(part)
                                // « ce livre-là », « cet été-là », « cette porte-ci »: what is pointed at is a noun.
                                p == 0 && parts.size == 2 && parts[1] in HERE_THERE && senses.pointedAt(text, tokens, i, part) != null ->
                                    senses.pointedAt(text, tokens, i, part)
                                // « La Colombie-Britannique » isn't in Colombia.
                                part == "colombie" && parts.getOrNull(p + 1) == "britannique" -> null
                                else -> senses.partOfName(part, parts.getOrNull(p - 1), text[at].isUpperCase(), senses.alone(part))
                            }
                            out += TextWord(at, at + part.length, part, meaning)
                        }
                        at += part.length + 1
                    }
                }
            }
            i++
        }
        return out
    }

    /** Adds the parts of [found], an expression that starts at token [i], and returns how many tokens it took. */
    private fun add(out: MutableList<TextWord>, text: String, tokens: List<Token>, i: Int, found: Expressions.Found): Int {
        if (found.inside.isNotEmpty()) return addAround(out, text, tokens, i, found)
        if (found.word.id in SPLIT_NEGATIONS && found.length >= 3) return addNegation(out, text, tokens, i, found)
        out += TextWord(tokens[i].start, tokens[i + found.length - 1].end, tokens.subList(i, i + found.length).joinToString(" ") { it.text }, found.word)
        return found.length
    }

    /**
     * « n'allait que »: n' and que are the negation, and the verb between them keeps its own meaning, so
     * each can be tapped on its own. In « n'ai plus besoin de » the verb is « avoir besoin de », around « plus ».
     */
    private fun addNegation(out: MutableList<TextWord>, text: String, tokens: List<Token>, i: Int, found: Expressions.Found): Int {
        val word = found.word
        val last = i + found.length - 1
        for (j in i + 1 until last) {
            val around = expressions.expressionAround(text, tokens, j) ?: continue
            val second = around.inside.firstOrNull { it in last - 1..last } ?: continue
            val negation = expressions.negation(tokens[second].text) ?: continue
            out += TextWord(tokens[i].start, tokens[i].end, tokens[i].text, negation)
            for (k in i + 1 until j) out += TextWord(tokens[k].start, tokens[k].end, tokens[k].text, senses.pick(text, tokens, k))
            return j - i + addAround(out, text, tokens, j, around, negation)
        }
        out += TextWord(tokens[i].start, tokens[i].end, tokens[i].text, word)
        for (j in i + 1 until last) {
            val t = tokens[j]
            val part = t.text == "plus" && j == last - 1 && word.id == GrammarWords.PREFIX + "ne... plus que"
            out += TextWord(t.start, t.end, t.text, if (part) word else senses.pick(text, tokens, j))
        }
        out += TextWord(tokens[last].start, tokens[last].end, tokens[last].text, word)
        return found.length
    }

    /** « ai pas besoin de »: « ai » and « besoin de » open the expression, and « pas » its own card. [before] is the negation « ne » began. */
    private fun addAround(out: MutableList<TextWord>, text: String, tokens: List<Token>, i: Int, found: Expressions.Found, before: MarkWord? = null): Int {
        val end = i + found.length
        val until = tokens[(i until end).last { it !in found.inside }].end
        // « Il ne faut pas plus de sel » has no « ne… plus ».
        val negation = before ?: if (tokens[i + 1].text in NE && i + 1 in found.inside && found.inside.none { tokens[it].text == "pas" }) found.inside.firstNotNullOfOrNull { expressions.negation(tokens[it].text) } else null
        var j = i
        while (j < end) {
            val from = j
            if (j !in found.inside) {
                while (j < end && j !in found.inside) j++
                val last = tokens[j - 1]
                out += TextWord(
                    tokens[from].start, last.end, tokens.subList(from, j).joinToString(" ") { it.text }, found.word,
                    until = if (from == i) until else last.end,
                )
                continue
            }
            val t = tokens[j++]
            val half = negation != null && (t.text in NE || expressions.negation(t.text) == negation)
            out += TextWord(t.start, t.end, t.text, if (half) negation else senses.pick(text, tokens, from))
        }
        return found.length
    }

    private companion object {
        private val NE = setOf("ne", "n")
        private val NEW_PLACE = Regex("Nouve(?:lle|au)-\\p{Lu}.*")
        private const val APOSTROPHES = "'’"
        /** Letters French only writes before an apostrophe as words (« m' », « l' », « s' »). */
        private val LONE_LETTERS = setOf("m", "l", "s", "t", "d", "n", "j", "c")
        /** What a glossary puts around a verb's dictionary form: « se faner », « s'aviser de », « consister en ». */
        private val DICTIONARY_FRAME = Regex("""^(se |s['’])|( (de|à|en|sur))$""")
        /**
         * Names spelled like a word in the decks. Written with a capital they are the name (« à Paris », « Mme
         * Forestier »), so a tap opens the name's own card, or says it isn't in the word lists, rather than opening
         * « pari » or « forestier ».
         */
        private val NAMES = setOf(
            "paris", "bordeaux", "boston", "tours", "digne", "claire", "marc", "martin", "marie", "jean", "jeanne",
            "julien", "pierre", "rose", "roux", "forestier", "billot", "félicité", "passepartout", "lac-saint-jean", "palais-royal",
            "racine", "avenant", "charmant", "rageuse", "violette", "cabriole", "baptiste", "cana", "suez", "fontaine", "laurent", "madeleine", "percé", "ré",
        )
        private val TITLES = setOf(
            "mme", "mlle", "madame", "mademoiselle", "monsieur", "docteur", "docteure", "professeur", "professeure", "maître",
        )
        private val STREETS = setOf("rue", "avenue", "boulevard", "pavillon")
        /** Titles that are only read with a capital: « M. », and « Me » for « maître ». */
        private val SHORT_TITLES = setOf("m", "mr", "dr", "me", "pr", "mme", "mlle")
        /** First names that often stand before a last name spelled like a place, those of [NAMES] included. */
        private val FIRST_NAMES = setOf(
            "alain", "alice", "andré", "andrée", "anne", "antoine", "camille", "catherine", "charles", "claude", "daniel", "david",
            "dominique", "édouard", "émilie", "éric", "françois", "françoise", "guy", "hélène", "henri", "isabelle", "jacques", "jean",
            "jeanne", "jérôme", "julie", "léa", "louis", "louise", "luc", "lucas", "lucie", "marc", "marie", "maxime", "michel",
            "michelle", "monique", "nathalie", "nicolas", "olivier", "patrick", "paul", "philippe", "pierre", "robert", "simon",
            "sophie", "sylvie", "thérèse", "thomas", "valérie",
        )
        private val SPLIT_NEGATIONS = setOf(
            GrammarWords.PREFIX + "ne... que",
            GrammarWords.PREFIX + "ne... plus",
            "ne-plus",
            GrammarWords.PREFIX + "ne... guère",
            GrammarWords.PREFIX + "ne... point",
            GrammarWords.PREFIX + "ne... plus que",
        )
        /** Prefixes written with a hyphen that are no word of their own: « mi-temps », « lèse-majesté ». */
        private val HYPHEN_PREFIXES = setOf("mi", "lèse")
        private val HERE_THERE = setOf("ci", "là")
        /** Pronouns joined to a verb by a hyphen in an order or a question: « aide-moi », « dit-il », « visite-t-on ». */
        private val HYPHEN_PRONOUNS = setOf(
            "moi", "toi", "nous", "vous", "le", "la", "les", "lui", "leur", "y", "en", "t",
            "je", "tu", "il", "elle", "on", "ils", "elles", "ce",
        )
    }
}
