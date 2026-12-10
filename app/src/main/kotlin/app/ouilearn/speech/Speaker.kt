/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import app.ouilearn.core.deck.Region
import app.ouilearn.data.Settings
import app.ouilearn.data.VoiceAccent
import java.util.Locale

class Speaker(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: (() -> Unit)? = null
    private var currentLocale: Locale? = null

    var available: Boolean = true
        private set

    fun speak(text: String, settings: Settings) {
        val spoken = speakable(text)
        if (spoken.isBlank()) return
        val action = {
            tts?.let { engine ->
                val locale = localeFor(settings)
                if (locale != currentLocale) {
                    val result = engine.setLanguage(locale)
                    if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.setLanguage(Locale.FRENCH)
                    }
                    currentLocale = locale
                }
                engine.setSpeechRate(settings.speechRate)
                engine.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, spoken.hashCode().toString())
            }
            Unit
        }
        if (ready) action() else {
            pending = action
            ensureEngine()
        }
    }

    fun stop() {
        // A word asked for while the engine was still starting must not play after the screen closed.
        pending = null
        tts?.stop()
    }

    fun shutdown() {
        pending = null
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
                    pending?.invoke()
                } else {
                    // No engine yet (still installing, or none set): let the next tap try again.
                    engine.shutdown()
                    tts = null
                }
                pending = null
            }
        }
        tts = engine
    }

    private fun localeFor(settings: Settings): Locale = when (settings.voiceAccent) {
        VoiceAccent.France -> Locale.FRANCE
        VoiceAccent.Quebec -> Locale.CANADA_FRENCH
        VoiceAccent.FollowRegion -> if (settings.region == Region.Quebec) Locale.CANADA_FRENCH else Locale.FRANCE
    }

    companion object {
        fun speakable(text: String): String = text
            .replace(Regex("\\(.*?\\)"), "")
            .replace(Regex("\\s*\\+\\s*[^,;]*"), "")
            .replace(Regex("\\bqqn\\b"), "quelqu'un")
            .replace(Regex("\\bqqch\\b"), "quelque chose")
            .replace("…", "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
