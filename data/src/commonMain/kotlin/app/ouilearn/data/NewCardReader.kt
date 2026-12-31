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

package app.ouilearn.data

import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.DeckRepository.Companion.FREQUENCY_DECK
import app.ouilearn.data.DeckRepository.Companion.QUERY_CHUNK
import app.ouilearn.data.db.ASKED
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.EntryEntity
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.PART_ALL
import app.ouilearn.data.db.PART_PHRASES
import app.ouilearn.data.db.PART_SENTENCES
import app.ouilearn.data.db.PART_WORDS
import app.ouilearn.data.db.StartedCount
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Reads the new cards that can come on the study day from [dayStart] to [dayEnd], in the order they come,
 * each word once: at least as many as there are [places], while there are any.
 *
 * Words in [busy] have a card in the session already, and those in [met] had one today. [spare] is how
 * many of the words read may be taken out again, because they come as easier words.
 */
internal class NewCardReader(
    private val db: OuiDatabase,
    private val settings: Settings,
    private val scope: StudyScope,
    private val dayStart: Long,
    private val dayEnd: Long,
    private val places: Int,
    private val turns: Turns,
    private val spare: Int,
    private val busy: Set<String>,
    private val met: Set<String>,
) {
    private val directions = scope.directions
    private val order = settings.newCardOrder

    /** A word can have a new card in every direction studied, and one that is busy in all but one. */
    private val limit = maxOf(directions.size, 2).let { each -> (places + spare) * each + busy.size * (each - 1) }

    /**
     * The new cards of [topic], or of everything the learner studies for null. In random order each level is
     * shuffled as a whole. Otherwise the frequency words and the expressions and idioms are read apart, each
     * in its own order, and mixed level by level.
     */
    suspend fun read(topic: String?): List<CardEntity> {
        if (order == NewCardOrder.Random) return part(PART_ALL, topic)
        // Each goes through every new card. Both at once is most of what a learner waits for when a session opens.
        val (first, phrases) = coroutineScope {
            val phrases = async { part(PART_PHRASES, topic) }
            part(PART_WORDS, topic) to phrases.await()
        }
        val words = openingFirst(first, topic)
        return if (words.isEmpty() || phrases.isEmpty()) words + phrases else mixed(words, phrases, topic)
    }

    /**
     * The first cards of one [part]. The query stops at a limit, so where one kind of card may have filled it,
     * it is asked again for the kinds that are missing. Those not yet in come after, in the same order.
     */
    private suspend fun part(part: Int, topic: String?): List<CardEntity> {
        suspend fun fresh(sentences: Boolean, among: List<String> = directions) =
            db.cards().fresh(scope, dayStart, dayEnd, limit, order, part, topic, among, sentences)
        val rows = fresh(scope.sentences)
        val full = rows.size >= limit
        // Sentences queued by lessons sort ahead of ordinary words, and only a share of them is taken each day.
        // After a few lessons they could fill the query on their own, leaving no words and not even the ones
        // the learner asked for. So when asked-for cards may have filled it, the words are read without them.
        val crowded = full && scope.sentences && topic == null && part != PART_PHRASES && rows.any { it.priority > 0 }
        val words = if (crowded) fresh(sentences = false) else emptyList()
        // A word that comes back can have two cards here, and a busy one doesn't come today.
        fun short(read: List<CardEntity>, most: Int, kind: (CardEntity) -> Boolean) =
            turns.staggered && read.size >= limit && read.filter { kind(it) && it.entryId !in busy }.distinctBy { it.entryId }.size < most
        // Turning listening cards on makes hundreds of cards of words already met, which could fill
        // the query in the same way.
        val first = listOf(Direction.Recognition.name)
        val unmet = if (short(rows, places) { it.isFirstOfWord }) fresh(scope.sentences, first) else null
        // Sentences that wait would pass for words not met yet, here and in the first rows.
        val hidden = short(words, places) { it.isFirstOfWord } && (unmet == null || unmet.size >= limit && holdSentences(unmet))
        val unmetWords = if (hidden) fresh(sentences = false, first) else emptyList()
        // The other way round, words already met can sit far behind a long list of words asked for, and
        // anywhere in a random order.
        val metShort = listOf(rows, words).any { read -> short(read, turns.forMet) { !it.isFirstOfWord } }
        val met = if (metShort) fresh(sentences = false, directions - first.toSet()) else emptyList()
        return (rows + words + unmet.orEmpty() + unmetWords + met).filter { it.entryId !in busy }.distinctBy { it.entryId }
    }

    /** The first sentences that wait, whatever stands before them in [read]. */
    suspend fun sentences(): List<CardEntity> =
        db.cards().fresh(scope, dayStart, dayEnd, limit, order, PART_SENTENCES).filter { it.entryId !in busy }.distinctBy { it.entryId }

    private suspend fun holdSentences(cards: List<CardEntity>): Boolean =
        cards.map { it.entryId }.chunked(QUERY_CHUNK).any { db.entries().sentencesAmong(it).isNotEmpty() }

    /**
     * By frequency, [words] with those of [OPENING_WORDS] before the ordinary ones. The most frequent words are nearly all
     * verbs and small words. A beginner's first forty have people, food, and places among them, and then the
     * words go on by frequency. The recommended order starts with people, food, and places on its own.
     */
    private suspend fun openingFirst(words: List<CardEntity>, topic: String?): List<CardEntity> {
        if (order != NewCardOrder.ByFrequency) return words
        if (settings.startLevel != Level.A1 || Level.A1 !in settings.levels || EntryType.Word !in settings.types) return words
        if (topic != null || settings.topics.isNotEmpty() || FREQUENCY_DECK !in settings.decks) return words
        if ((started()[Level.A1.name]?.words ?: 0) >= OPENING_WORDS.size) return words
        val opening = db.cards().forEntries(OPENING_WORDS).filter(::canOpen).sortedBy { OPENING_WORDS.indexOf(it.entryId) }
        val ordinary = words.indexOfFirst { it.priority == 0 && !it.entryId.startsWith(DeckRepository.CUSTOM_PREFIX) }.let { if (it < 0) words.size else it }
        return (words.take(ordinary) + opening + words.drop(ordinary)).distinctBy { it.entryId }
    }

    /**
     * The [FIRST_WORDS] a beginner with topics in focus hasn't met, one card a word. The words of those topics come before all
     * others, so « bonjour » would wait until a long topic has been started. Behind these come the ones met on an earlier day, in
     * their other direction, which would wait as long. Random order keeps to chance.
     */
    suspend fun firstWords(): List<CardEntity> {
        if (settings.topics.isEmpty() || order == NewCardOrder.Random) return emptyList()
        if (settings.startLevel != Level.A1 || Level.A1 !in settings.levels) return emptyList()
        val studied = db.entries().getAll(FIRST_WORDS).filter { it.deck in scope.decks && it.type in scope.types && it.region in scope.regions }.mapTo(HashSet()) { it.id }
        val cards = db.cards().forEntries(FIRST_WORDS).filter { it.entryId in studied }
        val started = cards.filter { it.isFirstOfWord && it.introducedAt != null }.mapTo(HashSet()) { it.entryId }
        return cards.filter { it.entryId !in busy && if (turns.staggered && it.entryId in started) isNew(it) else canOpen(it) }
            .sortedWith(compareBy({ it.entryId in started }, { FIRST_WORDS.indexOf(it.entryId) }, { it.direction })).distinctBy { it.entryId }
    }

    private fun canOpen(card: CardEntity): Boolean = isNew(card) && (!turns.staggered || card.isFirstOfWord)

    private fun isNew(card: CardEntity): Boolean =
        card.state == CardState.New && card.flag == Flag.None && card.priority == 0 && card.entryId !in met &&
            card.direction != Direction.Listening && card.direction.name in directions

    /** [words] and [phrases] of each level mixed, going on from what the learner has started ([mixPhrases]). */
    private suspend fun mixed(allWords: List<CardEntity>, corePhrases: List<CardEntity>, topic: String?): List<CardEntity> {
        // « Oui » counts as one of a beginner's first phrases, and so does the one they learnt in setup.
        val early = settings.startLevel == Level.A1 && topic == null && settings.topics.isEmpty()
        val yes = if (early) allWords.filter { it.entryId == SECOND && canOpen(it) } else emptyList()
        val words = allWords - yes.toSet()
        val phrases = if (yes.isEmpty()) corePhrases else afterFirst(corePhrases, yes)
        val cards = words + phrases
        val entries = db.entries().getAll(cards.map { it.entryId }).associateBy { it.id }
        val yesStarted = settings.startLevel == Level.A1 && db.cards().forEntry(SECOND).any { it.introducedAt != null }
        val counts = if (yesStarted) started().mapValues { (level, it) -> if (level == Level.A1.name) it.withPhrase() else it } else started()
        // A topic's words and those asked for are lists of their own, far from the numbers of a whole level.
        val shares = settings.sharesPhrases && topic == null
        // A word that comes back in its other direction is no longer among those left. It would take the turn of one that is.
        val back = if (shares) cards.map { it.entryId }.chunked(QUERY_CHUNK).flatMapTo(HashSet()) { db.cards().touchedAmong(it) } else emptySet()
        val groups = cards.associateWith { group(it, entries[it.entryId], comesBack = it.entryId in back) }
        val counted = if (shares) left(groups.values.filter { it >= ORDINARY_CARDS }.toSet()) else emptyMap()
        val yesGroup = yes.firstOrNull()?.let(groups::getValue)
        val left = counted.mapValues { (group, it) -> if (group == yesGroup) Left(it.words - 1, it.phrases + 1) else it }
        // A beginner's first cards are « bonjour » and « oui », not « être » and « pas ».
        val firstCards = if (settings.startLevel == Level.A1) ORDINARY_CARDS + NOT_MET else null
        return mixPhrases(
            words.sortedBy(groups::getValue), phrases.sortedBy(groups::getValue), settings.phraseEvery, groups::getValue,
            opening = { if (it == firstCards) OPENING_PHRASES else 0 },
            early = { if (levelOf(it) == Level.A1 && it % 2 == NOT_MET) EARLY_CARDS else 0 },
            left = left::get,
        ) { counts[levelOf(it)?.name] ?: Started(0, 0) }
    }

    /** [phrases] with [cards] behind « bonjour », or first of the ordinary ones once that has been met. */
    private fun afterFirst(phrases: List<CardEntity>, cards: List<CardEntity>): List<CardEntity> {
        val hello = phrases.indexOfLast { it.entryId == FIRST_WORDS.first() }
        val at = if (hello >= 0) hello + 1 else phrases.indexOfFirst { it.priority == 0 && !it.entryId.startsWith(DeckRepository.CUSTOM_PREFIX) }.let { if (it < 0) phrases.size else it }
        return phrases.take(at) + cards + phrases.drop(at)
    }

    private fun Started.withPhrase() = Started(words = words - 1, phrases = phrases + 1)

    /**
     * The place of [card] in the mix, lower first: asked for, with a list, or neither; the learner's own; from their
     * level up; its level; and in it, a word that [comesBack] before one not met yet.
     */
    private fun group(card: CardEntity, entry: EntryEntity?, comesBack: Boolean): Int {
        val level = Level.entries.indexOfFirst { it.name == entry?.level }.let { if (it < 0) Level.entries.size else it }
        val asked = when {
            card.priority >= ASKED -> 0
            card.priority > 0 -> 1000
            else -> 2000
        }
        return asked + (if (entry?.custom == true) 0 else 100) + (if (level < settings.startLevel.ordinal) 20 else 0) + 2 * level + (if (comesBack && card.priority == 0) 0 else NOT_MET)
    }

    private fun levelOf(group: Int): Level? = Level.entries.getOrNull(group % 20 / 2)

    /** What each of the [groups] of ordinary cards still has for the learner. */
    private suspend fun left(groups: Set<Int>): Map<Int, Left> {
        val (unmet, back) = groups.partition { it % 2 == NOT_MET }
        fun of(groups: List<Int>, rows: List<StartedCount>) = groups.associateWith { group ->
            val (phrases, words) = rows.filter { it.level == levelOf(group)?.name }.partition { it.phrase }
            Left(words = words.sumOf { it.count }, phrases = phrases.sumOf { it.count })
        }
        fun List<Int>.levels() = mapNotNull { levelOf(it)?.name }
        return of(unmet, db.cards().leftByLevel(scope, unmet.levels())) +
            if (back.isEmpty()) emptyMap() else of(back, db.cards().comingBackByLevel(scope, back.levels(), dayStart, dayEnd))
    }

    private var started: Map<String, Started>? = null

    /** What the learner has started at each level, read once at most. */
    private suspend fun started(): Map<String, Started> = started ?: db.cards().startedByLevel().groupBy { it.level }.mapValues { (_, rows) ->
        Started(words = rows.filterNot { it.phrase }.sumOf { it.count }, phrases = rows.filter { it.phrase }.sumOf { it.count })
    }.also { started = it }

    companion object {
        /** How many of the core deck's cards, phrases and numbers in turn, a new beginner meets before the first frequency word. */
        const val OPENING_PHRASES = 8

        /**
         * How many of the A1 cards have a phrase, number, or small word in every two. After ten days or so, a beginner has the
         * numbers to ten and « où sont les toilettes ? ».
         */
        const val EARLY_CARDS = 150

        /** « Oui » is in the frequency deck, and is dealt with the first phrases, after « bonjour ». */
        private const val SECOND = "lx-oui-adv"

        /** What a beginner says to anyone on the first day. With topics in focus, these take turns with the words of the topics. */
        val FIRST_WORDS = listOf(
            "bonjour", SECOND, "merci", "lx-non-adv", "s-il-vous-plait", "au-revoir", "salut", "je-m-appelle", "comment-ca-va",
            "bienvenue-chez-nous", "excusez-moi",
        )

        /** The first words of a new beginner who takes the most frequent words first ([NewCardOrder.ByFrequency]). */
        val OPENING_WORDS = listOf(
            "etre-verb", "avoir-verb", "homme-noun", "femme-noun", "aller-verb", "maison-noun", "vouloir-verb", "eau-noun", "enfant-noun", "faire-verb",
            "ami-noun", "pain-noun", "manger-verb", "cafe-noun", "boire-verb", "oui-adv", "non-adv", "famille-noun", "ville-noun", "pere-noun",
            "mere-noun", "habiter-verb", "parler-verb", "travail-noun", "aimer-verb", "jour-noun", "voiture-noun", "venir-verb", "rue-noun", "ecole-noun",
            "grand-adj", "petit-adj", "bon-adj", "aujourd-hui-adv", "demain-adv", "temps-noun", "heure-noun", "prendre-verb", "voir-verb", "chat-noun", "chien-noun",
        ).map { "lx-$it" }

        /** The place in the mix of cards that are neither asked for nor the learner's own, before their level is added. */
        private const val ORDINARY_CARDS = 2100

        /** Added to the place of a card whose word the learner hasn't met. */
        private const val NOT_MET = 1
    }
}
