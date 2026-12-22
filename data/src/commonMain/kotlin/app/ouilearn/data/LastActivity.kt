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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The practice Today offers to continue. [Phrases] keeps the trainer's [PhraseKind][app.ouilearn.core.phrases.PhraseKind] name as its target. */
enum class ActivityKind { Gender, Topic, Lesson, Reading, Conjugation, Situation, Mistake, Phrases }

data class LastActivity(val kind: ActivityKind, val targetId: String? = null)

/** What the learner picked under **Something else** on Today, on the study day numbered [day]. */
data class TodayChoice(val activity: LastActivity, val day: Long)

/**
 * Remembers the practice opened last, so Today can offer to finish it, and what the learner picked
 * there instead, which holds until the study day ends.
 */
class LastActivityStore(private val prefs: KeyValueStore) {
    private val _current = MutableStateFlow(read())
    val current: StateFlow<LastActivity?> = _current.asStateFlow()

    private val _chosen = MutableStateFlow(readChoice())
    val chosen: StateFlow<TodayChoice?> = _chosen.asStateFlow()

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

    fun record(kind: ActivityKind, targetId: String? = null) {
        val next = LastActivity(kind, targetId?.takeIf { it.isNotBlank() })
        prefs.edit {
            putString(KEY_KIND, next.kind.name)
            putString(KEY_TARGET, next.targetId)
        }
        _current.value = next
    }

    /**
     * Follows a lesson, text or topic renamed in `deck/ids.json` to its current ID, so Today still
     * opens it after an update.
     */
    fun rename(changes: IdChanges) {
        _current.value?.let { last -> last.renamed(changes)?.let { record(it.kind, it.targetId) } }
        _chosen.value?.let { choice -> choice.activity.renamed(changes)?.let { choose(it, choice.day) } }
    }

    /** This under its new ID, or null when that is still the one it has. */
    private fun LastActivity.renamed(changes: IdChanges): LastActivity? {
        val target = targetId ?: return null
        val table = when (kind) {
            ActivityKind.Lesson -> changes.lessons
            ActivityKind.Reading -> changes.readings
            ActivityKind.Topic -> changes.topics
            else -> return null
        }
        return table.current(target).takeIf { it != target }?.let { copy(targetId = it) }
    }

    fun clear() {
        prefs.edit { clear() }
        _current.value = null
        _chosen.value = null
    }

    private fun read(): LastActivity? = activity(KEY_KIND, KEY_TARGET)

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
        const val KEY_CHOSEN_KIND = "chosen_kind"
        const val KEY_CHOSEN_TARGET = "chosen_target"
        const val KEY_CHOSEN_DAY = "chosen_day"
    }
}
