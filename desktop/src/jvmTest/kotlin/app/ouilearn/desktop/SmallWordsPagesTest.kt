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

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.places.Place
import app.ouilearn.core.places.PlaceQuestion
import app.ouilearn.core.places.PlaceSentence
import app.ouilearn.core.places.PlaceTrainer
import app.ouilearn.core.places.PlaceWord
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.smallwords.SmallWordQuestion
import app.ouilearn.core.smallwords.WordChoice
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.data.SmallWordsPractice
import app.ouilearn.data.Trainer
import app.ouilearn.data.TrainerResult
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.KeyHandlers
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalKeyHandlers
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageKeys
import app.ouilearn.ui.components.TapWords
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.smallwords.SentencePages
import app.ouilearn.ui.smallwords.SmallWordsDrillScreen
import app.ouilearn.ui.smallwords.SmallWordsScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Small words: its page, and a round as a learner answers it. */
@OptIn(ExperimentalTestApi::class)
class SmallWordsPagesTest : RoundTests() {
    private val questions: Map<String, PlaceQuestion> by lazy {
        val places: List<Place> = runBlocking { container.content.places().places }
        PlaceSentence.entries.flatMap { sentence -> places.map { PlaceQuestion(it, sentence) } }.associateBy { plain("${it.sentence.french} … ${it.place.name}.") }
    }

    private fun DesktopComposeUiTest.asked(): PlaceQuestion {
        waitUntil(timeoutMillis = 60_000) { texts().any { it in questions } }
        return questions.getValue(texts().first { it in questions })
    }

    private fun DesktopComposeUiTest.choices(): List<String> = onAllNodes(hasClickAction()).fetchSemanticsNodes()
        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }.filter { text -> PlaceWord.entries.any { it.text == text } }

    /** What adds the page to Today and the routine stands under the card, and the two buttons share the line to the card's edge. */
    @Test
    fun theButtonsThatAddItStandUnderTheCard() {
        for (width in listOf(320, 412)) {
            play({ SmallWordsScreen(onBack = {}, onPractise = { _, _ -> }, onOpenLink = {}) }, width = width) {
                fun bounds(name: String) = onAllNodes((hasText(name) or hasContentDescription(name)) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
                waitUntil(timeoutMillis = 30_000) { onAllNodesWithContentDescription("Add to Today").fetchSemanticsNodes().isNotEmpty() }
                val (day, routine) = bounds("Add to Today") to bounds("Add to your routine")
                assertTrue(day.top > bounds("Change").bottom, "$day at $width")
                assertEquals(day.top, routine.top, "at $width")
                assertEquals(day.width, routine.width, 1f, "at $width")
                assertEquals(width - 20f, routine.right, 1f, "at $width")
            }
        }
    }

    @Test
    fun aRoundWithAMissThatComesBack() {
        container.smallWordsSetup.choose(SmallWordsPractice(setOf(WordGroup.CountriesIn)))
        play({ CompositionLocalProvider(LocalOpenNotes provides OpenNotes(container)) { Drill(null) } }) {
            val first = asked()
            assertEquals(listOf("en", "au", "aux", "à", "à la"), choices())
            assertTrue(shows("1 of 10"))
            press(PlaceTrainer.words(true).first { !first.accepts(it) }.text)
            waitForIdle()
            assertTrue(shows("Not quite") && shows("This one comes back later.") && shows("See the rule"), "${texts()}")
            assertTrue(plain(first.sentence()) in texts())
            // Turning the phone keeps the answer and the round.
            leaveAndComeBack()
            waitUntil(timeoutMillis = 30_000) { shows("Next") }
            press("Next")
            waitForIdle()
            for (place in 2..11) {
                assertTrue(shows("$place of 11"), "${texts()}")
                val question = asked()
                assertEquals(place == 5, question.place == first.place)
                assertEquals(place == 5, shows("Again"), "question $place")
                press(question.answer.text)
                waitForIdle()
                assertTrue(shows("Right"), "${texts()}")
                press("Next")
                waitForIdle()
            }
            assertTrue(shows("9 out of 10"), "${texts()}")
            assertEquals(9, container.activityProgress.totals.value.smallWordsRight)
            val result = runBlocking { withTimeout(10_000) { container.settings.settings.first { Trainer.SmallWords in it.trainerResults } } }.trainerResults[Trainer.SmallWords]
            assertEquals(9 to 10, result?.let { it.right to it.asked })
            // With the button of the rule beside them, the two lines on the answer once ran into the reason above.
            val lines = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()
            val answered = lines.first { node -> node.config[SemanticsProperties.Text].any { it.text.startsWith("You answered:") } }
            assertTrue(lines.none { it.id != answered.id && it.boundsInRoot.overlaps(answered.boundsInRoot) }, "${texts()}")
            // What was missed can be kept in My notes.
            onNodeWithContentDescription("Keep in My notes").performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithContentDescription("Take out of My notes").fetchSemanticsNodes().isNotEmpty() }
            press("Practise what you missed")
            waitUntil(timeoutMillis = 30_000) { shows("1 of 1") }
            assertEquals(first.place, asked().place)
        }
    }

    /** « En été » is about dates, and no lesson practises it, so it isn't kept from the one on « depuis ». */
    @Test
    fun everySentenceIsKeptFromAPageAboutIt() = runBlocking {
        val words = container.content.smallWords()
        val pages = SentencePages.read(container.content)
        val questions = WordGroup.entries.filterNot { it.countries }.flatMap { words.pool(WordChoice(it), Level.C2) }
        assertEquals(emptyList(), questions.filter { pages.of(it, words) == null }.map { it.sentence })
        val summer = questions.first { "en été" in it.sentence && (it as? SmallWordQuestion.OfSentence)?.row?.point == "dates" }
        assertEquals(container.content.grammarPoints().point("dates")!!.lessons.first(), pages.of(summer, words)!!.id)
    }

    /** The five words have the keys 1 to 5, and Enter goes on. */
    @Test
    fun theKeyboardAnswers() = play({ WithKeys { Drill("countries-from", endless = true) } }) {
        repeat(12) { round ->
            val question = asked()
            val key = PlaceTrainer.words(false).indexOf(question.answer)
            onNodeWithTag("root").requestFocus()
            onRoot().performKeyInput { pressKey(listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five)[key]) }
            waitForIdle()
            assertTrue(shows("Right"), "$round ${question.answer} ${texts()}")
            onNodeWithTag("root").requestFocus()
            onRoot().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(round + 1, container.activityProgress.totals.value.smallWordsRight)
        }
    }

    /** The questions of [words] by how they read on the page. */
    private fun written(words: String): Map<String, SmallWordQuestion> = runBlocking {
        WordChoice.parse(words).flatMap { container.content.smallWords().pool(it, Level.C2) }
            .associateBy { plain(if (it is SmallWordQuestion.Gap) it.text.replace(Lessons.GAP, "…") else (it as SmallWordQuestion.ToOrder).row.en) }
    }

    private fun DesktopComposeUiTest.type(text: String) {
        waitUntil(timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction()).performTextReplacement(text)
        press("Check")
        waitForIdle()
    }

    @Test
    fun fromB1TheWordIsTyped() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.B1) } }
        val asked = written("lequel")
        play({ Drill("lequel") }) {
            waitUntil(timeoutMillis = 60_000) { texts().any { it in asked } }
            val question = asked.getValue(texts().first { it in asked }) as SmallWordQuestion.Gap
            // Another word is not called wrong: the page says which ones it asks about.
            type("bonjour")
            assertTrue(texts().any { it.startsWith("The answer is one of these:") } && !shows("Not quite"), "${texts()}")
            type(question.answer.uppercase())
            assertTrue(shows("Right"), "${texts()}")
            assertEquals(1, container.activityProgress.totals.value.smallWordsRight)
            press("Next")
            waitForIdle()
            press("Pick from a list instead")
            waitForIdle()
            assertTrue(shows("Type the answers instead") && onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty(), "${texts()}")
        }
    }

    /** « Qui » isn't among the choices for « ce qui », but it is what a learner would try. It is wrong, and the answer says why. */
    @Test
    fun aUsualWordOutsideTheChoicesIsExplained() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.B1) } }
        val asked = written("ce-qui/object")
        play({ Drill("ce-qui/object") }) {
            waitUntil(timeoutMillis = 60_000) { texts().any { it in asked } }
            val question = asked.getValue(texts().first { it in asked }) as SmallWordQuestion.Gap
            type("qui")
            val note = runBlocking { container.content.smallWords() }.aboutTyped(question, "qui")!!.en
            assertTrue(shows("Not quite") && !shows("Try again."), "${texts()}")
            assertTrue(texts().any { plain(note) in plain(it) }, "${texts()}")
        }
    }

    /** « Le stylo avec quoi j'écris » is good French beside « avec lequel », so it isn't counted, and the learner tries again. */
    @Test
    fun aWordThatCouldBeRightIsNotCounted() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.B1) } }
        val asked = written("lequel").filterValues { it is SmallWordQuestion.OfSentence && "quoi" in it.row.open }
        play({ Drill("lequel/thing") }) {
            waitUntil(timeoutMillis = 60_000) { texts().any { it in asked } }
            val question = asked.getValue(texts().first { it in asked }) as SmallWordQuestion.Gap
            type("quoi")
            val note = runBlocking { container.content.smallWords() }.aboutTyped(question, "quoi")!!.en
            // One reply under the field, which a screen reader says when it comes in: that the word doesn't count, why, and the choices.
            val reply = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).fetchSemanticsNodes().single { node -> node.config[SemanticsProperties.Text].any { "Try again." in it.text } }
            val lines = reply.config[SemanticsProperties.Text].map { plain(it.text) }
            assertEquals(listOf(plain("“quoi” isn’t counted as a mistake. Try again."), plain(note)), lines.take(2))
            assertTrue(lines.size == 3 && lines.last().startsWith("The answer is one of these:") && !shows("Not quite"), "${texts()}")
            assertTrue(reply.boundsInRoot.top >= onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot.bottom)
        }
    }

    /** « Est en retard » is one phrase to tap, and one stop for the keyboard, also where only « en » stands out. */
    @Test
    fun aWordPartlyInColourIsOneLink() {
        val sentence = buildAnnotatedString {
            append("Il est ")
            withStyle(SpanStyle(Color.Red)) { append("en") }
            append(" retard.")
        }
        play({ TapWords({}, {}, {}) { FrenchText(sentence, TextStyle.Default, answered = true) } }) {
            var links = emptyList<String>()
            var drawn = AnnotatedString("")
            waitUntil(timeoutMillis = 60_000) {
                val layouts = ArrayList<TextLayoutResult>()
                onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)).fetchSemanticsNodes()
                    .forEach { it.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) }
                drawn = layouts.firstOrNull()?.layoutInput?.text ?: drawn
                links = layouts.map { it.layoutInput.text }.flatMap { text -> text.getLinkAnnotations(0, text.length).map { text.substring(it.start, it.end) } }
                links.isNotEmpty()
            }
            assertEquals(listOf("Il", "est en retard"), links)
            // The colour of « en » has to win over the style of the link, and its neighbours keep that of the text.
            fun colourAt(at: Int) = drawn.spanStyles.lastOrNull { at in it.start until it.end && it.item.color.isSpecified }?.item?.color
            assertEquals(Color.Red, colourAt(drawn.text.indexOf("en")))
            assertNull(colourAt(drawn.text.indexOf("est")))
        }
    }

    @Test
    fun severalRoundsAskEachQuestionOnce() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.C1) } }
        val questions = written("lequel")
        val asked = ArrayList<String>()
        play({ Drill("lequel") }) {
            repeat(3) {
                repeat(10) {
                    waitUntil(timeoutMillis = 60_000) { texts().any { it in questions } }
                    val text = texts().first { it in questions }
                    asked += text
                    type((questions.getValue(text) as SmallWordQuestion.Gap).answer)
                    press("Next")
                    waitForIdle()
                }
                press("Another round")
                waitForIdle()
            }
        }
        assertEquals(30, asked.toSet().size)
    }

    /** The round of what was missed stands between two whole rounds, and the second still asks other questions than the first. */
    @Test
    fun theQuestionsBeforeAMissedOneAreKeptToo() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.C1) } }
        val questions = written("lequel")
        play({ Drill("lequel") }) {
            fun answer(right: Boolean = true): String {
                waitUntil(timeoutMillis = 60_000) { texts().any { it in questions } }
                val text = texts().first { it in questions }
                val question = questions.getValue(text) as SmallWordQuestion.Gap
                type(if (right) question.answer else question.choices.first { question.check(it) == DrillResult.Wrong })
                press("Next")
                waitForIdle()
                return text
            }
            val first = listOf(answer(right = false)) + List(10) { answer() }
            assertEquals(10, first.toSet().size)
            press("Practise what you missed")
            waitForIdle()
            assertEquals(first.first(), answer())
            press("Another round")
            waitForIdle()
            assertEquals(emptySet(), List(10) { answer() }.toSet() intersect first.toSet())
        }
    }

    @Test
    fun belowB1ItIsPicked() = play({ Drill("quel") }) {
        waitUntil(timeoutMillis = 60_000) { shows("quelle") }
        assertTrue(onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
        press("Type the answers instead")
        waitUntil(timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Taps [tiles] in turn. Those left to pick are under the sentence, so the next hyphen is the last one on the page. */
    private fun DesktopComposeUiTest.build(tiles: List<String>) = tiles.forEach { tile ->
        if (tile == "-") onAllNodesWithContentDescription("hyphen").onLast().performClick() else place(listOf(tile))
        waitForIdle()
    }

    /** Any number of tiles can be checked. Without its hyphens, a command has the right letters and is still wrong. */
    @Test
    fun aSentenceWithTilesMissingIsChecked() {
        val asked = written("order")
        play({ Drill("order/two_command", endless = true) }) {
            fun checked(pick: (List<String>) -> List<String>) {
                waitUntil(timeoutMillis = 60_000) { texts().any { it in asked } }
                val question = asked.getValue(texts().first { it in asked }) as SmallWordQuestion.ToOrder
                onNodeWithText("Check").assertIsNotEnabled()
                val tiles = pick(Lessons.tiles(question.exercise))
                build(tiles)
                press("Check")
                waitForIdle()
                val said = plain("You answered: " + Lessons.joined(question.exercise, tiles))
                assertTrue(shows("Not quite") && texts().any { it.startsWith(said) }, "$said: ${texts()}")
                press("Next")
                waitForIdle()
            }
            checked { it.take(1) }
            checked { tiles -> tiles.filter { it != "-" } }
        }
    }

    /** A wrong tile gets a line on what it would mean. */
    @Test
    fun aWrongTileIsExplained() {
        val asked = written("order")
        play({ Drill("order/two_not_command", endless = true) }) {
            waitUntil(timeoutMillis = 60_000) { texts().any { it in asked } }
            assertTrue(shows("Put the words in order. You won’t need them all."), "${texts()}")
            val question = asked.getValue(texts().first { it in asked }) as SmallWordQuestion.ToOrder
            val tiles = Lessons.tiles(question.exercise)
            build(tiles.drop(1) + question.row.extra!!)
            press("Check")
            waitForIdle()
            assertTrue(shows("Not quite"), "${texts()}")
            val words = runBlocking { container.content.smallWords() }
            assertTrue(plain(words.aboutExtra(question)!!.en) in texts() && plain(words.reason(question.row)!!.en) in texts(), "${texts()}")
        }
    }

    @Test
    fun pronounsAreTappedInOrder() {
        val asked = written("order")
        play({ Drill("order/command") }) {
            waitUntil(timeoutMillis = 60_000) { texts().any { it in asked } }
            val question = asked.getValue(texts().first { it in asked }) as SmallWordQuestion.ToOrder
            assertTrue(question.row.reason.startsWith("order:command"), question.row.reason)
            build(Lessons.tiles(question.exercise))
            press("Check")
            waitForIdle()
            assertTrue(shows("Right"), "${texts()}")
            val why = runBlocking { container.content.smallWords() }.reason(question.row)
            assertTrue(plain(why?.en.orEmpty()) in texts(), "${texts()}")
        }
    }

    /** The rule itself opens over the question in every group, and not a page that only leads to lessons. */
    @Test
    fun seeTheRuleShowsTheRuleOfEveryGroup() {
        val rules = mapOf(
            WordGroup.CountriesIn to ("En or au" to "Feminine countries, and every singular one with an article that starts with a vowel"),
            WordGroup.CountriesFrom to ("From a country" to "Plural names"),
            WordGroup.DuDe to ("Du or de" to "After a negative"),
            WordGroup.CeCet to ("Ce, cet, cette" to "Before a feminine noun"),
            WordGroup.Quel to ("Quel, quelle" to "Masculine plural"),
            WordGroup.MeTeSe to ("Me, te, se" to "The pronoun goes with the subject"),
            WordGroup.LeLui to ("Le or lui" to "Lui or leur when the verb takes à and a person"),
            WordGroup.YEn to ("Y or en" to "Y for a place"),
            WordGroup.Order to ("Order of pronouns" to "A pronoun goes before its verb, or before avoir or être in the past"),
            WordGroup.ADe to ("À or de" to "Others take nothing"),
            WordGroup.QuiQue to ("Qui or que" to "Que is its object"),
            WordGroup.BonBien to ("Bon or bien" to "Bien says how, and goes with a verb"),
            WordGroup.Tout to ("Tout, tous, toutes" to "It agrees with its noun"),
            WordGroup.DansEn to ("Dans or en" to "How long it takes"),
            WordGroup.Lequel to ("Lequel" to "It agrees with the noun it stands for"),
            WordGroup.CeQui to ("Ce qui or ce que" to "Ce que is its object"),
        )
        assertEquals(WordGroup.entries.toSet(), rules.keys)
        val points = runBlocking { container.content.grammarPoints() }.points.map { plain(it.name(french = false).replaceFirstChar(Char::uppercase)) }
        val opened = ArrayList<AppLink>()
        WordGroup.entries.forEach { group ->
            opened.clear()
            val (title, rule) = rules.getValue(group)
            val asked = if (group.countries) emptyMap() else written(group.id)
            play({ SmallWordsDrillScreen(group.id, endless = false, onBack = {}, onOpenEntry = {}, onOpenLink = { opened += it }) }) {
                waitUntil("a question of ${group.id}", 60_000) { shows("1 of 10") && (group.countries || texts().any { it in asked }) }
                val question = asked[texts().firstOrNull { it in asked }]
                if (question is SmallWordQuestion.ToOrder) {
                    build(Lessons.tiles(question.exercise).reversed())
                    press("Check")
                } else {
                    // Only a miss has the button.
                    if (question is SmallWordQuestion.Gap) press(question.choices.first { !question.accepts(it) }.let { if (it == SmallWordQuestion.NO_WORD) "no word" else it })
                    else choices().let { those -> press(those.first { !asked().accepts(PlaceWord.entries.first { word -> word.text == it }) }) }
                }
                waitUntil("an answer to a question of ${group.id}", 30_000) { shows("See the rule") }
                assertTrue(!shows(title) && !shows(rule), "$group: ${texts()}")
                press("See the rule")
                waitUntil("the rule of ${group.id}", 30_000) { shows(title) && shows(rule) }
                assertTrue(opened.isEmpty() && !shows("Practise these words"), "$group: $opened ${texts()}")
                // The page of its grammar point is still a press away, and the way back leads to the question.
                if (!group.countries) {
                    waitUntil("its grammar point", 30_000) { texts().any { it in points } }
                    // A long rule has it further down.
                    val point = texts().first { it in points }
                    onAllNodes(hasClickAction() and SemanticsMatcher("shows $point") { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { plain(it.text) == point } }).onFirst().performScrollTo()
                    press(point)
                    waitForIdle()
                    assertEquals(LinkKind.Grammar, opened.single().kind)
                    assertTrue(shows("See the rule") && !shows(rule), "$group: ${texts()}")
                }
            }
        }
    }

    /** The end of a round has the rule beside each sentence that was missed. */
    @Test
    fun theRuleOpensFromTheEndOfARoundToo() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.C1) } }
        val asked = written("lequel")
        play({ Drill("lequel") }) {
            var missed = false
            repeat(11) {
                waitUntil(timeoutMillis = 60_000) { texts().any { it in asked } }
                val question = asked.getValue(texts().first { it in asked }) as SmallWordQuestion.Gap
                type(if (missed) question.answer else question.choices.first { question.check(it) == DrillResult.Wrong })
                missed = true
                press("Next")
                waitForIdle()
            }
            press("See the rule")
            waitUntil("the rule", 30_000) { shows("It agrees with the noun it stands for") }
        }
    }

    /** The numbers pick the pronouns, Backspace takes the last one back, and Enter checks them and goes on. */
    @Test
    fun theKeyboardPutsPronounsInOrder() {
        val asked = written("order")
        play({ WithKeys { Drill("order/before", endless = true) } }) {
            fun key(key: Key) {
                onNodeWithTag("root").requestFocus()
                onRoot().performKeyInput { pressKey(key) }
                waitForIdle()
            }
            repeat(3) { round ->
                waitUntil(timeoutMillis = 60_000) { texts().any { it in asked } }
                val question = asked.getValue(texts().first { it in asked }) as SmallWordQuestion.ToOrder
                // Nothing is picked yet, so there is nothing to check.
                key(Key.Enter)
                assertTrue(shows("Check") && !shows("Not quite"), "${texts()}")
                val tiles = onAllNodes(hasClickAction()).fetchSemanticsNodes().map { node -> plain(node.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString("") { it.text }) }
                    .filter { it in Lessons.tiles(question.exercise).map(::plain) + question.exercise.extra.map(::plain) }
                val keys = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)
                fun pick(tile: String) = key(keys[tiles.indexOf(plain(tile))])
                pick(Lessons.tiles(question.exercise).last())
                key(Key.Backspace)
                assertTrue(texts().any { it.endsWith("to build the sentence.") }, "${texts()}")
                Lessons.tiles(question.exercise).forEach(::pick)
                key(Key.Enter)
                assertTrue(shows("Right"), "$round ${question.exercise.answer}: ${texts()}")
                key(Key.Enter)
                assertEquals(round + 1, container.activityProgress.totals.value.smallWordsRight)
            }
        }
    }

    @Test
    fun thePageStartsOneGroupOrTheTickedOnes() {
        val started = ArrayList<Pair<String?, Boolean>>()
        runBlocking { container.settings.update { it.copy(startLevel = Level.A1) } }
        play({ SmallWordsScreen(onBack = {}, onPractise = { words, endless -> started += words to endless }, onOpenLink = {}) }, height = 4000) {
            waitUntil(timeoutMillis = 60_000) { texts().containsAll(listOf("Recommended for A1", "10 questions from", "En or au", "Du or de", "Me, te, se", "Ce, cet, cette")) }
            press("All 16")
            waitForIdle()
            press("Lequel")
            assertEquals("lequel" to false, started.single())
            // One group is for once, and the card keeps its own.
            assertEquals(null, container.smallWordsSetup.practice.value)
            press("Change")
            waitForIdle()
            press("Tick all the groups")
            waitForIdle()
            assertEquals(WordGroup.entries.toSet(), container.smallWordsSetup.practice.value?.groups)
            press("Use the groups recommended for A1")
            waitForIdle()
            listOf("Du or de", "Me, te, se", "Ce, cet, cette", "En or au").forEach { press(it); waitForIdle() }
            // The last one stays ticked.
            assertEquals(setOf(WordGroup.CountriesIn), container.smallWordsSetup.practice.value?.groups)
            press("Keep going")
            waitForIdle()
            press("Start practising")
            assertEquals(null to true, started.last())
            assertEquals(SmallWordsPractice(setOf(WordGroup.CountriesIn), endless = true), container.smallWordsSetup.practice.value)
        }
    }

    @Test
    fun aWideWindowHasEveryGroupAndItsRuleBesideIt() {
        val started = ArrayList<String?>()
        play({ CompositionLocalProvider(LocalWideLayout provides true) { SmallWordsScreen(onBack = {}, onPractise = { words, _ -> started += words }, onOpenLink = {}) } }, width = 1440, height = 900) {
            waitUntil(timeoutMillis = 60_000) { shows("Ce qui or ce que") }
            assertTrue(!shows("All 16") && !shows("How each one works"), "${texts()}")
            onNodeWithContentDescription("How Quel, quelle works").performClick()
            waitUntil(timeoutMillis = 30_000) { shows("quelles villes") }
            press("Practise these words")
            waitForIdle()
            assertEquals(listOf<String?>("quel"), started)
            assertTrue(!shows("quelles villes"), "${texts()}")
        }
    }

    @Test
    fun theCardShowsHowItsLastRoundWent() {
        runBlocking { container.settings.update { it.copy(trainerResults = mapOf(Trainer.SmallWords to TrainerResult(7, 10, 20_000))) } }
        play({ SmallWordsScreen(onBack = {}, onPractise = { _, _ -> }, onOpenLink = {}) }, height = 2400) {
            waitUntil(timeoutMillis = 60_000) { texts().any { "7 out of 10" in it || "7/10" in it || "7 of 10" in it } }
        }
    }

    /** A step for one group is named by it on Today, in the routine and in the next thing to do, and opens its questions. */
    @Test
    fun aStepForOneGroupOpensThatGroup() = withDesktopApp({ pastSetup(it).copy(firstDays = false, startLevel = Level.A2, routine = Routine(items = listOf(RoutineItem(RoutineKind.SmallWords, 10, of = "y-en")))) }) { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            val step = hasText("Small words: Y or en") and hasClickAction()
            waitUntil("the step in the routine", 30_000) { onAllNodes(step).fetchSemanticsNodes().isNotEmpty() }
            waitUntil("the group in what comes next", 30_000) { onAllNodes(hasText("Y or en · 10 right answers", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            onNode(step).performSemanticsAction(SemanticsActions.OnClick)
            waitUntil("its questions", 30_000) { onAllNodes(hasText("1 of 10", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    /** The keys as the app hands them to a page. Its root has the focus while nothing else does. */
    @Composable
    private fun WithKeys(page: @Composable () -> Unit) {
        val keys = remember { KeyHandlers() }
        val pageKeys = remember { PageKeys() }
        val scope = rememberCoroutineScope()
        CompositionLocalProvider(LocalPageKeys provides pageKeys, LocalKeyHandlers provides keys) {
            Box(pageKeys.modifier.onPreviewKeyEvent { keys.handle(it) || pageKeys.handle(it, scope, false) }.testTag("root").focusable()) { page() }
        }
    }

    @Composable
    private fun Drill(words: String?, endless: Boolean = false) = SmallWordsDrillScreen(words, endless, onBack = {}, onOpenEntry = {}, onOpenLink = {})
}
