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

package app.ouilearn

import android.content.Intent
import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.reading.OwnParagraph
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.FormKind
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.settingsStore
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Pages that are written on, once Android has closed the app in the background and makes them again. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rGB-w412dp-h915dp-xhdpi", application = FreshApp::class)
class DraftAgainTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    init {
        Locale.setDefault(Locale.UK)
    }

    private val app = RuntimeEnvironment.getApplication() as FreshApp

    @Before
    fun setUpIsDone() = runBlocking {
        SettingsRepository(app.settingsStore).update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true, animations = false) }
    }

    private fun build(intent: Intent = Intent(Intent.ACTION_MAIN)) = Robolectric.buildActivity(OuiLearnActivity::class.java, intent.setClass(app, OuiLearnActivity::class.java))

    private fun ActivityController<OuiLearnActivity>.closedAndOpened(kept: (Int) -> Unit = {}): ActivityController<OuiLearnActivity> {
        compose.waitForIdle()
        val state = Bundle()
        pause().stop().saveInstanceState(state)
        // As Android does before it closes the app. The bundle itself still follows the pages as they go.
        val saved = Parcel.obtain().run {
            writeBundle(state)
            kept(dataSize())
            setDataPosition(0)
            readBundle(OuiLearnActivity::class.java.classLoader)!!.also { it.size() }
        }
        destroy()
        return build().create(saved).start().restoreInstanceState(saved).postCreate(saved).resume().visible()
    }

    private fun shows(text: String) = compose.onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(text: String) = compose.waitUntil(text, 60_000) { shows(text) }

    private fun click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        compose.waitUntil("$name to press", 60_000) { compose.onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun leaveDraft(kind: FormKind, name: String, field: String) = app.container.data.forms.open(kind, given = name).run {
        write(name, mapOf(field to name, "level" to "A1"))
        leave()
        close()
        // Two drafts of the same millisecond have no newest one.
        Thread.sleep(5)
    }

    private fun drafts() = runBlocking { app.container.data.forms.waiting.first() }.map { it.name }

    @Test
    fun aCardIsAsItWas() {
        val first = build().setup()
        click("Browse")
        click("Add a card")
        val french = hasSetTextAction() and hasText("French")
        compose.onNode(french).performTextInput("une valise")
        val again = first.closedAndOpened()
        waitFor("French")
        compose.onNode(french).assertTextContains("une valise")
        // The learner never left it.
        assertFalse(shows("Not saved yet"))
        click("Cancel")
        assertEquals(listOf("une valise"), drafts())
        again.pause().stop().destroy()
    }

    @Test
    fun aStepThatIsNotSavedYetIsAsItWas() {
        val first = build().setup()
        click("Progress")
        click("Add a step")
        click("Conjugation")
        click("Imparfait")
        click("Increase, Right answers")
        click("Sunday")
        waitFor("25")
        val again = first.closedAndOpened()
        waitFor("25")
        fun steps() = runBlocking { app.container.data.settings.current() }.routine.items
        assertEquals(1, steps().size)
        click("Save")
        compose.waitUntil("the step is saved", 60_000) { steps().size == 2 }
        assertEquals(RoutineItem(RoutineKind.Conjugation, 25, "Imparfait", days = (1..6).toSet()), steps().last())
        again.pause().stop().destroy()
    }

    /** Android closes an app that gives it more than about a megabyte to keep. */
    @Test
    fun morePagesThanAndroidKeepsLeaveTheDraft() {
        val first = build().setup()
        click("Browse")
        click("Add a card")
        val french = hasSetTextAction() and hasText("French")
        compose.onNode(french).performTextInput("une valise")
        first.get().savedStateRegistry.registerSavedStateProvider("long") { Bundle().apply { putString("text", "a".repeat(600_000)) } }
        // A turned screen gives Android nothing, and keeps the page.
        first.recreate()
        waitFor("French")
        compose.onNode(french).assertTextContains("une valise")
        first.get().savedStateRegistry.registerSavedStateProvider("long") { Bundle().apply { putString("text", "a".repeat(600_000)) } }
        val again = first.closedAndOpened { assertTrue("$it bytes", it < 10_000) }
        waitFor("une valise")
        assertFalse(shows("French"))
        assertEquals(listOf("une valise"), drafts())
        again.pause().stop().destroy()
    }

    @Test
    fun aBookPastedIntoACardIsCut() {
        val first = build().setup()
        click("Browse")
        click("Add a card")
        compose.onNode(hasSetTextAction() and hasText("French")).performTextInput("mot ".repeat(100_000))
        compose.onNode(hasSetTextAction() and hasText("English")).performTextInput("word ".repeat(100_000))
        first.closedAndOpened { assertTrue("$it bytes", it in 1_000..100_000) }.pause().stop().destroy()
        assertEquals(1_000, runBlocking { app.container.data.forms.waiting.first() }.single().fields.getValue("english").length)
    }

    /** On a tablet a page waits in its tab, and its draft can be gone on with from Today before that tab is opened again. */
    @Test
    @Config(qualifiers = "en-rGB-w1280dp-h800dp-xhdpi")
    fun aTextThatWaitsInItsTabHasWhatWasWrittenLast() {
        val first = build().setup()
        click("Learn")
        click("Reading")
        click("Add a text")
        val field = hasSetTextAction() and hasText("The text")
        waitFor("The text")
        compose.onNode(field).performTextInput("Il pleut.")
        click("Browse")
        val again = first.closedAndOpened()
        waitFor("Learn")
        app.container.data.forms.open(FormKind.Text).run {
            assertEquals("Il pleut.", found?.fields?.get("text"))
            write("Il a plu.", found!!.fields + ("text" to "Il a plu."))
            leave()
            close()
        }
        click("Learn")
        waitFor("The text")
        compose.onNode(field).assertTextContains("Il a plu.")
        click("Close")
        assertEquals(1, drafts().size)
        again.pause().stop().destroy()
    }

    /** **Show** puts an older draft in the place of what was typed, which stays as a draft of its own. */
    @Test
    fun aTextWithItsOlderDraftShownIsAsItWas() {
        val text = OwnText("La pluie", listOf(OwnParagraph("Il pleut.")))
        val first = build().setup()
        waitFor("Browse")
        val id = runBlocking { app.container.data.texts.add(text) }
        app.container.data.forms.open(FormKind.Text, of = id).run {
            write("La pluie", mapOf("text" to "Il a plu.", "title" to "La pluie"), base = mapOf("text" to "Il pleuvait."))
            leave()
            close()
        }
        click("Learn")
        click("Reading")
        click("La pluie")
        click("More options")
        click("Change this text")
        waitFor("What is saved has changed since.")
        val field = hasSetTextAction() and hasText("The text")
        compose.onNode(field).performTextInput("Oui. ")
        click("Show")
        compose.onNode(field).assertTextContains("Il a plu.")
        val again = first.closedAndOpened()
        waitFor("The text")
        compose.onNode(field).assertTextContains("Il a plu.")
        assertEquals(1, drafts().size)
        again.pause().stop().destroy()
    }

    @Test
    fun undoFillsThePageAlsoAfterTheScreenWasTurned() {
        val first = build().setup()
        waitFor("Browse")
        leaveDraft(FormKind.Card, "chat", "term")
        click("Browse")
        click("Add a card")
        waitFor("Not saved yet")
        click("Discard")
        first.recreate()
        waitFor("French")
        click("Undo")
        waitFor("Not saved yet")
        compose.onNode(hasSetTextAction() and hasText("French")).assertTextContains("chat")
        click("Cancel")
        assertEquals(listOf("chat"), drafts())
        first.pause().stop().destroy()
    }

    /** Another draft would go with what the empty page lacks. */
    @Test
    fun anEmptyCardLeavesOtherDraftsAlone() {
        val first = build().setup()
        waitFor("Browse")
        leaveDraft(FormKind.Card, "chien", "term")
        leaveDraft(FormKind.Card, "chat", "term")
        click("Browse")
        click("Add a card")
        waitFor("Not saved yet")
        click("Discard")
        val again = first.closedAndOpened()
        waitFor("French")
        assertFalse(shows("Not saved yet"))
        click("Cancel")
        assertEquals(listOf("chien"), drafts())
        again.pause().stop().destroy()
    }

    @Test
    fun aListThatIsCheckedShowsItsWords() {
        val first = build().setup()
        click("Browse")
        click("Add a card")
        click("Make cards from a list")
        compose.onNode(hasSetTextAction() and hasText("Your list")).performTextInput("zorglub = thingy")
        click("Check the list")
        click("Feminine")
        val again = first.closedAndOpened()
        click("Add 1 card")
        compose.waitUntil("the card", 60_000) { runBlocking { app.container.deck.own.all() }.singleOrNull()?.gender == Gender.Feminine }
        again.pause().stop().destroy()
    }

    @Test
    fun aTextFromAnotherAppIsStillTheOneThatCame() {
        val message = OwnTextForm.write(OwnText("La pluie", listOf(OwnParagraph("Il pleut sur Montréal."))))
        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
        val first = build(share).setup()
        waitFor("Il pleut sur Montréal.")
        leaveDraft(FormKind.Text, "Une autre histoire", "text")
        val again = first.closedAndOpened()
        waitFor("Il pleut sur Montréal.")
        assertFalse(shows("Une autre histoire"))
        assertEquals(listOf("Une autre histoire"), drafts())
        again.pause().stop().destroy()
    }
}
