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

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.stripAccents

/**
 * The 1990 spelling reform (« rectifications orthographiques »), which French schools teach and
 * dictionaries list beside the older spellings: « boite » for « boîte », « connaitre » for
 * « connaître », « évènement » for « événement », « je cèderai » for « je céderai », « aigüe » for
 * « aiguë », « ognon » for « oignon », « weekend » for « week-end ». Either spelling is right, so
 * neither is an accent slip, even with strict accents on.
 *
 * The rules that hold for every word are applied as rules (the circumflex on i and u, the tréma on
 * gu). The rest are lists, and they hold only words that are in the decks: [JOINED] for the words
 * written as one, [RESPELLED] for single words, [GRAVE_STEMS] for é that became è. [RESPELLED] ends with
 * a few words that have two spellings for another reason, such as « tee-shirt » and « t-shirt ».
 */
object ReformSpelling {
    /**
     * True when [typed] is [expected] written the other way, word by word. Both are lower case
     * with their accents, as [AnswerChecker.normalize] leaves them with accents kept.
     *
     * [infinitive] is the verb being conjugated, when the answer is one of its forms: the reform
     * writes « il étiquète », « elle ruissèle » for the verbs in -eler and -eter that doubled their
     * consonant, all but « appeler », « jeter » and their families. Without the verb a form can't be
     * told from a noun the reform leaves alone (« une étiquette »), so it is only allowed with one.
     */
    fun same(typed: String, expected: String, infinitive: String? = null): Boolean {
        if (typed == expected) return true
        val grave = infinitive != null && takesGrave(infinitive)
        return sameWords(typed, expected, grave) || ('-' in typed && hyphenatedNumbers(expected).let { it != expected && sameWords(typed, it, grave) })
    }

    private fun sameWords(typed: String, expected: String, grave: Boolean): Boolean {
        val a = typed.split(' ')
        val b = expected.split(' ')
        return a.size == b.size && a.zip(b).all { (t, e) ->
            t == e || key(e, typed = false).let { it == key(t, typed = true) || (grave && it == key(doubled(t), typed = true)) }
        }
    }

    /** The reform joins every word of a number: « vingt-et-un » for « vingt et un », « deux-cents » for « deux cents ». */
    private fun hyphenatedNumbers(text: String): String =
        text.replace(TENS_AND_ONE, "$1-et-").replace(BETWEEN_NUMBERS, "$1-")

    /**
     * [term] in its other spelling: the reform's when the term is written the older way (« boite » for
     * « boîte », « weekend » for « week-end »), the older one when it is written the reform's way
     * (« base-ball » for « baseball »). Null when the reform leaves every word of it alone. Lower case.
     */
    fun other(term: String): String? {
        val words = term.split(' ')
        words.map { key(it, typed = false) }.takeIf { it != words }?.let { return it.joinToString(" ") }
        return words.map { older(it, lookup = false) }.takeIf { it != words }?.joinToString(" ")
    }

    /**
     * Other ways [word] may be written, for looking up a word that isn't known as it stands: the
     * reform's spelling, the older one, and each spelling with a circumflex that the reform would
     * bring back to [word] (« connaître » for « connaitre »). Some are not words at all.
     */
    fun spellings(word: String): List<String> {
        // Each « i » and « u » gives a spelling, so a pasted line without spaces would give thousands.
        if (word.length > LONGEST_WORD) return emptyList()
        val reformed = key(word, typed = false)
        val out = ArrayList<String>()
        fun add(spelling: String) {
            if (spelling != word && spelling !in out) out += spelling
        }
        add(reformed)
        add(older(word, lookup = true))
        add(doubled(word))
        add(FUTURE_GRAVE.replace(word) { "é${it.groupValues[1]}er${it.groupValues[2]}" })
        for (i in word.indices) {
            val hat = when (word[i]) {
                'i' -> 'î'
                'u' -> 'û'
                else -> continue
            }
            val spelling = word.substring(0, i) + hat + word.substring(i + 1)
            if (key(spelling, typed = false) == reformed) add(spelling)
        }
        return out
    }

    /**
     * [query] with one of its words in its other spelling, for a search that has already dropped the
     * accents: « ognon » gives « oignon », « base-ball » gives « baseball ». Only spellings whose letters
     * differ are listed, since a search without accents finds « boite » and « boîte » alike.
     */
    fun searchSpellings(query: String): List<String> {
        val words = query.split(' ')
        val out = ArrayList<String>()
        for ((i, token) in words.withIndex()) {
            val start = token.lastIndexOf('\'') + 1
            val word = token.substring(start)
            val found = PLAIN.mapNotNull { it.other(word) } + listOfNotNull(joinedOrHyphenated(word))
            for (spelling in found) {
                val phrase = (words.take(i) + (token.substring(0, start) + spelling) + words.drop(i + 1)).joinToString(" ")
                if (phrase != query && phrase !in out) out += phrase
            }
        }
        return out
    }

    private fun takesGrave(infinitive: String): Boolean =
        FrenchConjugator.doublesConsonant(infinitive) && !infinitive.endsWith("appeler") && !infinitive.endsWith("jeter")

    /** « étiquète » as it was written before, « étiquette »; any other word as it is. */
    private fun doubled(word: String): String =
        GRAVE_BEFORE_L_T.replace(word) { "e${it.groupValues[1]}${it.groupValues[1]}${it.groupValues[2]}" }

    private fun hyphenated(word: String): String? =
        JOINED[word] ?: OLD_PLURALS[word] ?: if (word.endsWith("s")) JOINED[word.dropLast(1)]?.plus("s") else null

    /** « week-end » for « weekend » and back, « weekends » for « week-ends »; null for any other word. */
    private fun joinedOrHyphenated(word: String): String? {
        (hyphenated(word) ?: JOINED_PLURALS[word])?.let { return it }
        val joined = word.replace("-", "")
        return if (joined != word && hyphenated(joined) == word) joined else null
    }

    /** [token] as the reform writes it. A typed token may also be a reformed future, which is put back. */
    private fun key(token: String, typed: Boolean): String {
        // « l'île », « qu'il », « s'entre-tuer »: the word is what follows the apostrophe.
        val start = token.lastIndexOf('\'') + 1
        val whole = token.substring(start)
        JOINED_PLURALS[whole]?.let { return token.substring(0, start) + it }
        val joined = whole.replace("-", "")
        if (hyphenated(joined) != null) return token.substring(0, start) + joined
        for (pair in RESPELLED) pair.reformed(whole)?.let { return token.substring(0, start) + it }
        return token.split('-').joinToString("-") { part ->
            val cut = part.lastIndexOf('\'') + 1
            part.substring(0, cut) + word(part.substring(cut), typed)
        }
    }

    /**
     * [token] as it was written before the reform, where a list says so; the circumflex is not put back.
     * A [lookup] also turns è and ü back, which gives a word that never was for « règlement » or
     * « dérèglement », so it is only for finding a word, not for showing one.
     */
    private fun older(token: String, lookup: Boolean): String {
        val start = token.lastIndexOf('\'') + 1
        val whole = token.substring(start)
        hyphenated(whole)?.let { return token.substring(0, start) + it }
        for (pair in RESPELLED) pair.older(whole)?.let { return token.substring(0, start) + it }
        if (!lookup) return token
        var w = whole
        for ((old, new) in GRAVE_STEMS) w = w.replace(new, old)
        return token.substring(0, start) + w.replace("güe", "guë").replace("güi", "guï")
    }

    private fun word(word: String, typed: Boolean): String {
        var w = word
        for ((old, new) in GRAVE_STEMS) w = w.replace(old, new)
        // The future and conditional of céder: « cèderai » may stand for « céderai », not the other
        // way round, since « lèverai » was never written « léverai ».
        if (typed) w = FUTURE_GRAVE.replace(w) { "é${it.groupValues[1]}er${it.groupValues[2]}" }
        w = w.replace("guë", "güe").replace("guï", "güi")
        // « les mûrs » is a slip for « les murs », though the reform writes « des fruits murs ».
        if (keepsCircumflex(w) || (typed && w == "mûrs")) return w
        return w.replace('î', 'i').replace('û', 'u')
    }

    /**
     * The circumflex stays where it tells words apart (dû, mûr, sûr, jeûne but not jeuner, the forms of croître
     * that look like croire) and in the verb endings of the passé simple and the imperfect
     * subjunctive (nous vîmes, vous fûtes, qu'il fût, nous vînmes), which a letter before î or û
     * other than a or o marks: « connaît » and « goût » lose it, « fît » and « eût » keep it.
     * « Mûr » and « sûr » have it only in the masculine singular: « sure », « surs », « une mure ».
     */
    private fun keepsCircumflex(w: String): Boolean =
        w in KEEP || (w !in DROP && VERB_ENDING.containsMatchIn(w))

    /**
     * One word the reform spells another way: [old] and [new] are what changes at the start of the
     * word, and [endings] what may follow, so that « ballotter » and « je ballotte » are found and
     * « un ballot » is not.
     */
    private class Respelled(val old: String, val new: String, endings: String = "s?") {
        private val oldForm = Regex("${Regex.escape(old)}($endings)")
        private val newForm = Regex("${Regex.escape(new)}($endings)")

        fun reformed(word: String): String? = turn(word, old, oldForm, new)
        fun older(word: String): String? = turn(word, new, newForm, old)

        private fun turn(word: String, from: String, form: Regex, to: String): String? =
            if (word.startsWith(from) && form.matches(word)) to + word.substring(from.length) else null
    }

    /** [Respelled] with the accents off both spellings, for a search; only where the letters still differ. */
    private class Plain(pair: Respelled) {
        private val plain = Respelled(stripAccents(pair.old), stripAccents(pair.new), PLAIN_ENDINGS)
        val differs = plain.old != plain.new

        fun other(word: String): String? = plain.reformed(word) ?: plain.older(word)
    }

    /**
     * Words in the decks that the reform writes as one: words from other languages, words made of a
     * repeated sound, compounds of contre, entre, extra and of a learned first part (auto, micro,
     * socio), and a list of French compounds. Other hyphens stay (« grand-mère »). A card has one of
     * the two spellings as its word, and its sheet shows the other.
     */
    private val JOINED: Map<String, String> = listOf(
        "week-end", "cow-boy", "hot-dog", "base-ball", "basket-ball", "volley-ball", "fair-play", "hara-kiri", "side-car", "strip-tease",
        "bla-bla", "boui-boui", "coin-coin", "gri-gri", "kif-kif", "ping-pong", "tam-tam", "train-train", "tic-tac", "yo-yo",
        "auto-stop", "auto-stoppeur", "basse-cour", "branle-bas", "chauve-souris", "haut-parleur", "plate-bande", "plate-forme",
        "pot-pourri", "sage-femme", "sauf-conduit", "croche-pied", "croque-mitaine", "croque-monsieur", "croque-mort",
        "passe-partout", "passe-passe", "pique-nique", "pique-niquer", "porte-monnaie", "porte-voix", "pousse-pousse", "tire-bouchon",
        "contre-courant", "contre-filet", "contre-mesure", "entre-temps", "entre-deux", "entre-tuer", "extra-terrestre",
        "auto-école", "micro-onde", "micro-organisme", "socio-économique",
        "baby-foot", "best-seller", "box-office", "fast-food", "fox-trot", "hold-up", "juke-box", "kung-fu", "rocking-chair",
        "cache-cache", "cahin-caha", "couci-couça", "dare-dare", "frou-frou", "pêle-mêle",
        "bas-fond", "bien-être", "bien-fondé", "en-cas", "en-tête", "essuie-tout", "main-forte", "mal-être", "pare-brise",
        "passe-temps", "pisse-froid", "rond-point", "volte-face",
        "contre-intuitif", "contre-terrorisme", "contre-torpilleur", "entre-croisement", "entre-tourmenter",
    ).associateBy { it.replace("-", "") }

    /** Those of them whose first word takes an s too when they have a hyphen: « des plates-formes », and « des plateformes ». */
    private val JOINED_PLURALS = mapOf(
        "basses-cours" to "bassecours",
        "chauves-souris" to "chauvesouris",
        "plates-bandes" to "platebandes",
        "plates-formes" to "plateformes",
        "pots-pourris" to "potpourris",
        "ronds-points" to "rondpoints",
        "sages-femmes" to "sagefemmes",
    )

    private val OLD_PLURALS = JOINED_PLURALS.entries.associate { (old, new) -> new to old }

    /** Longer than any French word, compounds with hyphens included. */
    private const val LONGEST_WORD = 60

    private const val VERB_ENDINGS =
        "e|es|ent|er|ons|ez|ais|ait|ions|iez|aient|ant|é|ée|és|ées|ai|as|a|âmes|âtes|èrent|" +
            "erai|eras|era|erons|erez|eront|erais|erait|erions|eriez|eraient"

    /** The endings before which a verb such as « assener » has no accent of its own on its stem. */
    private const val SOUNDED_ENDINGS = "er|ons|ez|ais|ait|ions|iez|aient|ant|é|ée|és|ées|ai|as|a|âmes|âtes|èrent"

    /** Single words the reform spells another way, older spelling first. */
    private val RESPELLED = listOf(
        Respelled("oignon", "ognon"),
        Respelled("nénuphar", "nénufar"),
        Respelled("chariot", "charriot"),
        Respelled("relais", "relai", ""),
        Respelled("asseoir", "assoir", ""),
        Respelled("rasseoir", "rassoir", ""),
        Respelled("eczéma", "exéma"),
        Respelled("joailli", "joaill", "ers?|ères?"),
        Respelled("serpilli", "serpill", "ères?"),
        Respelled("imbécillité", "imbécilité"),
        Respelled("combati", "combatti", "fs?|ves?|vité"),
        Respelled("boursoufl", "boursouffl", "er|ée?s?|ures?"),
        Respelled("renouvellement", "renouvèlement"),
        // « interpeler » goes like « appeler »: « j'interpelle » as before, « nous interpelons ».
        Respelled("interpell", "interpel", SOUNDED_ENDINGS),
        Respelled("ballott", "ballot", "$VERB_ENDINGS|ages?|ements?"),
        Respelled("grelott", "grelot", "$VERB_ENDINGS|ements?"),
        Respelled("cachott", "cachot", "eries?|iers?|ières?"),
        Respelled("guiboll", "guibol", "es?"),
        Respelled("marioll", "mariol", "es?"),
        Respelled("gageure", "gageüre"),
        Respelled("argu", "argü", VERB_ENDINGS),
        Respelled("contre-attaqu", "contrattaqu", "$VERB_ENDINGS|es?"),
        Respelled("contre-espionnage", "contrespionnage"),
        Respelled("contre-offensive", "controffensive"),
        Respelled("contre-interrogatoire", "contrinterrogatoire"),
        Respelled("boute-en-train", "boutentrain"),
        Respelled("mille-pattes", "millepatte", ""),
        Respelled("haut-de-forme", "hauteforme", ""),
        Respelled("mah-jong", "majong"),
        Respelled("bien-aimé", "bienaimé", "e?s?"),
        Respelled("bien-pensant", "bienpensant", "e?s?"),
        // Words from other languages, which take the accent they are said with.
        Respelled("revolver", "révolver"),
        Respelled("pizzeria", "pizzéria"),
        Respelled("senior", "sénior"),
        Respelled("placebo", "placébo"),
        Respelled("tequila", "téquila"),
        Respelled("edelweiss", "édelweiss", ""),
        Respelled("artefact", "artéfact"),
        Respelled("impresario", "imprésario"),
        Respelled("sombrero", "sombréro"),
        Respelled("peso", "péso"),
        Respelled("veto", "véto"),
        Respelled("referendum", "référendum"),
        Respelled("assen", "assén", SOUNDED_ENDINGS),
        Respelled("recel", "recél", "$SOUNDED_ENDINGS|eurs?|euses?"),
        // Not the reform's: two spellings that dictionaries list for one word.
        Respelled("t-shirt", "tee-shirt"),
        Respelled("zombie", "zombi"),
        Respelled("papy", "papi"),
        Respelled("mamy", "mamie"),
        Respelled("bulldog", "bouledogue"),
        Respelled("shampoing", "shampooing"),
        Respelled("espresso", "expresso"),
        Respelled("trimball", "trimbal", "$VERB_ENDINGS|ages?|ements?"),
    )

    private const val PLAIN_ENDINGS = "[a-z]*"

    private val PLAIN: List<Plain> = RESPELLED.map { Plain(it) }.filter { it.differs }

    private val KEEP = setOf(
        "dû", "mûr", "sûr", "jeûne", "jeûnes",
        "croît", "croîs", "crû", "crûs", "crûe", "crûes", "crûrent", "crûsse", "crûsses", "crûssions", "crûssiez", "crûssent",
    )

    /**
     * Nouns and present-tense verbs that look like those endings. « dîmes » isn't here: the passé
     * simple « nous dîmes » matters more to a learner than the plural of « dîme ».
     */
    private val DROP = setOf("affût", "abîmes", "gît", "gîtes", "flûtes", "affûtes")

    private val VERB_ENDING = Regex("[^ao][îû]n?(t|mes|tes)$")

    private val FUTURE_GRAVE = Regex("è([^aeiouyéèêëàâîïôûüœ]{1,2}|gu|qu)er(ai|as|a|ons|ez|ont|ais|ait|ions|iez|aient)$")

    /** « il étiquète », « elle ruissèlera »: è before the l or t that was doubled. */
    private val GRAVE_BEFORE_L_T = Regex("è([lt])(e|es|ent|er(?:ai|as|a|ons|ez|ont|ais|ait|ions|iez|aient))$")

    private val TENS_AND_ONE = Regex("(?<!\\p{L})(vingt|trente|quarante|cinquante|soixante) et (?=(?:une?|unième|onze|onzième)(?!\\p{L}))")

    private const val NUMBER = "une?|deux|trois|quatre|cinq|six|sept|huit|neuf|dix|onze|douze|treize|quatorze|quinze|seize|" +
        "vingts?|trente|quarante|cinquante|soixante|cents?|mille"

    private val BETWEEN_NUMBERS = Regex("(?<!\\p{L})($NUMBER) (?=(?:$NUMBER)(?!\\p{L}))")

    /** Words the reform writes with è before a silent e, both ways mapped to the reformed one. */
    private val GRAVE_STEMS = listOf(
        "événement" to "évènement",
        "réglement" to "règlement",
        "sécheresse" to "sècheresse",
        "crémerie" to "crèmerie",
        "allégement" to "allègement",
        "allégrement" to "allègrement",
        "céleri" to "cèleri",
        "empiétement" to "empiètement",
        "abrégement" to "abrègement",
    )
}

/**
 * The other spelling of this card's word, to show beside it:
 * « weekend » on « week-end », « boite » on « boîte », « base-ball » on « baseball ». Null when the
 * 1990 reform leaves the word alone, and for a sentence, which is not a word to look up.
 */
fun Entry.otherSpelling(): String? {
    if (type == EntryType.Sentence || term != term.lowercase()) return null
    return ReformSpelling.other(term)
}
