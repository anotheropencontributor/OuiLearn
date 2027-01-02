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

package app.ouilearn.ui.conjugation

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.conjugation.ConjugationResult
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.AssetLoader
import app.ouilearn.data.Choosing
import app.ouilearn.data.ConjugationChoices
import app.ouilearn.data.ConjugationSetup
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckInstaller
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.data.Progress
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.ui.MainThread
import app.ouilearn.ui.settled
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** What Conjugation keeps of a question: a card at its verb's level, and its place in the score. */
class ConjugationCardTest {
    @get:Rule
    val main = MainThread()
    private lateinit var db: OuiDatabase
    private lateinit var deck: DeckRepository
    private lateinit var vm: ConjugationViewModel
    private lateinit var open: suspend () -> ConjugationViewModel
    private lateinit var whileTheDeckLoads: suspend () -> ConjugationViewModel
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val deckReady = MutableStateFlow(true)
    private var finished = 0
    private var kept = 0

    private object NoAssets : AssetLoader {
        override fun read(path: String): String = error("not used: $path")
    }

    @Before
    fun setUp() = runBlocking {
        db = OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
        // The learner studies B2 only; common verbs first still asks about the one A2 verb.
        settings.update { it.copy(levels = setOf(Level.B2), startLevel = Level.A1) }
        val verb = Entry(id = "v-parler", type = EntryType.Word, level = Level.A2, term = "parler", en = listOf("to speak"), pos = "verbe")
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf(verb)))
        deck = DeckRepository(db, settings, ContentRepository(NoAssets))
        val activity = Progress(db, scope).activity
        val setup = ConjugationSetup(FileKeyValueStore(File(folder, "conjugation.json").path))
        open = {
            main.model(ConjugationViewModel(activity, setup, deck, deckReady, scope, StudyRepository(db), { finished++ }) { _, _ -> kept++ }).also {
                it.loadVerbs(settings.current())
                withTimeout(30_000) { it.ready.first { ready -> ready } }
            }
        }
        vm = open()
        whileTheDeckLoads = {
            deckReady.value = false
            main.model(ConjugationViewModel(activity, setup, deck, deckReady, scope, StudyRepository(db), {}, { true }) { _, _ -> }).also { it.loadVerbs(settings.current()) }
        }
    }

    @After
    fun tearDown() = runBlocking {
        main.stopModels()
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    /** The card was named after all the tenses of A1, and after the present alone once the verbs were there. */
    @Test
    fun aBeginnersTensesAreKnownBeforeTheVerbsAre() = runBlocking(Dispatchers.Main) {
        val opened = whileTheDeckLoads()
        withTimeout(30_000) { opened.beginning.first { it } }
        assertEquals(null, opened.verbs.value)
    }

    @Test
    fun aCardFromAVerbOutsideTheLearnersLevelsKeepsTheVerbsLevel() = runBlocking(Dispatchers.Main) {
        vm.start()
        val question = vm.asked.value!!.question
        assertEquals("v-parler", question.verbId)
        vm.makeCard(question, "")
        val made = withTimeout(30_000) {
            var found = deck.own.all()
            while (found.isEmpty()) {
                delay(20)
                found = deck.own.all()
            }
            found.single()
        }
        assertEquals(question.french, made.term)
        assertEquals(Level.A2, made.level)
    }

    /** Today opens the trainer with the tenses of a lesson, and that round is done too. */
    @Test
    fun aRoundOfOneTenseIsFinishedButLeavesTheLastResult() = runBlocking(Dispatchers.Main) {
        vm.start(setOf(VerbTense.Present))
        while (vm.end.value == null) {
            assertEquals(0, finished)
            vm.selfGrade(true)
            vm.next()
        }
        assertEquals(1, finished)
        assertEquals(0, kept)
    }

    /** While other verbs are read, a round waits for them, and it is called off by going to the choices meanwhile. */
    @Test
    fun aRoundWaitsForTheVerbsUnlessItIsCalledOff() = runBlocking(Dispatchers.Main) {
        val settings = Settings(levels = setOf(Level.A2), startLevel = Level.A1)
        // So few verbs could all be read before the round is asked for.
        deckReady.value = false
        vm.loadVerbs(settings)
        vm.start()
        assertEquals(false, vm.started.value)
        deckReady.value = true
        vm.started.settled { it }
        vm.stop()
        vm.loadVerbs(settings.copy(levels = setOf(Level.A2, Level.B1)))
        vm.start()
        vm.stop()
        vm.ready.settled { it }
        assertEquals(false, vm.started.value)
    }

    /** The verbs of the other region have yet to be read, so without a stop they would come after those asked for last. */
    @Test
    fun questionsWaitForTheVerbsAskedForLast() = runBlocking(Dispatchers.Main) {
        val settings = Settings(startLevel = Level.A1)
        vm.loadVerbs(settings.copy(levels = setOf(Level.B1), region = Region.Quebec))
        vm.loadVerbs(settings.copy(levels = setOf(Level.A2), region = Region.France))
        vm.ready.settled { it }
        assertEquals(setOf(Level.A2), levels())
        delay(300)
        assertEquals(setOf(Level.A2), levels())
    }

    private fun levels() = vm.verbs.value.orEmpty().mapTo(HashSet()) { it.level }

    /** A tense of the level above is chosen, but not by someone who said that they want to type. */
    @Test
    fun aHarderTenseIsChosenRatherThanTyped() = runBlocking(Dispatchers.Main) {
        val atB2 = Settings(levels = setOf(Level.A2), startLevel = Level.B2, finishedLevels = setOf(Level.B2))
        vm.loadVerbs(atB2)
        vm.ready.settled { it }
        fun harder(): List<AskedQuestion> {
            vm.start()
            val harder = ArrayList<AskedQuestion>()
            repeat(40) {
                val asked = vm.asked.value!!
                if (asked.aside?.harder == true) harder += asked else assertEquals(null, asked.options)
                vm.submit(asked.question.french, strictAccents = false)
                vm.next()
            }
            vm.stop()
            return harder
        }
        vm.update { it.copy(length = ConjugationChoices.KEEP_GOING, choosing = Choosing.Beginner) }
        val chosen = harder()
        assertEquals(setOf(VerbTense.PasseSimple), chosen.map { it.question.tense }.toSet())
        assertEquals(true, chosen.all { it.options.orEmpty().size > 1 })
        vm.update { it.copy(choosing = Choosing.Off) }
        assertEquals(true, harder().all { it.options == null })
        // Their own tenses, or none mixed in.
        vm.update { it.copy(tensesPicked = true, tenses = setOf(VerbTense.Conditionnel)) }
        assertEquals(0, harder().size)
        vm.update { it.copy(tensesPicked = false) }
        vm.loadVerbs(atB2.copy(mixLevels = false))
        assertEquals(0, harder().size)
    }

    @Test
    fun aQuestionThatComesBackIsNotCountedAgain() = runBlocking(Dispatchers.Main) {
        vm.start()
        vm.selfGrade(false)
        assertEquals(0 to 1, vm.score.value)
        vm.next()
        var first = 1
        while (vm.asked.value!!.firstTry) {
            vm.selfGrade(true)
            assertEquals(first to first + 1, vm.score.value)
            first++
            vm.next()
        }
        val before = vm.score.value
        vm.selfGrade(true)
        assertEquals(before, vm.score.value)
        // The same after Android closed the app in the middle of the round.
        val again = open()
        again.restore(vm.saved())
        assertEquals(before, again.score.value)
        vm.next()
        vm.selfGrade(true)
        assertEquals(before.first + 1 to before.second + 1, vm.score.value)
    }

    /** The one verb has no card of the learner's, so it is chosen until the tense was right twenty times. */
    @Test
    fun formsAreChosenUntilTheTenseIsKnown() = runBlocking(Dispatchers.Main) {
        vm.update { it.copy(length = 20) }
        vm.start(setOf(VerbTense.Present))
        repeat(20) {
            assertEquals(3, vm.asked.value!!.options!!.size)
            vm.submit(vm.asked.value!!.options!!.first { form -> ConjugationDrill.check(vm.asked.value!!.question, form) == ConjugationResult.Correct }, strictAccents = true)
            vm.next()
        }
        assertEquals(20, vm.end.value!!.right)
        vm.again()
        assertEquals(null, vm.asked.value!!.options)
        vm.stop()
        // Another tense is new again, unless the learner types.
        vm.start(setOf(VerbTense.Imparfait))
        assertEquals(3, vm.asked.value!!.options!!.size)
        vm.typeInstead()
        assertEquals(null, vm.asked.value!!.options)
        val again = open()
        again.restore(vm.saved())
        assertEquals(null, again.asked.value!!.options)
        vm.selfGrade(true)
        vm.next()
        assertEquals("for the rest of the round", null, vm.asked.value!!.options)
    }
}
