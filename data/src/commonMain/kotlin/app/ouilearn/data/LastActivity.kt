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

/** Remembers the most recent practice feature opened so Today can offer a quick resume button. */
class LastActivityStore(private val prefs: KeyValueStore) {
    private val _current = MutableStateFlow(read())
    val current: StateFlow<LastActivity?> = _current.asStateFlow()

    fun record(kind: ActivityKind, targetId: String? = null) {
        val next = LastActivity(kind, targetId?.takeIf { it.isNotBlank() })
        prefs.edit {
            putString(KEY_KIND, next.kind.name)
            putString(KEY_TARGET, next.targetId)
        }
        _current.value = next
    }

    /**
     * Follows a lesson, text or topic renamed in `deck/ids.json` to its current ID, so Today's
     * resume row still opens it after an update.
     */
    fun rename(changes: IdChanges) {
        val last = _current.value ?: return
        val target = last.targetId ?: return
        val table = when (last.kind) {
            ActivityKind.Lesson -> changes.lessons
            ActivityKind.Reading -> changes.readings
            ActivityKind.Topic -> changes.topics
            else -> return
        }
        val current = table.current(target)
        if (current != target) record(last.kind, current)
    }

    fun clear() {
        prefs.edit { clear() }
        _current.value = null
    }

    private fun read(): LastActivity? {
        val raw = prefs.string(KEY_KIND) ?: return null
        val kind = ActivityKind.entries.firstOrNull { it.name == raw } ?: return null
        return LastActivity(kind, prefs.string(KEY_TARGET)?.takeIf { it.isNotBlank() })
    }

    private companion object {
        const val KEY_KIND = "kind"
        const val KEY_TARGET = "target"
    }
}
