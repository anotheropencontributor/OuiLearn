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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package app.ouilearn.ios

import app.ouilearn.core.deck.Region
import app.ouilearn.data.Settings
import app.ouilearn.data.VoiceAccent
import app.ouilearn.ui.platform.Said
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.objcPtr
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.AVAudioSessionCategoryOptionDuckOthers
import platform.AVFAudio.AVAudioSessionCategoryOptions
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionModeDefault
import platform.AVFAudio.AVAudioSessionModeSpokenAudio
import platform.AVFAudio.AVAudioSessionRouteChangeNotification
import platform.AVFAudio.AVAudioSessionRouteChangeReasonKey
import platform.AVFAudio.AVAudioSessionRouteChangeReasonOldDeviceUnavailable
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesisAvailableVoicesDidChangeNotification
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesisVoiceQualityEnhanced
import platform.AVFAudio.AVSpeechSynthesisVoiceQualityPremium
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechUtterance
import platform.AVFAudio.AVSpeechUtteranceDefaultSpeechRate
import platform.AVFAudio.AVSpeechUtteranceMaximumSpeechRate
import platform.AVFAudio.AVSpeechUtteranceMinimumSpeechRate
import platform.AVFAudio.setActive
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSRange
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Reads French aloud with the device's own voices. A tapped word plays even with the ring switch
 * on silent, as the learner asked for it, and lowers other audio while it plays. The best voice
 * installed for the accent is used, so a learner who downloads an enhanced voice in Settings hears it.
 */
class IosSpeaker : Speaker {
    private val synthesizer = AVSpeechSynthesizer()
    private val _speaking = MutableStateFlow<String?>(null)
    override val speaking: StateFlow<String?> = _speaking.asStateFlow()
    private val _lastSaid = MutableStateFlow<Said?>(null)
    override val lastSaid: StateFlow<Said?> = _lastSaid.asStateFlow()
    private val _unread = MutableSharedFlow<SpeechEnd>(extraBufferCapacity = 1)
    override val unread: Flow<SpeechEnd> = _unread.asSharedFlow()
    private var current: AVSpeechUtterance? = null

    /** What [current] owes its answer to, when it is part of a text being [read]. */
    private var ending: CompletableDeferred<SpeechEnd>? = null

    /** How the audio session is held for reading aloud, or null while it is the quiet one. */
    private var held: AVAudioSessionCategoryOptions? = null

    /** The voice found for each accent, until the device's voices change: listing them all takes a while. */
    private val voices = mutableMapOf<VoiceAccent, AVSpeechSynthesisVoice>()

    private val delegate = object : NSObject(), AVSpeechSynthesizerDelegateProtocol {
        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didFinishSpeechUtterance: AVSpeechUtterance) =
            onMain { finished(didFinishSpeechUtterance, SpeechEnd.Finished) }

        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didCancelSpeechUtterance: AVSpeechUtterance) =
            onMain { finished(didCancelSpeechUtterance, SpeechEnd.Stopped) }

        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, willSpeakRangeOfSpeechString: CValue<NSRange>, utterance: AVSpeechUtterance) {
            val at = willSpeakRangeOfSpeechString.useContents { location.toInt() }
            onMain { if (utterance.isSame(current)) _lastSaid.value = Said(utterance.speechString, at) }
        }
    }

    init {
        synthesizer.delegate = delegate
        quietSession()
        watch()
    }

    override fun say(text: String, settings: Settings) {
        if (text.isBlank()) return
        if (_speaking.value == text) return stop()
        // The session is kept from one word to the next, or music would jump up and down between them.
        hush()
        if (!playSession(AVAudioSessionCategoryOptionDuckOthers)) {
            quietSession()
            _unread.tryEmit(SpeechEnd.Busy)
            return
        }
        begin(text, settings, voice(accent(settings)), null)
    }

    /** A whole text holds other audio back rather than lowering it: two stories at once are none. */
    override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit): SpeechEnd {
        stop()
        val voice = voice(accent(settings)) ?: return SpeechEnd.NoVoice
        if (!playSession(0u)) {
            quietSession()
            return SpeechEnd.Busy
        }
        try {
            texts.forEachIndexed { i, text ->
                onStart(i)
                val end = CompletableDeferred<SpeechEnd>()
                begin(text, settings, voice, end)
                try {
                    val how = end.await()
                    if (how != SpeechEnd.Finished) return how
                } catch (e: CancellationException) {
                    if (ending === end) stop()
                    throw e
                }
            }
            return SpeechEnd.Finished
        } finally {
            // Another text may have started by now, and the session is its own.
            if (current == null) quietSession()
        }
    }

    private fun begin(spoken: String, settings: Settings, voice: AVSpeechSynthesisVoice?, end: CompletableDeferred<SpeechEnd>?) {
        val utterance = AVSpeechUtterance(string = spoken)
        utterance.voice = voice
        utterance.rate = (AVSpeechUtteranceDefaultSpeechRate * settings.speechRate)
            .coerceIn(AVSpeechUtteranceMinimumSpeechRate, AVSpeechUtteranceMaximumSpeechRate)
        current = utterance
        ending = end
        _speaking.value = spoken
        _lastSaid.value = null
        synthesizer.speakUtterance(utterance)
    }

    override fun stop() {
        if (current == null) return
        hush()
        quietSession()
    }

    /** Ends what is being read and leaves the session as it is. */
    private fun hush() {
        if (current == null) return
        val end = ending
        current = null
        ending = null
        _speaking.value = null
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        end?.complete(SpeechEnd.Stopped)
    }

    private fun finished(utterance: AVSpeechUtterance, how: SpeechEnd) {
        if (!utterance.isSame(current)) return
        val end = ending
        current = null
        ending = null
        _speaking.value = null
        // The next paragraph of a text follows at once, and keeps the session.
        if (end == null) quietSession() else end.complete(how)
    }

    /**
     * A call, or headphones pulled out, ends what is being read. The voices are looked for again once
     * the device's own list changes, and after a visit to Settings, where they are downloaded.
     */
    private fun watch() {
        val center = NSNotificationCenter.defaultCenter
        val queue = NSOperationQueue.mainQueue
        center.addObserverForName(AVAudioSessionInterruptionNotification, null, queue) { stop() }
        center.addObserverForName(AVAudioSessionRouteChangeNotification, null, queue) { note ->
            // Compared as text: the number may come out of the map as an NSNumber or as one of Kotlin's own.
            val reason = note?.userInfo?.get(AVAudioSessionRouteChangeReasonKey)?.toString()
            if (reason == AVAudioSessionRouteChangeReasonOldDeviceUnavailable.toString()) stop()
        }
        center.addObserverForName(AVSpeechSynthesisAvailableVoicesDidChangeNotification, null, queue) { voices.clear() }
        center.addObserverForName(UIApplicationWillEnterForegroundNotification, null, queue) { voices.clear() }
    }

    /** False when the device keeps its sound for something else, such as a call. */
    private fun playSession(options: AVAudioSessionCategoryOptions): Boolean {
        if (held == options) return true
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayback, AVAudioSessionModeSpokenAudio, options, null)
        return session.setActive(true, null).also { held = if (it) options else null }
    }

    /** Back to the session the app's sounds use, which the ring switch silences, letting other audio come back up. */
    private fun quietSession() {
        held = null
        val session = AVAudioSession.sharedInstance()
        session.setActive(false, AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, null)
        session.setCategory(AVAudioSessionCategoryAmbient, AVAudioSessionModeDefault, 0u, null)
    }

    private fun accent(settings: Settings): VoiceAccent = when (settings.voiceAccent) {
        VoiceAccent.FollowRegion -> if (settings.region == Region.Quebec) VoiceAccent.Quebec else VoiceAccent.France
        else -> settings.voiceAccent
    }

    private fun voice(accent: VoiceAccent): AVSpeechSynthesisVoice? =
        voices[accent] ?: best(accent)?.also { voices[accent] = it }

    private fun best(accent: VoiceAccent): AVSpeechSynthesisVoice? {
        val wanted = if (accent == VoiceAccent.Quebec) "fr-CA" else "fr-FR"
        val french = AVSpeechSynthesisVoice.speechVoices().filterIsInstance<AVSpeechSynthesisVoice>()
            .filter { it.language.startsWith("fr") }
        val matching = french.filter { it.language == wanted }.ifEmpty { french }
        return matching.maxByOrNull { rank(it) } ?: AVSpeechSynthesisVoice.voiceWithLanguage(wanted)
    }

    /** Eloquence's old robotic voices, such as Eddy and Grandma, count as default ones too and can be listed first. */
    private fun rank(voice: AVSpeechSynthesisVoice): Int = when {
        voice.quality == AVSpeechSynthesisVoiceQualityPremium -> 2
        voice.quality == AVSpeechSynthesisVoiceQualityEnhanced -> 1
        ".eloquence." in voice.identifier -> -1
        else -> 0
    }

    private fun onMain(block: () -> Unit) = dispatch_async(dispatch_get_main_queue(), block)
}

/**
 * Whether this is the very utterance [other] is. Kotlin wraps an Objective-C object anew each time iOS hands it
 * over, so `===` is false even for the same one.
 */
private fun AVSpeechUtterance.isSame(other: AVSpeechUtterance?): Boolean = other != null && objcPtr() == other.objcPtr()

/** How the speaker tells one utterance from another, for the app's tests: nothing is read. */
object SpeechCheck {
    fun same(one: AVSpeechUtterance, other: AVSpeechUtterance): Boolean = one.isSame(other)
}
