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

import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.EnglishVerbGloss

/**
 * One way a card says what a verb means. [infinitive] is the French it belongs to: the card's own
 * verb, or its reflexive for « (s'arrêter) to stop ». [first] marks the card's main meaning, if the
 * verb has it without a preposition. [narrowed] is a wording the card limits, such as "to play (a
 * video)" for lire: it answers « je lis », but "I play" on its own doesn't mean « je lis ». The same
 * goes for a meaning that needs a preposition, « (disposer de) to have ».
 */
data class VerbWording(val infinitive: String, val english: String, val first: Boolean = false, val narrowed: Boolean = false)

/** Reads the meanings on a verb's card: which belong to the verb, and which to a region or a set phrase. */
object VerbSenses {
    private val BRACKET = Regex("""\(([^()]*)\)""")
    private val LEADING = Regex("""^\(([^()]*)\)\s*""")
    private val OTHER_VERB = Regex("""^(se |s'|s’|être )""")
    private val REFLEXIVE = Regex("""^(se |s'|s’)""")

    /** « (ne pas en démordre) to stick to one's guns »: the English is for the negative, so « il démord » means the opposite. */
    private val NEGATED = Regex("""^ne pas """)
    private val VERB_MEANING = Regex("""^(to |can\b|must\b|not to )""", RegexOption.IGNORE_CASE)
    private val LABELS = setOf(
        "informal", "very informal", "slang", "coarse", "vulgar", "humorous", "literary", "formal", "old", "dated",
        "rare", "figurative", "law", "in law", "sport", "climbing", "cosmetics", "wound", "québec", "france", "uk", "us", "canada",
    )

    /** "(of the sun) to rise": who or what the English is about. */
    private val ENGLISH_LIMIT = Regex("""^(of|in|for|with) """)
    private val PREPOSITIONS = setOf("à", "de", "sur", "dans", "avec", "pour", "contre", "vers", "en")

    /** Brackets that leave a wording as wide as it was: "to escape (from)", "to call (someone)". */
    private val OPEN = setOf(
        "someone", "someone's", "somebody", "something", "from", "at", "to", "for", "on", "up", "off", "out", "down", "with", "into",
        "in", "of", "over", "about", "away", "to be",
    )

    /** What a bracket says once « informal, », « informal: » or « , informal » is taken off. */
    private fun unlabelled(bracket: String): String {
        var text = bracket.trim()
        while (true) {
            val cut = text.indexOfFirst { it == ',' || it == ':' }.let { if (it < 0) text.length else it }
            if (text.isEmpty() || text.substring(0, cut).trim().lowercase() !in LABELS) break
            text = text.drop(cut + 1).trim()
        }
        val last = text.lastIndexOf(',')
        return if (last >= 0 && text.substring(last + 1).trim().lowercase() in LABELS) text.substring(0, last).trim() else text
    }

    /**
     * The other verb a sense names as its own: « se dépêcher » in "to hurry (se dépêcher)". A bracket
     * that also gives its English, "to deceive (se leurrer: to delude oneself)", only adds to the sense.
     */
    private fun otherVerb(sense: String): String? =
        BRACKET.findAll(sense).map { unlabelled(it.groupValues[1]) }
            .firstOrNull { OTHER_VERB.containsMatchIn(it) && ':' !in it }

    private fun isNegated(sense: String): Boolean =
        LEADING.find(sense)?.let { NEGATED.containsMatchIn(unlabelled(it.groupValues[1])) } == true

    private fun isVerbMeaning(sense: String): Boolean = VERB_MEANING.containsMatchIn(sense.replace(BRACKET, "").trim())

    /**
     * The first meaning that belongs to the verb as written. « to hurry (se dépêcher) » on the card
     * for dépêcher is the meaning of se dépêcher, and « je dépêche » doesn't mean "I hurry", so
     * senses marked as another verb are skipped; on the card for « se cabrer », « (se cabrer) to
     * rear up » is its own. A sense that isn't a verb in English is skipped too: « (doué) gifted »
     * is the participle's meaning, and "I gifted" is not « je doue ». So is one the card gives for « ne
     * pas … ». With a [region], wordings marked for the other one are left out. Null when no sense is left.
     */
    fun gloss(senses: List<String>, infinitive: String, region: Region): String? {
        val reflexive = isReflexive(infinitive)
        return forRegion(senses, region).firstOrNull { sense ->
            val other = otherVerb(sense)
            isVerbMeaning(sense) && !isNegated(sense) && (other == null || (reflexive && REFLEXIVE.containsMatchIn(other)))
        }
    }

    /** « se gorger » when a sense of [infinitive] is about its reflexive, with a preposition or without: « (se soucier de) to care about ». */
    fun reflexiveOnly(senses: List<String>, infinitive: String): String? {
        val verb = infinitive.trim()
        return senses.asSequence().filter(::isVerbMeaning).mapNotNull(::otherVerb).firstNotNullOfOrNull { reflexiveOf(it, verb) }
    }

    fun isReflexive(infinitive: String): Boolean = REFLEXIVE.containsMatchIn(infinitive.trim())

    /** The verb a card with these [senses] conjugates: « se gorger » for gorger, whose only verb meaning belongs to it, and otherwise [infinitive] itself. */
    fun conjugated(senses: List<String>, infinitive: String): String =
        if (gloss(senses, infinitive, Region.All) != null) infinitive else reflexiveOnly(senses, infinitive) ?: infinitive

    /** The verb of a card's first meaning: « s'asseoir » for asseoir, taught as "(s'asseoir) to sit down" before "to seat". */
    fun taughtFirst(senses: List<String>, infinitive: String): String =
        senses.firstOrNull()?.let(::otherVerb)?.let { reflexiveOf(it, infinitive.trim()) } ?: conjugated(senses, infinitive)

    /** « se soucier » for « se soucier » and « se soucier de » on the card for soucier; null when [other] is anything else. */
    private fun reflexiveOf(other: String, verb: String): String? {
        val se = REFLEXIVE.find(other)?.value ?: return null
        val rest = other.removePrefix(se)
        val withPreposition = rest.startsWith("$verb ") && rest.removePrefix("$verb ").split(", ").all { it in PREPOSITIONS }
        return if (rest == verb || withPreposition) se.replace('’', '\'') + verb else null
    }

    /** [senses] without the wordings a card marks for the other region: "to have dinner (France), to have lunch (Québec)". */
    fun forRegion(senses: List<String>, region: Region): List<String> {
        // « to scold; (se chicaner) to argue » is two senses, on whichever card writes them as one.
        val trimmed = senses.flatMap { split(it, ';') }
        val otherLabel = when (region) {
            Region.France -> "québec"
            Region.Quebec -> "france"
            else -> return trimmed
        }
        fun marks(bracket: String) = bracket.split(',').any { it.trim().lowercase() == otherLabel }
        fun marksAny(bracket: String) = bracket.split(',').any { it.trim().lowercase() in REGIONS }
        return trimmed.mapNotNull { sense ->
            val lead = LEADING.find(sense)?.groupValues?.get(1)
            if (lead != null && marks(lead)) return@mapNotNull null
            // "to complain, to moan (Québec)": the label covers the wordings before it, back to the last label.
            val kept = ArrayList<String>()
            val waiting = ArrayList<String>()
            for (wording in split(sense)) {
                waiting += wording
                val last = BRACKET.findAll(wording).lastOrNull()?.groupValues?.get(1) ?: continue
                if (!marksAny(last)) continue
                if (!marks(last)) kept += waiting
                waiting.clear()
            }
            (kept + waiting).joinToString(", ").ifEmpty { null }
        }
    }

    private val REGIONS = setOf("québec", "france")

    /** "to seat, to sit (a child, a guest)" at its commas outside brackets. */
    private fun split(sense: String, at: Char = ','): List<String> {
        val out = ArrayList<String>()
        var depth = 0
        var start = 0
        sense.forEachIndexed { i, c ->
            when {
                c == '(' -> depth++
                c == ')' -> depth--
                c == at && depth == 0 -> {
                    out += sense.substring(start, i)
                    start = i + 1
                }
            }
        }
        out += sense.substring(start)
        return out.map { it.trim() }.filter { it.isNotEmpty() }
    }

    /** Every wording on the card for [infinitive] that says what a verb means, its reflexive's among them. */
    fun wordings(senses: List<String>, infinitive: String, region: Region): List<VerbWording> {
        val verb = infinitive.trim()
        val base = REFLEXIVE.replace(verb, "")
        val own = gloss(senses, infinitive, region)
        return forRegion(senses, region).filter(::isVerbMeaning).flatMap { sense ->
            val other = otherVerb(sense)
            val belongsTo = if (other == null) verb else reflexiveOf(other, base) ?: return@flatMap emptyList()
            val withPreposition = other != null && other.length > belongsTo.length
            // « (se bourrer) (informal) to get drunk » has two.
            var rest = sense
            val leads = generateSequence { LEADING.find(rest)?.also { rest = rest.removeRange(it.range) }?.groupValues?.get(1)?.let(::unlabelled) }.toList()
            val lead = leads.firstOrNull { it.isNotEmpty() && !ENGLISH_LIMIT.containsMatchIn(it) }.orEmpty()
            val construction = other == null && lead.isNotEmpty()
            if (construction && !(lead.startsWith("$verb ") && lead.removePrefix("$verb ").split(", ").all { it in PREPOSITIONS })) {
                // « (broyer du noir) to be down in the dumps » is not what broyer means.
                return@flatMap emptyList()
            }
            val limited = leads.any { ENGLISH_LIMIT.containsMatchIn(it) }
            split(rest).filter { VERB_MEANING.containsMatchIn(it) }.mapIndexed { i, wording ->
                val limits = BRACKET.findAll(wording).map { unlabelled(it.groupValues[1]) }.any { it.isNotEmpty() && it !in OPEN && base !in it }
                VerbWording(belongsTo, wording, first = sense == own && i == 0 && !construction, narrowed = limits || limited || construction || withPreposition)
            }
        }
    }
}

/**
 * What the verbs of the decks mean, so that a translation counts when the learner words it another
 * way: "I pick up" for « je relève », shown as "I raise", or « il s'arrête » for "he stops".
 */
class VerbMeanings(wordings: List<VerbWording>) {
    private val byVerb: Map<String, List<VerbWording>> = wordings.groupBy { it.infinitive }
    private val byEnglish: Map<String, List<String>> = buildMap<String, LinkedHashSet<String>> {
        for (wording in wordings) {
            // "To play (a video)" is lire, but "I play" doesn't mean « je lis ». A card's first meaning always counts.
            if (wording.narrowed && !wording.first) continue
            EnglishVerbGloss.keys(wording.english).forEach { getOrPut(it) { LinkedHashSet() } += wording.infinitive }
        }
    }.mapValues { it.value.toList() }

    /** Every wording of [infinitive], in the card's order. */
    fun of(infinitive: String): List<String> = byVerb[infinitive].orEmpty().map { it.english }

    /** The other verbs that [gloss], as the drill words it, translates just as well. */
    fun sharing(gloss: String, infinitive: String): List<String> =
        EnglishVerbGloss.keys(gloss).flatMap { byEnglish[it].orEmpty() }.distinct() - infinitive

    companion object {
        val NONE = VerbMeanings(emptyList())

        /**
         * Verbs that share some of their forms: « je suis », « nous croissons », « ils peignent ». The
         * French alone doesn't say which verb is meant, so the English of either is right.
         */
        val SAME_FORMS: Map<String, String> = listOf(
            "être" to "suivre", "aller" to "ailler", "croire" to "croître", "peindre" to "peigner",
            "repeindre" to "repeigner", "fondre" to "fonder", "moudre" to "mouler", "recouvrir" to "recouvrer",
            "surfaire" to "surfer", "pâtir" to "pâtisser", "choir" to "choyer",
        ).flatMap { (a, b) -> listOf(a to b, b to a) }.toMap()
    }
}
