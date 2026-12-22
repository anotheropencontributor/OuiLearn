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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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

    var available: Boolean = true
        private set

    override fun speak(text: String, settings: Settings) {
        val spoken = Speaker.speakable(text)
        if (spoken.isBlank()) return
        if (_speaking.value == spoken) {
            stop()
            return
        }
        begin(spoken, settings, null)
    }

    override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit): SpeechEnd {
        stop()
        val quiet = AudioHold(context) { stop() }
        try {
            // During a call, say.
            if (!quiet.held) return SpeechEnd.Stopped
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
        val utteranceId = "u-${++utteranceCounter}"
        activeUtteranceId = utteranceId
        ending = end
        before?.complete(SpeechEnd.Stopped)
        _speaking.value = spoken
        val action = {
            tts?.let { engine ->
                val locale = localeFor(settings)
                if (locale != currentLocale) {
                    french = engine.setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE ||
                        engine.setLanguage(Locale.FRENCH) >= TextToSpeech.LANG_AVAILABLE
                    currentLocale = locale
                }
                if (end != null && !french) {
                    finish(SpeechEnd.NoVoice)
                } else {
                    engine.setSpeechRate(settings.speechRate)
                    val status = engine.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                    if (status != TextToSpeech.SUCCESS && activeUtteranceId == utteranceId) finish(SpeechEnd.Failed)
                }
            }
            Unit
        }
        if (ready) action() else {
            pending = action
            ensureEngine()
        }
    }

    private fun finish(how: SpeechEnd) {
        val end = ending
        ending = null
        activeUtteranceId = null
        _speaking.value = null
        end?.complete(how)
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
                    pending?.invoke()
                } else {
                    // No engine yet (still installing, or none set): let the next tap try again.
                    engine.shutdown()
                    tts = null
                    finish(SpeechEnd.NoVoice)
                }
                pending = null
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
 * Holds other apps' audio back while a text is read aloud, until it is [release]d. A call, or
 * another app that starts to play, ends the reading ([onLost]), and so do headphones pulled out,
 * which would leave the text playing to the whole room.
 */
private class AudioHold(private val context: Context, private val onLost: () -> Unit) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
        )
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
