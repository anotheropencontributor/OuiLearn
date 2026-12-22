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

package app.ouilearn.core.routine

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Something a routine can ask for each day, counted from the start of the study day. */
@Serializable
enum class RoutineKind {
    /** Flashcard reviews. Its target is the daily goal, so the two never disagree. */
    Reviews,

    /** New words started. Its target is the number of new cards a day. */
    NewWords,

    /** Right answers in Le or la. */
    LeOuLa,

    /** Right answers in Conjugation. */
    Conjugation,

    /** Right answers in the Expressions and idioms trainer. */
    Expressions,

    /** Right answers in the Constructions trainer. */
    Constructions,

    /** Right answers in the Linking words trainer. */
    LinkingWords,

    /** Lessons finished. */
    Lessons,

    /** Texts opened in Reading. */
    Readings,

    /** Rounds of Common mistakes. */
    Mistakes,

    /** Phrases practised from Situations. */
    Situations,
    ;

    /** Reviews and new words take their target from the study settings. */
    val linked: Boolean get() = this == Reviews || this == NewWords

    val maxTarget: Int
        get() = when (this) {
            Reviews -> 10_000
            NewWords -> 1_000
            LeOuLa, Conjugation, Expressions, Constructions, LinkingWords -> 500
            Lessons, Readings, Mistakes, Situations -> 20
        }

    /** What a learner adding this item starts from. */
    val suggested: Int
        get() = when (this) {
            Reviews -> 25
            NewWords -> 15
            LeOuLa -> 25
            Conjugation -> 20
            Expressions, Constructions, LinkingWords -> 10
            Lessons, Readings -> 1
            Mistakes, Situations -> 2
        }
}

@Serializable
data class RoutineItem(val kind: RoutineKind, val target: Int = kind.suggested)

/** A long-term goal, counted over all time. */
@Serializable
enum class GoalKind {
    /** Cards past their first steps: young, mature or marked as known. */
    CardsLearned,

    /** Days in a row with the daily goal met. */
    StreakDays,

    /** Lessons finished at least once. */
    Lessons,

    /** Texts read in Reading. */
    Readings,

    /** Flashcard reviews ever. */
    Reviews,

    /** Days the whole routine was done. */
    RoutineDays,

    /** Words the learner knows, each counted once whatever its cards. */
    WordsKnown,
    ;

    /** Goals on cards from earlier versions stay, but a new one counts words. */
    val offered: Boolean get() = this != CardsLearned

    val suggested: Int
        get() = when (this) {
            CardsLearned, WordsKnown -> 1_000
            StreakDays -> 30
            Lessons -> 20
            Readings -> 10
            Reviews -> 5_000
            RoutineDays -> 50
        }

    val maxTarget: Int get() = 1_000_000
}

@Serializable
data class LongGoal(val kind: GoalKind, val target: Int = kind.suggested)

/**
 * The learner's routine: what to do on each study day, on which days of the week, and goals that
 * take months. Days are ISO numbers, 1 for Monday to 7 for Sunday.
 */
@Serializable
data class Routine(
    val enabled: Boolean = true,
    val days: Set<Int> = ALL_DAYS,
    val items: List<RoutineItem> = DEFAULT_ITEMS,
    val goals: List<LongGoal> = emptyList(),
    /** Reminders only on routine days, saying what is left of the routine. */
    val remindOnRoutineDaysOnly: Boolean = true,
    /** Confetti once a day when the whole routine is done (the app-wide celebrations switch also applies). */
    val confetti: Boolean = true,
) {
    fun isRoutineDay(isoDay: Int): Boolean = isoDay in days

    /**
     * The same routine with reviews and new words set to the study settings, the one place they're
     * kept. New words ask for no more than [newLeft], the words today can still give, when known.
     */
    fun withLinked(dailyGoal: Int, newPerDay: Int, newLeft: Int = Int.MAX_VALUE): Routine = copy(
        items = items.map {
            when (it.kind) {
                RoutineKind.Reviews -> it.copy(target = dailyGoal)
                RoutineKind.NewWords -> it.copy(target = minOf(newPerDay, newLeft.coerceAtLeast(0)))
                else -> it
            }
        },
    )

    /** Every number in range, each kind at most once, at least one day. */
    fun sanitized(): Routine = copy(
        days = days.filter { it in 1..7 }.toSet().ifEmpty { ALL_DAYS },
        items = items.distinctBy { it.kind }.map { it.copy(target = it.target.coerceIn(if (it.kind == RoutineKind.NewWords) 0 else 1, it.kind.maxTarget)) },
        goals = goals.distinctBy { it.kind }.take(MAX_GOALS).map { it.copy(target = it.target.coerceIn(1, it.kind.maxTarget)) },
    )

    fun status(counts: Map<RoutineKind, Int>, isoDay: Int): RoutineStatus = RoutineStatus(
        items = items.map { ItemStatus(it, (counts[it.kind] ?: 0).coerceAtLeast(0)) },
        routineDay = enabled && isRoutineDay(isoDay),
    )

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        val ALL_DAYS: Set<Int> = (1..7).toSet()
        // The daily goal, as before routines existed. The learner adds the rest.
        val DEFAULT_ITEMS = listOf(RoutineItem(RoutineKind.Reviews))
        const val MAX_GOALS = 4

        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

        /**
         * A routine saved by this or another version. Items and goals of a kind this version doesn't
         * know, from a backup made by a later one, are left out and the rest kept. Anything else
         * unreadable gives the default routine.
         */
        fun decode(text: String?): Routine =
            if (text.isNullOrBlank()) Routine()
            else runCatching { json.decodeFromJsonElement(serializer(), knownKindsOnly(json.parseToJsonElement(text))) }.getOrNull()?.sanitized() ?: Routine()

        private val ITEM_KINDS = RoutineKind.entries.map { it.name }.toSet()
        private val GOAL_KINDS = GoalKind.entries.map { it.name }.toSet()

        private fun knownKindsOnly(element: JsonElement): JsonElement {
            val routine = element as? JsonObject ?: return element
            val fields = routine.toMutableMap()
            (routine["items"] as? JsonArray)?.let { items ->
                val kept = items.filter { it.kind() in ITEM_KINDS }
                // Left with none it knows, the routine starts from the usual item rather than from nothing.
                if (kept.isEmpty() && items.isNotEmpty()) fields.remove("items") else fields["items"] = JsonArray(kept)
            }
            (routine["goals"] as? JsonArray)?.let { goals -> fields["goals"] = JsonArray(goals.filter { it.kind() in GOAL_KINDS }) }
            return JsonObject(fields)
        }

        private fun JsonElement.kind(): String? = ((this as? JsonObject)?.get("kind") as? JsonPrimitive)?.takeIf { it.isString }?.content

        /** ISO day of the week of an epoch day: 1970-01-01 was a Thursday. */
        fun isoDayOf(epochDay: Long): Int = (((epochDay + 3) % 7 + 7) % 7).toInt() + 1
    }
}

data class ItemStatus(val item: RoutineItem, val done: Int) {
    val complete: Boolean get() = done >= item.target
    val left: Int get() = (item.target - done).coerceAtLeast(0)
    val fraction: Float get() = if (item.target <= 0) 1f else (done.toFloat() / item.target).coerceIn(0f, 1f)
}

data class RoutineStatus(val items: List<ItemStatus>, val routineDay: Boolean) {
    /** Done when it is a routine day and every item is met. A routine with nothing in it is never done. */
    val complete: Boolean get() = routineDay && items.isNotEmpty() && items.all { it.complete }
    val remaining: List<ItemStatus> get() = items.filterNot { it.complete }
    val fraction: Float get() = if (items.isEmpty()) 0f else items.map { it.fraction }.average().toFloat()
}

/**
 * Routine days done in a row, ending today or, while today's routine isn't done yet, yesterday.
 * Rest days (days not in the routine) neither count nor break the run.
 */
fun routineStreak(doneDays: Set<Long>, today: Long, days: Set<Int>): Int {
    if (days.isEmpty()) return 0
    var cursor = if (today in doneDays) today else today - 1
    var run = 0
    var looked = 0
    while (looked < 3_660) {
        looked++
        if (Routine.isoDayOf(cursor) !in days) {
            cursor--
            continue
        }
        if (cursor !in doneDays) break
        run++
        cursor--
    }
    return run
}

/** How far a long-term goal is, given the learner's totals. */
data class GoalProgress(val goal: LongGoal, val value: Int) {
    val complete: Boolean get() = value >= goal.target
    val fraction: Float get() = (value.toFloat() / goal.target.coerceAtLeast(1)).coerceIn(0f, 1f)
}

fun Routine.goalProgress(totals: Map<GoalKind, Int>): List<GoalProgress> =
    goals.map { GoalProgress(it, (totals[it.kind] ?: 0).coerceAtLeast(0)) }
