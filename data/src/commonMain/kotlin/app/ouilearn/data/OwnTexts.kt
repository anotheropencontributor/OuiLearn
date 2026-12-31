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

import app.ouilearn.core.notes.FREE_NOTE_PREFIX
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.reading.SharedText
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.data.db.FreeNoteEntity
import kotlin.concurrent.Volatile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Whether [id] is that of a text the learner added, here or on another device. No text of the app has one like it. */
fun isOwnText(id: String): Boolean = id.startsWith(FREE_NOTE_PREFIX)

/**
 * A [routine] from a message, with the [texts] that came with it and aren't here yet, by the steps that
 * ask for them. Of [missing] more there was nothing in the message, or not all.
 */
class ArrivingRoutine(val routine: Routine, val texts: Map<RoutineStep, OwnText> = emptyMap(), val missing: Int = 0)

/**
 * The texts the learner added to Reading. Each is saved as a free note of its own kind, so backups and
 * other versions of the app carry it as they do any note, and nothing here is counted as one. Its ID
 * is the note's, under which it is also marked as read and named by a routine.
 */
class OwnTexts internal constructor(private val notes: Notes, private val settings: SettingsRepository) {
    /** Read again only when a text changed, as any note being typed asks for all of them once more. */
    @Volatile
    private var known: Map<String, Pair<FreeNoteEntity, ReadingText>> = emptyMap()

    /** All of them, the last added first. */
    fun observe(): Flow<List<ReadingText>> = notes.observeTexts().distinctUntilChanged().map { rows ->
        val before = known
        val now = rows.associate { row -> row.id to (before[row.id]?.takeIf { it.first == row } ?: (row to row.asReading())) }
        known = now
        now.values.map { it.second }
    }

    suspend fun all(): List<ReadingText> = observe().first()

    suspend fun get(id: String): ReadingText? = notes.get(id)?.takeIf { it.kind == NoteKind.Text.name }?.asReading()

    private fun FreeNoteEntity.asReading() = OwnTextForm.ofSaved(title, text).asReading(id)

    /** Saves a new text and returns its ID. */
    suspend fun add(text: OwnText): String = notes.add(text.title, OwnTextForm.saved(text), NoteKind.Text)

    /**
     * Puts [text] in the place of the text [id], which stays marked as read, and returns its ID. If that
     * one is no longer [before], since a backup was restored or it was deleted meanwhile, [text] is
     * added as a new one and neither is lost.
     */
    suspend fun change(id: String, text: OwnText, before: OwnText?): String {
        val now = get(id)?.own
        if (now == text) return id
        if (now == null || now != before) return add(text)
        notes.edit(id, text.title, OwnTextForm.saved(text))
        return id
    }

    /**
     * Deletes the text [id], and takes its step out of the routine, those kept besides it, and the weeks
     * of courses. Returns what puts all of it back, where nothing else has changed since.
     */
    suspend fun delete(id: String): suspend () -> Unit {
        val step = RoutineStep(RoutineKind.NamedText, id)
        val before = settings.current()
        settings.update { it.changingInUse { r -> r.without(step) }.copy(savedRoutines = it.savedRoutines.map { saved -> saved.without(step) }) }
        val after = settings.current()
        // A step is one line there, and has the ID of a text of the learner's own in it.
        val courses = notes.observeCourses().first().filter { id in it.text }
        val without = courses.map { it.copy(text = it.text.lines().filterNot { line -> id in line }.joinToString("\n")) }
        without.forEach { notes.edit(it.id, it.title, it.text) }
        val change = notes.delete(setOf(id))
        return {
            notes.undo(change)
            courses.zip(without).forEach { (old, new) -> if (notes.get(old.id)?.text == new.text) notes.edit(old.id, old.title, old.text) }
            settings.update { now ->
                // Another can have been put first since, which gives both another number.
                fun Routine.was(): Routine? {
                    val same = before.routinesInUse.filter { it.name == name && it.course == course }
                    return same.firstOrNull { it.beside == beside } ?: same.firstOrNull() ?: before.routine.takeIf { now.besideRoutines.isEmpty() }
                }
                now.changingInUse { r -> r.was()?.let { r.withAgain(step, it) } ?: r }.copy(
                    savedRoutines = if (now.savedRoutines == after.savedRoutines) before.savedRoutines else now.savedRoutines.withAgain(step, before.savedRoutines),
                )
            }
        }
    }

    /** These routines with [step] where it was in [before], and at the end those that went because it was their only one. */
    private fun List<Routine>.withAgain(step: RoutineStep, before: List<Routine>): List<Routine> {
        val saved = before.filter { it.names(step) }
        val kept = map { now -> saved.firstOrNull { it.without(step).samePlanAs(now) }?.let { now.withAgain(step, it) } ?: now }
        val gone = saved.filter { was -> was.items.size == 1 && kept.none { it.samePlanAs(was) } }
        return (kept + gone).take(Routine.MAX_SAVED)
    }

    /**
     * [routine], which came in [message], as it can be used here. The texts it names follow its code in
     * the order of their steps. One the learner has already isn't added again.
     */
    suspend fun arriving(routine: Routine, message: String): ArrivingRoutine {
        val steps = routine.items.map { it.step }.filter { it.kind == RoutineKind.NamedText && isOwnText(it.of.orEmpty()) }.distinct()
        if (steps.isEmpty()) return ArrivingRoutine(routine)
        val here = all()
        val sent = OwnTextForm.readAll(message, steps.size)
        val known = HashMap<RoutineStep, String>()
        val texts = LinkedHashMap<RoutineStep, OwnText>()
        var missing = 0
        for ((i, step) in steps.withIndex()) {
            if (here.any { it.id == step.of }) continue
            // One with a line that is wrong may have lost much more on its way.
            val text = (sent.getOrNull(i) as? SharedText.Read)?.takeIf { it.errors.isEmpty() }?.text
            val same = text?.let { new -> here.firstOrNull { it.own?.samePartsAs(new) == true } }
            when {
                text == null -> missing++
                same != null -> known[step] = same.id
                else -> texts[step] = text
            }
        }
        return ArrivingRoutine(routine.naming(known), texts, missing)
    }

    /**
     * Adds those of [texts] that [plan] asks for, and calls [change] with the plan under their new IDs.
     * It returns what undoes it, or null if nothing came of it. The texts go again with either.
     */
    suspend fun addWith(plan: Routine, texts: Map<RoutineStep, OwnText>, change: suspend (Routine) -> (suspend () -> Unit)?): (suspend () -> Unit)? {
        val added = texts.filterKeys { plan.names(it) }.mapValues { add(it.value) }
        val undo = change(plan.naming(added))
        if (undo == null) added.values.forEach { delete(it) }
        return undo?.let {
            {
                it()
                added.values.forEach { id -> delete(id) }
            }
        }
    }

    private fun Routine.naming(ids: Map<RoutineStep, String>): Routine =
        if (ids.isEmpty()) this else copy(items = items.map { item -> ids[item.step]?.let { item.copy(of = it) } ?: item }.distinctBy { it.step })

    private fun Routine.names(step: RoutineStep) = items.any { it.step == step }

    private fun Routine.without(step: RoutineStep) = if (names(step)) copy(items = items.filterNot { it.step == step }) else this

    /** This routine with [step] where it was in [before], if there is still room for it. */
    private fun Routine.withAgain(step: RoutineStep, before: Routine): Routine {
        val at = before.items.indexOfFirst { it.step == step }
        if (at < 0 || names(step) || items.size >= Routine.MAX_ITEMS) return this
        return copy(items = items.take(at) + before.items[at] + items.drop(at))
    }
}
