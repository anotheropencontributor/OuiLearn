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
import android.os.Bundle
import android.os.Looper
import android.speech.tts.TextToSpeech
import app.ouilearn.data.Settings
import app.ouilearn.ui.platform.SpeechEnd
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import org.junit.After
import org.junit.Assert.assertEquals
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
        said.clear()
        lost.clear()
    }

    /** Lets each engine that was started say that it is there, which Android's own does by itself. */
    private fun settle() {
        do {
            val before = started.toList()
            started.clear()
            before.forEach { it.onInitListener.onInit(TextToSpeech.SUCCESS) }
            shadowOf(Looper.getMainLooper()).idle()
        } while (started.isNotEmpty())
    }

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

        init {
            started += this
        }

        @Implementation
        override fun speak(text: CharSequence, queueMode: Int, params: Bundle?, utteranceId: String?): Int {
            if (number in lost || text.length >= TextToSpeech.getMaxSpeechInputLength()) return TextToSpeech.ERROR
            said += text.toString()
            return super.speak(text, queueMode, params, utteranceId)
        }
    }

    private companion object {
        var engines = 0
        val started = mutableListOf<Engine>()
        val said = mutableListOf<String>()
        val lost = mutableSetOf<Int>()
    }
}
