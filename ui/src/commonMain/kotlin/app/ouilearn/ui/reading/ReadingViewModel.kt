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

package app.ouilearn.ui.reading

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.OwnTexts
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.isOwnText
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.platform.Speaker
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReadingUi(
    val text: ReadingText? = null,
    val lessons: List<Lesson> = emptyList(),
    /** Points of grammar the text shows at work, the closest to its level first. */
    val points: List<GrammarPoint> = emptyList(),
    val topics: List<Topic> = emptyList(),
    /** The texts at this one's level, in the library's order, to offer the next one at the end. */
    val levelTexts: List<ReadingText> = emptyList(),
    /** A text of the learner's own was deleted while it was open. */
    val gone: Boolean = false,
)

/** How many points of grammar the end of a text leads to. */
private const val MOST_POINTS = 3

class ReadingViewModel(
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val settingsRepo: SettingsRepository,
    speaker: Speaker,
    private val study: StudyRepository,
    private val ownTexts: OwnTexts,
    id: String,
) : ViewModel() {
    private val _state = MutableStateFlow(ReadingUi())
    val state: StateFlow<ReadingUi> = _state.asStateFlow()
    val words = WordTools(deck, deckReady, settingsRepo, speaker, study, viewModelScope)
    val listening = Listening(speaker, settingsRepo, viewModelScope)

    init {
        if (isOwnText(id)) viewModelScope.launch {
            // It can be changed, or deleted, while its page waits behind another.
            ownTexts.observe().map { texts -> texts.firstOrNull { it.id == id } }.distinctUntilChanged().collect { text ->
                if (text != null) {
                    val french = text.paragraphs.map { it.fr }
                    // The voice would go on with the old words.
                    val before = _state.value.text
                    if (before != null && before.paragraphs.map { it.fr } != french) listening.close()
                    words.setText(emptyList(), french)
                }
                _state.update { it.copy(text = text ?: it.text, gone = text == null) }
            }
        } else viewModelScope.launch {
            val text = content.reading().texts.firstOrNull { it.id == id } ?: return@launch
            words.setText(text.glossary, text.paragraphs.flatMap { listOfNotNull(it.fr, it.footnote) })
            val lessons = content.lessons().lessons.filter { it.id in text.lessons }
            val levelTexts = content.reading().texts.filter { it.level == text.level }
            _state.update { it.copy(text = text, lessons = lessons, levelTexts = levelTexts) }
            // Only the end of the text shows them, so the text doesn't wait.
            val points = content.grammarPoints().points.filter { point -> point.texts.any { it.id == id } }
                .sortedBy { abs(it.level.ordinal - text.level.ordinal) }.take(MOST_POINTS)
            _state.update { it.copy(points = points) }
            deckReady.first { it }
            val topics = content.topics().filter { it.id in text.topics }
            _state.update { it.copy(topics = topics) }
        }
    }

    // A text being listened to stops with viewModelScope. The next text may be playing by now, as this
    // page goes only once the other has slid in.
    override fun onCleared() = words.hush()
}
