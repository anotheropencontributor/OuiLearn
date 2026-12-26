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

/**
 * Where a text read aloud is: the paragraph it is [at], counted from 0 over the whole text, and
 * whether it is [playing]. It is [quiet] when the device has no French voice to read it with, and
 * [busy] when it keeps its sound for something else, such as a call.
 */
data class ListeningUi(val at: Int, val playing: Boolean, val slow: Boolean = false, val quiet: Boolean = false, val busy: Boolean = false)

/**
 * Reads a text aloud, one paragraph after the other. A pause goes on from the start of the
 * paragraph it stopped in, as a voice can't start in the middle of one on every device.
 */
class Listening(private val speaker: Speaker, private val settings: SettingsRepository, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<ListeningUi?>(null)

    /** Null while nothing is being listened to. */
    val state: StateFlow<ListeningUi?> = _state.asStateFlow()

    private val _finished = Channel<Unit>(Channel.CONFLATED)

    /** Tells that the last paragraph has been read to its end. */
    val finished: Flow<Unit> = _finished.receiveAsFlow()

    private var paragraphs = emptyList<String>()
    private var slow = false
    private var run: Job? = null

    /** Starts listening to [texts], a text's paragraphs, at the one numbered [from]. */
    fun start(texts: List<String>, from: Int) {
        if (texts.isEmpty()) return
        paragraphs = texts.map { it.replace(CUT, "").trim() }
        play(from)
    }

    /** Goes to paragraph [at], and reads on from there unless it was paused. */
    fun moveTo(at: Int) {
        val now = _state.value ?: return
        val to = at.coerceIn(paragraphs.indices)
        if (now.playing) play(to) else _state.value = now.copy(at = to, quiet = false, busy = false)
    }

    fun play(from: Int = _state.value?.at ?: 0) {
        val start = from.coerceIn(paragraphs.indices)
        _state.value = ListeningUi(start, playing = true, slow = slow)
        val before = run
        run = scope.launch {
            // The voice has let go of the device's sound before it takes hold of it again.
            before?.cancelAndJoin()
            val chosen = settings.current()
            val spoken = if (slow) chosen.copy(speechRate = (chosen.speechRate * SLOWER).coerceAtLeast(SLOWEST)) else chosen
            var heard = false
            val end = speaker.read(paragraphs.drop(start), spoken) { n ->
                if (n > 0) heard = true
                _state.update { it?.copy(at = start + n) }
            }
            when (end) {
                SpeechEnd.Finished -> {
                    _state.value = null
                    _finished.trySend(Unit)
                }
                SpeechEnd.Stopped -> _state.update { it?.copy(playing = false) }
                SpeechEnd.NoVoice -> _state.update { it?.copy(playing = false, quiet = true) }
                // A voice that never said a word is as good as none.
                SpeechEnd.Failed -> _state.update { it?.copy(playing = false, quiet = !heard) }
                SpeechEnd.Busy -> _state.update { it?.copy(playing = false, busy = true) }
            }
        }
    }

    fun pause() {
        if (_state.value?.playing != true) return
        run?.cancel()
        _state.update { it?.copy(playing = false) }
    }

    /** Slower or back to the learner's own speed, from the start of the paragraph being read. */
    fun setSlow(on: Boolean) {
        slow = on
        _state.update { it?.copy(slow = on) }
        if (_state.value?.playing == true) play()
    }

    fun close() {
        run?.cancel()
        _state.value = null
    }

    private companion object {
        /** Where a passage is left out, which a voice would spell out or say as « points de suspension ». */
        val CUT = Regex("\\s*\\[…]")

        /** How much slower Slow is than the learner's own speed. */
        const val SLOWER = 0.7f

        /** The slowest speed Settings offers. */
        const val SLOWEST = 0.5f
    }
}
