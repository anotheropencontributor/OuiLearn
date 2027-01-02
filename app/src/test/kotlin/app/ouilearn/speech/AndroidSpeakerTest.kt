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

import android.app.Application
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import app.ouilearn.core.deck.Region
import app.ouilearn.data.Settings
import app.ouilearn.data.VoiceAccent
import app.ouilearn.ui.platform.Said
import app.ouilearn.ui.platform.SpeechEnd
import java.time.Duration
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowTextToSpeech

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, shadows = [AndroidSpeakerTest.Engine::class])
class AndroidSpeakerTest {
    private val speaker = AndroidSpeaker(RuntimeEnvironment.getApplication())

    @Before
    fun giveTheVoiceFrench() = ShadowTextToSpeech.addLanguageAvailability(Locale.FRANCE)

    @After
    fun reset() {
        engines = 0
        started.clear()
        all.clear()
        said.clear()
        lost.clear()
        onMain.clear()
        reading = false
    }

    /** Lets the voice's thread and the main one do what they were given, and what each then gives the other. */
    private fun idle() = repeat(3) {
        ShadowLooper.getAllLoopers().filter { it != Looper.getMainLooper() }.forEach { shadowOf(it).idle() }
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** Lets each engine that was started say that it is there, or how it failed, which Android's own does by itself. */
    private fun settle(status: Int = TextToSpeech.SUCCESS) {
        idle()
        do {
            val before = started.toList()
            started.clear()
            before.forEach { it.onInitListener.onInit(status) }
            idle()
        } while (started.isNotEmpty())
    }

    /** Reads [texts] in the background. The parts that were begun go to [turns]. */
    private fun reading(vararg texts: String, settings: Settings = Settings(), turns: MutableList<Int> = mutableListOf()): Deferred<SpeechEnd> =
        CoroutineScope(Dispatchers.Unconfined).async { speaker.read(texts.toList(), settings) { turns += it } }

    /** The engine now in use tells how the last text it was given ended. */
    private fun tells(event: UtteranceProgressListener.(id: String) -> Unit) {
        all.last().run { utteranceProgressListener.event(ids.last()) }
        idle()
    }

    private val audio get() = shadowOf(RuntimeEnvironment.getApplication().getSystemService(AudioManager::class.java))

    /** The system tells the app that another one plays, as when a call comes in. */
    private fun losesTheSound(change: Int) = audio.lastAudioFocusRequest.listener.onAudioFocusChange(change)

    @Test
    fun aWordIsReadAfterTheVoiceWasUpdated() {
        speaker.speak("bonjour", Settings())
        settle()
        assertEquals(listOf("bonjour"), said)
        lost += engines
        speaker.speak("demain", Settings())
        settle()
        assertEquals(listOf("bonjour", "demain"), said)
        assertEquals(2, engines)
    }

    /** One new engine is tried, not one after the other. */
    @Test
    fun aVoiceThatNeverAnswersGivesUp() {
        lost += 1..10
        speaker.speak("bonjour", Settings())
        settle()
        assertEquals(2, engines)
        assertEquals(null, speaker.speaking.value)
        val end = CoroutineScope(Dispatchers.Unconfined).async { speaker.read(listOf("Un."), Settings()) {} }
        settle()
        assertEquals(SpeechEnd.Failed, end.getCompleted())
    }

    @Test
    fun aParagraphLongerThanAndroidTakesIsReadWhole() {
        val sentence = "Le train de nuit part à neuf heures. "
        val paragraph = sentence.repeat(250).trim()
        assertTrue(paragraph.length > 2 * TextToSpeech.getMaxSpeechInputLength())
        val turns = mutableListOf<Int>()
        val end = CoroutineScope(Dispatchers.Unconfined).async { speaker.read(listOf(paragraph, "Fin."), Settings()) { turns += it } }
        settle()
        assertEquals(SpeechEnd.Finished, end.getCompleted())
        assertEquals(listOf(0, 1), turns)
        assertEquals("$paragraph Fin.", said.joinToString(" "))
    }

    @Test
    fun theSameWordTappedAgainStops() {
        reading = true
        speaker.speak("bonjour", Settings())
        settle()
        assertEquals("bonjour", speaker.speaking.value)
        speaker.speak("bonjour", Settings())
        assertNull(speaker.speaking.value)
        idle()
        assertTrue(all.single().isStopped)
        assertEquals(listOf("bonjour"), said)
    }

    /** The engine answers late, and the page that asked slides in meanwhile. */
    @Test
    fun theEngineIsNeverCalledOnTheMainThread() {
        speaker.speak("bonjour", Settings())
        settle()
        speaker.stop()
        settle()
        speaker.shutdown()
        settle()
        assertEquals(listOf("bonjour"), said)
        assertTrue(all.single().isShutdown)
        assertEquals(emptyList<String>(), onMain)
    }

    /** The first word waits for the engine, which takes a second or two to start on a phone. */
    @Test
    fun whatIsStoppedBeforeTheVoiceHasStartedIsNeverHeard() {
        speaker.speak("bonjour", Settings())
        speaker.stop()
        speaker.speak("bonsoir", Settings())
        speaker.speak("bonsoir", Settings())
        settle()
        assertEquals(emptyList<String>(), said)
        assertNull(speaker.speaking.value)
        speaker.speak("demain", Settings())
        settle()
        assertEquals("the engine is kept for the next word", listOf("demain") to 1, said to engines)
    }

    @Test
    fun onlyTheLastWordTappedWhileTheVoiceStartsIsRead() {
        speaker.speak("bonjour", Settings())
        speaker.speak("demain", Settings())
        settle()
        assertEquals(listOf("demain"), said)
        assertEquals(1, engines)
    }

    /** What the engine says about a word comes late, when another one is being read. */
    @Test
    fun theEndOfAnEarlierWordDoesNotEndTheNext() {
        reading = true
        speaker.speak("bonjour", Settings())
        settle()
        val first = all.single().ids.last()
        speaker.speak("demain", Settings())
        tells { onStop(first, true) }
        assertEquals("demain", speaker.speaking.value)
        tells { onDone(first) }
        assertEquals("demain", speaker.speaking.value)
        tells { onDone(it) }
        assertNull(speaker.speaking.value)
    }

    /** The bar of a text follows the words, also in a text that is handed over in parts. */
    @Test
    fun theWordTheVoiceIsAtIsToldWithinTheWholeText() {
        reading = true
        speaker.speak("Il pleut.", Settings())
        settle()
        assertNull(speaker.lastSaid.value)
        tells { onRangeStart(it, 3, 8, 0) }
        assertEquals(Said("Il pleut.", 3), speaker.lastSaid.value)
        val first = all.single().ids.last()
        val most = TextToSpeech.getMaxSpeechInputLength() - 1
        val long = "a".repeat(most - 1) + ". Il pleut."
        speaker.say(long, Settings())
        settle()
        assertNull(speaker.lastSaid.value)
        tells { onRangeStart(first, 0, 2, 0) }
        assertNull("the word before", speaker.lastSaid.value)
        tells { onRangeStart(it, 3, 8, 0) }
        assertEquals("pleut.", long.drop(speaker.lastSaid.value!!.at))
    }

    @Test
    fun aPhoneWithoutAVoiceSaysSoAndTheNextTryStartsAnew() {
        val end = reading("Un.")
        settle(TextToSpeech.ERROR)
        assertEquals(SpeechEnd.NoVoice, end.getCompleted())
        assertFalse(speaker.available)
        assertNull(speaker.speaking.value)
        val again = reading("Un.")
        settle()
        assertEquals(SpeechEnd.Finished, again.getCompleted())
        assertTrue(speaker.available)
        assertEquals(2, engines)
    }

    @Test
    fun aVoiceWithoutFrenchReadsNoText() {
        ShadowTextToSpeech.reset()
        ShadowTextToSpeech.addLanguageAvailability(Locale.US)
        val end = reading("Un.", "Deux.")
        settle()
        assertEquals(SpeechEnd.NoVoice, end.getCompleted())
        assertEquals(emptyList<String>(), said)
        // It has been installed since.
        ShadowTextToSpeech.addLanguageAvailability(Locale.FRANCE)
        val again = reading("Un.")
        settle()
        assertEquals(SpeechEnd.Finished, again.getCompleted())
    }

    /** An English voice would read « pain » as the English word. */
    @Test
    fun aWordStaysUnreadWithoutAFrenchVoiceAndThePageHearsOfIt() {
        val unread = mutableListOf<SpeechEnd>()
        val listening = CoroutineScope(Dispatchers.Unconfined).launch { speaker.unread.collect { unread += it } }
        ShadowTextToSpeech.reset()
        ShadowTextToSpeech.addLanguageAvailability(Locale.US)
        speaker.speak("pain", Settings())
        settle()
        assertEquals(emptyList<String>(), said)
        assertNull(speaker.speaking.value)
        assertEquals(listOf(SpeechEnd.NoVoice), unread)
        // It has been installed since.
        ShadowTextToSpeech.addLanguageAvailability(Locale.FRANCE)
        speaker.speak("pain", Settings())
        settle()
        assertEquals(listOf("pain"), said)
        assertEquals(listOf(SpeechEnd.NoVoice), unread)
        listening.cancel()
    }

    @Test
    fun aWordTheVoiceFailsAtIsToldAndOneThatIsReadOrStoppedIsNot() {
        reading = true
        val unread = mutableListOf<SpeechEnd>()
        val listening = CoroutineScope(Dispatchers.Unconfined).launch { speaker.unread.collect { unread += it } }
        speaker.speak("pain", Settings())
        settle()
        tells { onDone(it) }
        speaker.speak("chat", Settings())
        settle()
        speaker.stop()
        idle()
        assertEquals(emptyList<SpeechEnd>(), unread)
        speaker.speak("chien", Settings())
        settle()
        tells { onError(it, TextToSpeech.ERROR_NETWORK) }
        assertEquals(listOf(SpeechEnd.Failed), unread)
        // Nor does it take the text, and neither does the engine started in its place.
        lost += 1..10
        speaker.speak("pain", Settings())
        settle()
        assertEquals(listOf(SpeechEnd.Failed, SpeechEnd.Failed), unread)
        listening.cancel()
    }

    @Test
    fun musicIsLoweredForAWordAndUntilTheLastOfSeveral() {
        reading = true
        speaker.speak("bonjour", Settings())
        settle()
        assertEquals(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK, audio.lastAudioFocusRequest.durationHint)
        tells { onDone(it) }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        speaker.speak("demain", Settings())
        idle()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3))
        assertNull("still low while the second is read", audio.lastAbandonedAudioFocusRequest)
        tells { onDone(it) }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertNotNull(audio.lastAbandonedAudioFocusRequest)
    }

    @Test
    fun aVoiceStillBeingInstalledIsNoVoiceAndAnyOtherErrorAFailure() {
        reading = true
        val installing = reading("Un.")
        settle()
        tells { onError(it, TextToSpeech.ERROR_NOT_INSTALLED_YET) }
        assertEquals(SpeechEnd.NoVoice, installing.getCompleted())
        val broken = reading("Un.")
        settle()
        tells { onError(it, TextToSpeech.ERROR_OUTPUT) }
        assertEquals(SpeechEnd.Failed, broken.getCompleted())
        assertEquals("each try after a failure has an engine of its own", 2, engines)
        assertTrue(all.all { it.isShutdown })
    }

    @Test
    fun theAccentFollowsTheRegionUnlessOneIsChosen() {
        fun accent(settings: Settings): Locale {
            speaker.speak("bonjour", settings)
            settle()
            return all.last().currentLanguage
        }
        ShadowTextToSpeech.addLanguageAvailability(Locale.CANADA_FRENCH)
        assertEquals(Locale.FRANCE, accent(Settings(region = Region.France)))
        assertEquals(Locale.CANADA_FRENCH, accent(Settings(region = Region.Quebec)))
        assertEquals(Locale.FRANCE, accent(Settings(region = Region.Quebec, voiceAccent = VoiceAccent.France)))
        assertEquals(Locale.CANADA_FRENCH, accent(Settings(region = Region.France, voiceAccent = VoiceAccent.Quebec)))
        assertEquals(1, engines)
    }

    @Test
    fun aTextEndsWhereAWordIsTapped() {
        reading = true
        val turns = mutableListOf<Int>()
        val end = reading("Un.", "Deux.", turns = turns)
        settle()
        speaker.speak("chat", Settings())
        idle()
        assertEquals(SpeechEnd.Stopped, end.getCompleted())
        assertEquals("chat", speaker.speaking.value)
        assertEquals(listOf("Un.", "chat"), said)
        assertEquals(listOf(0), turns)
    }

    @Test
    fun leavingThePageOfATextStopsIt() {
        reading = true
        val end = reading("Un.", "Deux.")
        settle()
        end.cancel()
        assertNull(speaker.speaking.value)
        idle()
        assertTrue(all.single().isStopped)
        assertEquals(listOf("Un."), said)
    }

    @Test
    fun aTextDuringACallSaysWhyItIsQuiet() {
        audio.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        assertEquals(SpeechEnd.Busy, reading("Un.").getCompleted())
        assertEquals(0, engines)
    }

    @Test
    fun aWordDuringACallStaysUnreadAndThePageHearsOfIt() {
        val unread = mutableListOf<SpeechEnd>()
        val listening = CoroutineScope(Dispatchers.Unconfined).launch { speaker.unread.collect { unread += it } }
        audio.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        speaker.speak("bonjour", Settings())
        settle()
        assertEquals(emptyList<String>(), said)
        assertNull(speaker.speaking.value)
        assertEquals(listOf(SpeechEnd.Busy), unread)
        listening.cancel()
    }

    @Test
    fun aCallEndsAWordButNotTheTextReadAfterIt() {
        reading = true
        speaker.speak("bonjour", Settings())
        settle()
        val word = audio.lastAudioFocusRequest.listener
        word.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertNull(speaker.speaking.value)
        speaker.speak("demain", Settings())
        settle()
        val text = reading("Un.")
        settle()
        // The text takes the sound from the word, as another app would.
        word.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        idle()
        assertTrue(text.isActive)
        assertEquals("Un.", speaker.speaking.value)
    }

    @Test
    fun aCallOrHeadphonesPulledOutEndAText() {
        reading = true
        val app = RuntimeEnvironment.getApplication()
        val unplugged = Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        for (end in listOf<() -> Unit>(
            { losesTheSound(AudioManager.AUDIOFOCUS_LOSS) },
            { losesTheSound(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) },
            { app.sendBroadcast(unplugged) },
        )) {
            val text = reading("Un.", "Deux.")
            settle()
            // Another app that only lowers the sound, for directions say, doesn't end it.
            losesTheSound(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
            assertTrue(text.isActive)
            end()
            idle()
            assertEquals(SpeechEnd.Stopped, text.getCompleted())
            assertNull(speaker.speaking.value)
        }
        assertEquals(listOf("Un.", "Un.", "Un."), said)
        assertFalse("nothing listens for headphones any more", shadowOf(app).hasReceiverForIntent(unplugged))
    }

    @Test
    fun aLongTextIsCutWhereItCanBe() {
        assertEquals(listOf("Oui."), spokenParts("Oui.", 10))
        assertEquals(listOf(""), spokenParts("", 10))
        assertEquals(listOf("Un. Deux.", "Trois."), spokenParts("Un. Deux. Trois.", 12))
        assertEquals(listOf("« Un ! »", "a dit Zoé"), spokenParts("« Un ! » a dit Zoé", 14))
        assertEquals(listOf("un deux", "trois"), spokenParts("un deux trois", 10))
        assertEquals(listOf("abcde", "fgh"), spokenParts("abcdefgh", 5))
    }

    /** Refuses what Android's own does: a text that is too long, and any text once its service has gone. */
    @Implements(TextToSpeech::class)
    class Engine : ShadowTextToSpeech() {
        private val number = ++engines

        /** What each text it was given is called. */
        val ids = mutableListOf<String>()

        init {
            called("start")
            started += this
            all += this
        }

        private fun called(what: String) {
            if (Looper.myLooper() == Looper.getMainLooper()) onMain += what
        }

        @Implementation
        override fun setLanguage(loc: Locale): Int {
            called("setLanguage")
            return super.setLanguage(loc)
        }

        @Implementation
        override fun stop(): Int {
            called("stop")
            return super.stop()
        }

        @Implementation
        override fun shutdown() {
            called("shutdown")
            super.shutdown()
        }

        @Implementation
        override fun speak(text: CharSequence, queueMode: Int, params: Bundle?, utteranceId: String?): Int {
            called("speak")
            if (number in lost || text.length >= TextToSpeech.getMaxSpeechInputLength()) return TextToSpeech.ERROR
            said += text.toString()
            utteranceId?.let { ids += it }
            return if (reading) TextToSpeech.SUCCESS else super.speak(text, queueMode, params, utteranceId)
        }
    }

    private companion object {
        var engines = 0
        val started = mutableListOf<Engine>()
        val said = mutableListOf<String>()
        val lost = mutableSetOf<Int>()

        /** The calls an engine had on the main thread. */
        val onMain = mutableListOf<String>()

        /** Every engine that was started, the one in use last. */
        val all = mutableListOf<Engine>()

        /** The engines go on reading until a test has them say otherwise. */
        var reading = false
    }
}
