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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.PointPractice
import app.ouilearn.core.lessons.PointQuestion
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.CultureRoute
import app.ouilearn.ui.EntryRoute
import app.ouilearn.ui.GrammarWordRoute
import app.ouilearn.ui.LessonRoute
import app.ouilearn.ui.Navigator
import app.ouilearn.ui.PractiseRoute
import app.ouilearn.ui.ReadingRoute
import app.ouilearn.ui.RouteScreen
import app.ouilearn.ui.SearchRoute
import app.ouilearn.ui.SituationRoute
import app.ouilearn.ui.StudyRoute
import app.ouilearn.ui.TabState
import app.ouilearn.ui.TopicRoute
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.entry.EntryScreen
import app.ouilearn.ui.grammar.GrammarPointScreen
import app.ouilearn.ui.grammar.PointPracticeScreen
import app.ouilearn.ui.linkOpener
import app.ouilearn.ui.mistakes.MistakeScreen
import app.ouilearn.ui.study.StudyScreen
import app.ouilearn.ui.topics.TopicScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Pages that lead to what else the app has on their subject. */
@OptIn(ExperimentalTestApi::class)
class RelatedPagesTest : RoundTests() {
    private val opened = mutableListOf<AppLink>()

    /** The pages opened from a whole page of the app. */
    private val routes = mutableListOf<Any>()

    private val nav = object : Navigator {
        override fun open(route: Any) { routes += route }
        override fun close() = true
        override fun replace(route: Any) { routes += route }
        override fun showTab(index: Int) = Unit
        override fun openSettings(folder: String) { routes += folder }
        override fun finishSetup() = Unit
        override fun restart() = Unit
    }

    private fun page(route: Any): @Composable () -> Unit = { RouteScreen(route, nav, TabState(learnTab = 0, onLearnTab = {})) }

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil("shows $text", timeoutMillis = 30_000) { texts().any { it == text } }

    /** A word in dozens of expressions shows the first few, and the rest where they stand. */
    @Test
    fun aWordShowsItsExpressionsAFewAtATime() = play({ EntryScreen("lx-tete-noun", onBack = {}, onEdit = {}, onOpenLink = { opened += it }) }) {
        waitFor("Expressions and idioms")
        val all = texts().first { it.startsWith("Show all ") }
        val count = all.removePrefix("Show all ").toInt()
        val before = texts().size
        onAllNodesWithText(all).onFirst().performScrollTo()
        press(all)
        waitForIdle()
        assertFalse(shows(all))
        assertTrue(texts().size - before >= count - 4, "$count: ${texts()}")
        press("perdre la tête")
        assertEquals(LinkKind.Word, opened.single().kind)
    }

    /** Small words asks for « bon », « bien », and what compares them, so their pages lead there. The nouns are other words. */
    @Test
    fun bonAndBienLeadToTheirPracticeButTheNounsDoNot() {
        val link = "Small words: Bon or bien"
        for (id in listOf("lx-bon-adj", "lx-bien-adv", "lx-bien-adj", "meilleur-better", "lx-mieux-adv", "lx-mauvais-adj", "lx-mal-adv", "lx-mal-adj", "lx-pire-adj")) {
            opened.clear()
            play({ EntryScreen(id, onBack = {}, onEdit = {}, onOpenLink = { opened += it }) }) {
                waitUntil(id, 30_000) { shows(link) }
                assertTrue(shows("Practise it"))
                onAllNodesWithText(link).onFirst().performScrollTo()
                press(link)
                assertEquals(LinkKind.SmallWords to "bon-bien", opened.single().let { it.kind to it.id })
            }
        }
        for (id in listOf("lx-bien-noun", "lx-mal-noun", "lx-bon-noun", "lx-mieux-noun", "lx-meilleur-noun")) {
            play({ EntryScreen(id, onBack = {}, onEdit = {}, onOpenLink = {}) }) {
                // The links come together, and the synonyms or the topics of a noun with them.
                waitUntil(id, 30_000) { shows("Examples") || shows("Synonyms") }
                waitForIdle()
                assertFalse(shows(link), id)
            }
        }
    }

    /** A common verb's page goes on for several screens, so its conjugations aren't left for the end. */
    @Test
    fun conjugationsStandAboveTheSynonyms() = play({ EntryScreen("lx-partir-verb", onBack = {}, onEdit = {}) }) {
        waitFor("Conjugations")
        waitFor("Topics")
        val shown = texts()
        assertTrue(shown.indexOf("Conjugations") in 0 until shown.indexOf("Synonyms"), "$shown")
        assertTrue(shown.indexOf("Synonyms") < shown.indexOf("Topics"), "$shown")
        assertFalse(shown.any { it.startsWith("passé composé il") }, "$shown")
    }

    /** The language is masculine, so the title has one article, and the adjective's feminine stands under it. */
    @Test
    fun aLanguageShowsTheFeminineOfItsAdjective() = play({ EntryScreen("lx-anglais-noun", onBack = {}, onEdit = {}) }) {
        waitUntil("shows the feminine", timeoutMillis = 30_000) { texts().any { it.startsWith("feminine anglaise") } }
        assertTrue(texts().any { it == "l’anglais" }, "${texts()}")
    }

    /** Each leads to its opposite. */
    @Test
    fun avoirChaudLeadsToAvoirFroid() = play({ EntryScreen("avoir-chaud", onBack = {}, onEdit = {}, onOpenLink = { opened += it }) }) {
        // On the first page after a start, the word can show a moment before a press opens its card.
        waitUntil("« avoir froid » opens", timeoutMillis = 30_000) { onAllNodes(hasText("avoir froid") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        press("avoir froid")
        assertEquals("avoir-froid", opened.single().id)
    }

    /** « En raison de » is a linking word in Browse and in the trainer of that name, and no idiom here. */
    @Test
    fun linkingWordsHaveAHeadingOfTheirOwn() = play({ EntryScreen("lx-raison-noun", onBack = {}, onEdit = {}, onOpenLink = { opened += it }) }) {
        waitFor("Linking words")
        val shown = texts()
        assertTrue(shown.indexOf("en raison de") > shown.indexOf("Linking words"), "$shown")
        assertTrue(shown.indexOf("Expressions and idioms") > shown.indexOf("en raison de"), "$shown")
    }

    /** The expressions of the first word opened take a moment to work out, and come in above the note. */
    @Test
    fun nothingMovesWhileANoteIsWritten() = play({ EntryScreen("lx-tete-noun", onBack = {}, onEdit = {}) }) {
        val late = "Expressions and idioms"
        waitFor("Add a note")
        press("Add a note")
        waitForIdle()
        // On a slow machine they can be there first, and nothing is left to move.
        if (shows(late)) return@play
        onAllNodes(hasSetTextAction()).onFirst().performTextInput("the head")
        runBlocking {
            container.deck.finder.expressionWords()
            container.deck.finder.sentences.of("lx-tete-noun", Level.A1)
        }
        repeat(10) {
            Thread.sleep(50)
            waitForIdle()
        }
        assertFalse(shows(late))
        press("Done")
        waitFor(late)
    }

    @Test
    fun anExpressionLeadsToItsWords() = play({ EntryScreen("avoir-besoin-de", onBack = {}, onEdit = {}, onOpenLink = { opened += it }) }) {
        waitFor("Word by word")
        onAllNodesWithText("besoin").onFirst().performScrollTo()
        press("besoin")
        assertEquals("lx-besoin-noun", opened.single().id)
    }

    @Test
    fun aWordOpensTheOnesItIsMixedUpWith() = play({ EntryScreen("lx-voir-verb", onBack = {}, onEdit = {}, onOpenLink = { opened += it }) }) {
        waitFor("Easily mixed up")
        onAllNodesWithText("regarder").onFirst().performScrollTo()
        press("regarder")
        assertEquals("lx-regarder-verb", opened.single().id)
    }

    private fun DesktopComposeUiTest.meanings(text: String): List<CustomAccessibilityAction> =
        onAllNodesWithText(text, substring = true).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }

    /** The words of [text] can be tapped once the word finder is there. */
    private fun DesktopComposeUiTest.openWord(word: String, text: String) {
        waitUntil("« $word » can be tapped", timeoutMillis = 30_000) { meanings(text).any { it.label == "Meaning of $word" } }
        runOnIdle { meanings(text).first { it.label == "Meaning of $word" }.action() }
    }

    @Test
    fun aSmallWordAmongTheSynonymsOpensItsPage() = play(page(EntryRoute("a-peine-que"))) {
        waitFor("dès que")
        waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("dès que") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        onAllNodesWithText("dès que").onFirst().performScrollTo()
        press("dès que")
        assertEquals(GrammarWordRoute("dès que"), routes.single())
    }

    /** « Je suis ravi pour toi » has no card, so its words lead on. */
    @Test
    fun thePhrasesAmongTheSynonymsOpenWordByWord() = play(page(EntryRoute("felicitations"))) {
        waitFor("je suis ravi pour toi")
        openWord("ravi", "je suis ravi pour toi")
        waitUntil(timeoutMillis = 30_000) { texts().any { it.startsWith("delighted") } }
    }

    @Test
    fun aPhraseUnderAnAnsweredCardOpensWordByWord() = play(page(StudyRoute(words = "felicitations"))) {
        waitFor("Show answer")
        assertFalse(shows("je suis ravi pour toi"))
        press("Show answer")
        waitFor("je suis ravi pour toi")
        openWord("ravi", "je suis ravi pour toi")
        waitUntil(timeoutMillis = 30_000) { texts().any { it.startsWith("delighted") } }
    }

    @Test
    fun theFrenchInANoteOpens() = play(page(EntryRoute("repartir-share"))) {
        waitUntil(timeoutMillis = 30_000) { texts().any { "Conjugated like" in it } }
        openWord("Repartir", "Conjugated like")
        waitUntil(timeoutMillis = 30_000) { texts().any { "to leave again" in it && "Conjugated" !in it } }
        assertEquals(listOf("finir", "répartissons", "Repartir", "nous").map { "Meaning of $it" }, meanings("Conjugated like").map { it.label })
    }

    /** A lesson looked at through a link leaves the one under way on Today, until its own questions start. */
    @Test
    fun aLessonOpenedByALinkIsUnderWayOnceItsQuestionsStart() {
        linkOpener(nav)(AppLink(LinkKind.Lesson, "b2-dont-lequel", ""))
        val link = routes.single()
        container.lastActivity.record(ActivityKind.Lesson, "a1-greetings")
        play(page(link)) {
            waitFor("Key phrases")
            assertEquals("a1-greetings", container.lastActivity.current.value?.targetId)
            startLesson("Practise (8 questions)")
            waitForIdle()
            assertEquals("b2-dont-lequel", container.lastActivity.current.value?.targetId)
        }
    }

    /** The card a learner makes from a small word leads to the word's grammar, as the word's own page does. */
    @Test
    fun aCardOfASmallWordKeepsItsGrammar() {
        play(page(GrammarWordRoute("dont"))) {
            waitFor("Add to my cards")
            press("Add to my cards")
            waitFor("Open the card")
            press("Open the card")
        }
        val card = routes.single() as EntryRoute
        routes.clear()
        play(page(card)) {
            waitFor("Use dont and lequel")
            assertTrue(shows("Grammar"))
            onAllNodesWithText("Use dont and lequel").onFirst().performScrollTo()
            press("Use dont and lequel")
            assertEquals(LessonRoute("b2-dont-lequel", lookedAt = true), routes.single())
        }
    }

    /** A small word's page shows it in sentences near the learner's level, as a card's page does. */
    @Test
    fun aSmallWordIsShownInSentences() {
        val sentence = runBlocking {
            val word = container.deck.finder.wordMarker().allGrammarWords().first { it.term == "avec" }
            container.deck.finder.sentences.of(word.id, container.settings.current().startLevel).sentences.first()
        }
        play(page(GrammarWordRoute("avec"))) { waitFor(plain(sentence.en)) }
    }

    @Test
    fun aSituationAsksItsOwnExpressionsFirst() {
        play(page(SituationRoute("apologise"))) {
            waitFor("What would you say?")
            press("What would you say?")
            assertEquals(PractiseRoute("apologise"), routes.single())
        }
    }

    @Test
    fun whatWouldYouSayStartsWithTheSituationItCameFrom() = play(page(PractiseRoute("thank"))) {
        waitFor("Thanking, and replying to thanks")
        press("Show expressions")
        waitForIdle()
        press("Next")
        waitForIdle()
        assertFalse(shows("Thanking, and replying to thanks"), texts().toString())
    }

    /** « Je suis désolé(e) » is for a beginner. « En vouloir à » comes much later, and is no commoner in tone. */
    @Test
    fun whatWouldYouSayHasTheEasiestAnswersFirst() = play(page(PractiseRoute("apologise"))) {
        waitFor("Show expressions")
        press("Show expressions")
        waitForIdle()
        val shown = texts().map(::plain)
        val (easy, hard) = listOf("je suis désolé(e)", "en vouloir (à qqn)").map { term -> shown.indexOfFirst { it == term } }
        assertTrue(easy >= 0 && hard > easy, shown.toString())
    }

    /** Disagreeing has about 30 expressions, which are far more than fit. */
    @Test
    fun nextStaysInViewUnderALongListOfExpressions() = play(page(PractiseRoute("disagree"))) {
        waitFor("Show expressions")
        press("Show expressions")
        waitForIdle()
        onAllNodesWithText("Learn these expressions").onFirst().assertIsNotDisplayed()
        onAllNodesWithText("Next").onFirst().assertIsDisplayed()
        onAllNodesWithText("Learn these expressions").onFirst().performScrollTo()
        onAllNodesWithText("Next").onFirst().assertIsDisplayed()
        press("Next")
        waitForIdle()
        // The next situation is read from its top.
        onAllNodesWithText("What could you say?", substring = true).onFirst().assertIsDisplayed()
        press("Show expressions")
        waitForIdle()
        onAllNodesWithText("What could you say?", substring = true).onFirst().assertIsDisplayed()
    }

    /** The drill shows a situation's expressions, and its page is where they can be added to the cards. */
    @Test
    fun whatWouldYouSayLeadsToTheSituation() = play(page(PractiseRoute("thank"))) {
        waitFor("Show expressions")
        assertFalse(shows("Learn these expressions"))
        press("Show expressions")
        waitForIdle()
        onAllNodesWithText("Learn these expressions").onFirst().performScrollTo()
        press("Learn these expressions")
        assertEquals(SituationRoute("thank"), routes.single())
    }

    @Test
    fun theSearchLeadsIntoSettings() = play(page(SearchRoute)) {
        waitUntil(timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(hasSetTextAction()).onFirst().performTextInput("text size")
        waitFor("Appearance")
        press("Appearance")
        assertEquals("Appearance", routes.single())
    }

    @Test
    fun aGrammarPointLeadsToItsSmallWords() = play({ GrammarPointScreen("dont-lequel", onBack = {}, onOpenLink = { opened += it }, onOpenText = { _, _ -> }, onPractise = {}) }) {
        waitFor("The words it’s about")
        onAllNodesWithText("dont").onFirst().performScrollTo()
        press("dont")
        assertEquals(LinkKind.GrammarWord to "dont", opened.single().let { it.kind to it.id })
    }

    @Test
    fun aTopicLeadsToItsLessonsAndTexts() = play({ TopicScreen("shopping", onBack = {}, onPractise = {}, onOpenEntry = {}, onOpenLink = { opened += it }) }) {
        val content = container.content
        val lessons = runBlocking { content.lessons().lessons.filter { "shopping" in it.practice.topics } }
        val texts = runBlocking { content.reading().texts.filter { "shopping" in it.topics } }
        waitFor("${lessons.size} lessons on this")
        press("${lessons.size} lessons on this")
        waitForIdle()
        press(lessons.first().title)
        press("${lessons.size} lessons on this")
        waitForIdle()
        assertFalse(texts().any { it == plain(lessons.first().title) })
        press("${texts.size} texts to read")
        waitForIdle()
        press("${texts.first().title} · ${texts.first().level.name}")
        assertEquals(listOf(lessons.first().id, texts.first().id), opened.map { it.id })
    }

    /** « En France, au Canada » is practised with the countries, so each leads to the other. */
    @Test
    fun theCountriesLeadToTheMistakeOnTheirPrepositions() = play({ TopicScreen("countries", onBack = {}, onPractise = {}, onOpenEntry = {}, onOpenLink = { opened += it }) }) {
        waitFor("1 common mistake")
        press("1 common mistake")
        waitForIdle()
        press("En France, au Canada, à Paris")
        assertEquals(LinkKind.Mistake to "places", opened.single().let { it.kind to it.id })
    }

    /** The mistake is about two hundred countries, so its page names their topic and the one of the places, and lists none of them. */
    @Test
    fun theMistakeOnPrepositionsLeadsToTheCountries() = play({ MistakeScreen("places", onBack = {}, onPractise = {}, onOpenLink = { opened += it }) }) {
        waitFor("Countries and nationalities")
        assertFalse(texts().any { it == "Allemagne" || it == "Zimbabwe" || it == "Paris" })
        assertTrue("Places in France and Québec" in texts())
        onAllNodesWithText("Countries and nationalities").onFirst().performScrollTo()
        press("Countries and nationalities")
        assertEquals(LinkKind.Topic to "countries", opened.single().let { it.kind to it.id })
    }

    /** The same mistake is about regions and towns, so their topic leads to it too. */
    @Test
    fun thePlacesLeadToTheMistakeOnTheirPrepositions() = play({ TopicScreen("places", onBack = {}, onPractise = {}, onOpenEntry = {}, onOpenLink = { opened += it }) }) {
        waitFor("1 common mistake")
        press("1 common mistake")
        waitForIdle()
        press("En France, au Canada, à Paris")
        assertEquals(LinkKind.Mistake to "places", opened.single().let { it.kind to it.id })
    }

    @Test
    fun theCountriesLeadToTheirDrill() = play({ TopicScreen("countries", onBack = {}, onPractise = {}, onOpenEntry = {}, onOpenLink = { opened += it }) }) {
        waitFor("Small words: En or au")
        press("Small words: En or au")
        assertEquals(LinkKind.SmallWords to "countries-in,countries-from", opened.single().let { it.kind to it.id })
    }

    /** The page of a country leads to the trainer that asks which small word goes with it. */
    @Test
    fun aCountryLeadsToItsSmallWords() = play({ EntryScreen("senegal", onBack = {}, onEdit = {}, onOpenLink = { opened += it }) }) {
        waitFor("Small words: En or au")
        assertTrue(shows("Small words: From a country"))
        onAllNodesWithText("Small words: En or au").onFirst().performScrollTo()
        press("Small words: En or au")
        assertEquals(LinkKind.SmallWords to "countries-in", opened.single().let { it.kind to it.id })
    }

    /** So does the card of a small word, as the word's own page does. */
    @Test
    fun theCardOfASmallWordLeadsToItsGroup() = play({ EntryScreen("mot-dans", onBack = {}, onEdit = {}, onOpenLink = { opened += it }) }) {
        waitFor("Small words: Dans or en")
        onAllNodesWithText("Small words: Dans or en").onFirst().performScrollTo()
        press("Small words: Dans or en")
        assertEquals(LinkKind.SmallWords to "dans-en", opened.single().let { it.kind to it.id })
    }

    @Test
    fun theTopicOfTheArtsLeadsToCulture() = play(page(TopicRoute("culture"))) {
        waitFor("Life in France and Québec, and jokes")
        press("Culture")
        assertEquals(CultureRoute, routes.single())
    }

    /** At the end of a text about culture, the others are one press away. */
    @Test
    fun aTextAboutCultureLeadsToTheOthers() = play(page(ReadingRoute("culture-chalet"))) {
        val link = hasText("Culture") and hasClickAction()
        waitUntil("the text is there", timeoutMillis = 30_000) { onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
        waitUntil("the link to Culture", timeoutMillis = 30_000) {
            runCatching { onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(link) }.isSuccess
        }
        press("Culture")
        assertEquals(CultureRoute, routes.single())
    }

    /** A whole round leaves the lessons' scores and everything a backup keeps of practice as they were. */
    @Test
    fun practisingAPointKeepsNothing() {
        val questions = runBlocking {
            val content = container.content
            val point = content.grammarPoints().points.first { it.id == "passe-compose" }
            val library = content.lessons().lessons.associateBy { it.id }
            container.lessonProgress.record(point.lessons.first(), LessonScore(5, 10))
            PointPractice.questions(point.lessons.mapNotNull(library::get), content.mistakes().mistakes.filter { it.id in point.mistakes })
        }
        val choices = questions.mapNotNull {
            when (it) {
                is PointQuestion.OfLesson -> it.exercise.choices to it.exercise.answer
                is PointQuestion.OfMistake -> it.drill.choices to it.drill.answer
            }.takeIf { (all, _) -> all.isNotEmpty() }
        }
        val built = questions.mapNotNull { (it as? PointQuestion.OfLesson)?.exercise?.takeIf { e -> e.type == ExerciseType.Build } }.associateBy { plain(it.en) }
        val lessons = container.lessonProgress.export()
        val activity = container.activityProgress.export()
        play({ PointPracticeScreen("passe-compose", onBack = {}, onOpenMistake = {}, onOpenLesson = {}, onOpenLink = { opened += it }) }) {
            // The last few of a point go into its last round.
            waitFor("1 of ${questions.size}")
            var asked = 0
            fun answerAll() {
                while (!shows("Done")) {
                    assertTrue(asked++ < 4 * questions.size, "the round never ends: ${texts()}")
                    val shown = texts().toSet()
                    val choice = choices.firstOrNull { (all, _) -> all.all { plain(it) in shown } }
                    when {
                        shows("Show answer") -> press("Show answer")
                        choice != null -> press(choice.second)
                        else -> {
                            place(Lessons.tiles(built.getValue(shown.first { it in built })).reversed())
                            press("Check")
                        }
                    }
                    waitForIdle()
                    press("Next")
                    waitForIdle()
                }
            }
            answerAll()
            val score = texts().first { it.endsWith("out of ${questions.size}") }
            assertTrue(shows("You’ve now had every question on this point."))
            assertFalse(shows("Another round"))
            // Those asked for are missed, and no question of the point is new after them either.
            val missed = questions.size - score.substringBefore(' ').toInt()
            press("Practise what you missed")
            waitFor("1 of $missed")
            answerAll()
            assertTrue(texts().any { it.endsWith("out of $missed") }, "${texts()}")
            assertTrue(shows("You’ve now had every question on this point."))
            assertFalse(shows("Another round"))
            press("Practise the passé composé")
            assertEquals(LinkKind.Conjugation, opened.single().kind)
        }
        assertEquals(lessons, container.lessonProgress.export())
        assertEquals(activity, container.activityProgress.export())
    }

    /** The end of a session suggests a text with the words just studied, below what it shows already. */
    @Test
    fun aSessionEndsOnATextWithItsWords() {
        runBlocking {
            container.settings.update { it.copy(newPerDay = 3) }
            container.study.prioritiseAll(listOf("lx-fromage-noun", "lx-renard-noun", "lx-corbeau-noun"))
            // At A1 the first lessons come before any text.
            for (id in listOf("a1-bonjour", "a1-verbs", "a1-numbers")) container.lessonProgress.mark(id, true)
            // A session has been through its cards for a while by then.
            container.deck.finder.prepareTexts(Level.A1, emptySet())
        }
        var text: String? = null
        play({ StudyScreen(topic = null, onClose = {}, onOpenEntry = {}, onOpenText = { text = it }) }) {
            waitFor("Show answer")
            repeat(3) {
                press("Show answer")
                waitForIdle()
                onAllNodes(hasContentDescription("Easy, comes back in", substring = true)).onFirst().performClick()
                waitUntil(timeoutMillis = 30_000) { shows("Show answer") || shows("Done") }
            }
            val line = "A text to read, with"
            waitUntil(line, timeoutMillis = 30_000) { texts().any { it.startsWith(line) } }
            onAllNodesWithText(line, substring = true).onFirst().performScrollTo().performClick()
            assertTrue(text != null)
        }
    }

    /** What is often got wrong with a missed word stands under it, and leads to the other word or to the mistake. */
    @Test
    fun aMissedWordLeadsToWhatIsOftenGotWrong() {
        // Known before, so that missing them is slipping and not meeting them.
        val words = listOf("supporter", "lx-savoir-verb", "lx-table-noun")
        runBlocking { words.forEach { container.study.setFlag(it, Flag.Shaky, container.settings.current()) } }
        play({ StudyScreen(topic = null, onClose = {}, onOpenEntry = {}, onOpenLink = { opened += it }, words = words.joinToString(",")) }) {
            repeat(40) {
                waitUntil(timeoutMillis = 30_000) { shows("Show answer") || shows("Missed this time") }
                if (shows("Missed this time")) return@repeat
                press("Show answer")
                waitForIdle()
                val first = it < words.size
                onAllNodes(hasContentDescription(if (first) "Again" else "Easy", substring = true)).onFirst().performClick()
                waitForIdle()
            }
            waitFor("Easily mixed up")
            assertEquals(1, texts().count { it == "Easily mixed up" })
            assertEquals(1, texts().count { it == "A common mistake" })
            for (link in listOf("connaître", "Supporter = to put up with")) {
                onAllNodesWithText(link).onFirst().performScrollTo()
                press(link)
            }
            assertEquals(listOf(LinkKind.Word to "lx-connaitre-verb", LinkKind.Mistake to "supporter"), opened.map { it.kind to it.id })
        }
    }
}
