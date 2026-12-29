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

import app.ouilearn.core.reading.HeardPlace
import app.ouilearn.core.reading.HeardText
import app.ouilearn.data.SettingsRepository
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Where a text read aloud is: the paragraph it is [at], counted from 0 over the whole text, and
 * whether it is [playing]. The voice began, or begins again, [char] characters into that paragraph. It
 * is [quiet] when the device has no French voice to read it with, and [busy] when it keeps its sound
 * for something else, such as a call.
 */
data class ListeningUi(val at: Int, val playing: Boolean, val char: Int = 0, val quiet: Boolean = false, val busy: Boolean = false) {
    val place: HeardPlace get() = HeardPlace(at, char)
}

/**
 * Reads a text aloud, one paragraph after the other. A voice can't start at any word on every device,
 * so a pause goes on from the start of the sentence it stopped in.
 */
class Listening(
    private val speaker: Speaker,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    private val _state = MutableStateFlow<ListeningUi?>(null)

    /** Null while nothing is being listened to. */
    val state: StateFlow<ListeningUi?> = _state.asStateFlow()

    private val _finished = Channel<Unit>(Channel.CONFLATED)

    /** Tells that the last paragraph has been read to its end. */
    val finished: Flow<Unit> = _finished.receiveAsFlow()

    /** The text as it is read, for the bar that shows how far the voice is. */
    var text = HeardText(emptyList())
        private set
    private var run: Job? = null

    /** Whether the voice has got through a paragraph since this was opened, so that it is there when one fails. */
    private var heard = false

    /** What the voice was given last, from its [start] in the paragraph, when, and at which speed. */
    private class Spoken(val text: String, val start: HeardPlace, val since: TimeMark, val speed: Float)

    private var spoken: Spoken? = null

    /** Whether the voice tells which word it is at. Until it has, the place is worked out from its [pace]. */
    private var tells = false

    /** Characters a second at a speed of 1, as the last paragraphs were read. */
    private var pace = USUAL_PACE

    /** Starts listening to [texts], a text's paragraphs, at the one numbered [from]. */
    fun start(texts: List<String>, from: Int) {
        if (texts.isEmpty()) return
        text = HeardText(texts.map(Speaker::paragraph))
        heard = false
        play(from)
    }

    /** Goes to paragraph [at], and reads on from there unless it was paused. */
    fun moveTo(at: Int) = moveTo(HeardPlace(at.coerceIn(text.paragraphs.indices)))

    /** Goes to [place], the start of a sentence, and reads on from there unless it was paused. */
    fun moveTo(place: HeardPlace) {
        val now = _state.value ?: return
        if (now.playing) read(place) else _state.value = ListeningUi(place.paragraph, playing = false, char = place.char)
    }

    /** Reads on from where it was paused. */
    fun play() = read(_state.value?.place ?: HeardPlace(0))

    /** Reads from the start of paragraph [from]. */
    fun play(from: Int) = read(HeardPlace(from.coerceIn(text.paragraphs.indices)))

    private fun read(from: HeardPlace) {
        if (text.paragraphs.isEmpty()) return
        _state.value = ListeningUi(from.paragraph, playing = true, char = from.char)
        spoken = null
        val before = run
        run = scope.launch {
            // The voice has let go of the device's sound before it takes hold of it again.
            before?.cancelAndJoin()
            val chosen = settings.current()
            val speed = chosen.textSpeed
            val texts = text.paragraphs.drop(from.paragraph).mapIndexed { n, it -> if (n == 0) it.drop(from.char) else it }
            val end = speaker.read(texts, chosen.copy(speechRate = speed)) { n ->
                if (n > 0) {
                    heard = true
                    learnPace()
                }
                val start = if (n == 0) from else HeardPlace(from.paragraph + n)
                spoken = Spoken(texts[n], start, clock.markNow(), speed)
                _state.update { it?.copy(at = start.paragraph, char = start.char) }
            }
            when (end) {
                SpeechEnd.Finished -> {
                    learnPace()
                    _state.value = null
                    _finished.trySend(Unit)
                }
                SpeechEnd.Stopped -> hold()
                SpeechEnd.NoVoice -> _state.update { it?.copy(playing = false, quiet = true) }
                // A voice that never said a word is as good as none.
                SpeechEnd.Failed -> if (heard) hold() else _state.update { it?.copy(playing = false, quiet = true) }
                SpeechEnd.Busy -> _state.update { it?.copy(playing = false, busy = true) }
            }
        }
    }

    fun pause() {
        if (_state.value?.playing != true) return
        val at = sentence()
        run?.cancel()
        _state.update { it?.copy(playing = false, char = at) }
    }

    private fun hold() {
        val at = sentence()
        _state.update { it?.copy(playing = false, char = at) }
    }

    /** Reads texts at [speed] from now on, this one from the start of the sentence it is in. */
    fun setSpeed(speed: Float) {
        val playing = _state.value?.playing == true
        scope.launch {
            settings.update { it.copy(textRate = speed) }
            // Started since, it has the new speed already.
            val now = _state.value?.takeIf { playing && it.playing } ?: return@launch
            read(HeardPlace(now.at, sentence()))
        }
    }

    fun close() {
        run?.cancel()
        _state.value = null
    }

    /** Where the voice is: at the word it told of last, or else as far as it would have got at its usual pace. */
    fun place(): HeardPlace {
        val now = _state.value ?: return HeardPlace(0)
        val on = spoken?.takeIf { now.playing && it.start.paragraph == now.at } ?: return now.place
        val word = word(on)
        val into = when {
            word != null -> word
            tells -> 0
            // It waits for the voice at the end of the paragraph.
            else -> guess(on).toInt().coerceAtMost(on.text.length)
        }
        return HeardPlace(now.at, on.start.char + into)
    }

    private fun word(on: Spoken): Int? = speaker.lastSaid.value?.takeIf { it.text == on.text }?.also { tells = true }?.at

    private fun guess(on: Spoken): Float = on.since.elapsedNow().inWholeMilliseconds / 1000f * pace * on.speed

    /** The start of the sentence being read. A guess can be ahead of the voice, and words are better heard twice than missed. */
    private fun sentence(): Int {
        val here = place()
        val on = spoken ?: return here.char
        val sure = if (word(on) != null) here.char else on.start.char + ((here.char - on.start.char) * SURE_PART).toInt() - SURE_CHARS
        return text.sentence(here.copy(char = sure.coerceAtLeast(on.start.char))).char
    }

    private fun learnPace() {
        val on = spoken ?: return
        val seconds = on.since.elapsedNow().inWholeMilliseconds / 1000f
        if (on.text.length < ENOUGH_CHARS || seconds <= 0f) return
        pace = ((pace + on.text.length / seconds / on.speed) / 2).coerceIn(USUAL_PACE / 2, USUAL_PACE * 2)
    }

    private companion object {
        /** What the voices read in a second at a speed of 1, measured with the one for Linux. */
        const val USUAL_PACE = 16f

        /** The part of a guess to rely on, and the characters to take off it, about a second's worth. */
        const val SURE_PART = 0.85f
        const val SURE_CHARS = 15

        /** A shorter paragraph says little about the pace. */
        const val ENOUGH_CHARS = 60
    }
}
