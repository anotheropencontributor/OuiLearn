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

import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.reading.SharedText
import app.ouilearn.core.routine.ChangedWeeks
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseForm
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.ReadCourse
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineNames
import app.ouilearn.core.routine.numbersIn
import app.ouilearn.core.routine.startingOn
import app.ouilearn.core.text.cut
import app.ouilearn.data.db.FreeNoteEntity
import kotlin.concurrent.Volatile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A [course] that is kept under this [id]. */
data class KeptCourse(val id: String, val course: Course) {
    /** The answer to the offer of this course at its start, in [Settings.declinedOffers]. The day is in it, so a new start asks again. */
    internal val startAnswer: String? get() = course.start?.let { "start:$id@$it" }
}

/**
 * The course that was kept for later and has started, for Today to offer until its last week is over. None that is in
 * use or was, and none the learner has said not now to.
 */
fun List<KeptCourse>.startsNow(settings: Settings, today: Long): KeptCourse? = filter { kept ->
    settings.routinesInUse.none { it.course == kept.id } && kept.course.start.let { it != null && it <= today } && today <= kept.course.end!! && kept.startAnswer !in settings.declinedOffers
}.minByOrNull { it.course.start!! }

/**
 * What a message says of a routine in weeks. Its steps name the learner's texts by their IDs, and those
 * in [texts], which came along and aren't here yet, by the ones they have in it. [names] knows them all.
 */
class ArrivingCourse(val read: ReadCourse, val names: RoutineNames, val texts: Map<String, OwnText> = emptyMap())

/**
 * The routines that change from week to week. Each is saved as a free note of its own kind, the same
 * lines as in a message, so backups and other versions of the app carry it as they do any note. The week
 * in use is a routine like any other in the settings, which says the course and the week it is.
 */
class Courses internal constructor(
    private val notes: Notes,
    private val texts: OwnTexts,
    private val content: ContentRepository,
    private val settings: SettingsRepository,
    private val clock: () -> Long = ::nowMillis,
) {
    /** Read again only when a course changed. */
    @Volatile
    private var known: Map<String, Pair<FreeNoteEntity, KeptCourse>> = emptyMap()

    /** One change at a time, each made to what the one before it left. */
    private val writing = Mutex()

    /** All of them, the last added first. */
    fun observe(): Flow<List<KeptCourse>> = notes.observeCourses().distinctUntilChanged().map { rows ->
        val before = known
        val ids = if (rows.isEmpty()) IdChanges() else content.idChanges()
        val now = rows.associate { row -> row.id to (before[row.id]?.takeIf { it.first == row } ?: (row to KeptCourse(row.id, row.asCourse(ids)))) }
        known = now
        now.values.map { it.second }
    }

    suspend fun all(): List<KeptCourse> = observe().first()

    suspend fun get(id: String): Course? = notes.get(id)?.takeIf { it.kind == NoteKind.Course.name }?.asCourse(content.idChanges())

    /** The week that [routine] is, as its course has it now, or null when it is of none or the course has gone. */
    suspend fun weekOf(routine: Routine): CourseWeek? {
        val week = routine.week ?: return null
        return routine.course?.let { get(it) }?.week(week)
    }

    private fun FreeNoteEntity.asCourse(ids: IdChanges): Course = CourseForm.ofSaved(title, text).let { course ->
        course.copy(weeks = course.weeks.map { week -> week.copy(items = week.items.map { it.copy(of = it.step.current(ids).of) }.distinctBy { it.step }) })
    }

    /** The names a routine can use here and now. [sent] are the titles of texts that aren't here yet, with the IDs they go by. */
    suspend fun names(sent: Map<String, String> = emptyMap()): RoutineNames =
        RoutineNames(content.lessons().lessons, content.grammarPoints(), content.reading().texts, content.topics(), texts.all().asReversed().associate { it.title to it.id } + sent, content.idChanges())

    /** The first routine in weeks in [message], or null when there is none. The texts it names follow it in the message, or are here already. */
    suspend fun arriving(message: String): ArrivingCourse? {
        if (!CourseForm.isIn(message)) return null
        val here = texts.all()
        val new = LinkedHashMap<String, OwnText>()
        val titles = LinkedHashMap<String, String>()
        // One with a line that is wrong may have lost much more on its way, so it doesn't count as sent.
        for (sent in OwnTextForm.readAll(message, Course.MAX_WEEKS * Routine.MAX_ITEMS)) {
            val text = (sent as? SharedText.Read)?.takeIf { it.errors.isEmpty() }?.text ?: continue
            titles[text.title] = here.firstOrNull { it.own?.samePartsAs(text) == true }?.id ?: "$SENT${new.size + 1}".also { new[it] = text }
        }
        val names = names(titles)
        val read = CourseForm.read(message, names) ?: return null
        val used = read.course?.weeks.orEmpty().flatMapTo(HashSet()) { week -> week.items.map { it.of } }
        return ArrivingCourse(read, names, new.filterKeys { it in used })
    }

    /** [course] as a message, with the learner's own texts it asks for, and whether it is [whole]. A step whose text was deleted is left out. */
    suspend fun message(course: Course, whole: Boolean = false): Pair<String, List<OwnText>> {
        val own = texts.all().associate { it.id to it.own }
        fun isMine(item: RoutineItem) = item.kind == RoutineKind.NamedText && isOwnText(item.of.orEmpty())
        val sent = course.copy(weeks = course.weeks.map { week -> week.copy(items = week.items.filter { !isMine(it) || own[it.of] != null }) })
        // A message names a text by its title, so a second one with the same title gets a number.
        val titles = LinkedHashMap<String, String>()
        val texts = sent.weeks.flatMap { it.items }.filter(::isMine).mapNotNull { it.of }.distinct().mapNotNull { id ->
            val text = own[id] ?: return@mapNotNull null
            val title = generateSequence(1) { it + 1 }.map { if (it == 1) text.title else "${text.title.cut(OwnText.TITLE - 5)} ($it)" }.first { it !in titles }
            titles[title] = id
            text.copy(title = title)
        }
        return CourseForm.write(sent, names(titles), whole) to texts
    }

    /**
     * Keeps [course], with those of the texts it came with that it asks for, and returns its ID. It takes
     * the place of the one [onto], when that is there. [undo] takes all of it back.
     */
    suspend fun keep(course: Course, sent: Map<String, OwnText> = emptyMap(), onto: String? = null): Kept {
        val used = course.weeks.flatMapTo(HashSet()) { week -> week.items.map { it.of } }
        val added = sent.filterKeys { it in used }.mapValues { texts.add(it.value) }
        val named = course.copy(weeks = course.weeks.map { week -> week.copy(items = week.items.map { item -> added[item.of]?.let { item.copy(of = it) } ?: item }) })
        val before = onto?.let { id -> get(id)?.let { id to it } }
        val was = settings.current()
        val id = if (before == null) notes.add(named.name.orEmpty(), CourseForm.saved(named, names()), NoteKind.Course) else before.first.also { replace(it, named) }
        val now = settings.current().routinesInUse
        // Whoever keeps one that has started was asked just now whether to use it, except in a week off, which can't be used.
        val today = StudyDay(settings.current().dayStartHour).dayNumber(clock())
        val asked = if (named.start.let { it != null && it <= today } && named.next(today, inUse = null)?.items.orEmpty().isNotEmpty()) answerStart(id) else null
        return Kept(id, named) {
            asked?.invoke()
            if (before == null) notes.delete(setOf(id)) else writing.withLock {
                if (get(id) != named) return@withLock
                // The week alone doesn't say what the learner had taken out of it or done once more.
                val asLeft = settings.current().routinesInUse == now
                put(id, named, before.second)
                if (asLeft) settings.update { it.copy(routine = was.routine, besideRoutines = was.besideRoutines) }
            }
            added.values.forEach { texts.delete(it) }
        }
    }

    /** What [keep] did: the [course] with the IDs its texts have now, under its own [id], and what takes it back. */
    class Kept(val id: String, val course: Course, val undo: suspend () -> Unit)

    private suspend fun save(id: String, course: Course) = notes.edit(id, course.name.orEmpty(), CourseForm.saved(course, names()))

    /**
     * Changes the week [number] of the course [id]. The routine in use goes along when it is that week as
     * it was, and keeps what the learner has done of it.
     */
    suspend fun change(id: String, number: Int, change: (Routine) -> Routine) = changeWeek(id, number) { week, name -> week.with(change(week.routine(name))) }

    /** Says what the week [number] of the course [id] is about, or nothing when [about] is blank. */
    suspend fun describe(id: String, number: Int, about: String) = changeWeek(id, number) { week, _ -> week.copy(about = Routine.plainName(about)) }

    private suspend fun changeWeek(id: String, number: Int, change: (CourseWeek, name: String?) -> CourseWeek): Unit = writing.withLock {
        val course = get(id) ?: return
        val old = course.week(number) ?: return
        val new = change(old, course.name)
        if (new != old) put(id, course, course.with(new))
    }

    /** Puts the course [id] in the place of what it was, weeks and all. The routine in use goes along as in [change]. */
    suspend fun replace(id: String, course: Course): Unit = writing.withLock { put(id, get(id) ?: return, course) }

    /**
     * Adds a week to the course [id], moves one, or takes one out, as [change] says. The learner goes on
     * with the week they use, whatever its number is now, and one used before it starts waits for its new days. One that is taken out while it is in use stays as
     * a routine of its own, as after [delete]. Returns what it did and what takes it back, or null when
     * nothing changed.
     */
    suspend fun rearrange(id: String, change: (Course) -> ChangedWeeks?): Rearranged? = writing.withLock {
        val before = get(id) ?: return null
        val changed = change(before) ?: return null
        save(id, changed.course)
        var alone = emptyList<Routine>()
        var was = emptyList<Routine>()
        var now = emptyList<Routine>()
        settings.update { s ->
            alone = (s.savedRoutines + s.routinesInUse).filter { it.course == id && it.week !in changed.numbers }
            was = s.routinesInUse
            val today = StudyDay(s.dayStartHour).dayNumber(clock())
            val moved = s.renumbered(id) { changed.numbers[it] }
            now = moved.routinesInUse.zip(was) { new, old -> new.waitingFrom(old, before, changed.course, today) }
            moved.copy(routine = now.first(), besideRoutines = now.drop(1))
        }
        Rearranged(changed) {
            writing.withLock {
                val back = get(id)?.let { changed.undone(before, it) }
                if (back != null) {
                    save(id, back)
                    val numbers = changed.numbers.entries.associate { (old, new) -> new to old }
                    fun Routine.again() = alone.firstOrNull { course == null && it.samePlanAs(this) }?.let { copy(course = id, week = it.week) } ?: this
                    settings.update { s ->
                        val old = s.renumbered(id) { numbers[it] }
                        val inUse = s.routinesInUse.zip(old.routinesInUse) { here, back -> back.again().let { one -> was.getOrNull(now.indexOfFirst { it.samePlanAs(here) })?.let { one.copy(items = it.items) } ?: one } }
                        old.copy(routine = inUse.first(), besideRoutines = inUse.drop(1), savedRoutines = old.savedRoutines.map { it.again() })
                    }
                }
            }
        }
    }

    /**
     * Has the course [id] start on the Monday [day], or on none. The lessons and texts of the week in use wait
     * for their new days, unless they are done. Returns what takes it back, or null when nothing changed.
     */
    suspend fun start(id: String, day: Long?, ofClass: Boolean? = null): (suspend () -> Unit)? = writing.withLock {
        val before = get(id) ?: return null
        val after = before.startingOn(day).let { it.copy(ofClass = ofClass ?: it.ofClass) }
        if (after == before) return null
        val was = settings.current()
        put(id, before, after)
        val now = settings.current().routinesInUse
        suspend {
            writing.withLock {
                val here = get(id)
                // A step that was changed since stays as it is.
                val back = if (here == after) before else here?.takeIf { course -> course.weeks.map { it.number } == before.weeks.map { it.number } }
                    ?.let { course -> course.copy(weeks = course.weeks.zip(before.weeks) { week, old -> week.copy(start = old.start) }, ofClass = before.ofClass) }
                if (here != null && back != null) {
                    save(id, back)
                    if (settings.current().routinesInUse == now) settings.update { it.copy(routine = was.routine, besideRoutines = was.besideRoutines) } else follow(id, here, back)
                }
            }
        }
    }

    /**
     * Leaves the course [id] out of what Today offers when it starts ([startsNow]), because the learner used it
     * or said not now. Another start is offered again. Returns what takes that back, or null without dates.
     */
    suspend fun answerStart(id: String): (suspend () -> Unit)? {
        val answer = get(id)?.let { KeptCourse(id, it).startAnswer } ?: return null
        if (answer in settings.current().declinedOffers) return {}
        settings.update { it.copy(declinedOffers = it.declinedOffers + answer) }
        return { settings.update { it.copy(declinedOffers = it.declinedOffers - answer) } }
    }

    /**
     * This routine, which [was] a week of [before] that starts after [today], with its lessons and texts waiting
     * for the days that week has in [after]. A week that has begun goes on as it is.
     */
    private fun Routine.waitingFrom(was: Routine, before: Course, after: Course, today: Long): Routine {
        val old = was.week?.let(before::week)?.start?.takeIf { course != null && was.course == course && it > today } ?: return this
        val by = (week?.let(after::week)?.start ?: return this) - old
        return copy(items = items.map { item -> if (item.waits(today, ofCourse = true)) item.copy(from = maxOf(today, item.from!! + by)) else item })
    }

    /** What [rearrange] did, and what takes it back. */
    class Rearranged(val weeks: ChangedWeeks, val undo: suspend () -> Unit)

    /** These settings with every week of the course [id] under the number it has now, and those that are gone as routines of their own. */
    private fun Settings.renumbered(id: String, now: (Int) -> Int?): Settings {
        fun Routine.moved(): Routine = if (course != id) this else week?.let(now).let { copy(course = id.takeIf { _ -> it != null }, week = it) }
        return changingInUse { it.moved() }.copy(savedRoutines = savedRoutines.map { it.moved() })
    }

    /** Gives the routine [id] another [name], and with it the week of it in use, also one that was given a name of its own. */
    suspend fun rename(id: String, name: String): Unit = writing.withLock {
        val before = get(id) ?: return
        val named = before.copy(name = Routine.plainName(name) ?: return)
        save(id, named)
        settings.update { s -> s.changingInUse { if (it.course == id) it.copy(name = named.name) else it } }
    }

    private suspend fun put(id: String, before: Course, after: Course) {
        save(id, after)
        follow(id, before, after)
    }

    private suspend fun follow(id: String, before: Course, after: Course) {
        val numbers = before.numbersIn(after)
        settings.update { s ->
            val today = StudyDay(s.dayStartHour).dayNumber(clock())
            // One in use needs no offer at its new start either, should the learner go back to another routine.
            val answer = KeptCourse(id, after).startAnswer?.takeIf { s.routinesInUse.any { it.course == id } }
            s.changingInUse { it.followed(id, before, after, numbers, today) }.copy(savedRoutines = s.renumbered(id) { numbers[it] ?: it }.savedRoutines)
                .let { if (answer == null) it else it.copy(declinedOffers = it.declinedOffers + answer) }
        }
    }

    /** This routine once the course [id] has gone from [before] to [after], where its weeks have the [numbers] they are given there. */
    private fun Routine.followed(id: String, before: Course, after: Course, numbers: Map<Int, Int>, today: Long): Routine {
        val used = week?.takeIf { course == id } ?: return this
        val moved = copy(week = numbers[used] ?: used)
        val old = before.week(used)?.takeIf { it.has(this) } ?: return moved
        val new = moved.week?.let(after::week)?.takeIf { it.items.isNotEmpty() } ?: return moved
        return moved.following(old, new, new.toUse(after.name, id), today, after.isTaughtAgain(before))
    }

    /** The routine in use, once [old] has become [new], with what the learner did of it left as it was, unless it is [taughtAgain]. */
    private fun Routine.following(old: CourseWeek, new: CourseWeek, plan: Routine, today: Long, taughtAgain: Boolean): Routine {
        val was = old.items.associateBy { it.step }
        val mine = items.associateBy { it.step }
        val same = new.items.mapNotNullTo(HashSet()) { item -> item.step.takeIf { was[it] == item && new.start == old.start } }
        val items = plan.items.mapNotNull { item ->
            // What the learner took out doesn't come back, whether a lesson was done or a step was too much.
            if (item.step in was && item.step !in mine) null
            else if (item.step in same && item.kind.named) mine[item.step]
            else item.acceptedOn(today, ofCourse = true).let { if (!taughtAgain && was[item.step]?.again == true && mine[item.step]?.again == false) it.copy(again = false) else it }
        }
        return if (items.isEmpty()) this else copy(items = items, days = plan.days, name = plan.name)
    }

    /** Deletes the course [id]. A week of it that is in use stays. Returns what puts it back. */
    suspend fun delete(id: String): suspend () -> Unit {
        val change = notes.delete(setOf(id))
        return { notes.undo(change) }
    }

    private companion object {
        /** What the ID of a text starts with until it is added. No text that is here has one like it. */
        const val SENT = "note-sent-"
    }
}
