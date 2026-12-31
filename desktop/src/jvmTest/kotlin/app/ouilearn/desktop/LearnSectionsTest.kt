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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.SquareTiles
import app.ouilearn.ui.components.Tile
import app.ouilearn.ui.phrasebook.LearnSection
import app.ouilearn.ui.phrasebook.learnTab
import app.ouilearn.ui.platform.LocalOpenDialog
import java.io.File
import java.nio.file.Files
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Learn's three sections: their order, the one it opens on, and the tiles of Practice. */
@OptIn(ExperimentalTestApi::class)
class LearnSectionsTest {
    /** The names are stored and in backups. A new one is fine, and none may change. */
    @Test
    fun practiceComesFirstAndEachSectionIsStoredByItsName() {
        assertEquals(listOf("Practice", "Lessons", "Reading"), LearnSection.entries.map { it.name })
        assertEquals(LearnSection.Practice.ordinal, learnTab(null))
        assertEquals(LearnSection.Practice.ordinal, learnTab(Settings()))
        assertEquals(LearnSection.Practice.ordinal, learnTab(Settings(learnSection = "From a later version")))
        for (section in LearnSection.entries) assertEquals(section.ordinal, learnTab(Settings(learnSection = section.name)))
    }

    @Test
    fun learnOpensOnPracticeAndThenWhereItWasLeft() = withDesktopApp({ pastSetup(it) }) { app ->
        for (width in listOf(412, 1366)) {
            runBlocking { app.container.settings.update { it.copy(learnSection = null) } }
            open(width, app) {
                click("Learn")
                waitForSelected("Practice")
                val across = listOf("Practice", "Lessons", "Reading").map { onAllNodes(section(it)).onFirst().fetchSemanticsNode().boundsInRoot.left }
                assertEquals(across.sorted(), across)
                click("Lessons")
                waitFor("Next lesson")
                waitUntil("it is stored", 30_000) { runBlocking { app.container.settings.current() }.learnSection == "Lessons" }
            }
            // Everything on the screen is new, as after a restart.
            open(width, app) {
                click("Learn")
                waitForSelected("Lessons")
                waitFor("Next lesson")
            }
        }
    }

    /** A backup restored during setup brings the section with it, after the pages were made. */
    @Test
    fun learnOpensOnTheSectionOfARestoredBackup() = withDesktopApp({ pastSetup(it) }) { app ->
        open(412, app) {
            waitFor("Learn")
            runBlocking { app.container.settings.update { it.copy(learnSection = "Lessons") } }
            waitUntil("it is read", 30_000) { app.container.settingsState.value?.learnSection == "Lessons" }
            click("Learn")
            waitForSelected("Lessons")
        }
    }

    /** Setup after a reset can restore one too, in the same window where a section was picked before. */
    @Test
    fun learnOpensOnTheSectionOfABackupRestoredAfterAReset() = withDesktopApp({ pastSetup(it) }) { app ->
        val backup = File(Files.createTempDirectory("ouilearn-backup").toFile(), "mine.ouilearn")
        runBlocking {
            app.container.settings.update { it.copy(learnSection = "Lessons") }
            app.container.backups.export(backup.path, null)
        }
        runDesktopComposeUiTest(width = 412, height = 900) {
            setContent { CompositionLocalProvider(LocalOpenDialog provides { backup.path }) { Screens(app, launch = null, onLaunchHandled = {}) } }
            click("Learn")
            click("Reading")
            waitForSelected("Reading")
            click("Settings")
            click("Backups and data")
            waitFor("Reset OuiLearn")
            onNode(hasText("Reset OuiLearn") and hasClickAction()).performScrollTo().performClick()
            click("I understand this can’t be undone")
            click("Erase everything")
            waitFor("I have a backup")
            assertEquals(null, runBlocking { app.container.settings.current() }.learnSection)
            click("I have a backup")
            click("Learn")
            waitForSelected("Lessons")
        }
        backup.parentFile.deleteRecursively()
    }

    /** What the routine still asks for today comes before the practice of the last lesson, as on Today. */
    @Test
    fun theRoutinesNextExerciseComesFirst() = withDesktopApp({ pastSetup(it).copy(routine = ROUTINE) }) { app ->
        runBlocking { app.container.lessonProgress.record("a1-greetings", LessonScore(8, 8)) }
        fun answered(count: Int) = repeat(count) { app.container.activityProgress.recordConjugationRight(VerbTense.PlusQueParfait) }
        open(412, app) {
            click("Learn")
            waitFor("From your routine · 10 right answers")
            waitFor("Conjugation: Plus-que-parfait")
            answered(4)
            waitFor("From your routine · 6 right answers")
            answered(6)
            waitFor("Small words: Bon or bien")
            waitFor("From your routine · 5 right answers")
            repeat(5) { app.container.activityProgress.recordSmallWordsRight(WordGroup.BonBien) }
            // Nothing is left of it but the text, which is no exercise.
            waitUntil("the lesson's practice", 30_000) { onAllNodes(hasText("From the lesson", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    /** Tiles that grow to fill a large window have about as much room over their text as beside their icon. */
    @Test
    fun aGrownTileHasEvenMargins() = withDesktopApp({ pastSetup(it) }) { app ->
        for (width in listOf(1440, 1920)) open(width, app) {
            click("Learn")
            waitFor("Listening")
            for (name in NAMES) {
                val tile = onAllNodes(hasText(name) and hasClickAction() and hasAnyAncestor(hasScrollAction())).onLast().fetchSemanticsNode().boundsInRoot
                val texts = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
                    .fetchSemanticsNodes().map { it.boundsInRoot }.filter { tile.contains(it.center) }
                val over = texts.minOf { it.top } - tile.top
                // The icon is 40 dp wide, with 16 between it and the text.
                val beside = texts.minOf { it.left } - tile.left - 56
                assertTrue(abs(over - beside) <= 6, "$name at $width: $over over, $beside beside")
                assertEquals(96f, tile.height, "$name at $width")
            }
        }
    }

    /** Between the two, more room at the sides would break a name that fits on one line. */
    @Test
    fun aGrownTileKeepsItsNameOnOneLine() = withDesktopApp({ pastSetup(it) }) { app ->
        for (width in listOf(1366, 1400, 1440)) open(width, app) {
            click("Learn")
            waitFor("Listening")
            val name = onAllNodes(hasText("Common mistakes"), useUnmergedTree = true).onFirst().fetchSemanticsNode()
            assertTrue(name.size.height <= 24, "at $width: ${name.size.height}")
        }
    }

    /** The level looked at stays from one visit to the next, until the learner has another level of their own. */
    @Test
    fun lessonsFollowANewLevel() = withDesktopApp({ pastSetup(it).copy(startLevel = Level.A2, learnSection = "Lessons") }) { app ->
        fun level(name: String) = (hasText(name) or hasContentDescription(name, substring = true)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)
        open(412, app) {
            fun waitForLevel(name: String) = waitUntil("$name is shown", 30_000) { onAllNodes(level(name) and isSelected()).fetchSemanticsNodes().isNotEmpty() }
            click("Learn")
            waitForLevel("A2")
            onAllNodes(level("B2")).onFirst().performClick()
            waitForLevel("B2")
            click("Today")
            click("Learn")
            waitForLevel("B2")
            click("Today")
            waitForIdle()
            runBlocking { app.container.settings.update { it.copy(startLevel = Level.B1) } }
            click("Learn")
            waitForLevel("B1")
        }
    }

    @Test
    fun everyTileOpensItsPageAndBackLeadsToTheSamePlace() = withDesktopApp({ pastSetup(it) }) { app ->
        for (width in listOf(412, 1440)) open(width, app) {
            click("Learn")
            for (name in NAMES) {
                val tile = onAllNodes(hasText(name) and hasClickAction() and hasAnyAncestor(hasScrollAction())).also { waitUntil(name, 30_000) { it.fetchSemanticsNodes().isNotEmpty() } }.onLast()
                tile.performScrollTo()
                waitForIdle()
                val place = tile.fetchSemanticsNode().positionInRoot
                // The floating tabs may lie over its middle.
                tile.performSemanticsAction(SemanticsActions.OnClick)
                // What to say begins at once, as a round that is closed.
                click(if (name == "What to say") "Close" else "Back")
                waitForSelected("Practice")
                waitFor("Search words, lessons, and texts")
                waitForIdle()
                assertEquals(place, tile.fetchSemanticsNode().positionInRoot, "$name at $width")
            }
        }
    }

    /** Counts are longer than the examples before them. */
    @Test
    fun aLaptopKeepsFourAcrossOnceThereAreCounts() = withDesktopApp({ pastSetup(it) }) { app ->
        repeat(1_000) { app.container.activityProgress.recordPhraseRight(PhraseKind.Expressions) }
        open(1280, app) {
            click("Learn")
            waitFor("1,000 correct so far")
            assertEquals(listOf(4), rows(PHRASES).map { it.size })
        }
    }

    @Test
    fun practiceShowsItsTilesInPairsOnAPhone() = withDesktopApp({ pastSetup(it) }) { app ->
        for (width in listOf(360, 412)) {
            open(width, app) {
                click("Learn")
                waitFor("All practice")
                assertEquals(listOf(2, 2, 2, 2, 2), rows(NAMES).map { it.size }, "at $width")
                assertEquals(1, rows(NAMES).flatten().map { it.size }.distinct().size, "$width: one size")
            }
        }
    }

    /** With three texts beside it, the way to all of them isn't alone in its group. */
    @Test
    fun aWidePageGroupsPracticeAndHasTextsToHear() = withDesktopApp({ pastSetup(it).copy(startLevel = Level.C1) }) { app ->
        // Each text says how many minutes it takes.
        val texts = hasText("minute", substring = true) and hasClickAction()
        for ((width, across) in listOf(800 to 2, 1000 to 2, 1280 to 4, 1366 to 4, 1920 to 4)) {
            open(width, app) {
                click("Learn")
                for (group in listOf("Grammar", "Phrases", "Listening")) waitFor(group)
                assertEquals(List(4 / across) { across }, rows(PHRASES).map { it.size }, "at $width")
                assertEquals(1, rows(NAMES.take(5) + "Compare the tenses").map { it.size }.distinct().size, "every row of the grammar is full at $width")
                val listening = onAllNodes(texts).fetchSemanticsNodes() + rows(listOf("Listen to a text")).flatten()
                assertEquals(List(4 / across) { across }, listening.groupBy { it.positionInRoot.y }.values.map { it.size }, "at $width")
                onAllNodes(texts).onLast().performScrollTo().performClick()
                click("Back")
                waitFor("Listening")
            }
        }
    }

    private fun DesktopComposeUiTest.rows(names: List<String>) =
        names.map { onAllNodes(hasText(it) and hasClickAction()).onFirst().fetchSemanticsNode() }.groupBy { it.positionInRoot.y }.toSortedMap().values

    /** One button with its name and its line for a screen reader, whatever the text size. The last of nine fills its row. */
    @Test
    fun eachTileIsOneButtonAndNoneIsLeftWithAGapBesideIt() {
        for (scale in listOf(1f, 1.4f, 2f)) for ((width, across) in listOf(328 to 2, 380 to 2, 1000 to 3)) runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                    Box(Modifier.width(width.dp).verticalScroll(rememberScrollState())) { SquareTiles(NINE, 400.dp) }
                }
            }
            val tiles = onAllNodes(hasClickAction()).fetchSemanticsNodes()
            assertEquals(NINE.size, tiles.size)
            for ((tile, node) in NINE.zip(tiles)) {
                assertEquals(Role.Button, node.config.getOrNull(SemanticsProperties.Role))
                assertEquals(listOfNotNull(tile.name, tile.line), node.config.getOrNull(SemanticsProperties.Text)?.map { it.text })
                assertTrue(node.size.height >= 48 && node.size.width >= 48)
            }
            val rows = tiles.groupBy { it.positionInRoot.y }.values
            for (row in rows) assertTrue(abs(row.last().right() - width) <= 1f, "$width at $scale: a row ends at ${row.last().right()}")
            if (scale == 1f) assertEquals(across, rows.first().size, "at $width")
        }
    }

    private fun SemanticsNode.right() = positionInRoot.x + size.width

    private fun open(width: Int, app: DesktopApp, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = width, height = 900) {
        setContent { Screens(app, launch = null, onLaunchHandled = {}) }
        test()
    }

    private fun section(name: String): SemanticsMatcher =
        (hasText(name) or hasContentDescription(name)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun DesktopComposeUiTest.waitForSelected(name: String) =
        waitUntil("$name is open", 30_000) { onAllNodes(section(name) and isSelected()).fetchSemanticsNodes().isNotEmpty() }

    private fun DesktopComposeUiTest.waitFor(text: String) =
        waitUntil(text, 30_000) { onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasText(name) or hasContentDescription(name)) and hasClickAction()
        waitUntil(name, 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(button).onFirst().performClick()
    }

    private companion object {
        val NAMES = listOf("Le or la?", "Small words", "Conjugation", "Which tense?", "Common mistakes", "Expressions", "Constructions", "Linking words", "What to say", "Listen to a text")
        val PHRASES = NAMES.subList(5, 9)
        val ICON = ImageVector.Builder("mark", 24.dp, 24.dp, 24f, 24f).build()
        val ROUTINE = Routine(
            items = listOf(
                RoutineItem(RoutineKind.Readings, 1),
                RoutineItem(RoutineKind.Conjugation, 10, "PlusQueParfait"),
                RoutineItem(RoutineKind.SmallWords, 5, "bon-bien"),
            ),
        )
        val NINE = (NAMES - "Which tense?").map { Tile(ICON, it, "What it is, in a few words") {} }
    }
}
