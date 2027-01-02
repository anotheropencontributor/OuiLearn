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

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelStore
import app.ouilearn.core.reading.OwnParagraph
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.text.Punctuation
import app.ouilearn.data.ReadingPosition
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.KeyHandlers
import app.ouilearn.ui.components.LocalKeyHandlers
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageKeys
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.platform.Said
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import app.ouilearn.ui.platform.commandIsMeta
import app.ouilearn.ui.reading.ReadingScreen
import app.ouilearn.ui.reading.ReadingViewModel
import app.ouilearn.ui.theme.OuiLearnTheme
import java.nio.file.Files
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Listening to a text on its page, with a voice that reads as fast as the test lets it. */
@OptIn(ExperimentalTestApi::class)
class ListeningPageTest {
    private val before = Locale.getDefault()
    private val container = DesktopContainer(Files.createTempDirectory("ouilearn").toFile(), "test")
    private val voice = Voice()
    private val services = object : AppServices by container {
        override val speaker = voice
    }

    private class Voice : Speaker {
        override val speaking = MutableStateFlow<String?>(null)
        override val lastSaid = MutableStateFlow<Said?>(null)
        var french = true

        @Volatile
        var reading: String? = null
        private var end = CompletableDeferred<SpeechEnd>()

        override fun say(text: String, settings: Settings) {
            speaking.value = text
        }

        override fun stop() {
            speaking.value = null
            end.complete(SpeechEnd.Stopped)
        }

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit): SpeechEnd {
            if (!french) return SpeechEnd.NoVoice
            try {
                texts.forEachIndexed { i, text ->
                    end = CompletableDeferred()
                    onStart(i)
                    reading = text
                    speaking.value = text
                    val how = end.await()
                    if (how != SpeechEnd.Finished) return how
                }
                return SpeechEnd.Finished
            } finally {
                reading = null
                speaking.value = null
            }
        }

        fun ends(how: SpeechEnd = SpeechEnd.Finished) = end.complete(how)
    }

    @BeforeTest
    fun setUp() {
        InPlace.useAsMain()
        Locale.setDefault(Locale.UK)
        container.start()
        runBlocking {
            withTimeout(180_000) { container.deckReady.first { it } }
            container.settings.update { it.copy(onboarded = true, tutorialSeen = true, animations = false, soundEffects = false) }
        }
    }

    @AfterTest
    fun tearDown() {
        container.quit()
        Locale.setDefault(before)
    }

    /** A page on a phone, in a [wide] window, or on a [small] phone with text twice the size. */
    private fun page(id: String, listen: Boolean = false, wide: Boolean = false, small: Boolean = false, animatedKeys: Boolean = false, test: DesktopComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = if (wide) 1280 else if (small) 320 else 412, height = if (small) 568 else 800) {
            val settings = runBlocking { container.settings.current() }
            setContent {
                val keys = remember { KeyHandlers() }
                val pageKeys = remember { PageKeys() }
                val scope = rememberCoroutineScope()
                CompositionLocalProvider(LocalPageKeys provides pageKeys, LocalAppServices provides services, LocalWideLayout provides wide, LocalKeyHandlers provides keys, LocalDensity provides Density(1f, if (small) 2f else 1f)) {
                    Box(pageKeys.modifier.onPreviewKeyEvent { keys.handle(it) || pageKeys.handle(it, scope, animatedKeys) }) {
                        OuiLearnTheme(settings) { ReadingScreen(id, {}, {}, {}, {}, listen = listen) }
                    }
                }
            }
            test()
        }

    private fun DesktopComposeUiTest.shows(text: String) =
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil("shows $text", 60_000) { shows(text) }

    private fun DesktopComposeUiTest.press(name: String) {
        waitFor(name)
        onAllNodes((hasText(name, substring = true) or hasContentDescription(name)) and hasClickAction()).onFirst().performClick()
        waitForIdle()
    }

    /** The paragraph that stands out, as it is on the page. */
    private fun DesktopComposeUiTest.standsOut(): String =
        onAllNodes(isSelected() and hasClickAction()).fetchSemanticsNodes().firstNotNullOf { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text?.takeIf { it.length > 20 }
        }

    private fun DesktopComposeUiTest.endsParagraph() {
        voice.ends()
        waitForIdle()
    }

    private val windows = System.getProperty("os.name").orEmpty().startsWith("Windows")
    private val mac = commandIsMeta()

    /** Without a voice, the panel leads to the speech settings of Windows and of a Mac. Linux has none to open. */
    private val firstButton = if (windows || mac) "Open settings" else "Try again"

    /** Starts once more from the panel without a voice, and leaves the computer's own settings closed. */
    private fun DesktopComposeUiTest.triesAgain() {
        if (windows || mac) {
            press("Not now")
            press("Listen to the whole text")
        } else {
            press("Try again")
        }
    }

    private fun read(id: String) = id in container.activityProgress.totals.value.readingsDone

    @Test
    fun aTextHeardToItsEndIsReadAndClosesOnTheQuestions() = page(MILKMAID) {
        press("Listen to the whole text")
        waitFor("Paragraph 1 of 5")
        assertEquals("Perrette va au marché. Elle a un pot de lait sur la tête. Elle marche vite.", voice.reading)
        assertTrue(standsOut().startsWith("Perrette va"))
        repeat(4) { endsParagraph() }
        assertTrue(shows("Paragraph 5 of 5"))
        // The end of the page is in view by now, and only the end of the voice counts.
        assertFalse(read(MILKMAID))
        assertEquals(ReadingPosition(0, 4), container.readingPositions.of(MILKMAID))
        endsParagraph()
        waitFor("Did you understand?")
        assertFalse(shows("Paragraph 5 of 5"))
        assertTrue(read(MILKMAID))
        assertNull(container.readingPositions.of(MILKMAID))
    }

    @Test
    fun theEndMarksNothingWithTheSettingOff() {
        runBlocking { container.settings.update { it.copy(autoMarkReadings = false) } }
        page(MILKMAID, listen = true) {
            waitFor("Paragraph 1 of 5")
            repeat(5) { endsParagraph() }
            waitFor("Did you understand?")
            assertFalse(read(MILKMAID))
            assertNull(container.readingPositions.of(MILKMAID))
        }
    }

    @Test
    fun turningBackFromTheEndKeepsAPlaceAgainWithTheSettingOff() {
        runBlocking { container.settings.update { it.copy(autoMarkReadings = false) } }
        val pages = runBlocking { container.content.reading().texts.first { it.id == NECKLACE }.pages }
        container.readingPositions.save(NECKLACE, ReadingPosition(pages.lastIndex, pages.last().paragraphs.lastIndex))
        page(NECKLACE, listen = true, wide = true) {
            waitFor("Page 5 of 5")
            endsParagraph()
            waitFor("Did you understand?")
            assertNull(container.readingPositions.of(NECKLACE))
            press("3. Le bal")
            waitFor("Page 3 of 5")
            assertEquals(2, container.readingPositions.of(NECKLACE)?.page)
        }
    }

    @Test
    fun aPageThatGoesStopsItsOwnVoiceAndNotTheNextText() {
        fun open(id: String): Pair<ViewModelStore, ReadingViewModel> {
            val vm = with(services) { ReadingViewModel(content, deck, deckReady, settings, speaker, study, texts, id) }
            return ViewModelStore().apply { put("reading", vm) } to vm
        }
        fun waitForVoice(text: String?) = runBlocking { withTimeout(30_000) { voice.speaking.first { it == text } } }

        val (old, before) = open(MILKMAID)
        before.words.say("lait")
        waitForVoice("lait")
        val (next, after) = open(NECKLACE)
        after.listening.start(listOf("un"), from = 0)
        waitForVoice("un")
        old.clear()
        assertEquals("un", voice.reading)
        next.clear()
        waitForVoice(null)

        val (alone, word) = open(MILKMAID)
        word.words.say("lait")
        waitForVoice("lait")
        alone.clear()
        waitForVoice(null)
    }

    @Test
    fun aTapOnAParagraphReadsFromThereAndTheCrossLeavesThePlace() = page(MILKMAID, listen = true) {
        waitFor("Paragraph 1 of 5")
        press("Perrette est très contente")
        assertTrue(shows("Paragraph 4 of 5"))
        assertTrue(voice.reading!!.startsWith("Perrette est"))
        press("Pause")
        assertNull(voice.reading)
        press("Next paragraph")
        assertTrue(shows("Paragraph 5 of 5"))
        assertNull(voice.reading)
        press("Stop listening")
        assertFalse(shows("Paragraph 5 of 5"))
        assertEquals(ReadingPosition(0, 4), container.readingPositions.of(MILKMAID))
        assertFalse(read(MILKMAID))
    }

    /** On a wide page a text of the learner's own can be changed beside the voice that reads it. */
    @Test
    fun aTextChangedWhileItIsHeardStopsTheVoice() {
        val before = OwnText("Québec", listOf(OwnParagraph("Il neige ce matin à Québec."), OwnParagraph("Nous restons à la maison.")))
        val id = runBlocking { container.texts.add(before) }
        page(id, listen = true, wide = true) {
            waitFor("Paragraph 1 of 2")
            // Its title is no part of what is read.
            val renamed = before.copy(title = "La neige")
            runBlocking { container.texts.change(id, renamed, before) }
            waitFor("La neige")
            assertEquals("Il neige ce matin à Québec.", voice.reading)
            runBlocking { container.texts.change(id, renamed.copy(paragraphs = listOf(OwnParagraph("Il pleut ce matin à Québec."))), renamed) }
            waitFor("Il pleut ce matin")
            waitUntil("the voice stops", 30_000) { voice.reading == null }
            assertFalse(shows("Paragraph 1 of"))
            press("Listen to the whole text")
            waitFor("Paragraph 1 of 1")
            assertEquals("Il pleut ce matin à Québec.", voice.reading)
        }
    }

    /** The five paragraphs are 75, 69, 82, 106, and 110 letters or so, and the bar shows them by their length. */
    @Test
    fun aTapOrAnArrowKeyOnTheBarGoesToTheSentenceThere() = page(MILKMAID, listen = true) {
        waitFor("Paragraph 1 of 5")
        val bar = onNode(hasContentDescription("Place in the text"))
        assertTrue(bar.fetchSemanticsNode().size.height >= 48)
        bar.performTouchInput { click(centerRight) }
        waitForIdle()
        assertTrue(shows("Paragraph 5 of 5"))
        val last = voice.reading!!
        assertTrue(last.first().let { it.isUpperCase() || it == '«' } && !last.dropLast(1).contains(". "), last)
        // A drag shows where it would go, and goes there once the finger lifts.
        bar.performTouchInput {
            down(centerRight)
            moveTo(center)
            moveTo(centerLeft)
        }
        waitForIdle()
        assertTrue(shows("Paragraph 1 of 5"))
        assertEquals(last, voice.reading)
        bar.performTouchInput { up() }
        waitForIdle()
        assertTrue(voice.reading!!.startsWith("Perrette va"))
        bar.requestFocus()
        bar.performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals("Elle a un pot de lait sur la tête. Elle marche vite.", voice.reading)
        bar.performKeyInput { pressKey(Key.DirectionLeft) }
        waitForIdle()
        assertTrue(voice.reading!!.startsWith("Perrette va"))
        // A screen reader moves it by a step, which is never lost inside a sentence.
        bar.performSemanticsAction(SemanticsActions.SetProgress) { it(0.01f) }
        waitForIdle()
        assertTrue(voice.reading!!.startsWith("Elle a un pot"))
    }

    /** The speaker beside a paragraph reads it and waits, and hearing it doesn't count as reading the text. */
    @Test
    fun theSpeakerOfAParagraphReadsItAndPauses() = page(MILKMAID) {
        waitFor("Listen to the whole text")
        fun speaker(n: Int) = onAllNodes(hasContentDescription("Listen") and hasClickAction())[n].performClick().also { waitForIdle() }
        speaker(1)
        assertTrue(shows("Paragraph 2 of 5"))
        val second = voice.reading!!
        endsParagraph()
        assertNull(voice.reading)
        assertTrue(shows("Paragraph 2 of 5"))
        speaker(1)
        assertEquals(second, voice.reading)
        // Another one can be asked for while this one is read.
        speaker(0)
        assertTrue(shows("Paragraph 1 of 5"))
        endsParagraph()
        assertNull(voice.reading)
        press("Continue listening")
        assertTrue(shows("Paragraph 2 of 5"))
        endsParagraph()
        assertTrue(shows("Paragraph 3 of 5"))
        assertTrue(voice.reading != null)
        assertFalse(read(MILKMAID))
    }

    /** The words are buttons only while the voice waits, and the lines are the same either way. */
    @Test
    fun aWordOpensWhileTheVoiceIsPaused() = page(MILKMAID, listen = true) {
        waitFor("Paragraph 1 of 5")
        fun words() = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)).fetchSemanticsNodes().size
        assertEquals(0, words())
        val panel = onNode(hasContentDescription("Place in the text")).fetchSemanticsNode().boundsInRoot
        press("Pause")
        waitUntil("the words are buttons", 30_000) { words() > 0 }
        assertEquals(panel, onNode(hasContentDescription("Place in the text")).fetchSemanticsNode().boundsInRoot)
        val opens = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)).fetchSemanticsNodes().first().config[SemanticsActions.CustomActions]
        opens.first { "marché" in it.label }.action()
        waitFor("market")
        assertNull(voice.reading)
    }

    /** The keys scroll too, whether the page glides or, with animations off, jumps. */
    @Test
    fun readingOnWithTheKeysCountsWhenThePageJumps() = readsOnWithKeys(animated = false)

    @Test
    fun readingOnWithTheKeysCountsWhenThePageGlides() = readsOnWithKeys(animated = true)

    private fun readsOnWithKeys(animated: Boolean) = page(MILKMAID, listen = true, small = true, animatedKeys = animated) {
        waitFor("Paragraph 1 of 5")
        press("Pause")
        mainClock.advanceTimeBy(1_000)
        onNode(hasContentDescription("Place in the text")).requestFocus()
        repeat(60) {
            if (!read(MILKMAID)) onNode(hasContentDescription("Place in the text")).performKeyInput { pressKey(Key.PageDown) }
            waitForIdle()
        }
        assertTrue(read(MILKMAID))
    }

    /** Someone who hears one paragraph and reads on by themselves has read the text, with the controls still open. */
    @Test
    fun readingOnWhileTheVoiceIsPausedCounts() = page(MILKMAID, small = true) {
        waitFor("Listen to the whole text")
        onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasContentDescription("Listen") and hasClickAction())
        onAllNodes(hasContentDescription("Listen") and hasClickAction()).onFirst().performClick()
        waitFor("Paragraph 1 of 5")
        endsParagraph()
        assertFalse(read(MILKMAID))
        // Going to the last paragraph is no reading, though the page scrolls there.
        repeat(4) { press("Next paragraph") }
        waitFor("Paragraph 5 of 5")
        mainClock.advanceTimeBy(1_000)
        assertFalse(read(MILKMAID))
        repeat(12) {
            onAllNodes(hasScrollToIndexAction()).onFirst().performTouchInput { swipeUp() }
            waitForIdle()
        }
        waitUntil("the text is read", 10_000) { read(MILKMAID) }
        assertTrue(shows("Paragraph 5 of 5"))
    }

    /** One text in the place of another ends the app while it is being selected, so the whole of it has to go. */
    @Test
    fun theVoiceCanStartAndStopWhileTextIsSelected() = page(MILKMAID, listen = true, wide = true) {
        waitFor("Paragraph 1 of 5")
        press("Pause")
        waitUntil("the words are buttons", 30_000) { onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)).fetchSemanticsNodes().isNotEmpty() }
        val row = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)).fetchSemanticsNodes().first().boundsInRoot
        fun mouse(does: MouseInjectionScope.() -> Unit) = onAllNodes(isRoot()).onFirst().performMouseInput(does).also { waitForIdle() }
        fun plays() = onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.L) }.also { waitForIdle() }
        for (held in listOf(true, false)) {
            mouse {
                moveTo(Offset(row.right - 2f, row.bottom - 4f))
                press()
                moveTo(Offset(row.left + 60f, row.top + 8f))
                if (!held) release()
            }
            plays()
            assertTrue(voice.reading != null)
            mouse {
                moveTo(Offset(row.left + 120f, row.top + 8f))
                if (held) release()
            }
            plays()
            assertNull(voice.reading)
        }
    }

    /** The keyboard's place in the text isn't lost as its words turn into buttons and back. */
    @Test
    fun theFocusStaysInTheParagraph() = page(MILKMAID, listen = true) {
        waitFor("Paragraph 1 of 5")
        onAllNodes(isSelected() and hasClickAction()).onFirst().requestFocus()
        waitForIdle()
        endsParagraph()
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.L) }
        waitForIdle()
        assertNull(voice.reading)
        onAllNodes(hasContentDescription("Listen") and hasClickAction()).onFirst().assertIsFocused()
    }

    /** A new learner at A1 starts at the slowest. */
    @Test
    fun theSliderSetsTheSpeedOfTextsAndLeavesThatOfWords() = page(MILKMAID, listen = true) {
        waitFor("Paragraph 1 of 5")
        press("Speed for texts, 0.6×")
        waitFor("Kept for every text")
        onNode(hasContentDescription("Speed for texts") and hasProgressBarRangeInfo(ProgressBarRangeInfo(0.6f, 0.6f..1.4f, 3)))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.8f) }
        waitFor("Speed for texts, 0.8×")
        val now = runBlocking { container.settings.current() }
        assertEquals(listOf(0.8f, 1f), listOf(now.textSpeed, now.speechRate))
    }

    @Test
    fun theLKeyStartsAndPauses() = page(MILKMAID, wide = true) {
        waitFor("Listen to the whole text")
        onNode(hasContentDescription("Back")).requestFocus()
        fun pressL() {
            // The focus opens the label of Back, which is a second root.
            onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.L) }
            waitForIdle()
        }
        pressL()
        waitFor("Paragraph 1 of 5")
        assertTrue(voice.reading!!.startsWith("Perrette va"))
        pressL()
        assertNull(voice.reading)
        pressL()
        assertTrue(voice.reading!!.startsWith("Perrette va"))
    }

    @Test
    fun aLongTextTurnsItsPagesAndGoesOnWhereItWasLeft() {
        val pages = runBlocking { container.content.reading().texts.first { it.id == NECKLACE }.pages }
        container.readingPositions.save(NECKLACE, ReadingPosition(0, pages[0].paragraphs.lastIndex))
        page(NECKLACE, listen = true, wide = true) {
            val last = pages[0].paragraphs.size
            waitFor("Paragraph $last of ")
            waitFor("Page 1 of 5")
            endsParagraph()
            waitFor("Page 2 of 5")
            assertEquals(Punctuation.typographic(pages[1].paragraphs[0].fr).take(20), standsOut().replace('\u202F', ' ').replace('\u00A0', ' ').take(20))
            assertNull(container.readingPositions.of(NECKLACE)?.takeIf { it != ReadingPosition(1, 0) })
            // Turning the page takes the voice along.
            press("3. Le bal")
            waitFor("Page 3 of 5")
            assertEquals(pages[2].paragraphs[0].fr, voice.reading)
        }
    }

    @Test
    fun withoutAFrenchVoiceTheTextIsStillThereToRead() {
        voice.french = false
        page(MILKMAID, listen = true) {
            waitFor("No French voice on this device")
            assertTrue(shows(if (windows) "Manage voices" else if (mac) "System voice" else "Install eSpeak NG"))
            assertTrue(shows(firstButton))
            voice.french = true
            triesAgain()
            waitFor("Paragraph 1 of 5")
            press("Stop listening")
            voice.french = false
            press("Listen to the whole text")
            press("Not now")
            assertFalse(shows("No French voice on this device"))
            assertTrue(shows("Perrette va au marché"))
        }
    }

    @Test
    fun withoutAFrenchVoiceAPageCanStillBeTurned() {
        voice.french = false
        page(NECKLACE, listen = true, wide = true) {
            waitFor("No French voice on this device")
            press("3. Le bal")
            waitFor("Page 3 of 5")
            assertFalse(shows("No French voice on this device"))
            assertFalse(shows("Stop listening"))
        }
    }

    /** A paragraph pasted without breaks can be several times as tall as the page. */
    @Test
    fun thePageFollowsTheVoiceDownALongParagraph() {
        val long = List(40) { "Phrase numéro ${it + 1}, il neige ce matin à Québec." }.joinToString(" ")
        val id = runBlocking { container.texts.add(OwnText("La neige", listOf(OwnParagraph(long), OwnParagraph("La fin.")))) }
        page(id, listen = true) {
            waitFor("Paragraph 1 of 2")
            fun top() = onAllNodes(isSelected() and hasText("Phrase numéro 1,", substring = true)).onFirst().fetchSemanticsNode().positionInRoot.y
            fun says(part: Float) {
                voice.lastSaid.value = Said(long, (long.length * part).toInt())
                mainClock.advanceTimeBy(1_000)
                waitForIdle()
            }
            says(0.05f)
            val start = top()
            says(0.1f)
            assertEquals(start, top())
            says(0.6f)
            val further = top()
            assertTrue(further < start - 200, "$start, $further")
            // Scrolled by hand, the page stays where the learner put it.
            onAllNodes(hasScrollToIndexAction()).onFirst().performTouchInput { swipeDown(startY = 200f, endY = 500f) }
            mainClock.advanceTimeBy(1_000)
            val byHand = top()
            assertTrue(byHand > further)
            says(0.9f)
            assertEquals(byHand, top())
        }
    }

    /** Closing the panel leaves the end of the page in view, which says nothing about how far the learner got. */
    @Test
    fun leavingTheVoiceBeforeTheEndMarksNothingUntilThePageIsScrolled() {
        val lines = List(6) { OwnParagraph("Paragraphe ${it + 1}. " + "Il neige ce matin à Québec et nous restons à la maison. ".repeat(4)) }
        val id = runBlocking { container.texts.add(OwnText("La neige", lines)) }
        page(id, listen = true) {
            waitFor("Paragraph 1 of 6")
            repeat(4) { endsParagraph() }
            waitFor("Paragraph 5 of 6")
            press("Stop listening")
            mainClock.advanceTimeBy(2_000)
            waitForIdle()
            assertFalse(read(id))
            assertFalse(id in container.activityProgress.totals.value.readingsDone)
            assertEquals(ReadingPosition(0, 4), container.readingPositions.of(id))
            onAllNodes(hasScrollToIndexAction()).onFirst().performTouchInput { swipeUp() }
            waitUntil("the end counts", 30_000) { read(id) }
            assertTrue(id in container.activityProgress.totals.value.readingsDone)
        }
    }

    /** Reading a text a second time, a page turned is a place to come back to. */
    @Test
    fun aTextReadBeforeKeepsAPlaceOnceAPageIsTurned() {
        container.activityProgress.markReading(NECKLACE, true)
        page(NECKLACE, wide = true) {
            waitFor("Page 1 of 5")
            press("3. Le bal")
            waitFor("Page 3 of 5")
            assertEquals(2, container.readingPositions.of(NECKLACE)?.page)
            // Today doesn't offer to go on with it.
            assertFalse(NECKLACE in container.readingPositions.unfinished(container.activityProgress.totals.value.readingsDone))
        }
    }

    /** With the largest text on the smallest screen, the words scroll and the buttons stay. */
    @Test
    fun thePanelFitsASmallScreenWithLargeText() {
        voice.french = false
        page(MILKMAID, listen = true, small = true) {
            waitFor("No French voice on this device")
            for (button in listOf(firstButton, "Not now")) {
                val bounds = onAllNodes(hasText(button) and hasClickAction()).onFirst().fetchSemanticsNode().let { it.boundsInRoot to it.size }
                assertTrue(bounds.first.bottom <= 568f && bounds.first.height >= 47f && bounds.first.height == bounds.second.height.toFloat(), "$button: $bounds")
            }
            voice.french = true
            triesAgain()
            waitFor("Paragraph 1 of 5")
            // The place has a line of its own, and the speed is under it.
            fun bounds(text: String) = onAllNodes(hasText(text)).onFirst().fetchSemanticsNode().boundsInRoot
            assertTrue(bounds("0.6×").top >= bounds("Paragraph 1 of 5").bottom - 1f)
            // The cross stays at the end of the line, as it is with smaller text.
            val cross = onAllNodes(hasContentDescription("Stop listening")).onFirst().fetchSemanticsNode().boundsInRoot
            assertTrue(cross.right > 290f, "$cross")
        }
    }

    @Test
    fun anAnswerIsStillThereAfterThePageIsTurned() = page(NECKLACE) {
        val question = runBlocking { container.content.reading().texts.first { it.id == NECKLACE }.questions.first { it.page == 0 } }
        val region = runBlocking { container.settings.current() }.region
        val answer = Punctuation.display(question.answer, region)
        val why = Punctuation.display(question.why, region)
        fun goTo(text: String) = onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText(text, substring = true))
        waitFor("Listen to the whole text")
        goTo(answer)
        assertFalse(shows(why))
        press(answer)
        goTo(why)
        press("Next page")
        waitFor("Previous page")
        press("Previous page")
        waitFor("Listen to the whole text")
        goTo(why)
    }

    /** Answered at the foot of the screen, a question had its reason below it, or under the bar of a text with pages. */
    @Test
    fun theReasonOfAnAnswerComesIntoView() {
        for (id in listOf(MILKMAID, NECKLACE)) page(id) {
            val text = runBlocking { container.content.reading().texts.first { it.id == id } }
            val region = runBlocking { container.settings.current() }.region
            val question = text.pages.first().questions.first()
            val answer = hasText(Punctuation.display(question.answer, region)) and hasClickAction()
            val list = onAllNodes(hasScrollToIndexAction()).onFirst()
            waitFor("Listen")
            list.performScrollToNode(answer)
            val foot = list.fetchSemanticsNode().boundsInRoot.bottom - if (text.pages.size > 1) 96 else 32
            val at = onAllNodes(answer).onFirst().fetchSemanticsNode()
            list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, at.positionInRoot.y + at.size.height - foot) }
            waitForIdle()
            onAllNodes(answer).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            waitForIdle()
            val why = onNode(hasText(Punctuation.display(question.why, region))).fetchSemanticsNode()
            assertTrue(why.positionInRoot.y + why.size.height <= foot, "$id ${why.positionInRoot}")
        }
    }

    private companion object {
        /** « La laitière et le pot au lait », in five paragraphs. */
        const val MILKMAID = "laitiere-simple"

        /** « La Parure », in five pages. */
        const val NECKLACE = "la-parure"
    }

    /** During a call the device keeps its sound, and the page says so instead of only not playing. */
    @Test
    fun aDeviceThatKeepsItsSoundIsExplained() = page(MILKMAID, listen = true) {
        waitFor("Paragraph 1 of 5")
        voice.ends(SpeechEnd.Busy)
        waitFor("The sound is in use")
        assertTrue(shows("Paragraph 1 of 5"))
        press("Continue listening")
        assertFalse(shows("The sound is in use"))
    }
}
