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

package app.ouilearn.core.places

import app.ouilearn.core.deck.Level
import app.ouilearn.core.gender.NounGender
import kotlin.random.Random
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What stands before a place. The order is the one the answers are shown in. */
@Serializable
enum class PlaceWord(val text: String, val going: Boolean) {
    @SerialName("en") En("en", true),
    @SerialName("au") Au("au", true),
    @SerialName("aux") Aux("aux", true),
    @SerialName("à") A("à", true),
    @SerialName("à la") ALa("à la", true),
    @SerialName("de") De("de", false),
    @SerialName("d'") D("d’", false),
    @SerialName("du") Du("du", false),
    @SerialName("des") Des("des", false),
    @SerialName("de la") DeLa("de la", false),
    ;

    /** The word and [name] as they are written together: « au Sénégal », « d’Italie ». */
    fun before(name: String): String = if (this == D) text + name else "$text $name"
}

/**
 * A country, territory, or province with the word before its name. [article] is null for a name used
 * without one (Cuba, Haïti). [alsoTo] and [alsoFrom] are said too, so they are never wrong.
 * [city] is for a name that a city shares, such as Québec or Luxembourg.
 */
@Serializable
data class Place(
    val id: String,
    val name: String,
    val en: String,
    val level: Level,
    val gender: NounGender,
    @SerialName("in") val to: PlaceWord,
    val from: PlaceWord,
    val article: String? = null,
    @SerialName("also_in") val alsoTo: List<PlaceWord> = emptyList(),
    @SerialName("also_from") val alsoFrom: List<PlaceWord> = emptyList(),
    val city: Boolean = false,
) {
    fun word(going: Boolean): PlaceWord = if (going) to else from
    fun also(going: Boolean): List<PlaceWord> = if (going) alsoTo else alsoFrom

    /** « le Sénégal », « l’Italie », or the name alone. */
    val withArticle: String
        get() = when (article) {
            null -> name
            "l'" -> "l’$name"
            else -> "$article $name"
        }
}

@Serializable
data class PlacesFile(val version: Int, val places: List<Place>)

/** The sentences a place completes, with its verb's meaning. The stored round keeps their names. */
enum class PlaceSentence(val french: String, val going: Boolean) {
    Lives("Ma cousine habite", true),
    Goes("Je vais", true),
    Works("Mon cousin travaille", true),
    Comes("Mon cousin vient", false),
    Returns("Ma cousine revient", false),
}

data class PlaceQuestion(val place: Place, val sentence: PlaceSentence) {
    val going: Boolean get() = sentence.going
    val answer: PlaceWord get() = place.word(going)

    fun accepts(word: PlaceWord): Boolean = word == answer || word in place.also(going)

    /** The whole sentence, with [word] in it. */
    fun sentence(word: PlaceWord = answer): String = "${sentence.french} ${word.before(place.name)}."

    /** What a round is kept by while the page is open. */
    val key: String get() = "${place.id}:${sentence.name}"
}

/** Why a place takes the word it takes. */
enum class PlaceReason {
    Feminine,
    /** Masculine, and starting with a vowel: en Iran. */
    Vowel,
    Masculine,
    /** Masculine although it ends in -e: au Mexique. */
    MasculineInE,
    Plural,
    /** Used without an article, like a city: à Cuba. */
    NoArticle,
    /** Used without an article, and still with en: en Haïti, en Israël. */
    NoArticleEn,
    /** An island whose name keeps its article: à la Barbade. */
    KeepsArticle,
}

/** Picks the questions on countries for Small words, and says why each is right. */
object PlaceTrainer {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): PlacesFile = json.decodeFromString(PlacesFile.serializer(), text)

    fun words(going: Boolean): List<PlaceWord> = PlaceWord.entries.filter { it.going == going }

    fun reason(place: Place): PlaceReason = when {
        place.to == PlaceWord.ALa -> PlaceReason.KeepsArticle
        place.to == PlaceWord.Aux -> PlaceReason.Plural
        place.article == null -> if (place.to == PlaceWord.En) PlaceReason.NoArticleEn else PlaceReason.NoArticle
        place.to == PlaceWord.Au -> if (place.name.endsWith('e')) PlaceReason.MasculineInE else PlaceReason.Masculine
        place.gender == NounGender.Masculine -> PlaceReason.Vowel
        else -> PlaceReason.Feminine
    }

    /**
     * The places a learner at [level] is asked about: those up to it, and never fewer than those up to
     * A2. The A1 countries alone nearly all take en, which would teach nobody to choose.
     */
    fun pool(places: List<Place>, level: Level): List<Place> = places.filter { it.level <= maxOf(level, Level.A2) }

    /**
     * A round of [size] questions, each about another place: [going] to it, or coming from it. En would be right for most of them if they
     * were drawn at random, so each reason gets its share, and half of a share comes from the
     * learner's own [level] when there are enough, or from the hardest there is below it. The places in [asked], those
     * of the rounds before with the latest at the end, wait until there are no others.
     */
    fun round(places: List<Place>, level: Level, going: Boolean, size: Int, random: Random, asked: List<String> = emptyList()): List<PlaceQuestion> {
        val turns = asked.withIndex().associate { (at, id) -> id to at }
        val pool = pool(places, level).shuffled(random).sortedBy { turns[it.id] ?: -1 }
        val hardest = minOf(level, pool.maxOfOrNull { it.level } ?: level)
        val picked = LinkedHashSet<Place>()
        fun take(from: List<Place>, count: Int) {
            val left = from.filter { it !in picked }
            val own = left.filter { it.level == hardest && it.id !in turns }.take((count + 1) / 2)
            picked += (own + (left - own.toSet())).take(count)
        }
        SHARES.forEach { (reasons, share) -> take(pool.filter { reason(it) in reasons }, share * size / 10) }
        take(pool, size - picked.size)
        return picked.shuffled(random).take(size).map { place ->
            PlaceQuestion(place, PlaceSentence.entries.filter { it.going == going }.random(random))
        }
    }

    /** The questions kept by their [PlaceQuestion.key]. */
    fun questions(places: List<Place>, keys: List<String>): List<PlaceQuestion> {
        val byId = places.associateBy { it.id }
        return keys.mapNotNull { key ->
            val place = byId[key.substringBefore(':')] ?: return@mapNotNull null
            val sentence = PlaceSentence.entries.firstOrNull { it.name == key.substringAfter(':') } ?: return@mapNotNull null
            PlaceQuestion(place, sentence)
        }
    }

    /** How many of ten questions go to each reason. The one left over goes to any place. */
    private val SHARES = listOf(
        listOf(PlaceReason.Feminine) to 3,
        listOf(PlaceReason.Vowel, PlaceReason.NoArticleEn) to 1,
        listOf(PlaceReason.Masculine) to 2,
        listOf(PlaceReason.MasculineInE) to 1,
        listOf(PlaceReason.Plural) to 1,
        listOf(PlaceReason.NoArticle, PlaceReason.KeepsArticle) to 1,
    )
}
