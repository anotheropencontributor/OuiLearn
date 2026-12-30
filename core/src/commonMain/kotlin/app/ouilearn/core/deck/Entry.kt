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

package app.ouilearn.core.deck

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What kind of card an entry is. Idioms are filed with expressions from 1.0.0-rc.17: [Idiom] stays
 * only so cards, settings and backups saved before then still read, and counts as [Expression].
 */
@Serializable
enum class EntryType {
    @SerialName("word") Word,
    @SerialName("expression") Expression,
    @SerialName("construction") Construction,
    @SerialName("idiom") Idiom,
    @SerialName("connector") Connector,

    /**
     * A key sentence from a lesson (deck/sentences.json). It is unlisted, so it joins the new cards
     * only when its lesson is passed, and it isn't a word: it stays out of the word counts.
     */
    @SerialName("sentence") Sentence,
    ;

    /** The type a learner sees and picks: [Idiom] is shown, filtered and studied as [Expression]. */
    val category: EntryType get() = if (this == Idiom) Expression else this

    companion object {
        /** The types offered in Settings, setup, Browse and a new card, in that order. */
        val categories: List<EntryType> = listOf(Word, Expression, Construction, Connector)

        /** The types studied from the word lists, which a learner picks among: all but [Sentence]. */
        val studied: Set<EntryType> = entries.toSet() - Sentence
    }
}

/**
 * Types as read from settings or a backup: one saved before idioms were filed with expressions keeps
 * the merged type if it had either, so nobody loses cards they studied.
 */
fun Set<EntryType>.withIdiomsMerged(): Set<EntryType> =
    if (EntryType.Expression in this || EntryType.Idiom in this) this + EntryType.Expression + EntryType.Idiom else this

/** Types as picked on screen, where only [EntryType.Expression] is offered: [EntryType.Idiom] follows it. */
fun Set<EntryType>.idiomsFollowExpressions(): Set<EntryType> =
    if (EntryType.Expression in this) this + EntryType.Idiom else this - EntryType.Idiom

@Serializable
enum class Level { A1, A2, B1, B2, C1, C2 }

/** This level and the one below it: what a learner at this level still gets wrong, without what they have known for years. */
val Level.near: Set<Level> get() = setOf(this, Level.entries[maxOf(ordinal - 1, 0)])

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
    @SerialName("fpl") FemininePlural;

    /** Whether the noun's title is a plural: « les vacances ». */
    val plural: Boolean get() = this == MasculinePlural || this == FemininePlural
}

@Serializable
data class Example(
    val fr: String,
    val en: String,
    val region: Region = Region.All,
)

/**
 * Another way to say an entry: a variant, a synonym or an antonym. A different word or expression has
 * a card of its own where it is one to learn, and [card] is that card's ID. One without is only shown
 * here: another spelling or form of the word, a plain paraphrase, or a word no card teaches.
 */
@Serializable
data class Alternative(
    val term: String,
    val register: Register? = null,
    val region: Region = Region.All,
    val note: String? = null,
    val gender: Gender? = null,
    /** Written only when there is one, like [Entry.unlisted]. */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val card: String? = null,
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
     * The card's place in the recommended order of new cards, from 1 within its level. The core deck
     * is counted apart from the other decks, because the app takes from both in turn. Only bundled
     * cards that come on their own have one, and it is written only then.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val place: Int? = null,
    /**
     * Kept out of every list the app picks words from (new cards, levels, topics, Le or la), so a
     * learner only meets it by searching Browse and adding it. Used for profanity and for entries
     * that aren't words to learn, such as the letter a. Written only when true, so backups and the
     * stored JSON of every other entry stay as they were.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val unlisted: Boolean = false,
    /**
     * An [unlisted] word that is only too rare to be studied unasked. A synonym or an opposite on
     * another card opens it, which one kept out for what it means never does. Written only when true.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val rare: Boolean = false,
    /**
     * The feminine of a person or animal noun that has no card of its own (amie on ami, autrice then
     * auteure on auteur), most usual first. Such a card has the gender [Gender.Both]: the masculine
     * term takes le, the feminine la. The card of a language is masculine, and has the feminine of the
     * adjective it also is (anglaise on anglais). Written only when there is one, like [unlisted].
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val feminine: List<String> = emptyList(),
    /**
     * The other word of a pair whose masculine and feminine have a card each: « une rousse » on « un roux ».
     * A word can have two, as « une fille » has « un garçon » and « un fils ». They are only shown and opened,
     * and change nothing in how an answer is marked. Written only when there is one, like [unlisted].
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val counterparts: List<Alternative> = emptyList(),
    /**
     * Vulgar or sexual meanings the word has beside the everyday ones in [en] (brouter: "to perform
     * cunnilingus"). They are apart from [en] so that nothing shows one by accident: only what asks for
     * [meanings] with **Show explicit meanings** on does. Written only when there is one, like [unlisted].
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val explicit: List<String> = emptyList(),
    /**
     * Whether the card says that it has [explicit] meanings while they are hidden: only for a word
     * someone could embarrass themselves with. Written only when true, like [unlisted].
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val explicitWarning: Boolean = false,
    /**
     * What a typed card takes for its [explicit] meanings: those the word has by itself, not only in a set
     * phrase (« caisse » in « lâcher une caisse »), and slang for them. The card never shows this list, and
     * only an answer typed as it is written here counts. Written only when there is one, like [unlisted].
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val explicitAnswers: List<String> = emptyList(),
    /**
     * English answers a typed card takes besides [en] and doesn't show: a fair way to say a meaning
     * that the card words more exactly ("van" on fourgonnette, "small van"). They are written in the
     * notation of [en]. Written only when there is one, like [unlisted].
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val accept: List<String> = emptyList(),
    /**
     * Whether the front of a French to English card shows an example under the word: one spelled like a
     * more common word (« avec » for "with it"), or that lives only in a phrase (« clin »). Without it,
     * the front has two right answers, or none. Written only when true, like [unlisted].
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val frontExample: Boolean = false,
) {
    /** What the word means, with its [explicit] meanings last when they are to be [shown][showExplicit]. */
    fun meanings(showExplicit: Boolean): List<String> = if (showExplicit) en + explicit else en

    /** The one region where the word has its [explicit] meanings (gosse in Québec), or all of them. */
    val explicitRegion: Region
        get() = when {
            explicit.isEmpty() -> Region.All
            explicit.all { it.startsWith("(Québec") } -> Region.Quebec
            explicit.all { it.startsWith("(France") } -> Region.France
            else -> Region.All
        }

    /**
     * The headword with its feminine, as a card or a list shows it: « ami / amie », « auteur / autrice
     * (auteure) ». The screen spaces the slash the French way (« ami/amie »).
     */
    fun shownTerm(): String {
        if (feminine.isEmpty()) return term
        return "$term / ${feminine.first()}" + feminine.drop(1).joinToString("") { " ($it)" }
    }

    /** Whether [feminine] is the adjective's and the noun itself is only masculine, as for a language: « l'anglais », « une amie anglaise ». */
    val hasFeminineAsAdjective: Boolean get() = feminine.isNotEmpty() && gender == Gender.Masculine

    /**
     * The gender [form] of this noun takes: feminine for one of its [feminine] forms, masculine for
     * the term of a noun that has them, and the card's gender otherwise. An adjective has none.
     */
    fun genderOf(form: String, gender: Gender? = this.gender): Gender? = when {
        feminine.isEmpty() || gender == null -> gender
        feminine.any { it.equals(form, ignoreCase = true) } -> Gender.Feminine
        else -> Gender.Masculine
    }

    /**
     * The examples a learner in [region] sees, the other region's among them with [includeOther]. A card
     * of the other region's word keeps its own examples either way: they show the word it teaches.
     */
    fun examplesFor(region: Region, includeOther: Boolean): List<Example> =
        examples.filter { includeOther || it.region == Region.All || it.region == region || it.region == this.region || region == Region.All }
}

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

/** The situations with [least] of their expressions or more near [level], or all of them when none has. */
fun Map<Situation, List<Entry>>.near(level: Level, least: Int): Set<Situation> =
    filterValues { entries -> entries.count { it.level in level.near } >= least }.keys.ifEmpty { keys }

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

/** The entry's own word written another way: « à coup de » on the card « à coups de ». A variant with a card is another word. */
val List<Alternative>.otherForms: List<String> get() = filter { it.card == null }.map { it.term }
