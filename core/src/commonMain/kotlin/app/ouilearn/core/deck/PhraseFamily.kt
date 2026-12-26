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

/** The headings the families are listed under, each for cards of one [type]. */
enum class FamilyGroup(val type: EntryType) {
    /** By a word in the expression: « avoir d'autres chats à fouetter » is an animal one. */
    Mentions(EntryType.Expression),

    /** By what is said with it, whatever its words. */
    About(EntryType.Expression),

    /** Kinds of expressions, and those in no other family. */
    Other(EntryType.Expression),

    /** By what a construction does in the sentence. */
    Does(EntryType.Construction),
}

/**
 * The families phrases are listed and practised by. Every expression and construction of the decks
 * has at least one, as a [tag] on its card, and can have several. families.tsv and
 * construction_groups.tsv in tools/idioms hold them, and tools/apply_families.py writes them on the cards.
 *
 * Browse finds cards by the tags that are [searched]. The others hold everyday words, and would put
 * a whole family before the cards a search for "time" or "love" is after.
 */
enum class PhraseFamily(val tag: String, val group: FamilyGroup, val searched: Boolean = false) {
    Animals("animal idioms", FamilyGroup.Mentions, searched = true),
    Body("body idioms", FamilyGroup.Mentions, searched = true),
    Food("food idioms", FamilyGroup.Mentions, searched = true),
    WeatherAndColours("weather and colour idioms", FamilyGroup.Mentions, searched = true),
    Clothes("clothes idioms", FamilyGroup.Mentions),
    Objects("object idioms", FamilyGroup.Mentions),
    Numbers("number idioms", FamilyGroup.Mentions),
    CoupDe("coup de", FamilyGroup.Mentions, searched = true),
    Greetings("greetings", FamilyGroup.About),
    Reactions("reactions", FamilyGroup.About),
    Feelings("feelings", FamilyGroup.About),
    LoveAndQuarrels("love and quarrels", FamilyGroup.About),
    LooksAndCharacter("looks and character", FamilyGroup.About),
    TalkingAndLies("talking and lies", FamilyGroup.About),
    EffortAndTrouble("effort and trouble", FamilyGroup.About),
    HealthAndSleep("health and sleep", FamilyGroup.About),
    Time("time phrases", FamilyGroup.About),
    WorkAndMoney("work and money", FamilyGroup.About),
    DailyLife("daily life", FamilyGroup.About),
    NewsAndSociety("news and society", FamilyGroup.About),
    Adverbs("adverb phrases", FamilyGroup.Other, searched = true),
    Proverbs("proverbs", FamilyGroup.Other, searched = true),
    Formal("formal phrases", FamilyGroup.Other, searched = true),
    OtherExpressions("everyday idioms", FamilyGroup.Other, searched = true),
    MustAndShould("must and should", FamilyGroup.Does),
    CanAndMay("can and may", FamilyGroup.Does),
    WantingAndFeeling("wanting and feeling", FamilyGroup.Does),
    TryingAndHabits("trying and habits", FamilyGroup.Does),
    MakingThingsHappen("making things happen", FamilyGroup.Does),
    TimeAndStages("time and stages", FamilyGroup.Does),
    IfAndAlthough("if and although", FamilyGroup.Does),
    CauseAndResult("cause and result", FamilyGroup.Does),
    Comparing("comparing", FamilyGroup.Does),
    NoAndOnly("no and only", FamilyGroup.Does),
    OpinionAndDoubt("opinion and doubt", FamilyGroup.Does),
    StressAndQuestions("stress and questions", FamilyGroup.Does),
    EverydayBasics("everyday basics", FamilyGroup.Does),
    ;

    companion object {
        private val byTag = entries.associateBy { it.tag }

        fun of(tag: String): PhraseFamily? = byTag[tag]

        /** The families for cards of [type], or with null all of them. */
        fun listed(type: EntryType?): List<PhraseFamily> = entries.filter { type == null || it.group.type == type }

        /** The families among a card's [tags], in their own order. */
        fun among(tags: Collection<String>): Set<PhraseFamily> = tags.mapNotNull(::of).sorted().toSet()

        /** The [tags] Browse searches. */
        fun searched(tags: List<String>): List<String> = tags.filter { of(it)?.searched != false }
    }
}
