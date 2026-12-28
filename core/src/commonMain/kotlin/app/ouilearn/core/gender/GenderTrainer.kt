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

package app.ouilearn.core.gender

import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import kotlin.random.Random
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** How far an ending can be trusted, measured on the bundled nouns. */
@Serializable
enum class Strength {
    @SerialName("always") Always,
    @SerialName("usually") Usually,
}

@Serializable
enum class NounGender {
    @SerialName("m") Masculine,
    @SerialName("f") Feminine,
}

/**
 * A word that breaks its ending's rule, such as la plage for -age. [level] is set only for the C1 and
 * C2 words (le trampoline, la brebis), which [GenderFile.withExceptions] leaves out unless asked for.
 */
@Serializable
data class RuleBreaker(
    val term: String,
    val gender: NounGender,
    val en: String,
    val fr: String,
    val level: Level? = null,
) {
    val advanced: Boolean get() = level != null && level >= Level.C1
}

/**
 * An ending that points to one gender, with words that show it and the common words that don't.
 * [note] is for an ending that meaning splits better than counting does: -eur is masculine for
 * jobs and machines and feminine for qualities and feelings.
 */
@Serializable
data class EndingRule(
    val ending: String,
    val gender: NounGender,
    val strength: Strength,
    val examples: List<String>,
    val exceptions: List<RuleBreaker> = emptyList(),
    val note: Sense? = null,
)

@Serializable
data class Sense(val en: String, val fr: String)

/** A word whose meaning changes with its gender: le tour (a turn), la tour (a tower). */
@Serializable
data class DoubleGender(val term: String, val masculine: Sense, val feminine: Sense)

@Serializable
data class GenderFile(
    val version: Int,
    val endings: List<EndingRule>,
    val doubles: List<DoubleGender> = emptyList(),
) {
    /** Longest first, so -ment wins over -ent and -tion over -ion. */
    val byLength: List<EndingRule> by lazy { endings.sortedByDescending { it.ending.length } }

    /** The lesson as a learner sees it: without the C1 and C2 exceptions unless [advanced]. */
    fun withExceptions(advanced: Boolean): GenderFile =
        if (advanced) this else copy(endings = endings.map { rule -> rule.copy(exceptions = rule.exceptions.filterNot { it.advanced }) })
}

/** One question in a round. [meaning] is shown under the word; for doubles it decides the answer. */
data class GenderQuestion(
    val id: String,
    val term: String,
    val gender: NounGender,
    val meaning: String,
    val kind: Kind = Kind.Word,
    val level: Level = Level.A1,
) {
    enum class Kind { Word, Exception, Double }
}

/** What an ending says about a word: the rule, and whether this word follows it or breaks it. */
data class Hint(val rule: EndingRule, val follows: Boolean)

object GenderTrainer {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): GenderFile = json.decodeFromString(GenderFile.serializer(), text)

    /**
     * The ending rule for [term], judged on its first word (pomme de terre goes by pomme). In a
     * hyphenated word, a prefix or an adjective in front is passed over, so la demi-heure goes by
     * heure and l'arrière-plan by plan. A verb in front (le porte-monnaie) has no ending rule: see
     * [isVerbCompound].
     */
    fun hint(file: GenderFile, term: String, gender: NounGender): Hint? {
        if (isVerbCompound(term)) return null
        val parts = compoundParts(term)
        // mi- and semi- set the gender themselves: la mi-temps, un semi-remorque.
        if (parts.size > 1 && parts.first() in OWN_GENDER_PREFIXES) return null
        val head = parts.dropLast(1).dropWhile { it in LEADING_WORDS }.firstOrNull() ?: parts.lastOrNull() ?: return null
        val rule = file.byLength.firstOrNull { head.endsWith(it.ending) } ?: return null
        return Hint(rule, follows = rule.gender == gender)
    }

    /** The ending of [day], with exceptions to learn. */
    fun endingOfTheDay(file: GenderFile, day: Long): EndingRule? {
        val shown = COMMON_ENDINGS.mapNotNull { ending -> file.endings.firstOrNull { it.ending == ending && it.exceptions.isNotEmpty() } }
        return if (shown.isEmpty()) null else shown[day.mod(shown.size)]
    }

    /** The endings with exceptions that at least 50 nouns in the decks have, those with the most first. */
    internal val COMMON_ENDINGS = listOf(
        "ion", "ie", "eur", "té", "ment", "on", "age", "t", "teur", "s", "in", "ette", "i", "ure", "er", "l", "ance",
        "ée", "ine", "ence", "ille", "is", "eau", "c", "ot", "an", "d", "ade", "um", "elle", "ière", "nte", "ent", "ise",
    )

    /**
     * True for a noun made of a verb and what it acts on: le porte-monnaie, le lave-vaisselle,
     * l'essuie-glace. These are masculine, whatever the gender of the noun inside (la monnaie).
     */
    fun isVerbCompound(term: String): Boolean {
        val parts = compoundParts(term)
        return parts.size > 1 && parts.first() in VERB_STEMS
    }

    /**
     * Whether Le or la asks [entry] as one of the everyday nouns, for a learner in [region]. Left
     * out: the other region's words, slang and vulgar words, nouns whose note accepts the other gender too (interview), and
     * nouns that change with the person they describe (un ouvrier, une ouvrière), which have no
     * single answer. Those are the nouns in [PERSON_NOUNS], and the masculine nouns spelled like an
     * adjective with its own feminine, listed in [variableAdjectives], apart from the ones that name a
     * thing (le plan, le feu). A
     * feminine noun spelled like an adjective names a thing (la rose, la fin), and so does a noun
     * spelled like a verb or an adverb (le dîner, le bien), unless it is in [SKIPPED_NOUNS] (le
     * peu, la reum). A noun French uses with no article (août, minuit) has no le or la to
     * choose, and one it uses only with l' (l'est, l'anglais) can't show its gender without a wrong « un est ».
     */
    fun asks(entry: Entry, region: Region, variableAdjectives: Set<String>): Boolean {
        if (entry.type != EntryType.Word) return false
        if (entry.region != Region.All && entry.region != region) return false
        if (entry.register in setOf(Register.Slang, Register.Vulgar)) return false
        if (entry.notes?.contains("also accepted", ignoreCase = true) == true) return false
        if (entry.term in SKIPPED_NOUNS || entry.term in PERSON_NOUNS || Articles.takesNone(entry) || (Articles.hidesGender(entry) && !Articles.hasGender(entry))) return false
        return when (entry.gender) {
            Gender.Masculine -> entry.term !in variableAdjectives || entry.term in THING_NOUNS
            Gender.Feminine -> true
            else -> false
        }
    }

    /** Masculine nouns spelled like an adjective with a feminine that name a thing, never a person. */
    private val THING_NOUNS = setOf(
        "abrégé", "actif", "aimant", "ascendant", "baladeur", "barbelé", "bas", "blanc", "bleu", "bon",
        "brouillon", "calculateur", "capital", "carré", "chaud", "clair", "clignotant", "collant", "complet",
        "consommé", "cordial", "courant", "court", "couvert", "croquant", "cuirassé", "décolleté", "découvert",
        "désert", "déshabillé", "différentiel", "digestif", "diminutif", "direct", "droit", "écrit",
        "élévateur", "enregistreur", "explosif", "exposé", "fait", "feu", "final", "fondant", "fort", "franc",
        "froid", "gras", "haut", "immobilier", "impair", "imparfait", "imprévu", "indicateur", "indicatif",
        "infini", "instant", "interdit", "latin", "laxatif", "local", "long", "mal", "manuel", "matériel",
        "mobilier", "moisi", "moral", "mordant", "moteur", "moyen", "négatif", "négligé", "objectif", "parfait",
        "parmesan", "parti", "passé", "personnel", "plan", "plat", "plein", "positif", "postérieur",
        "précédent", "présent", "prêt", "public", "purificateur", "quotidien", "reçu", "réel", "remontant",
        "révélateur", "rond", "salin", "secret", "silencieux", "sous-entendu", "sous-marin", "stabilisateur",
        "stupéfiant", "sujet", "surgelé", "terminal", "vécu", "volant", "vrai",
    )

    /**
     * Masculine nouns for a person that no adjective gives away. A woman is « une serveuse », « une
     * vétérane », or the same word: « une témoin ».
     */
    private val PERSON_NOUNS = setOf(
        "boucher", "chef", "clown", "courtisan", "faucheur", "foreur", "hôte", "jumeau", "maître", "sauveur",
        "serveur", "skipper", "témoin", "tondeur", "vainqueur", "veilleur", "vétéran",
    )

    /**
     * Nouns that would teach a gender nobody needs: grammar words whose use as a noun is rare or
     * fixed (le peu, le tout, le non), a literary sense (la superbe), and verlan (la reum).
     */
    private val SKIPPED_NOUNS = setOf(
        "environ", "mieux", "moi", "moins", "non", "peu", "plus", "reum", "rien", "sortir", "superbe", "tout",
    )

    private fun compoundParts(term: String): List<String> =
        term.trim().lowercase().substringBefore(' ').split('-').filter { it.isNotEmpty() }

    /** Words that start a compound without deciding its gender: the noun after them does. */
    private val LEADING_WORDS = setOf(
        "anti", "après", "arrière", "auto", "avant", "contre", "demi", "entre", "ex", "hors",
        "micro", "non", "plus", "sous", "super", "vice",
        "bas", "basse", "beau", "belle", "court", "faux", "franc", "grand", "grande", "haut", "haute",
        "libre", "longue", "mort", "nouveau", "petit", "petite", "premier", "pur", "sage",
    )

    private val OWN_GENDER_PREFIXES = setOf("mi", "semi")

    /** Verbs that start a compound noun (porte-, lave-, ouvre-), as they are written there. */
    private val VERB_STEMS = setOf(
        "abat", "amuse", "appuie", "attrape", "brise", "cache", "casse", "chasse", "chauffe",
        "compte", "coupe", "couvre", "crève", "croche", "croque", "cure", "démonte", "essuie", "fourre",
        "gagne", "garde", "gratte", "grille", "grippe", "lance", "lave", "lèche", "lève", "marque",
        "monte", "ouvre", "pare", "passe", "pense", "perce", "pèse", "pique", "porte", "pousse",
        "presse", "protège", "rabat", "remue", "rentre", "réveille", "sauve", "serre", "sèche",
        "souffre", "taille", "tire", "tord", "tourne", "traîne", "trompe", "tue", "vide",
    )

    /**
     * True when the word starts with a vowel or h, so le and la would both become l'. A y doesn't
     * count: le yaourt, le yoga.
     */
    fun elides(term: String): Boolean =
        term.trim().firstOrNull()?.lowercaseChar()?.let { it in "aeiouhàâéèêëîïôûüœ" } == true

    /**
     * The word with an article a learner can say aloud: le or la when the article stays whole,
     * un or une before a vowel or h, where l' would hide the gender.
     */
    fun withArticle(term: String, gender: NounGender): String {
        val article = when {
            elides(term) && gender == NounGender.Masculine -> "un "
            elides(term) -> "une "
            gender == NounGender.Masculine -> "le "
            else -> "la "
        }
        return article + term.trim()
    }

    /** Every exception and both senses of every double, as questions. */
    fun specials(file: GenderFile, english: Boolean): List<GenderQuestion> {
        val exceptions = file.endings.flatMap { rule ->
            rule.exceptions.map {
                GenderQuestion("x:${it.term}", it.term, it.gender, if (english) it.en else it.fr, GenderQuestion.Kind.Exception)
            }
        }
        val doubles = file.doubles.flatMap { d ->
            listOf(
                GenderQuestion("d:${d.term}:m", d.term, NounGender.Masculine, if (english) d.masculine.en else d.masculine.fr, GenderQuestion.Kind.Double),
                GenderQuestion("d:${d.term}:f", d.term, NounGender.Feminine, if (english) d.feminine.en else d.feminine.fr, GenderQuestion.Kind.Double),
            )
        }
        return exceptions + doubles
    }

    /**
     * A round of [size] questions (fewer if there aren't enough): about a fifth exceptions, two
     * words that change meaning with gender, and the rest everyday nouns from [pool], which is
     * expected in frequency order. Anything in [missed] comes back first.
     *
     * With [upTo], half of the everyday nouns come from anywhere up to that level instead of the most
     * frequent few hundred, so a learner past the basics meets the less common nouns they get wrong.
     */
    fun round(
        file: GenderFile,
        pool: List<GenderQuestion>,
        missed: Set<String>,
        size: Int,
        random: Random,
        english: Boolean = true,
        upTo: Level? = null,
    ): List<GenderQuestion> {
        val specials = specials(file, english)
        val exceptions = specials.filter { it.kind == GenderQuestion.Kind.Exception }
        val doubles = specials.filter { it.kind == GenderQuestion.Kind.Double }
        val picked = LinkedHashMap<String, GenderQuestion>()
        fun add(items: List<GenderQuestion>, limit: Int) = items.filter { it.id !in picked }.take(limit.coerceAtLeast(0)).forEach { picked[it.id] = it }

        add(exceptions.filter { it.id in missed }.shuffled(random), size / 5)
        add(exceptions.shuffled(random), size / 5 - picked.size)
        // « la mort » is an exception and changes meaning with its gender: once in a round is enough.
        val other = doubles.filter { d -> picked.values.none { it.term == d.term } }
        add(other.filter { it.id in missed }.shuffled(random), if (size >= 10) 2 else 0)
        add(other.shuffled(random), if (size >= 10) 2 - picked.values.count { it.kind == GenderQuestion.Kind.Double } else 0)

        // Words that change meaning with gender are only asked with their meaning, and an exception
        // already in the round isn't asked twice.
        val skip = picked.values.map { it.term.lowercase() }.toSet() + file.doubles.map { it.term.lowercase() }
        val words = pool.filter { it.term.lowercase() !in skip }.distinctBy { it.term.lowercase() }
        add(words.filter { it.id in missed }.shuffled(random), (size - picked.size) / 2)

        // Then, with a level, half of what's left from every noun up to it.
        if (upTo != null) {
            val wider = words.filter { it.level <= upTo && it.id !in picked }.shuffled(random)
            add(wider, (size - picked.size) / 2)
        }

        // Then draw from the most frequent part of the pool, widening it as it runs out.
        var window = minOf(words.size, maxOf(size * 10, 200))
        while (picked.size < size) {
            val candidates = words.take(window).filter { it.id !in picked }
            if (candidates.isEmpty()) {
                if (window >= words.size) break
                window = minOf(words.size, window * 2)
                continue
            }
            val pick = candidates[random.nextInt(candidates.size)]
            picked[pick.id] = pick
        }
        return picked.values.shuffled(random)
    }
}
