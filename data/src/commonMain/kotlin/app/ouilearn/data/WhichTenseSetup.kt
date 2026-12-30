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
import app.ouilearn.core.whichtense.Misses
import app.ouilearn.core.whichtense.TenseGroup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How the learner answers in Which tense?. [stored] is never changed. */
enum class TenseAnswering(internal val stored: String) {
    Choose("choose"),

    /** The verb is typed once the learner does well in its contrast. */
    ChooseThenType("choose_then_type"),
    Type("type"),
    ;

    companion object {
        /** Until the learner picks one, it is typed more often the higher their level. */
        fun startingAt(level: Level): TenseAnswering = when {
            level <= Level.A2 -> Choose
            level <= Level.B2 -> ChooseThenType
            else -> Type
        }
    }
}

/**
 * What Which tense? asks, in a round of about 10 or until the learner stops ([endless]). [groups] is empty and
 * [answering] is null until they choose, and until then both follow their level.
 */
data class WhichTensePractice(val groups: Set<TenseGroup> = emptySet(), val answering: TenseAnswering? = null, val endless: Boolean = false) {
    fun groupsFor(level: Level): Set<TenseGroup> = groups.ifEmpty { TenseGroup.startingAt(level) }

    fun answeringFor(level: Level): TenseAnswering = answering ?: TenseAnswering.startingAt(level)

    /** Whether a verb of [group] is typed, after so many answers [right] among the last ones there. */
    fun types(group: TenseGroup, level: Level, right: Int): Boolean = when (answeringFor(level)) {
        TenseAnswering.Choose -> false
        // « avant que je parte » or « avant de partir » is a choice between two turns of phrase more than a form to recall.
        TenseAnswering.ChooseThenType -> right >= TYPED_AFTER && (answering != null || group != TenseGroup.SubjonctifInfinitif)
        TenseAnswering.Type -> answering != null || group != TenseGroup.SubjonctifInfinitif
    }

    companion object {
        /** One round's worth of right answers. */
        const val TYPED_AFTER = 10
    }
}

/**
 * What the learner last chose to practise in Which tense?, or null before they have, and how their last answers in each
 * contrast went. Those only say what to ask more often and when to type, and nothing about what they know.
 */
class WhichTenseSetup(private val prefs: KeyValueStore) : TrainerSetup {
    private val _practice = MutableStateFlow(read(prefs))
    val practice: StateFlow<WhichTensePractice?> = _practice.asStateFlow()

    private val _answers = MutableStateFlow(readAnswers(prefs))

    /** The last [MOST_KEPT] answers in each contrast, true for right on the first try, with the latest at the end. */
    val answers: StateFlow<Map<TenseGroup, List<Boolean>>> = _answers.asStateFlow()

    private fun read(prefs: KeyValueStore): WhichTensePractice? {
        val length = prefs.string(KEY_LENGTH) ?: return null
        // A contrast of a later version is left out, and with none left the level chooses again.
        val groups = TenseGroup.parse(prefs.string(KEY_GROUPS)).toSet()
        val answering = prefs.string(KEY_ANSWERING)?.let { stored -> TenseAnswering.entries.firstOrNull { it.stored == stored } }
        return WhichTensePractice(groups, answering, endless = length == ENDLESS)
    }

    private fun readAnswers(prefs: KeyValueStore): Map<TenseGroup, List<Boolean>> = prefs.string(KEY_ANSWERS).orEmpty().split(',').mapNotNull { one ->
        val group = TenseGroup.of(one.substringBefore('=')) ?: return@mapNotNull null
        val last = one.substringAfter('=', "").filter { it == RIGHT || it == MISSED }.takeLast(MOST_KEPT)
        if (last.isEmpty()) null else group to last.map { it == RIGHT }
    }.toMap()

    fun choose(practice: WhichTensePractice): Unit = locked(this) {
        prefs.edit { put(practice) }
        _practice.value = practice
    }

    fun answered(group: TenseGroup, right: Boolean): Unit = locked(this) {
        val all = _answers.value
        val next = all + (group to (all[group].orEmpty() + right).takeLast(MOST_KEPT))
        prefs.edit { put(next) }
        _answers.value = next
    }

    /** How many of the last answers in [group] were right. */
    fun rightIn(group: TenseGroup): Int = _answers.value[group].orEmpty().count { it }

    /** The share of the last answers in each contrast that was missed. */
    fun misses(): Misses = _answers.value.mapValues { (_, last) -> last.takeLast(LATELY).let { late -> late.count { !it }.toDouble() / late.size } }

    private fun KeyValueStore.Editor.put(practice: WhichTensePractice) {
        putString(KEY_GROUPS, TenseGroup.write(TenseGroup.entries.filter { it in practice.groups }).ifEmpty { null })
        putString(KEY_ANSWERING, practice.answering?.stored)
        putString(KEY_LENGTH, if (practice.endless) ENDLESS else ROUND)
    }

    private fun KeyValueStore.Editor.put(answers: Map<TenseGroup, List<Boolean>>) = putString(
        KEY_ANSWERS,
        answers.entries.sortedBy { it.key }.joinToString(",") { (group, last) -> group.id + "=" + last.joinToString("") { if (it) "$RIGHT" else "$MISSED" } }.ifEmpty { null },
    )

    fun clear(): Unit = locked(this) {
        prefs.edit { clear() }
        _practice.value = null
        _answers.value = emptyMap()
    }

    override fun export(): Map<String, String> = locked(this) {
        TextValues().apply {
            edit {
                _practice.value?.let { put(it) }
                put(_answers.value)
            }
        }.values
    }

    override fun restore(values: Map<String, String>): Unit = locked(this) {
        val backup = TextValues(values)
        val practice = read(backup)
        val answers = readAnswers(backup)
        prefs.edit {
            clear()
            if (practice != null) put(practice)
            put(answers)
        }
        _practice.value = practice
        _answers.value = answers
    }

    private companion object {
        const val KEY_GROUPS = "groups"
        const val KEY_ANSWERING = "answering"
        const val KEY_LENGTH = "length"
        const val KEY_ANSWERS = "answers"
        const val ENDLESS = "Endless"
        const val ROUND = "Round"
        const val RIGHT = '1'
        const val MISSED = '0'

        /** Two rounds' worth. */
        const val MOST_KEPT = 20

        /** What a round goes by when it brings back what was missed. */
        const val LATELY = 10
    }
}
