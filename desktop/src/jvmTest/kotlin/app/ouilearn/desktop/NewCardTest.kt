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
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Example
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.srs.Rating
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** The form for a card of the learner's own. */
@OptIn(ExperimentalTestApi::class)
class NewCardTest {
    @Test
    fun theArticleGivesTheGenderAndTheRestStaysFolded() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Add a card")
            type("French", "une girouette")
            type("English", "weathervane")
            waitFor("On the card: une girouette")
            assertTrue(!shows("Notes"))
            save()
            val card = own(app).single()
            assertEquals("girouette", card.term)
            assertEquals(Gender.Feminine, card.gender)
            assertEquals(listOf("weathervane"), card.en)
        }
    }

    @Test
    fun aBookPastedInEveryFieldOfACardIsNoTrouble() = withApp { app ->
        runDesktopComposeUiTest(width = 1_440, height = 3_120) {
            setContent { CompositionLocalProvider(LocalDensity provides Density(3.5f)) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("Add a card")
            val book = "un mot\n".repeat(60_000)
            type("French", book)
            type("English", book)
            click("More details")
            type("Notes", "un\n".repeat(13_000))
            type("Notes", book)
            waitUntil("the note is too long", timeoutMillis = 30_000) { onAllNodes(hasText("That is too long for a note", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    /** The key at the end of the French goes on to the English, and there a new line is a new meaning. */
    @Test
    fun aNewLineSeparatesMeanings() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Add a card")
            type("French", "un chien")
            onNode(hasSetTextAction() and hasText("French")).performImeAction()
            waitForIdle()
            onNode(hasSetTextAction() and isFocused()).performTextInput("dog\nhound; mutt\n")
            save()
            assertEquals(listOf("dog", "hound", "mutt"), own(app).single().en)
        }
    }

    /**
     * « L’ » hides the gender, so the form asks, and the keyboard alone can answer. A wide window
     * shows the rest of the form beside it, with nothing to open.
     */
    @Test
    fun theGenderIsAskedForAndPickedWithTheKeyboard() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Add a card")
            type("French", "l’abat-jour")
            type("English", "lampshade")
            // The last of the accents is in sight too, under both French fields.
            assertEquals(2, onAllNodes(hasText("œ")).fetchSemanticsNodes().size)
            waitFor("If it’s a noun, its gender")
            assertTrue(shows("Formality (register)") && !shows("More details"))
            repeat(12) { if (onAllNodes(isFocused() and hasText("Masculine")).fetchSemanticsNodes().isEmpty()) press(Key.Tab) }
            press(Key.Spacebar)
            waitFor("On the card: un abat-jour")
            save()
            assertEquals("abat-jour" to Gender.Masculine, own(app).single().let { it.term to it.gender })
        }
    }

    @Test
    fun anExampleStaysInSightWhenTheWindowGetsNarrow() = withApp { app ->
        var width by mutableStateOf(1440.dp)
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Box(Modifier.width(width)) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("Add a card")
            type("Example sentence (French)", "La girouette tourne.")
            width = 412.dp
            waitFor("More details")
            waitFor("La girouette tourne.")
        }
    }

    /** A card shows an example by its French, so the form says that a translation alone goes. */
    @Test
    fun aTranslationWithoutItsSentenceIsNotDroppedInSilence() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Add a card")
            type("Example translation", "The weathervane turns.")
            val alone = "Add the French sentence too. Without it, this translation isn’t saved."
            waitFor(alone)
            type("Example sentence (French)", "La girouette tourne.")
            waitUntil(timeoutMillis = 30_000) { !shows(alone) }
        }
    }

    /** A report is a public issue on GitHub, and nobody else can correct this card. */
    @Test
    fun aSessionOffersNoReportOfACardOfOnesOwn() {
        for (width in listOf(412, 1440)) for (own in listOf(true, false)) withApp { app ->
            runBlocking {
                val id = if (own) app.container.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "monsecret", en = listOf("my secret"))) else "lx-chien-noun"
                app.container.study.prioritise(id)
            }
            runDesktopComposeUiTest(width = width, height = 915) {
                setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
                waitFor("Show answer")
                assertEquals(own, shows("monsecret"))
                if (width == 412) click("More options")
                assertEquals(!own, shows("Report a problem with this card"), "width $width, own $own")
            }
        }
    }

    /** What was read from an article goes with it: « des » makes no plural of the word typed after it. */
    @Test
    fun anotherWordStartsAfresh() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Add a card")
            type("French", "des lunettes")
            click("Feminine")
            waitFor("On the card: des lunettes")
            onNode(hasSetTextAction() and hasText("French")).performTextReplacement("maison")
            waitFor("On the card: une maison")
            click("Both")
            waitFor("On the card: maison")
            onNode(hasSetTextAction() and hasText("French")).performTextReplacement("la plupart")
            click("Both")
            waitUntil(timeoutMillis = 30_000) { !shows("If it’s a noun, its gender") }
            type("English", "most")
            save()
            assertEquals("la plupart" to null, own(app).single().let { it.term to it.gender })
        }
    }

    /** Only what was typed changes: not what the form doesn't show, nor how far the learner is with the card. */
    @Test
    fun anEditKeepsTheRestOfTheCard() = withApp { app ->
        val before = Entry(
            id = "user-old", type = EntryType.Word, level = Level.B2, term = "bésicles", en = listOf("spectacles"), gender = Gender.FemininePlural, pos = "nom",
            register = Register.Literary, region = Region.France, examples = listOf(Example("Où sont mes bésicles ?", "Where are my spectacles?"), Example("Il ôta ses bésicles.", "He took off his spectacles.")),
            synonyms = listOf(Alternative("lunettes")), notes = "Old word", tags = listOf("custom", "mine"),
        )
        val progress = runBlocking {
            val settings = app.container.settings.current()
            app.container.deck.own.save(before)
            app.container.study.prioritise(before.id)
            val card = app.container.study.buildQueue(settings).first { it.entryId == before.id }
            app.container.study.grade(card, Rating.Easy, settings, 5_000)
            app.container.study.cards(before.id)
        }
        assertTrue(progress.any { it.reps > 0 })
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Search words, lessons, and texts")
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("bésicles")
            val hit = hasText("spectacles", substring = true) and hasClickAction() and !hasSetTextAction()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hit).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(hit).onFirst().performClick()
            click("Edit")
            waitFor("On the card: des bésicles")
            onNode(hasSetTextAction() and hasText("English")).performTextReplacement("glasses")
            click("Save")
            waitUntil(timeoutMillis = 30_000) { own(app).single().en == listOf("glasses") }
        }
        assertEquals(before.copy(en = listOf("glasses")), own(app).single())
        assertEquals(progress, runBlocking { app.container.study.cards(before.id) })
    }

    @Test
    fun aCardWithMoreOnItOpensWithItsDetails() = withApp { app ->
        runBlocking {
            app.container.deck.own.save(
                Entry(id = "", type = EntryType.Word, level = Level.B1, term = "papoter", en = listOf("to chat"), examples = listOf(Example("On papote.", "We’re chatting."))),
            )
            app.container.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B1, term = "roupiller", en = listOf("to snooze")))
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            for ((term, open) in listOf("papoter" to true, "roupiller" to false)) {
                click("Search words, lessons, and texts")
                waitUntil(timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
                onAllNodes(hasSetTextAction()).onFirst().performTextInput(term)
                click(term)
                click("Edit")
                waitFor("More details")
                assertEquals(open, shows("Formality (register)"), term)
                click("Cancel")
                click("Back")
                click("Back")
            }
        }
    }

    /** The saved card opens on its page, which has to be there before the app of the test goes. */
    private fun DesktopComposeUiTest.save() {
        click("Save")
        waitFor("Edit")
    }

    private fun own(app: DesktopApp) = runBlocking { app.container.deck.own.all() }

    private fun DesktopComposeUiTest.type(field: String, text: String) {
        val node = hasSetTextAction() and hasText(field)
        waitUntil(field, timeoutMillis = 30_000) { onAllNodes(node).fetchSemanticsNodes().isNotEmpty() }
        onNode(node).performTextInput(text)
        waitForIdle()
    }

    private fun DesktopComposeUiTest.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) { shows(text) }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil(name, timeoutMillis = 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        val _ = runCatching { onAllNodes(button).onFirst().performScrollTo() }
        onAllNodes(button).onFirst().performClick()
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) = withDesktopApp(test = test)
}
