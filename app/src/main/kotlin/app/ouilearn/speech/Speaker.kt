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

package app.ouilearn.speech

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import app.ouilearn.core.deck.Region
import app.ouilearn.data.Settings
import app.ouilearn.data.VoiceAccent
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

class AndroidSpeaker(private val context: Context) : Speaker {
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: (() -> Unit)? = null
    private var currentLocale: Locale? = null
    private var utteranceCounter = 0L
    private var activeUtteranceId: String? = null

    /** What the active utterance owes its answer to, when it is part of a text being [read]. */
    private var ending: CompletableDeferred<SpeechEnd>? = null

    /** False once the engine has said it can't read [currentLocale] nor any other French. */
    private var french = true

    private val _speaking = MutableStateFlow<String?>(null)
    /** The normalized text currently being read aloud, or null when idle. */
    override val speaking: StateFlow<String?> = _speaking.asStateFlow()

    private val _unread = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val unread: Flow<Unit> = _unread.asSharedFlow()

    private val audio = context.getSystemService(AudioManager::class.java)

    /** Lowers other apps' sound while a word is read. */
    private val overOthers = soundRequest(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).build()
    private val letOthersBack = Runnable { val _ = audio.abandonAudioFocusRequest(overOthers) }

    var available: Boolean = true
        private set

    override fun say(text: String, settings: Settings) {
        if (text.isBlank()) return
        if (_speaking.value == text) {
            stop()
            return
        }
        main.removeCallbacks(letOthersBack)
        val _ = audio.requestAudioFocus(overOthers)
        begin(text, settings, null)
    }

    override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit): SpeechEnd {
        stop()
        val quiet = AudioHold(context) { stop() }
        try {
            if (!quiet.held) return SpeechEnd.Busy
            texts.forEachIndexed { i, text ->
                onStart(i)
                val end = CompletableDeferred<SpeechEnd>()
                begin(text, settings, end)
                try {
                    val how = end.await()
                    // The next try starts the engine afresh: it may have a voice by then, or have been updated under us.
                    if (how == SpeechEnd.NoVoice || how == SpeechEnd.Failed) shutdown()
                    if (how != SpeechEnd.Finished) return how
                } catch (e: CancellationException) {
                    if (ending === end) stop()
                    throw e
                }
            }
            return SpeechEnd.Finished
        } finally {
            quiet.release()
        }
    }

    private fun begin(spoken: String, settings: Settings, end: CompletableDeferred<SpeechEnd>?) {
        val before = ending
        ending = end
        before?.complete(SpeechEnd.Stopped)
        _speaking.value = spoken
        activeUtteranceId = null
        whenReady { say(spoken, settings, end, again = true) }
    }

    /** Reads [spoken] with the engine there is. When that one no longer answers, [again] starts another in its place. */
    private fun say(spoken: String, settings: Settings, end: CompletableDeferred<SpeechEnd>?, again: Boolean) {
        val engine = tts ?: return
        val utteranceId = "u-${++utteranceCounter}"
        activeUtteranceId = utteranceId
        val locale = localeFor(settings)
        if (locale != currentLocale) {
            french = engine.setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE ||
                engine.setLanguage(Locale.FRENCH) >= TextToSpeech.LANG_AVAILABLE
            currentLocale = locale
        }
        if (!french) {
            // Any other voice would read the French as its own language. One may be there by the next try.
            currentLocale = null
            return finish(SpeechEnd.NoVoice)
        }
        engine.setSpeechRate(settings.speechRate)
        val parts = spokenParts(spoken, TextToSpeech.getMaxSpeechInputLength() - 1)
        // The last part tells how the whole of it ended.
        val taken = parts.withIndex().all { (i, part) ->
            val last = i == parts.lastIndex
            val queue = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(part, queue, null, if (last) utteranceId else "$utteranceId-$i") == TextToSpeech.SUCCESS
        }
        if (taken || activeUtteranceId != utteranceId) return
        if (!again) return finish(SpeechEnd.Failed)
        // Android can let go of a voice whose app was stopped, and not come back to it by itself.
        activeUtteranceId = null
        letGo()
        whenReady { say(spoken, settings, end, again = false) }
    }

    private fun whenReady(action: () -> Unit) {
        if (ready) return action()
        pending = action
        ensureEngine()
    }

    private fun finish(how: SpeechEnd) {
        val end = ending
        ending = null
        activeUtteranceId = null
        _speaking.value = null
        // The next word often follows at once, and music would swell between the two.
        main.removeCallbacks(letOthersBack)
        main.postDelayed(letOthersBack, WORDS_APART_MS)
        if (end != null) end.complete(how) else if (how == SpeechEnd.NoVoice) _unread.tryEmit(Unit)
    }

    override fun stop() {
        // A word asked for while the engine was still starting must not play after the screen closed.
        pending = null
        finish(SpeechEnd.Stopped)
        tts?.stop()
    }

    fun shutdown() {
        pending = null
        finish(SpeechEnd.Stopped)
        letGo()
    }

    private fun letGo() {
        tts?.shutdown()
        tts = null
        ready = false
        currentLocale = null
    }

    private fun ensureEngine() {
        if (tts != null) return
        lateinit var engine: TextToSpeech
        engine = TextToSpeech(context.applicationContext) { status ->
            // Post to the main thread so tts is always assigned first and stop()/shutdown() can't race.
            main.post {
                if (tts !== engine) return@post
                ready = status == TextToSpeech.SUCCESS
                available = ready
                if (ready) {
                    engine.setOnUtteranceProgressListener(
                        object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) = Unit
                            override fun onDone(utteranceId: String?) = finishIfCurrent(utteranceId, SpeechEnd.Finished)
                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) = finishIfCurrent(utteranceId, SpeechEnd.Failed)
                            override fun onError(utteranceId: String?, errorCode: Int) = finishIfCurrent(
                                utteranceId,
                                if (errorCode == TextToSpeech.ERROR_NOT_INSTALLED_YET) SpeechEnd.NoVoice else SpeechEnd.Failed,
                            )
                            override fun onStop(utteranceId: String?, interrupted: Boolean) = finishIfCurrent(utteranceId, SpeechEnd.Stopped)
                        },
                    )
                    val waiting = pending
                    pending = null
                    waiting?.invoke()
                } else {
                    // No engine yet (still installing, or none set): let the next tap try again.
                    engine.shutdown()
                    tts = null
                    pending = null
                    finish(SpeechEnd.NoVoice)
                }
            }
        }
        tts = engine
    }

    private fun finishIfCurrent(utteranceId: String?, how: SpeechEnd) {
        main.post { if (utteranceId != null && utteranceId == activeUtteranceId) finish(how) }
    }

    private fun localeFor(settings: Settings): Locale = when (settings.voiceAccent) {
        VoiceAccent.France -> Locale.FRANCE
        VoiceAccent.Quebec -> Locale.CANADA_FRENCH
        VoiceAccent.FollowRegion -> if (settings.region == Region.Quebec) Locale.CANADA_FRENCH else Locale.FRANCE
    }
}

/**
 * [text] in parts of up to [most] characters, as the system takes no more at a time: a long text
 * pasted without paragraphs is one. It is cut after a sentence, or else between two words.
 */
internal fun spokenParts(text: String, most: Int): List<String> = buildList {
    var rest = text
    while (rest.length > most) {
        val start = rest.take(most)
        val sentence = SENTENCE_END.findAll(start).lastOrNull()?.range?.last
        val cut = (sentence ?: start.indexOfLast { it.isWhitespace() }.takeIf { it > 0 } ?: (most - 1)) + 1
        add(rest.take(cut).trim())
        rest = rest.drop(cut).trim()
    }
    if (rest.isNotEmpty() || isEmpty()) add(rest)
}

private val SENTENCE_END = Regex("""[.!?…]([\s\u00A0\u202F]?»)?\s""")

private const val WORDS_APART_MS = 1_000L

private fun soundRequest(gain: Int) = AudioFocusRequest.Builder(gain).setAudioAttributes(
    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
)

/**
 * Holds other apps' audio back while a text is read aloud, until it is [release]d. A call, or
 * another app that starts to play, ends the reading ([onLost]), and so do headphones pulled out,
 * which would leave the text playing to the whole room.
 */
private class AudioHold(private val context: Context, private val onLost: () -> Unit) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val request = soundRequest(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setOnAudioFocusChangeListener { change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) onLost()
        }
        .build()
    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = onLost()
    }

    /** False when the device keeps its sound for something else, such as a call. */
    val held = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED

    init {
        ContextCompat.registerReceiver(context, unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun release() {
        context.unregisterReceiver(unplugged)
        val _ = audio.abandonAudioFocusRequest(request)
    }
}
