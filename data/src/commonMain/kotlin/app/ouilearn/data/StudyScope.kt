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

import app.ouilearn.core.deck.Level
import app.ouilearn.data.db.AMONG_HAND_WRITTEN
import app.ouilearn.data.db.AMONG_LEVELS
import app.ouilearn.data.db.AMONG_MET
import app.ouilearn.data.db.CardDao
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.EasyWord
import app.ouilearn.data.db.LevelCount
import app.ouilearn.data.db.LevelProgress
import app.ouilearn.data.db.PART_PHRASES
import app.ouilearn.data.db.PART_SENTENCES
import app.ouilearn.data.db.StartedCount
import app.ouilearn.data.db.Upcoming
import kotlinx.coroutines.flow.Flow

/**
 * What the learner studies, by their [settings], in the form the queries ask for it. Every count and
 * every session reads cards through one of the functions below, so Today can't promise twelve cards
 * where the session has eleven because one of them left a setting out.
 */
class StudyScope(settings: Settings) {
    val directions: List<String> = settings.studyDirections.map { it.name }
    val levels: List<String> = settings.levels.map { it.name }
    val types: List<String> = settings.types.map { it.name }
    val regions: List<String> = settings.regionsToStudy.map { it.name }
    val region: String = settings.region.name
    val decks: List<String> = settings.decksToStudy
    val topics: List<String> = settings.topics.toList()
    val startLevel: String = settings.startLevel.name

    /** [levels] in the order their new cards come: the learner's own level and those above it, then the easier ones. */
    val levelsInTurn: List<String> = levels.sorted().partition { it >= startLevel }.let { (own, easier) -> own + easier }
    val includeMastered: Boolean = settings.reviewMastered

    /** A word's second direction waits for a day after its first. */
    val staggered: Boolean = settings.staggerDirections && settings.directions == StudyDirections.Both

    /** Sentences from lessons and mistakes are among the new cards. */
    val sentences: Boolean = settings.lessonCards
}

suspend fun CardDao.learning(scope: StudyScope, until: Long, dayStart: Long, topic: String? = null): List<CardEntity> =
    learning(until, dayStart, scope.directions, scope.regions, scope.includeMastered, topic)

suspend fun CardDao.due(scope: StudyScope, until: Long, dayStart: Long, limit: Int, topic: String? = null): List<CardEntity> =
    due(until, dayStart, scope.directions, scope.regions, scope.includeMastered, topic, limit)

fun CardDao.observeLearningCount(scope: StudyScope, until: Long, dayStart: Long): Flow<Int> =
    observeLearningCount(until, dayStart, scope.directions, scope.regions, scope.includeMastered)

fun CardDao.observeLearningDue(scope: StudyScope, until: Long, dayStart: Long): Flow<List<Long>> =
    observeLearningDue(until, dayStart, scope.directions, scope.regions, scope.includeMastered)

fun CardDao.observeDueWordCount(scope: StudyScope, until: Long, dayStart: Long): Flow<Int> =
    observeDueWordCount(until, dayStart, scope.directions, scope.regions, scope.includeMastered)

fun CardDao.observeUpcoming(scope: StudyScope, last: Long, until: Long, dayStart: Long): Flow<List<Upcoming>> =
    observeUpcoming(last, until, dayStart, scope.directions, scope.regions, scope.includeMastered)

/**
 * New cards, the ones asked for first. [directions] can narrow the learner's own, and [sentences] leave the sentences out.
 *
 * They come level by level, so the first level is read alone, and the others only when it has fewer than
 * [limit]: a session of fifteen new words needn't sort the twenty thousand there are.
 */
suspend fun CardDao.fresh(
    scope: StudyScope,
    dayStart: Long,
    dayEnd: Long,
    limit: Int,
    order: NewCardOrder,
    part: Int,
    topic: String? = null,
    directions: List<String> = scope.directions,
    sentences: Boolean = scope.sentences,
): List<CardEntity> {
    suspend fun read(among: Int, near: List<String> = emptyList()) = fresh(
        directions = directions,
        levels = scope.levels,
        types = scope.types,
        regions = scope.regions,
        region = scope.region,
        decks = scope.decks,
        topics = scope.topics,
        topic = topic,
        startLevel = scope.startLevel,
        among = among,
        near = near,
        staggered = scope.staggered,
        dayStart = dayStart,
        dayEnd = dayEnd,
        random = order == NewCardOrder.Random,
        recommended = order == NewCardOrder.ByLevel,
        part = part,
        limit = limit,
        sentences = sentences,
    )
    // A word's other directions come after its first, and the core deck is small.
    if (scope.staggered && Direction.Recognition.name !in directions) return read(AMONG_MET)
    if (part == PART_PHRASES) return read(AMONG_HAND_WRITTEN)
    // A sentence only comes once it was asked for, and those cards are looked at whatever the levels.
    if (part == PART_SENTENCES) return read(AMONG_LEVELS)
    val levels = scope.levelsInTurn
    // Every card of a topic is read at once, whatever its level.
    if (topic == null) for (count in 1..minOf(2, levels.size - 1)) read(AMONG_LEVELS, levels.take(count)).let { if (it.size >= limit) return it }
    return read(AMONG_LEVELS, levels)
}

/**
 * How many words a session could start on the day from [dayStart] to [dayEnd], counted up to [limit].
 * With [besideReviews], those with a card to review that day are left out, as in a session that has both, and
 * those with a card in its learning steps always are.
 */
fun CardDao.observeFreshCount(scope: StudyScope, dayStart: Long, dayEnd: Long, limit: Int, besideReviews: Boolean): Flow<Int> =
    observeFreshCount(scope, dayStart, dayEnd, dueBefore = if (besideReviews) dayEnd else 0, stepsBefore = dayEnd, limit, scope.staggered)

/**
 * 1 while any new card is left at all, else 0: the one direction of a word a day, and the second
 * direction coming a day after the first, only hold cards back until tomorrow.
 */
fun CardDao.observeAnyFresh(scope: StudyScope): Flow<Int> =
    observeFreshCount(scope, dayStart = Long.MAX_VALUE, dayEnd = Long.MAX_VALUE, dueBefore = 0, stepsBefore = 0, limit = 1, staggered = false)

private fun CardDao.observeFreshCount(
    scope: StudyScope,
    dayStart: Long,
    dayEnd: Long,
    dueBefore: Long,
    stepsBefore: Long,
    limit: Int,
    staggered: Boolean,
): Flow<Int> = observeFreshCount(
    directions = scope.directions,
    levels = scope.levels,
    types = scope.types,
    regions = scope.regions,
    decks = scope.decks,
    topics = scope.topics,
    staggered = staggered,
    dayStart = dayStart,
    dayEnd = dayEnd,
    dueBefore = dueBefore,
    stepsBefore = stepsBefore,
    includeMastered = scope.includeMastered,
    sentences = scope.sentences,
    limit = limit,
)

suspend fun CardDao.practice(scope: StudyScope, topic: String, limit: Int): List<CardEntity> =
    practice(topic, scope.directions, scope.regions, limit)

suspend fun CardDao.practiceKnown(scope: StudyScope, direction: Direction, justSince: Long, dayStart: Long, until: Long, limit: Int): List<CardEntity> =
    practiceKnown(direction.name, scope.directions, scope.regions, scope.includeMastered, justSince, dayStart, until, limit)

/**
 * Easier words not sorted yet, the likeliest gaps first: the level just below, starting with its
 * rarest words ([Triage.inTurn]). Someone who knows those knows « bonjour » too.
 *
 * With [asNewCards] they are only of the card types studied, like any new card. Sorting goes through every type.
 */
suspend fun CardDao.untriaged(scope: StudyScope, limit: Int, asNewCards: Boolean = false): List<String> {
    val found = mutableListOf<String>()
    for (level in Level.entries.map { it.name }.filter { it < scope.startLevel }.sortedDescending()) {
        if (found.size >= limit) break
        val words = easierWords(level, scope.decks, scope.topics, scope.regions, scope.region)
        Triage.inTurn(words).filter { it.untouched && (!asNewCards || it.type in scope.types) }.mapTo(found) { it.id }
    }
    return found.take(limit)
}

suspend fun CardDao.untriagedWords(scope: StudyScope): List<EasyWord> =
    untriagedWords(scope.startLevel, scope.decks, scope.topics, scope.regions)

fun CardDao.observeUntriaged(scope: StudyScope): Flow<Int> =
    observeUntriaged(scope.startLevel, scope.decks, scope.topics, scope.regions)

suspend fun CardDao.leftByLevel(scope: StudyScope, levels: List<String>): List<StartedCount> =
    leftByLevel(levels, scope.types, scope.regions, scope.decks, scope.topics)

suspend fun CardDao.comingBackByLevel(scope: StudyScope, levels: List<String>, dayStart: Long, dayEnd: Long): List<StartedCount> =
    comingBackByLevel(levels, scope.directions, scope.types, scope.regions, scope.decks, scope.topics, dayStart, dayEnd)

suspend fun CardDao.levelStarted(scope: StudyScope, level: String): LevelCount = levelStarted(level, scope.regions, scope.types, scope.decks)

fun CardDao.observeLevelProgress(scope: StudyScope): Flow<List<LevelProgress>> = observeLevelProgress(scope.regions, scope.types, scope.decks)
