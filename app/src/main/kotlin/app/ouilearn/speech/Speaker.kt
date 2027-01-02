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
import android.os.HandlerThread
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import app.ouilearn.core.deck.Region
import app.ouilearn.data.Settings
import app.ouilearn.data.VoiceAccent
import app.ouilearn.ui.platform.Said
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

/**
 * Reads French aloud with Android's voice. Each call to the engine waits for another app, up to half a
 * second for the first word after a start, so all of them are made on a thread of their own ([voice]).
 * What the app asks for and shows stays on the main thread.
 */
class AndroidSpeaker(private val context: Context) : Speaker {
    private val main = Handler(Looper.getMainLooper())
    private val voice by lazy { Handler(HandlerThread("voice").apply { start() }.looper) }

    // These five are only for the voice's thread.
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: Request? = null
    private var currentLocale: Locale? = null

    /** False once the engine has said it can't read [currentLocale] nor any other French. */
    private var french = true

    private var utteranceCounter = 0L

    /** What is being read, or waits for the engine. Written on the main thread. */
    @Volatile
    private var activeUtteranceId: String? = null

    /** What the active utterance owes its answer to, when it is part of a text being [read]. */
    private var ending: CompletableDeferred<SpeechEnd>? = null

    private val _speaking = MutableStateFlow<String?>(null)
    /** The normalized text currently being read aloud, or null when idle. */
    override val speaking: StateFlow<String?> = _speaking.asStateFlow()

    private val _lastSaid = MutableStateFlow<Said?>(null)
    override val lastSaid: StateFlow<Said?> = _lastSaid.asStateFlow()

    /** The text handed to the engine last, and where in it each part of it starts. */
    private class Handed(val id: String, val text: String, val starts: List<Int>)

    @Volatile
    private var handed: Handed? = null

    private val _unread = MutableSharedFlow<SpeechEnd>(extraBufferCapacity = 1)
    override val unread: Flow<SpeechEnd> = _unread.asSharedFlow()

    private val audio = context.getSystemService(AudioManager::class.java)

    /** Lowers other apps' sound while a word is read. A call that comes in meanwhile ends the word. */
    private val overOthers = soundRequest(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK) {
        // A text that is [read] right after a word takes the sound from it too, and has its own hold on it.
        if (ending == null) stop()
    }
    private val letOthersBack = Runnable { val _ = audio.abandonAudioFocusRequest(overOthers) }

    @Volatile
    var available: Boolean = true
        private set

    override fun say(text: String, settings: Settings) {
        if (text.isBlank()) return
        if (_speaking.value == text) {
            stop()
            return
        }
        main.removeCallbacks(letOthersBack)
        if (audio.requestAudioFocus(overOthers) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            stop()
            _unread.tryEmit(SpeechEnd.Busy)
            return
        }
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
        _lastSaid.value = null
        val request = Request("u-${++utteranceCounter}", spoken, settings)
        activeUtteranceId = request.id
        voice.post { whenReady(request) }
    }

    private class Request(val id: String, val text: String, val settings: Settings, val again: Boolean = true)

    /** Reads [request] with the engine there is. When that one no longer answers, another is started in its place, once. */
    private fun say(request: Request) {
        val engine = tts ?: return
        val locale = localeFor(request.settings)
        if (locale != currentLocale) {
            french = engine.setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE ||
                engine.setLanguage(Locale.FRENCH) >= TextToSpeech.LANG_AVAILABLE
            currentLocale = locale
        }
        if (!french) {
            // Any other voice would read the French as its own language. One may be there by the next try.
            currentLocale = null
            return finishIfCurrent(request.id, SpeechEnd.NoVoice)
        }
        engine.setSpeechRate(request.settings.speechRate)
        val parts = spokenParts(request.text, TextToSpeech.getMaxSpeechInputLength() - 1)
        // It may have been stopped while the voice was being set.
        if (activeUtteranceId != request.id) return
        var from = 0
        handed = Handed(request.id, request.text, parts.map { part -> request.text.indexOf(part, from).coerceAtLeast(from).also { from = it + part.length } })
        // The last part tells how the whole of it ended.
        val taken = parts.withIndex().all { (i, part) ->
            val last = i == parts.lastIndex
            val queue = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(part, queue, null, if (last) request.id else "${request.id}$PART$i") == TextToSpeech.SUCCESS
        }
        if (taken || activeUtteranceId != request.id) return
        if (!request.again) return finishIfCurrent(request.id, SpeechEnd.Failed)
        // Android can let go of a voice whose app was stopped, and not come back to it by itself.
        letGo()
        whenReady(Request(request.id, request.text, request.settings, again = false))
    }

    private fun whenReady(request: Request) {
        if (activeUtteranceId != request.id) return
        if (ready) return say(request)
        pending = request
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
        if (end != null) end.complete(how) else if (how == SpeechEnd.NoVoice || how == SpeechEnd.Failed) _unread.tryEmit(how)
    }

    override fun stop() {
        finish(SpeechEnd.Stopped)
        voice.post {
            // A word asked for while the engine was still starting must not play after the screen closed.
            pending = null
            tts?.stop()
        }
    }

    fun shutdown() {
        finish(SpeechEnd.Stopped)
        voice.post {
            pending = null
            letGo()
        }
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
            // Posted, so that tts is always assigned first and stop() and shutdown() can't race.
            voice.post { if (tts === engine) started(engine, status == TextToSpeech.SUCCESS) }
        }
        tts = engine
    }

    private fun started(engine: TextToSpeech, works: Boolean) {
        ready = works
        available = works
        val waiting = pending
        pending = null
        if (!works) {
            // No engine yet (still installing, or none set): let the next tap try again.
            letGo()
            waiting?.let { finishIfCurrent(it.id, SpeechEnd.NoVoice) }
            return
        }
        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) = saidAt(utteranceId, start)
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
        waiting?.let(::whenReady)
    }

    /** Notes that the voice has come to the word at [start] in the part of the text called [utteranceId]. */
    private fun saidAt(utteranceId: String?, start: Int) {
        val now = handed ?: return
        if (now.id != activeUtteranceId || utteranceId?.substringBefore(PART) != now.id) return
        val part = utteranceId.substringAfter(PART, "").toIntOrNull() ?: now.starts.lastIndex
        _lastSaid.value = Said(now.text, now.starts[part] + start)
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

/** Between the name of a text and the number of its part, for all parts but the last. */
private const val PART = "/"

private const val WORDS_APART_MS = 1_000L

private fun soundRequest(gain: Int, onLost: () -> Unit) = AudioFocusRequest.Builder(gain)
    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
    .setOnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) onLost()
    }
    .build()

/**
 * Holds other apps' audio back while a text is read aloud, until it is [release]d. A call, or
 * another app that starts to play, ends the reading ([onLost]), and so do headphones pulled out,
 * which would leave the text playing to the whole room.
 */
private class AudioHold(private val context: Context, private val onLost: () -> Unit) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val request = soundRequest(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT, onLost)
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
