/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.core.deck

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class EntryType {
    @SerialName("word") Word,
    @SerialName("expression") Expression,
    @SerialName("construction") Construction,
    @SerialName("idiom") Idiom,
    @SerialName("connector") Connector,
}

@Serializable
enum class Level { A1, A2, B1, B2, C1, C2 }

@Serializable
enum class Register {
    @SerialName("soutenu") Formal,
    @SerialName("courant") Neutral,
    @SerialName("familier") Informal,
    @SerialName("populaire") Slang,
    @SerialName("vulgaire") Vulgar,
    @SerialName("littéraire") Literary,
    @SerialName("technique") Technical,
}

@Serializable
enum class Region {
    @SerialName("all") All,
    @SerialName("fr") France,
    @SerialName("qc") Quebec,
}

@Serializable
enum class Gender {
    @SerialName("m") Masculine,
    @SerialName("f") Feminine,
    @SerialName("mf") Both,
    @SerialName("mpl") MasculinePlural,
    @SerialName("fpl") FemininePlural,
}

@Serializable
data class Example(
    val fr: String,
    val en: String,
    val region: Region = Region.All,
)

@Serializable
data class Alternative(
    val term: String,
    val register: Register? = null,
    val region: Region = Region.All,
    val note: String? = null,
    val gender: Gender? = null,
)

@Serializable
data class Entry(
    val id: String,
    val type: EntryType,
    val level: Level,
    val term: String,
    val en: List<String>,
    val gender: Gender? = null,
    val pos: String? = null,
    val register: Register = Register.Neutral,
    val region: Region = Region.All,
    val definition: String? = null,
    val examples: List<Example> = emptyList(),
    val variants: List<Alternative> = emptyList(),
    val synonyms: List<Alternative> = emptyList(),
    val antonyms: List<Alternative> = emptyList(),
    val notes: String? = null,
    val tags: List<String> = emptyList(),
    val uses: List<String> = emptyList(),
    val rank: Int? = null,
    /**
     * Kept out of every list the app picks words from (new cards, levels, topics, Le or la), so a
     * learner only meets it by searching Browse and adding it. Used for profanity and for entries
     * that aren't words to learn, such as the letter a. Written only when true, so backups and the
     * stored JSON of every other entry stay as they were.
     */
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val unlisted: Boolean = false,
) {
    /**
     * The variant a learner in [region] should produce instead of the headword, or null when the
     * headword is right for them. A word from the other region falls back to a variant used everywhere
     * (char -> voiture), and an everyday register beats a familiar one.
     */
    fun variantFor(region: Region): Alternative? {
        if (region == Region.All || this.region == region) return null
        val usable = variants.filter { it.region == region || (it.region == Region.All && this.region != Region.All) }
        return usable.firstOrNull { it.region == region && it.register.isNeutral() }
            ?: usable.firstOrNull { it.region == Region.All && it.register.isNeutral() }
            // A familiar variant only stands in for a word that isn't already right for the learner: a
            // word from the other region, or one that is itself informal. « Avoir du mal à » is
            // everyday French in Québec too, so it isn't swapped for the familiar « avoir de la misère à ».
            ?: usable.firstOrNull { it.register == Register.Informal && (this.region != Region.All || this.register != Register.Neutral) }
    }

    fun termFor(region: Region): String = variantFor(region)?.term ?: term

    fun genderFor(region: Region): Gender? = variantFor(region).let { if (it == null) gender else it.gender }

    fun registerFor(region: Region): Register = variantFor(region).let { if (it == null) register else it.register ?: Register.Neutral }

    fun regionFor(region: Region): Region = variantFor(region)?.region ?: this.region

    fun examplesFor(region: Region, includeOther: Boolean): List<Example> =
        examples.filter { includeOther || it.region == Region.All || it.region == region || region == Region.All }
}

private fun Register?.isNeutral() = this == null || this == Register.Neutral

@Serializable
data class Deck(
    val id: String,
    val version: Int,
    val name: String,
    val license: String,
    val entries: List<Entry>,
    val topics: List<Topic> = emptyList(),
)

/** Titles are English, with an optional French version for the French interface. */
@Serializable
data class Topic(
    val id: String,
    val title: String,
    val summary: String,
    val entries: List<String>,
    @SerialName("title_fr") val titleFr: String? = null,
    @SerialName("summary_fr") val summaryFr: String? = null,
) {
    fun title(french: Boolean): String = if (french) titleFr ?: title else title
    fun summary(french: Boolean): String = if (french) summaryFr ?: summary else summary
}

@Serializable
data class Situation(
    val id: String,
    val title: String,
    val prompt: String,
    @SerialName("title_fr") val titleFr: String? = null,
    @SerialName("prompt_fr") val promptFr: String? = null,
    /** The folder this situation is listed under on the Say it screen. */
    val group: String? = null,
) {
    fun title(french: Boolean): String = if (french) titleFr ?: title else title
    fun prompt(french: Boolean): String = if (french) promptFr ?: prompt else prompt
}

@Serializable
data class SituationGroup(
    val id: String,
    val title: String,
    @SerialName("title_fr") val titleFr: String? = null,
) {
    fun title(french: Boolean): String = if (french) titleFr ?: title else title
}

@Serializable
data class SituationList(
    val version: Int,
    val situations: List<Situation>,
    val groups: List<SituationGroup> = emptyList(),
)

@Serializable
data class DeckFile(val id: String, val file: String, val version: Int)

@Serializable
data class DeckIndex(val decks: List<DeckFile>)
