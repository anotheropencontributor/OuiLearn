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

package app.ouilearn.core.notes

import app.ouilearn.core.backup.BackupNote
import app.ouilearn.core.progress.ProgressMerge

/**
 * How the notes of a backup join those on the device, so that none is lost and none comes twice.
 *
 * Every text of a note is told by the time it was written ([NoteText.updatedAt]), and keeps the times
 * of the texts it grew from. So a text that the other side already knows is older, a text that knows
 * the other side's is newer, and two that don't know each other were changed apart. Then the longer one
 * stays if it holds the other. If it doesn't, both stay: joined on a word, which has one note, and as
 * a second note otherwise.
 */
object NoteMerge {
    /** What bringing in notes changes. Notes that stay as they are aren't in it. */
    class Result(
        val onWords: Map<String, NoteText>,
        val free: List<BackupNote>,
        /** Notes that weren't here. */
        val added: Int,
        /** Notes here whose text or title is another one now. */
        val changed: Int,
        /** Free notes changed on both sides, kept a second time. */
        val doubled: Int,
        /** Notes left out because they were deleted here since. */
        val leftDeleted: Int,
        /** Notes here that the other side doesn't have. */
        val onlyHere: Int,
    )

    /**
     * Brings [other], from a backup made at [madeAt], into [here]. With [deleted], the times at which
     * notes were deleted here, one deleted after its text in [other] was written stays deleted.
     */
    fun merge(here: LearnerNotes, other: LearnerNotes, madeAt: Long, now: Long, deleted: Map<String, Long> = emptyMap()): Result {
        var added = 0
        var changed = 0
        var doubled = 0
        var leftDeleted = 0

        val onWords = LinkedHashMap<String, NoteText>()
        for ((id, theirs) in other.onWords) {
            val ours = here.onWords[id]
            if (ours == null) {
                val written = theirs.updatedAt ?: madeAt
                if ((deleted[id] ?: Long.MIN_VALUE) >= written) {
                    leftDeleted++
                } else {
                    onWords[id] = theirs.copy(updatedAt = written, versions = theirs.versions + listOfNotNull(theirs.updatedAt))
                    added++
                }
                continue
            }
            val merged = onWord(ours, theirs, now)
            if (merged != ours) onWords[id] = merged
            if (merged.text != ours.text) changed++
        }

        // A note and the second copies made of it, whose ids add « .2 » and so on, are looked at together:
        // after two devices have changed one note, each can hold the other's text as its copy.
        val groups = here.free.groupByTo(HashMap()) { base(it.id) }
        val deletedCopies = deleted.entries.groupBy({ base(it.key) }, { it.value }).mapValues { it.value.max() }
        val free = LinkedHashMap<String, BackupNote>()
        for (theirs in other.free) {
            val group = groups.getOrPut(base(theirs.id)) { ArrayList() }
            val found = rules.firstNotNullOfOrNull { rule ->
                group.indices.firstNotNullOfOrNull { i -> rule(group[i].asText(), theirs.asText())?.let { i to it } }
            }
            if (found != null) {
                val (i, text) = found
                val ours = group[i]
                val merged = ours.copy(
                    title = text.title,
                    text = text.text,
                    kind = if (text.text == ours.text) ours.kind else theirs.kind,
                    createdAt = minOf(ours.createdAt, theirs.createdAt),
                    updatedAt = text.updatedAt ?: ours.updatedAt,
                    versions = text.versions.sorted(),
                    links = (ours.links + theirs.links).distinct(),
                    words = (ours.words + theirs.words).distinctBy { it.entryId },
                )
                if (merged == ours) continue
                group[i] = merged
                free[merged.id] = merged
                if (merged.text != ours.text || merged.title != ours.title) changed++
            } else if ((deletedCopies[base(theirs.id)] ?: Long.MIN_VALUE) >= theirs.updatedAt) {
                leftDeleted++
            } else {
                val taken = group.map { it.id }.toSet()
                val id = if (theirs.id !in taken) theirs.id else (2..Int.MAX_VALUE).asSequence().map { "${base(theirs.id)}.$it" }.first { it !in taken }
                val copy = theirs.copy(id = id, versions = (theirs.versions + theirs.updatedAt).distinct().sorted())
                if (group.isEmpty()) added++ else doubled++
                group += copy
                free[id] = copy
            }
        }
        val theirs = other.free.mapTo(HashSet()) { base(it.id) }
        return Result(
            onWords, free.values.toList(), added, changed, doubled, leftDeleted,
            onlyHere = here.onWords.keys.count { it !in other.onWords } + here.free.count { !it.isBlank && base(it.id) !in theirs },
        )
    }

    /** The one note to keep on a word that has [here] and [other]. */
    fun onWord(here: NoteText, other: NoteText, now: Long): NoteText {
        val merged = rules.firstNotNullOfOrNull { rule -> rule(here, other) }
        if (merged?.updatedAt != null) return merged
        // A text that no other device has yet, so it gets a time that none of them knows.
        val written = timeAfter(maxOf(here.updatedAt ?: 0, other.updatedAt ?: 0), now)
        val joined = merged ?: here.knowing(other).copy(text = ProgressMerge.note(here.text, other.text))
        return joined.copy(updatedAt = written, versions = joined.versions + listOfNotNull(here.updatedAt))
    }

    /**
     * The time for a new text that follows one from [last]: [now], or up to a second after [last] if the
     * clock is behind it. Two devices can both be behind the same text, once a clock that was ahead is
     * set right. With the same step on both, their next texts would be taken for one, and one would be lost.
     */
    fun timeAfter(last: Long, now: Long): Long = if (now > last) now else last + 1 + now.mod(1_000L)

    /** One text under two times. The other side's goes on from its own, so that is the one to know it by. */
    private fun same(here: NoteText, other: NoteText): NoteText? = when {
        here.text != other.text || here.title != other.title -> null
        // An older time that is known here already.
        other.updatedAt == null || other.updatedAt != here.updatedAt && other.updatedAt in here.versions -> here.knowing(other)
        else -> other.after(here)
    }

    private fun older(here: NoteText, other: NoteText): NoteText? =
        if (other.updatedAt != here.updatedAt && other.updatedAt in here.versions) here.knowing(other) else null

    private fun newer(here: NoteText, other: NoteText): NoteText? =
        if (other.updatedAt != here.updatedAt && here.updatedAt in other.versions) other.after(here) else null

    /** The one that holds all of the other, if either does. */
    private fun longer(here: NoteText, other: NoteText): NoteText? = when {
        here.holds(other) -> here.knowing(other)
        other.holds(here) -> other.after(here)
        else -> null
    }

    /** Whether nothing of [other] is missing here, its title included: a note can be a title and no more. */
    private fun NoteText.holds(other: NoteText) = ProgressMerge.holds(text, other.text) &&
        (other.title.trim() in title || ProgressMerge.holds(text, other.title))

    /**
     * What stays of two texts that can be told apart, first rule first. One that this side has or knows
     * comes first, so that the same backup finds the same note when it is taken again.
     */
    private val rules = listOf(::same, ::older, ::newer, ::longer)

    /** This text, which stays, knowing the [other] side's versions too. */
    private fun NoteText.knowing(other: NoteText) = copy(versions = versions + other.versions + listOfNotNull(other.updatedAt))

    /** This text from the other side, taken in place of [old]. Its own time is known there already. */
    private fun NoteText.after(old: NoteText) = copy(versions = versions + old.versions + listOfNotNull(updatedAt, old.updatedAt))

    private fun BackupNote.asText() = NoteText(text, updatedAt, versions.toSet(), title)

    /** The id of the note that [id] is a second copy of, or [id] itself. */
    private fun base(id: String): String = id.replace(COPY, "")

    private val COPY = Regex("""\.\d+$""")
}
