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

import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.reading.KnownWords
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What Today can offer. The names are stored. [Phrases] keeps the trainer's [PhraseKind][app.ouilearn.core.phrases.PhraseKind] name as its target. */
enum class ActivityKind { Gender, Topic, Lesson, Reading, Conjugation, Situation, Mistake, Phrases, SmallWords, WhichTense }

data class LastActivity(val kind: ActivityKind, val targetId: String? = null)

/** What the learner picked under **Something else** on Today, on the study day numbered [day]. */
data class TodayChoice(val activity: LastActivity, val day: Long)

/** The lesson with this [id], opened last on [day], an epoch day. */
data class LeftLesson(val id: String, val day: Long)

/**
 * Remembers the lesson opened last, so Today can offer to finish it, and what the learner picked
 * there instead, which holds until it is done or the study day ends. Versions before 2.0.0 kept any practice here.
 */
class LastActivityStore(private val prefs: KeyValueStore, private val today: () -> Long = { todayEpochDay() }) {
    private val _current = MutableStateFlow(read())
    val current: StateFlow<LastActivity?> = _current.asStateFlow()

    private val _chosen = MutableStateFlow(readChoice())
    val chosen: StateFlow<TodayChoice?> = _chosen.asStateFlow()

    private val _lesson = MutableStateFlow(_current.value?.lessonLeft(readDay()))

    /** The lesson in [current], with its day. [leftLesson] says whether it is still offered. */
    val lesson: StateFlow<LeftLesson?> = _lesson.asStateFlow()

    private val _knownInTexts = MutableStateFlow(readKnown())

    /**
     * How many words of each text at their level the learner knew when it was last counted. Counting takes the
     * word finder, which isn't there yet as the app opens, and Today would change its suggestion under the
     * learner's finger.
     */
    val knownInTexts: StateFlow<Map<String, KnownWords>> = _knownInTexts.asStateFlow()

    fun keepKnownInTexts(known: Map<String, KnownWords>) {
        if (known == _knownInTexts.value) return
        prefs.edit { putStringSet(KEY_KNOWN, known.mapTo(HashSet()) { (id, k) -> "$id ${k.known} ${k.words}" }) }
        _knownInTexts.value = known
    }

    /** The lesson opened last, for as many days as a text left halfway is offered. */
    fun leftLesson(): LeftLesson? {
        val now = today()
        // A clock that was ahead can leave a day still to come.
        val left = _lesson.value?.let { it.copy(day = minOf(it.day, now)) }
        return left?.takeIf { now - it.day < ReadingPositions.UNFINISHED_DAYS }
    }

    /** Keeps [activity] as Today's next step for the study day numbered [day]. */
    fun choose(activity: LastActivity, day: Long) {
        val next = TodayChoice(activity.copy(targetId = activity.targetId?.takeIf { it.isNotBlank() }), day)
        prefs.edit {
            putString(KEY_CHOSEN_KIND, next.activity.kind.name)
            putString(KEY_CHOSEN_TARGET, next.activity.targetId)
            putString(KEY_CHOSEN_DAY, day.toString())
        }
        _chosen.value = next
    }

    /**
     * A round of a trainer was finished, so it no longer stands as the learner's choice on Today. [targetId]
     * says which of the phrase trainers it was.
     */
    fun finished(kind: ActivityKind, targetId: String? = null) {
        val activity = _chosen.value?.activity ?: return
        if (activity.kind != kind || kind == ActivityKind.Phrases && activity.targetId != targetId) return
        prefs.edit {
            remove(KEY_CHOSEN_KIND)
            remove(KEY_CHOSEN_TARGET)
            remove(KEY_CHOSEN_DAY)
        }
        _chosen.value = null
    }

    fun record(kind: ActivityKind, targetId: String? = null) = write(LastActivity(kind, targetId?.takeIf { it.isNotBlank() }), today())

    private fun write(next: LastActivity, on: Long) {
        prefs.edit {
            putString(KEY_KIND, next.kind.name)
            putString(KEY_TARGET, next.targetId)
            putString(KEY_DAY, on.toString())
        }
        _current.value = next
        _lesson.value = next.lessonLeft(on)
    }

    private fun LastActivity.lessonLeft(on: Long): LeftLesson? = targetId?.takeIf { kind == ActivityKind.Lesson }?.let { LeftLesson(it, on) }

    /**
     * Follows a lesson, text or topic renamed in `deck/ids.json` to its current ID, so Today still
     * opens it after an update.
     */
    fun rename(changes: IdChanges) {
        _current.value?.let { last -> last.renamed(changes)?.let { write(it, _lesson.value?.day ?: today()) } }
        _chosen.value?.let { choice -> choice.activity.renamed(changes)?.let { choose(it, choice.day) } }
    }

    /** This under its new ID, or null when that is still the one it has. */
    private fun LastActivity.renamed(changes: IdChanges): LastActivity? {
        val target = targetId ?: return null
        val table = when (kind) {
            ActivityKind.Lesson -> changes.lessons
            ActivityKind.Reading -> changes.readings
            ActivityKind.Topic -> changes.topics
            ActivityKind.Situation -> changes.situations
            ActivityKind.Mistake -> changes.mistakes
            else -> return null
        }
        return table.current(target).takeIf { it != target }?.let { copy(targetId = it) }
    }

    fun clear() {
        prefs.edit { clear() }
        _current.value = null
        _lesson.value = null
        _chosen.value = null
        _knownInTexts.value = emptyMap()
    }

    private fun readKnown(): Map<String, KnownWords> = prefs.stringSet(KEY_KNOWN).orEmpty().mapNotNull { raw ->
        val (id, known, words) = raw.split(' ').takeIf { it.size == 3 } ?: return@mapNotNull null
        val of = words.toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
        known.toIntOrNull()?.takeIf { it in 0..of }?.let { id to KnownWords(it, of) }
    }.toMap()

    private fun read(): LastActivity? = activity(KEY_KIND, KEY_TARGET)

    /** What an earlier version kept has no day, and gets the one it is first seen on here. */
    private fun readDay(): Long = prefs.string(KEY_DAY)?.toLongOrNull()
        ?: today().also { now -> prefs.edit { putString(KEY_DAY, now.toString()) } }

    private fun readChoice(): TodayChoice? {
        val day = prefs.string(KEY_CHOSEN_DAY)?.toLongOrNull() ?: return null
        return activity(KEY_CHOSEN_KIND, KEY_CHOSEN_TARGET)?.let { TodayChoice(it, day) }
    }

    private fun activity(kindKey: String, targetKey: String): LastActivity? {
        val raw = prefs.string(kindKey) ?: return null
        val kind = ActivityKind.entries.firstOrNull { it.name == raw } ?: return null
        return LastActivity(kind, prefs.string(targetKey)?.takeIf { it.isNotBlank() })
    }

    internal companion object {
        const val KEY_KIND = "kind"
        const val KEY_TARGET = "target"
        const val KEY_DAY = "day"
        const val KEY_CHOSEN_KIND = "chosen_kind"
        const val KEY_CHOSEN_TARGET = "chosen_target"
        const val KEY_CHOSEN_DAY = "chosen_day"
        const val KEY_KNOWN = "known_in_texts"
    }
}
