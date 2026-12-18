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
import app.ouilearn.ui.platform.Speaker
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.AVAudioSessionCategoryOptionDuckOthers
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionModeDefault
import platform.AVFAudio.AVAudioSessionModeSpokenAudio
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.AVSpeechBoundary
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
    private var current: AVSpeechUtterance? = null

    private val delegate = object : NSObject(), AVSpeechSynthesizerDelegateProtocol {
        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didFinishSpeechUtterance: AVSpeechUtterance) =
            onMain { finished(didFinishSpeechUtterance) }

        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didCancelSpeechUtterance: AVSpeechUtterance) =
            onMain { finished(didCancelSpeechUtterance) }
    }

    init {
        synthesizer.delegate = delegate
        quietSession()
    }

    override fun speak(text: String, settings: Settings) {
        val spoken = Speaker.speakable(text)
        if (spoken.isBlank()) return
        if (_speaking.value == spoken) return stop()
        stop()
        val utterance = AVSpeechUtterance(string = spoken)
        utterance.voice = voice(accent(settings))
        utterance.rate = (AVSpeechUtteranceDefaultSpeechRate * settings.speechRate)
            .coerceIn(AVSpeechUtteranceMinimumSpeechRate, AVSpeechUtteranceMaximumSpeechRate)
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayback, AVAudioSessionModeSpokenAudio, AVAudioSessionCategoryOptionDuckOthers, null)
        session.setActive(true, null)
        current = utterance
        _speaking.value = spoken
        synthesizer.speakUtterance(utterance)
    }

    override fun stop() {
        if (current == null) return
        current = null
        _speaking.value = null
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        quietSession()
    }

    private fun finished(utterance: AVSpeechUtterance) {
        if (current !== utterance) return
        current = null
        _speaking.value = null
        quietSession()
    }

    /** Back to the session the app's sounds use, which the ring switch silences, letting other audio come back up. */
    private fun quietSession() {
        val session = AVAudioSession.sharedInstance()
        session.setActive(false, AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, null)
        session.setCategory(AVAudioSessionCategoryAmbient, AVAudioSessionModeDefault, 0u, null)
    }

    private fun accent(settings: Settings): VoiceAccent = when (settings.voiceAccent) {
        VoiceAccent.FollowRegion -> if (settings.region == Region.Quebec) VoiceAccent.Quebec else VoiceAccent.France
        else -> settings.voiceAccent
    }

    private fun voice(accent: VoiceAccent): AVSpeechSynthesisVoice? {
        val wanted = if (accent == VoiceAccent.Quebec) "fr-CA" else "fr-FR"
        val french = AVSpeechSynthesisVoice.speechVoices().filterIsInstance<AVSpeechSynthesisVoice>()
            .filter { it.language.startsWith("fr") }
        val matching = french.filter { it.language == wanted }.ifEmpty { french }
        return matching.maxByOrNull { rank(it) } ?: AVSpeechSynthesisVoice.voiceWithLanguage(wanted)
    }

    private fun rank(voice: AVSpeechSynthesisVoice): Int = when (voice.quality) {
        AVSpeechSynthesisVoiceQualityPremium -> 2
        AVSpeechSynthesisVoiceQualityEnhanced -> 1
        else -> 0
    }

    private fun onMain(block: () -> Unit) = dispatch_async(dispatch_get_main_queue(), block)
}
