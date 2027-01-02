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

package app.ouilearn.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Choosing
import app.ouilearn.data.Settings
import app.ouilearn.ui.conjugation.ConjugationScreen
import app.ouilearn.ui.lessons.LessonScreen
import app.ouilearn.ui.mistakes.DrillScreen
import app.ouilearn.ui.phrasebook.PractiseScreen
import app.ouilearn.ui.phrases.PhraseScreen
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking

/** A trainer reads the right answer aloud once it is given, once, and not while autoplay is off. */
@OptIn(ExperimentalTestApi::class)
class AnswersReadAloudTest : RoundTests() {
    private class Voice : Speaker {
        val said = CopyOnWriteArrayList<String>()
        override val speaking = MutableStateFlow<String?>(null)

        override fun say(text: String, settings: Settings) {
            said += text
            speaking.value = text
        }

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = SpeechEnd.NoVoice

        override fun stop() {
            speaking.value = null
        }
    }

    private val voice = Voice()

    private fun heard(autoplay: Autoplay = Autoplay.WhenShown, page: @Composable () -> Unit, test: DesktopComposeUiTest.() -> Unit) {
        runBlocking { container.settings.update { it.copy(autoplay = autoplay) } }
        val services = object : AppServices by container {
            override val speaker = voice
        }
        play({ CompositionLocalProvider(LocalAppServices provides services) { page() } }, test = test)
    }

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil("shows $text", 60_000) { shows(text) }

    private fun DesktopComposeUiTest.type(answer: String) {
        onAllNodes(hasSetTextAction()).onFirst().performTextInput(answer)
        onAllNodes(hasSetTextAction()).onFirst().performImeAction()
        waitForIdle()
    }

    /** The gap is filled once it is answered. The English half of a question is under the French one, and isn't read. */
    @Test
    fun aCommonMistake() {
        val drills = runBlocking { Mistakes.drills(container.content.mistakes().mistakes.filter { it.id == "age" }) }.map { it.drill }
        val sentences = mapOf("My brother is 30. → Mon frère ___ 30 ans." to "Mon frère a 30 ans.")
        heard(page = { DrillScreen("age", onBack = {}, onOpenMistake = {}) }) {
            waitFor("1 of ${drills.size}")
            val listen = hasContentDescription("Listen") and hasClickAction()
            drills.indices.forEach { at ->
                val drill = drills.single { heardAs(it.prompt) in texts() }
                assertEquals(at, voice.said.size, "${voice.said}")
                assertTrue(onAllNodes(listen).fetchSemanticsNodes().isEmpty())
                if (drill.isChoice) press(drill.answer) else type(drill.answer)
                waitForIdle()
                val spoken = Speaker.speakable(sentences[drill.prompt] ?: drill.answer)
                assertEquals(spoken, voice.said.last())
                if ("___" in drill.prompt) {
                    assertTrue(texts().containsAll(listOf(plain("Mon frère a 30 ans."), "My brother is 30.")), "${texts()}")
                    assertFalse(texts().any { "___" in it })
                }
                leaveAndComeBack()
                assertEquals(at + 1, voice.said.size, "a rotation reads nothing again")
                onNode(listen).performClick()
                assertEquals(spoken, voice.said.removeLast())
                assertEquals(spoken, voice.speaking.value)
                press("Next")
                waitForIdle()
                assertEquals(null, voice.speaking.value, "it goes on over the next question")
            }
        }
    }

    @Test
    fun aPhraseStopsAtTheNextSituation() = heard(page = { PractiseScreen("greet", onOpenSituation = {}, onBack = {}) }) {
        waitFor("Show expressions")
        press("Show expressions")
        waitForIdle()
        onAllNodes(hasContentDescription("Listen") and hasClickAction()).onFirst().performClick()
        assertEquals(voice.said.single(), voice.speaking.value)
        press("Next")
        waitForIdle()
        assertEquals(null, voice.speaking.value)
    }

    @Test
    fun aVerbThatIsTyped() {
        container.conjugationSetup.update { it.copy(length = 10, choosing = Choosing.Off) }
        heard(page = { ConjugationScreen(onBack = {}, verb = "finir") }) {
            waitFor("finir")
            waitForIdle()
            assertEquals(0, voice.said.size)
            val form = presentOfFinir()
            type("zzz")
            waitUntil(timeoutMillis = 10_000) { voice.said.isNotEmpty() }
            press("Count it as right")
            waitForIdle()
            leaveAndComeBack()
            assertTrue(shows("Right"))
            assertEquals(listOf(form), voice.said.map(::plain))
        }
    }

    /** With cards to flip, it is read as the answer is shown, and not again after **I knew it**. */
    @Test
    fun aVerbOnACardToFlip() {
        container.conjugationSetup.update { it.copy(length = 10, choosing = Choosing.Off, typing = false) }
        heard(page = { ConjugationScreen(onBack = {}, verb = "finir") }) {
            waitFor("finir")
            val form = presentOfFinir()
            press("Show answer")
            waitForIdle()
            assertEquals(listOf(form), voice.said.map(::plain))
            press("I knew it")
            waitFor("Next")
            waitForIdle()
            assertEquals(1, voice.said.size)
        }
    }

    private fun DesktopComposeUiTest.presentOfFinir(): String {
        val subject = texts().first { it.endsWith(" …") }.removeSuffix(" …")
        return FrenchConjugator.conjugate("finir")!!.tenses.getValue(VerbTense.Present).first { plain(it.pronoun) == subject }.let { plain(Speaker.speakable("${it.pronoun.substringBefore('/')} ${it.form}")) }
    }

    private fun aPhrase(autoplay: Autoplay) = heard(autoplay, { PhraseScreen(PhraseKind.Expressions, onBack = {}) }) {
        waitUntil(timeoutMillis = 60_000) { onAllNodes(hasText("Start") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        press("Start")
        waitUntil(timeoutMillis = 30_000) { texts().any { it.startsWith("1 of ") } }
        assertEquals(0, voice.said.size)
        choice().performClick()
        waitFor("Next")
        waitForIdle()
    }

    /** One of the phrases or meanings to choose from, right or not. */
    private fun DesktopComposeUiTest.choice(): SemanticsNodeInteraction {
        val offered = runBlocking { container.deck.trainers.phraseItems(PhraseKind.Expressions, container.settings.current().region) }.flatMap { listOf(it.term, it.meaning) }.map(::plain).toSet()
        return onAllNodes(hasClickAction() and SemanticsMatcher("a choice") { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { plain(it.text) in offered } }).onFirst()
    }

    @Test
    fun anExpression() {
        aPhrase(Autoplay.WhenShown)
        assertEquals(1, voice.said.size, "${voice.said}")
    }

    /** A miss is when it helps most to hear the right sentence. */
    @Test
    fun aQuestionOfALessonThatWasMissed() {
        val lesson = runBlocking { container.content.lessons().lessons.first { it.level == Level.A1 && it.exercises.first().type == ExerciseType.Gap } }
        val asked = lesson.exercises.first()
        heard(page = { LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            startLesson("Practise (${lesson.exercises.size} questions)")
            waitForIdle()
            assertEquals(0, voice.said.size, "${voice.said}")
            press(asked.choices.first { it != asked.answer })
            waitFor("Next")
            assertEquals(listOf(Speaker.speakable(asked.sentence)), voice.said)
        }
    }

    @Test
    fun nothingIsReadWhileAutoplayIsOff() {
        aPhrase(Autoplay.Never)
        assertEquals(0, voice.said.size, "${voice.said}")
    }
}
