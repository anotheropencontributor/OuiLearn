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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.deck.Level
import app.ouilearn.core.reading.OwnParagraph
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.ReadingPosition
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** The learner's own texts in the whole app: added, changed, shared, received, and carried by a routine. */
@OptIn(ExperimentalTestApi::class)
class OwnTextPagesTest {
    private val weekend = OwnText(
        title = "Une fin de semaine à Québec",
        paragraphs = listOf(
            OwnParagraph("Samedi matin, notre classe a pris l’autobus pour Québec.", "On Saturday morning, our class took the bus to Québec City."),
            OwnParagraph("Nous avons marché dans le Vieux-Québec.", "We walked around Old Québec."),
        ),
        titleEn = "A Weekend in Québec City",
        level = Level.A2,
        from = "Written for French 102",
    )

    private val DesktopApp.texts get() = runBlocking { container.texts.all() }
    private val DesktopApp.settings get() = runBlocking { container.settings.current() }

    @Test
    fun aTextIsPastedReadChangedDeletedAndPutBack() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openReading()
            waitFor("Add French you want to read, such as a song or a message.")
            click("Add a text")
            write("The text", "Notes sur Gabrielle Roy\n\nen | Notes on Gabrielle Roy\n\nElle est née au Manitoba.\n\nElle a écrit Bonheur d’occasion.")
            waitFor("To give a paragraph its English, start a line under it with “en |”.")
            click("Add to Reading")
            // Without a title it has the heading for one, and says that it has no level.
            waitFor("This text doesn’t come with OuiLearn, which hasn’t checked its French.")
            waitFor("No level · 1\u00A0min")
            val added = app.texts.single()
            assertEquals("Notes sur Gabrielle Roy", added.title)
            assertEquals("Notes on Gabrielle Roy", added.own?.titleEn)
            assertEquals(null, added.own?.level)
            assertEquals(listOf("Elle est née au Manitoba.", "Elle a écrit Bonheur d’occasion."), added.own?.paragraphs?.map { it.fr })
            // It has no English to show, and nothing to report.
            assertTrue(!shows("Show the English") && !shows("Report a problem with this text"))

            click("More options")
            click("Mark as read")
            waitFor { added.id in app.container.activityProgress.totals.value.readingsDone }

            click("More options")
            click("Change this text")
            write("Title (optional)", "Gabrielle Roy")
            write("Where it comes from (optional)", "Mes notes de cours")
            click("B1")
            click("Save")
            waitFor("B1 · 1\u00A0min · Mes notes de cours")
            assertEquals("Gabrielle Roy", app.texts.single().title)
            assertEquals(added.id, app.texts.single().id)

            click("More options")
            click("Delete this text")
            waitFor("Text deleted")
            waitFor("Your texts")
            assertEquals(emptyList(), app.texts)
            click("Undo")
            waitFor("Gabrielle Roy")
            assertEquals(Level.B1, app.texts.single().own?.level)
        }
    }

    /** The place and the wine are spelled alike: each adds its own card. */
    @Test
    fun aWordTappedInATextAddsTheCardItOpened() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openReading()
            click("Add a text")
            write("The text", "Marc boit du Champagne.\n\nElle habite en Champagne.")
            click("Add to Reading")
            fun asked(id: String) = runBlocking { app.container.study.cards(id) }.any { it.priority > 0 }
            tap("Champagne", "Elle habite en Champagne.")
            click("Add to my cards")
            waitFor { asked("tp-champagne") }
            assertTrue(!asked("lx-champagne-noun"))
            tap("Champagne", "Marc boit du Champagne.")
            click("Add to my cards")
            waitFor { asked("lx-champagne-noun") }
        }
    }

    @Test
    fun whatIsWrittenIsNotLostByAccident() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openReading()
            click("Add a text")
            write("The text", "Bonjour à tous.")
            click("Close")
            waitFor("Draft kept")
            waitFor("Your texts")
            click("Add a text")
            waitFor("Not saved yet")
            waitFor("Bonjour à tous.")
            click("Discard")
            waitFor("Draft discarded")
            click("Close")
            waitFor("Your texts")
            assertEquals(emptyList(), app.texts)
        }
    }

    @Test
    fun aTextTooLongCantBeAdded() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openReading()
            click("Add a text")
            write("The text", "Il pleut. ".repeat(4_100).trim())
            waitFor("This text has 41,004 characters, English included. The most is 40,000.")
            onAllNodes(hasText("Add to Reading") and hasClickAction()).onFirst().assertIsNotEnabled()
        }
    }

    @Test
    fun aTextSharedFromAnotherAppIsShownFirst() = withApp { app ->
        val launch = Launch.shared("Bonjour,\n\n${OwnTextForm.write(weekend)}\n\nÀ jeudi !")
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = launch, onLaunchHandled = {}) }
            waitFor("New text")
            waitFor("A2 · 1\u00A0min · with English · Written for French 102")
            waitFor("OuiLearn hasn’t checked the French in this text.")
            assertEquals(emptyList(), app.texts)
            click("Add to Reading")
            waitFor("This text doesn’t come with OuiLearn, which hasn’t checked its French.")
            assertEquals(weekend, app.texts.single().own)
        }
        // The same one again, then another version of it.
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = launch, onLaunchHandled = {}) }
            waitFor("You already have this text.")
            click("Open it")
            waitFor("A2 · 1\u00A0min · Written for French 102")
            assertEquals(1, app.texts.size)
        }
        val id = app.texts.single().id
        val longer = weekend.copy(paragraphs = weekend.paragraphs + OwnParagraph("Le soir, tout le monde était fatigué."))
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.shared(OwnTextForm.write(longer)), onLaunchHandled = {}) }
            waitFor("You already have a text with this title.")
            assertTrue(shows("Keep both"))
            click("Replace the old one")
            waitFor("This text doesn’t come with OuiLearn, which hasn’t checked its French.")
            assertEquals(longer, app.texts.single().own)
            assertEquals(id, app.texts.single().id)
            waitFor("Old text replaced")
            click("Undo")
            waitFor { app.texts.single().own == weekend }
        }
    }

    /** An article shared from a browser has its heading for a title, and is seen before it is added. */
    @Test
    fun anyTextSharedFromAnotherAppCanBeAddedToReading() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            val article = "Le marché de Noël\n\nIl ouvre samedi à dix heures.\n\nOn y trouve des jouets et du pain d’épices."
            setContent { Screens(app, launch = Launch.shared("$article\nhttps://example.org/marche"), onLaunchHandled = {}) }
            waitFor("Keep this text?")
            assertTrue(!shows("Make cards"))
            click("Add to Reading")
            waitFor("It stays on this device until you share it.")
            assertEquals(emptyList(), app.texts)
            click("Add to Reading")
            waitFor("This text doesn’t come with OuiLearn, which hasn’t checked its French.")
            val added = app.texts.single()
            assertEquals("Le marché de Noël", added.title)
            assertEquals(listOf("Il ouvre samedi à dix heures.", "On y trouve des jouets et du pain d’épices."), added.own?.paragraphs?.map { it.fr })
        }
    }

    /** Another text pasted over a message isn't called what the message was. */
    @Test
    fun aTextPastedOverAMessageHasItsOwnTitle() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openReading()
            click("Add a text")
            write("The text", OwnTextForm.write(weekend))
            waitFor(weekend.title)
            write("The text", "Le marché\n\nIl y a des pommes.\n\nIl y a du pain.")
            click("Add to Reading")
            waitFor { app.texts.isNotEmpty() }
            assertEquals("Le marché", app.texts.single().title)
            assertEquals(null, app.texts.single().own?.level)
        }
    }

    @Test
    fun whatIsWrongIsSaidLineByLine() = withApp { app ->
        val wrong = OwnTextForm.write(weekend).replace("level | A2", "level | B3").replace("fr | ", "").replace("\n:end", "\npicture | the old town")
        val clipboard = HeldText()
        runDesktopComposeUiTest(width = 412, height = 2000) {
            setContent { CompositionLocalProvider(LocalClipboard provides clipboard) { Screens(app, launch = Launch.shared(wrong), onLaunchHandled = {}) } }
            waitFor("3 things to correct")
            waitFor("level | B3")
            waitFor("B3 isn’t a level. The levels are A1, A2, B1, B2, C1, and C2.")
            waitFor("What the rest says")
            click("Copy the errors")
            waitFor("Errors copied")
            assertTrue("level | B3" in clipboard.text, clipboard.text)
            click("Leave them out")
            click("Add to Reading")
            waitFor("This text doesn’t come with OuiLearn, which hasn’t checked its French.")
            assertEquals(weekend.copy(level = null), app.texts.single().own)
        }
    }

    @Test
    fun aWideWindowShowsTheTextBesideItsForm() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openReading()
            click("Add a text")
            write("The text", OwnTextForm.write(weekend))
            waitFor("A2 · 1\u00A0min · with English · Written for French 102")
            write("Title (optional)", "Québec")
            write("The text", OwnTextForm.write(weekend).replace("\n:end", ""))
            waitFor("1 thing to correct")
            write("The text", OwnTextForm.write(weekend))
            // What was changed by hand stays while the same message is corrected.
            click("Add to Reading")
            waitFor("This text doesn’t come with OuiLearn, which hasn’t checked its French.")
            assertEquals(weekend.copy(title = "Québec"), app.texts.single().own)
        }
    }

    @Test
    fun aRoutineCarriesItsTextToSomeoneElse() {
        var message = ""
        withApp { app ->
            runBlocking {
                val id = app.container.texts.add(weekend)
                app.container.settings.update { it.copy(routine = week(id)) }
            }
            runDesktopComposeUiTest(width = 412, height = 2400) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                click("Settings")
                click("Routine")
                click("Share this routine")
                waitFor("Copy the message")
                message = texts().first { "OuiLearn-routine:1:" in it }
                assertTrue(OwnTextForm.write(weekend) in message, message)
            }
        }
        withApp { app ->
            runDesktopComposeUiTest(width = 412, height = 2400) {
                setContent { Screens(app, launch = Launch.shared("Voici :\n$message"), onLaunchHandled = {}) }
                waitFor("New routine")
                waitFor("Included")
                waitFor("Une fin de semaine à Québec")
                assertEquals(emptyList(), app.texts)
                click("Use this routine")
                waitFor("Routine changed")
                val text = app.texts.single()
                assertEquals(weekend, text.own)
                assertEquals(week(text.id).items, app.settings.routine.items)
                // Nothing of it stays when it is undone.
                click("Undo")
                waitFor { app.settings.routine.name != "Week 3" }
                waitFor { app.texts.isEmpty() }
            }
            // The code alone, as beta.1 or a cut message leaves it.
            runDesktopComposeUiTest(width = 412, height = 2400) {
                setContent { Screens(app, launch = Launch.shared(message.substringBefore("OuiLearn-text")), onLaunchHandled = {}) }
                waitFor("Use this routine")
                assertTrue(!shows("Included"))
                assertTrue(!shows("Une fin de semaine à Québec"))
            }
        }
    }

    @Test
    fun theSearchAndTodayKnowTheTextAndMyNotesDoesnt() = withApp { app ->
        val id = runBlocking { app.container.texts.add(weekend) }
        app.container.readingPositions.save(id, ReadingPosition(0, 1), beside = false)
        runDesktopComposeUiTest(width = 412, height = 2400) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Not finished yet · Text · A2")
            waitFor("Une fin de semaine à Québec")
            openReading()
            click("Search")
            onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("weekend in")
            waitFor("One of your texts · A2")
            click("Une fin de semaine à Québec")
            waitFor("This text doesn’t come with OuiLearn, which hasn’t checked its French.")
        }
    }

    @Test
    fun aPastedMessageGoesToThePageItIsFor() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openReading()
            click("Add a text")
            write("The text", RoutineCode.write(week("a1-hello").copy(items = listOf(RoutineItem(RoutineKind.LeOuLa, 15)))))
            click("Show the routine")
            waitFor("New routine")
        }
    }

    private fun week(id: String) = Routine(name = "Week 3", days = setOf(1, 3, 5), items = listOf(RoutineItem(RoutineKind.LeOuLa, 15), RoutineItem(RoutineKind.NamedText, 1, id)))

    private fun DesktopComposeUiTest.openReading() {
        click("Learn")
        click("Reading")
    }

    private fun DesktopComposeUiTest.write(field: String, text: String) {
        val node = hasText(field) and hasSetTextAction()
        waitUntil("“$field” can be written in", 30_000) { onAllNodes(node).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(node).onFirst().performTextReplacement(text)
        waitForIdle()
    }

    private fun DesktopComposeUiTest.texts(): List<String> =
        onAllNodes(hasText("", substring = true)).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } }

    private fun DesktopComposeUiTest.waitFor(text: String) =
        try {
            waitUntil("“$text” shows", 30_000) { shows(text) }
        } catch (e: Throwable) {
            throw AssertionError("“$text” doesn’t show. Shown: ${texts()}", e)
        }

    private fun DesktopComposeUiTest.shows(text: String): Boolean =
        onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(condition: () -> Boolean) = waitUntil(timeoutMillis = 30_000, condition = condition)

    /** Opens [word] in the paragraph [text], as a screen reader does. */
    private fun DesktopComposeUiTest.tap(word: String, text: String) {
        fun meaning() = onAllNodes(hasText(text)).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .firstOrNull { it.label == "Meaning of $word" }
        waitUntil("“$word” can be tapped", 30_000) { meaning() != null }
        runOnIdle { meaning()!!.action() }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil("“$name” can be clicked", 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }, EnglishChoice.UK, test = test)
}
