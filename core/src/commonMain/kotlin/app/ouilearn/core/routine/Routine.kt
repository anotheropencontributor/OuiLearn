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

import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.TenseGroup
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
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

    /** Right answers in Small words. */
    SmallWords,

    /** Right answers in Which tense?. */
    WhichTense,

    /** Lessons finished. */
    Lessons,

    /** Texts opened in Reading. */
    Readings,

    /** Those of them that are about culture. */
    Culture,

    /** Rounds of Common mistakes. */
    Mistakes,

    /** Phrases practised from Situations. */
    Situations,

    /** Words of one topic answered, in study or in free practice. */
    Topic,

    /** One lesson, until it is passed. */
    NamedLesson,

    /** One text, until it is marked as read. */
    NamedText,
    ;

    /** Asks for one thing, once, instead of an amount each day. It stays until it is done, and the streak never waits for it. */
    val named: Boolean get() = this == NamedLesson || this == NamedText

    /** Can be narrowed by [RoutineItem.of], and asks for any of them without it. */
    val takesOf: Boolean get() = this == Conjugation || this == SmallWords || this == WhichTense

    /** Says nothing without [RoutineItem.of], so a list of kinds to add can't offer it. */
    val needsOf: Boolean get() = this == Topic || named

    /** Reviews and new words take their target from the study settings. */
    val linked: Boolean get() = this == Reviews || this == NewWords

    val maxTarget: Int
        get() = when (this) {
            Reviews -> 10_000
            NewWords -> 1_000
            LeOuLa, Conjugation, Expressions, Constructions, LinkingWords, SmallWords, WhichTense -> 500
            Lessons, Readings, Culture, Mistakes, Situations -> 20
            Topic -> 200
            NamedLesson, NamedText -> 1
        }

    /** What a learner adding this item starts from. */
    val suggested: Int
        get() = when (this) {
            Reviews -> 25
            NewWords -> 15
            LeOuLa -> 25
            Conjugation -> 20
            Expressions, Constructions, LinkingWords, SmallWords, WhichTense, Topic -> 10
            Lessons, Readings, Culture, NamedLesson, NamedText -> 1
            Mistakes, Situations -> 2
        }
}

/**
 * What a step of a routine asks for, without how much: a kind of practice, narrowed to one tense, group of
 * small words or of Which tense?, topic, lesson, or text by [of]. A routine has each step once, and the day's counts are kept by it.
 */
data class RoutineStep(val kind: RoutineKind, val of: String? = null) {
    /** Its name in the day's counts, which is stored: "LeOuLa", or "Conjugation:Imparfait". */
    val key: String get() = if (of == null) kind.name else kind.name + SEPARATOR + of

    /** The same step under the current ID of a topic, lesson, or text that was renamed in `deck/ids.json`. */
    fun current(ids: IdChanges): RoutineStep = when {
        of == null -> this
        kind == RoutineKind.Topic -> copy(of = ids.topics.current(of))
        kind == RoutineKind.NamedLesson -> copy(of = ids.lessons.current(of))
        kind == RoutineKind.NamedText -> copy(of = ids.readings.current(of))
        else -> this
    }

    /**
     * The version of OuiLearn that brought this step, for a message to name when the one who gets it may have
     * an older one, or null for a step that 2.2.0 can take. An older version leaves out what it doesn't know.
     */
    val since: String?
        get() = when {
            kind == RoutineKind.SmallWords || kind == RoutineKind.WhichTense || kind == RoutineKind.Culture -> "2.3.0"
            kind == RoutineKind.NamedText && of.orEmpty().startsWith("culture-") -> "2.3.0"
            kind == RoutineKind.Topic && of in setOf("countries", "places", "everyday-quebec") -> "2.3.0"
            else -> null
        }

    companion object {
        private const val SEPARATOR = ":"

        /** The step [key] stands for, or null for a kind this version doesn't know. */
        fun ofKey(key: String): RoutineStep? {
            val kind = RoutineKind.entries.firstOrNull { it.name == key.substringBefore(SEPARATOR) } ?: return null
            return RoutineStep(kind, key.substringAfter(SEPARATOR, "").ifEmpty { null })
        }
    }
}

/**
 * One step of a routine. [of] is a [VerbTense] for Conjugation, the ID of a [WordGroup] for Small words, and
 * that of a topic, lesson, or text for the kinds that need one. [days] are the days it falls on, as in [Routine.days], which it follows
 * when null. A lesson or text has one day at most, the first it is asked for: [from] is the epoch day
 * that stands for, once the routine is in use. With [again], a lesson or text done before this step was
 * added is to be done once more: the app takes that off once it has been.
 */
@Serializable
data class RoutineItem(
    val kind: RoutineKind,
    val target: Int = kind.suggested,
    val of: String? = null,
    val days: Set<Int>? = null,
    val again: Boolean = false,
    val from: Long? = null,
) {
    val step: RoutineStep get() = RoutineStep(kind, of)

    /**
     * Whether this lesson or text isn't asked for yet on [day]. One more than a week away was set by a clock
     * that was wrong, unless it has the date of a week [ofCourse], which can be used long before it starts.
     */
    fun waits(day: Long, ofCourse: Boolean = false): Boolean = from != null && from - day in 1..(if (ofCourse) A_YEAR else 7)

    /** The day of the week that this lesson or text [waits] for on [day], from 1 for Monday. */
    fun waitsFor(day: Long, ofCourse: Boolean = false): Int? = days?.singleOrNull()?.takeIf { waits(day, ofCourse) }

    /** This lesson or text from the next [isoDay] on, which can be [today], or from now on without one. */
    fun startingOn(isoDay: Int?, today: Long): RoutineItem {
        if (isoDay == null) return copy(days = null, from = null)
        val ahead = (isoDay - Routine.isoDayOf(today) + 7) % 7
        return copy(days = setOf(isoDay), from = today + ahead)
    }

    /**
     * This step in a routine that is used from [today] on. A lesson or text that came with a date waits
     * for it, and is asked for at once when it has passed. With a day of the week alone, one that has
     * passed this week means at once too. Sunday counts with the week after it, as a routine that
     * arrives then is for that one.
     */
    fun acceptedOn(today: Long, ofCourse: Boolean = false): RoutineItem {
        val day = days?.singleOrNull()?.takeIf { kind.named } ?: return copy(from = null)
        val now = Routine.isoDayOf(today)
        return when {
            isAhead(today, ofCourse) -> this
            from != null && from <= today -> copy(from = today)
            now == 7 || day > now -> startingOn(day, today)
            else -> copy(from = today)
        }
    }

    /** Whether [from] is a day still to come that can be right: one that it [waits] for, and the day of the week that [days] says. */
    private fun isAhead(today: Long, ofCourse: Boolean): Boolean = from != null && waits(today, ofCourse) && days == setOf(Routine.isoDayOf(from))

    /**
     * This step in a routine that the learner comes back to on [today], still asked for from the day it
     * was in [left], unless it comes in a message with a new date.
     */
    fun resumedOn(today: Long, left: RoutineItem?, ofCourse: Boolean = false): RoutineItem =
        if (left?.from != null && left.from - today <= 7 && !isAhead(today, ofCourse)) copy(from = left.from) else acceptedOn(today, ofCourse)

    /** In range, or null for a step that asks for nothing this version can count. */
    fun sanitized(): RoutineItem? {
        val narrowed = when {
            kind.needsOf -> of?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            kind == RoutineKind.Conjugation && of != null -> of.takeIf { tense -> VerbTense.entries.any { it.name == tense } } ?: return null
            kind == RoutineKind.SmallWords && of != null -> of.takeIf { WordGroup.of(it) != null } ?: return null
            kind == RoutineKind.WhichTense && of != null -> of.takeIf { TenseGroup.of(it) != null } ?: return null
            else -> null
        }
        val known = days?.filter { it in 1..7 }?.toSet()?.ifEmpty { null }
        val own = if (kind.named) known?.let { setOf(it.min()) } else known
        return RoutineItem(
            kind,
            target.coerceIn(if (kind == RoutineKind.NewWords) 0 else 1, kind.maxTarget),
            narrowed,
            own,
            again && kind.named,
            from.takeIf { kind.named && own != null },
        )
    }

    private companion object {
        const val A_YEAR = 366
    }
}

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
    /** Whether versions before 2.3.0 show confetti when the whole routine is done. Later ones go by the switch for all confetti, and keep this for them. */
    val confetti: Boolean = true,
    /** What the learner, or whoever made it, calls it. */
    val name: String? = null,
    /** The ID of the [Course] whose [week] this is, or null for any other routine. */
    val course: String? = null,
    val week: Int? = null,
    /**
     * The number of this routine while it is in use beside the learner's first one, or null for that one and for
     * a routine that is only saved. An earlier version skips it, and has the routine among the saved ones.
     */
    val beside: Int? = null,
) {
    /**
     * Whether a step that repeats falls on this day, which makes it count for the streak. Any other
     * day is a rest day, as is every day of a routine that only names lessons and texts, or has no steps.
     */
    fun isRoutineDay(isoDay: Int): Boolean = items.any { !it.kind.named && isoDay in daysOf(it) }

    /** The days [item] falls on, for one that repeats. */
    fun daysOf(item: RoutineItem): Set<Int> = item.days ?: days

    /** The same routine with [step] on [on], and every other step on the days it had. */
    fun withDays(step: RoutineStep, on: Set<Int>): Routine =
        if (on.isEmpty()) this else copy(items = items.map { if (it.step == step && !it.kind.named) it.copy(days = on) else it }).settled()

    /**
     * The same steps on the same days, with [days] the days that any of them repeats on. Only steps with
     * fewer than those say which. 1.2.0 reads [days] alone, so each day with a step stays a day there.
     */
    private fun settled(): Routine {
        val all = items.filterNot { it.kind.named }.flatMapTo(HashSet()) { daysOf(it) }
        if (all.isEmpty()) return this
        return copy(days = all.sorted().toSet(), items = items.map { if (it.kind.named) it else it.copy(days = daysOf(it).takeIf { own -> own != all }) })
    }

    /** Nothing but the reviews, as every routine starts. */
    val onlyFlashcards: Boolean get() = items.all { it.kind == RoutineKind.Reviews }

    /** Nothing but reviews and new words, which **Study** on Today covers. */
    val coveredByStudy: Boolean get() = items.all { it.kind.linked }

    /** Whether this asks for the same as [other] on the same days, whatever its goals, reminders, and name. */
    fun asksTheSameAs(other: Routine): Boolean {
        // The amounts of reviews and new words are study settings, not the routine's.
        fun steps(r: Routine) = r.items.mapTo(HashSet()) { if (it.kind.linked) it.copy(target = 0) else it.copy(again = false, from = null) }
        return enabled == other.enabled && days == other.days && steps(this) == steps(other)
    }

    /** Whether using [other] in this one's place would change nothing: the same name, steps, and days. */
    fun samePlanAs(other: Routine): Boolean = name == other.name && plan().asksTheSameAs(other.plan())

    /**
     * What of this can be kept for later or sent to someone: its name, steps, and days, and the week of a course it is. The goals, the
     * reminders, the confetti, and the switch belong to the learner, whichever routine is in use.
     */
    fun plan(): Routine = Routine(days = days, items = items, name = name, course = course, week = week)

    /**
     * [plan] as it is sent on [today]. The date of a lesson or text goes along while it is still to
     * come. One that has passed says only when this learner began, so the day of the week goes alone.
     */
    fun sentOn(today: Long): Routine = plan().let { plan ->
        plan.copy(items = plan.items.map { if (it.from != null && (it.from < today || it.days != setOf(isoDayOf(it.from)))) it.copy(from = null) else it })
    }

    /** This learner's routine with the name, steps, and days of [plan]. Using one switches the routine on. */
    fun using(plan: Routine): Routine = copy(enabled = true, days = plan.days, items = plan.items, name = plan.name, course = plan.course, week = plan.week)

    /**
     * The same routine with the steps of [plan] that it doesn't have yet, as many as there is room for,
     * each on the days it has there.
     */
    fun plusSteps(plan: Routine): Routine {
        val new = plan.items.filter { step -> items.none { it.step == step.step } }.take((MAX_ITEMS - items.size).coerceAtLeast(0))
        return copy(
            items = items + new.map { if (it.kind.named) it else it.copy(days = plan.daysOf(it)) },
        ).settled()
    }

    /**
     * The same routine with [item] at the end, on the days it says or else on those of the routine. If the step
     * is there already, [item] takes its place, so that what was chosen for it is never dropped.
     */
    fun withStep(item: RoutineItem): Routine = copy(items = items.filterNot { it.step == item.step }).plusSteps(Routine(days = days, items = listOf(item)))

    private val isOfCourse: Boolean get() = course != null && course.length <= MAX_COURSE_ID && week != null && week > 0

    /** The lessons and texts this names. */
    val named: Set<RoutineStep> get() = items.filter { it.kind.named }.mapTo(LinkedHashSet()) { it.step }

    /** The same routine with every step under its [current][RoutineStep.current] ID. */
    fun withCurrentIds(ids: IdChanges): Routine {
        if (items.none { it.kind.needsOf }) return this
        return copy(items = items.map { it.copy(of = it.step.current(ids).of) }.distinctBy { it.step })
    }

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

    /** Every number in range, each step at most once, at least one day. */
    fun sanitized(): Routine = copy(
        days = days.filter { it in 1..7 }.toSet().ifEmpty { ALL_DAYS },
        items = items.mapNotNull { it.sanitized() }.distinctBy { it.step }.take(MAX_ITEMS),
        goals = goals.distinctBy { it.kind }.take(MAX_GOALS).map { it.copy(target = it.target.coerceIn(1, it.kind.maxTarget)) },
        name = name?.let(::plainName),
        course = course.takeIf { isOfCourse },
        week = week.takeIf { isOfCourse },
        beside = beside?.takeIf { it > 0 },
    ).settled()

    /**
     * The steps of a day and how far each is. [counts] is what was done that day, and [done] the named
     * lessons and texts that are done, whenever that was. One done on the day keeps its place until the
     * day ends, so the list doesn't get shorter while the learner works through it. One done before is
     * left out, unless the step asks for it [again][RoutineItem.again]. One that [waits][RoutineItem.waits]
     * on [day], the epoch day this is, is left out until its day comes. It is then a step of that day, and
     * of that day of each week until it is done, even when nothing that repeats falls on it. One to do
     * again isn't done by a look at the text before that day. A day of a week [off] is a rest day whatever
     * the steps say, and nothing reminds of them.
     */
    fun status(counts: Map<RoutineStep, Int>, isoDay: Int, done: Set<RoutineStep> = emptySet(), day: Long = Long.MAX_VALUE, off: Boolean = false): RoutineStatus {
        val (named, repeating) = items.partition { it.kind.named }
        val routineDay = enabled && !off && isRoutineDay(isoDay)
        fun isDone(item: RoutineItem) = item.step in done && (!item.again || ((counts[item.step] ?: 0) > 0 && !item.waits(day, course != null)))
        fun isListed(item: RoutineItem) = if (isDone(item)) (counts[item.step] ?: 0) > 0 else !item.waits(day, course != null)
        val namedToday = named.any { (isoDay in it.days.orEmpty() || it.from == day) && isListed(it) }
        // On a rest day the steps still show for whoever wants to do them anyway, unless they have days of
        // their own or the day has a lesson or text to do.
        val today = repeating.filter { isoDay in daysOf(it) }.ifEmpty { if (!namedToday && repeating.all { it.days == null }) repeating else emptyList() }.toSet()
        val namedDone = named.isNotEmpty() && named.all(::isDone)
        return RoutineStatus(
            items = items.mapNotNull {
                val count = (counts[it.step] ?: 0).coerceAtLeast(0)
                when {
                    !it.kind.named -> if (it in today) ItemStatus(it, count) else null
                    isListed(it) -> ItemStatus(it, if (isDone(it)) 1 else 0)
                    else -> null
                }
            },
            routineDay = routineDay,
            // Named steps have no streak to make a day of, so they go by the days of the routine. A day
            // when all that are left still wait is like a rest day.
            reminds = routineDay || (enabled && !off && namedToday) || (enabled && !off && repeating.isEmpty() && isoDay in days && (namedDone || named.any { !isDone(it) && !it.waits(day, course != null) } || items.isEmpty())),
            finished = enabled && repeating.isEmpty() && (namedDone || named.isEmpty()),
            namedDone = namedDone,
        )
    }

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        val ALL_DAYS: Set<Int> = (1..7).toSet()
        // The daily goal, as before routines existed. The learner adds the rest.
        val DEFAULT_ITEMS = listOf(RoutineItem(RoutineKind.Reviews))
        const val MAX_GOALS = 4
        const val MAX_ITEMS = 12
        const val MAX_NAME = 40
        private const val MAX_COURSE_ID = 100

        /** How many routines are kept besides the first one in use, with those in use [beside] it. */
        const val MAX_SAVED = 20

        /** How many can be in use at once, such as four courses and the learner's own. Version 2.3.0 has room for three, and keeps the others as saved ones. */
        const val MAX_IN_USE = 5

        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

        /**
         * A routine saved by this or another version. Items and goals of a kind this version doesn't
         * know, from a backup made by a later one, are left out and the rest kept. Anything else
         * unreadable gives the default routine.
         */
        fun decode(text: String?): Routine =
            if (text.isNullOrBlank()) Routine()
            else runCatching { json.decodeFromJsonElement(serializer(), knownKindsOnly(json.parseToJsonElement(text))) }.getOrNull()?.let { read ->
                val clean = read.sanitized()
                if (clean.items.isEmpty() && read.items.isNotEmpty()) clean.copy(items = DEFAULT_ITEMS) else clean
            } ?: Routine()

        /** Routines kept for later, as one text. */
        fun encodeAll(routines: List<Routine>): String = json.encodeToString(ListSerializer(serializer()), routines)

        /** What [encodeAll] wrote. A routine with no step that this version knows is left out. */
        fun decodeAll(text: String?): List<Routine> {
            if (text.isNullOrBlank()) return emptyList()
            val saved = runCatching { json.parseToJsonElement(text) as? JsonArray }.getOrNull() ?: return emptyList()
            return saved.mapNotNull { one ->
                val items = (one as? JsonObject)?.get("items") as? JsonArray
                // Without the field it is the usual step, which isn't written. One in use can have no steps yet.
                if (items != null && items.none { it.kind() in ITEM_KINDS } && (items.isNotEmpty() || "beside" !in one)) return@mapNotNull null
                runCatching { json.decodeFromJsonElement(serializer(), knownKindsOnly(one)) }.getOrNull()?.sanitized()?.let { it.plan().copy(beside = it.beside) }?.takeIf { it.items.isNotEmpty() || it.beside != null }
            }
        }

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

        /** On one line, without emoji or the invisible characters that can turn or hide text around them. */
        fun plainName(name: String): String? = name
            .map { if (it.isWhitespace()) ' ' else it }
            .filterNot { it.isISOControl() || it.isSurrogate() || it.category == CharCategory.FORMAT }
            .joinToString("")
            .replace(Regex(" {2,}"), " ")
            .trim().take(MAX_NAME).trim()
            .ifEmpty { null }

        /** ISO day of the week of an epoch day: 1970-01-01 was a Thursday. */
        fun isoDayOf(epochDay: Long): Int = (((epochDay + 3) % 7 + 7) % 7).toInt() + 1

        /** The Monday of the week to begin with on [today], which on a Sunday is the next one. */
        fun mondayFor(today: Long): Long = isoDayOf(today).let { if (it == 7) today + 1 else today - it + 1 }
    }
}

data class ItemStatus(val item: RoutineItem, val done: Int) {
    val complete: Boolean get() = done >= item.target
    val left: Int get() = (item.target - done).coerceAtLeast(0)
    val fraction: Float get() = if (item.target <= 0) 1f else (done.toFloat() / item.target).coerceIn(0f, 1f)
}

data class RoutineStatus(
    val items: List<ItemStatus>,
    /** A day that counts for the streak: see [Routine.isRoutineDay]. */
    val routineDay: Boolean,
    /** A day to remind the learner of [remaining]. */
    val reminds: Boolean = routineDay,
    /** The routine only named lessons and texts, and all of them are done, or it has no steps, so it asks for nothing more. */
    val finished: Boolean = false,
    /** The routine names lessons or texts, and all of them are done, whatever else it asks for. */
    val namedDone: Boolean = false,
) {
    /**
     * Done when it is a routine day and every step that repeats is met. A named lesson or text can take
     * days, so the day doesn't wait for it. A routine with nothing in it is never done.
     */
    val complete: Boolean
        get() = routineDay && items.filterNot { it.item.kind.named }.let { steps -> steps.isNotEmpty() && steps.all { it.complete } }
    val remaining: List<ItemStatus> get() = items.filterNot { it.complete }
    val fraction: Float get() = if (items.isEmpty()) 0f else items.map { it.fraction }.average().toFloat()
}

/**
 * Routine days done in a row, ending today or, while today's routine isn't done yet, yesterday.
 * Rest days, which [isRest] tells, neither count nor break the run. Today counts once it is done, whatever the
 * routine has been changed to since.
 */
fun routineStreak(doneDays: Set<Long>, today: Long, isRest: (Long) -> Boolean): Int {
    val first = doneDays.minOrNull() ?: return 0
    var run = 0
    for (day in (if (today in doneDays) today else today - 1) downTo maxOf(first, today - 3_660)) {
        if (day != today && isRest(day)) continue
        if (day !in doneDays) break
        run++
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
