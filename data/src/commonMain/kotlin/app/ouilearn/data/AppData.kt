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

package app.ouilearn.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.ouilearn.core.backup.Backup
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.copyLog
import app.ouilearn.data.db.wipeDeleted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What every version of the app keeps about the learner: the database, the settings and the small
 * preference stores, with the repositories over them, and the steps that change all of them at once
 * (start-up, restore, reset). Each platform opens the files where it keeps them and passes them in.
 *
 * The database is opened and read as this is made. If that fails, the database is closed again and
 * making it throws; see [openData].
 *
 * @param store opens the named preference store ("triage", "last_activity" and so on).
 * @param beforeLoad runs before progress is first read, for a platform that moves older files in.
 * @param databaseFile the file of [database], which is checked here if damage showed the last time. The copies made
 *   before a restore go in the same folder as a database set aside.
 * @param log reports a start-up step that failed; the step is tried again on the next start.
 */
class AppData(
    val database: OuiDatabase,
    settingsStore: DataStore<Preferences>,
    assets: AssetLoader,
    override val files: DocumentFiles<String>,
    versionName: String,
    store: (name: String) -> KeyValueStore,
    private val log: (message: String, error: Throwable) -> Unit,
    beforeLoad: suspend () -> Unit = {},
    private val databaseFile: DatabaseFile? = null,
) : DataServices {
    override val beta = isBeta(versionName)
    override val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Counts for the routine go by study day, which starts at the hour chosen in Settings.
    private val today: () -> Long = { StudyDay(settingsState.value?.dayStartHour ?: Settings().dayStartHour).dayNumber(nowMillis()) }
    val progress = Progress(database, scope, today)
    private val writer = progress.writer
    override val unsaved = writer.unsaved

    override val settings = SettingsRepository(settingsStore, writer)
    override val content = ContentRepository(assets)
    override val deck = DeckRepository(database, settings, content, writer)
    override val drafts = NoteDrafts(deck.notes, scope)
    override val texts = OwnTexts(deck.notes, settings)
    override val courses = Courses(deck.notes, texts, content, settings)
    override val study = StudyRepository(database, writer)
    override val finishedLevels = FinishedLevels(database, settings, study)
    private val looks = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val stats = StatsRepository(database, settings, looks = looks)
    override val triageHistory = TriageHistory(store(TRIAGE))

    // Before the start below, which may have to finish a restore that brings the choices of a backup.
    override val conjugationSetup = ConjugationSetup(store(CONJUGATION))
    override val phraseSetup = PhraseSetup(store(PHRASES))
    override val genderSetup = GenderSetup(store(GENDER))
    override val smallWordsSetup = SmallWordsSetup(store(SMALL_WORDS))
    override val whichTenseSetup = WhichTenseSetup(store(WHICH_TENSE))
    private val trainers = TrainerChoices(
        mapOf(CONJUGATION to conjugationSetup, PHRASES to phraseSetup, GENDER to genderSetup, SMALL_WORDS to smallWordsSetup, WHICH_TENSE to whichTenseSetup),
    )

    /** Keeps the latest settings warm, so a recreated screen has them from its first frame. */
    override val settingsState: StateFlow<Settings?> = settings.settings.stateIn(scope, SharingStarted.Eagerly, null)

    override val genderHistory = progress.gender
    override val lessonProgress = progress.lessons
    override val activityProgress = progress.activity

    /** Whether this start had to finish a restore. */
    private var restoreFinished = false

    /** Whether the database had no words yet as it opened: a new one, or one made from what a damaged one still held. */
    private var hadNoDecks = false

    /** Whether the database had no cards either, so nobody has learned anything here. */
    private var isNew = false

    init {
        // Read once here, before the routine follows it, so every screen has progress from its
        // first frame and the routine never sees an empty day that then fills up.
        try {
            runBlockingIo {
                databaseFile?.check(database)
                beforeLoad()
                progress.load()
                // Before any page reads the settings, or a restore made in setup would ask for everything again.
                restoreFinished = finishRestore()
                hadNoDecks = !database.entries().hasDecks()
                isNew = hadNoDecks && database.cards().count() == 0
            }
        } catch (e: Exception) {
            // Nothing else has read the database yet, so it can close, and be opened again later.
            scope.cancel()
            try {
                database.close()
            } catch (closing: Exception) {
                e.addSuppressed(closing)
            }
            throw e
        }
    }

    override val lastActivity = LastActivityStore(store(LAST_ACTIVITY), today)
    override val readingPositions = ReadingPositions(store(READING_POSITIONS), today)
    override val waitingTexts = WaitingTexts(store(WAITING_TEXTS))
    override val told = Told(store(TOLD))
    override val askedQuestions = AskedQuestions(store(ASKED_QUESTIONS))
    override val updateReminder = UpdateReminder(store(UPDATE_REMINDER), versionName)
    override val forms = FormDrafts(store(FORM_DRAFTS), scope)

    init {
        if (restoreFinished) forgetPlaces()
    }

    override val deckReady = MutableStateFlow(false)

    override val lookUps = LookUps(store(LOOKED_UP), settings.settings.map { it.lookUpsKept }, scope, looks)

    override fun lookAtClock() {
        looks.tryEmit(Unit)
    }

    override val routine = RoutineTracker(database, settings, activityProgress, lessonProgress, scope, log, looks = looks)
    override val routines = Routines(settings, activityProgress, weekOf = courses::weekOf)
    private val breaks = BreakTracker(StudyRepository(database), settings, scope, log, looks = looks, cardsAreThere = { if (hadNoDecks) deckReady.first { it } })
    override val share = ShareRepository(stats, settings, lessonProgress, activityProgress, content)
    override val backups = BackupManager(files, database, deck, settings, versionName, deckReady, progress, trainers)

    private val copies = databaseFile?.let { RestoreCopies(it.folder) }
    override val restoreCopies: StateFlow<List<RestoreCopy>> = copies?.all ?: MutableStateFlow(emptyList())

    /** Moves progress from renamed content IDs to their current ones; see [IdUpdater]. */
    val ids = IdUpdater(database, settings, progress, triageHistory, lastActivity, readingPositions, lookUps, content::idChanges)

    /** Copies progress from cards that taught two phrases to the card of the second one; see [PairSplitter]. */
    private val pairs = PairSplitter(database, settings, progress, triageHistory, content::idChanges)

    /** Copies progress to words that have had a card of their own since 2.0.0; see [CardSplitter]. */
    private val splitter = CardSplitter(database, settings, progress, content::idChanges)

    /** Puts the words asked for before 2.1.0 before those of a list; see [EarlierAsks]. */
    private val earlierAsks = EarlierAsks(database, progress)

    /** Marks the cards for small words known for a learner who was past them; see [KnownSmallWords]. */
    private val knownSmallWords by lazy { KnownSmallWords(database, settings, progress, study, content) }

    /**
     * Moves progress to renamed IDs, then installs or updates the bundled decks. Either can fail
     * without keeping the app from opening; both run again on the next start. Progress moves first,
     * so a deck update finds it where the new content is. What was learnt on a shared card is copied
     * after, to the cards the update brings. After a deck update that failed, on a full
     * disk say, the learner studies the cards already there.
     */
    fun start(): Job = scope.launch {
        tried("keep the backups of a lost database") { if (!database.entries().hasDecks()) settings.keepBackupsSoFar() }
        // Before the decks: setup can save a higher level while they are being installed.
        tried("leave the small words of a new app as they are") {
            if (isNew) knownSmallWords.skip()
            isNew = false
        }
        try {
            moveProgress()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log("Could not move progress to renamed IDs", e)
        }
        // Before the decks, which include some words with the priority this raises.
        tried("put the words asked for first") { earlierAsks.run() }
        try {
            deck.installBundledDecks { id, before -> if (id == DeckRepository.SENTENCES_DECK) addNewLessonSentences(before) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log("Could not install the decks", e)
            if (!hasCards()) return@launch
        }
        // The cards are split by the region in the settings, so a restore that still misses its own comes first.
        if (finishRestore()) settingsCameLate()
        // Asked once: the restore can end at any moment from here, and still needs to know what the backup left out.
        val restoring = settings.isRestoring()
        tried("copy progress to the cards that were split") { if (restoring) finishRestoreLater() else splitter.run() }
        tried("mark the small words known") { if (!restoring) knownSmallWords.run() }
        tried("forget which sentences a backup left out") {
            if (!restoring && DeckRepository.SENTENCES_DECK in settings.current().deckVersions) settings.forgetSentencesOut()
        }
        tried("take deleted cards off the words looked up") { forgetGoneLookUps() }
        tried("drop the drafts of deleted cards and texts") { forms.forgetGone { kind, id -> if (kind == FormKind.Text) texts.get(id) != null else deck.get(id) != null } }
        deckReady.value = true
        try {
            deck.own.refreshSearchTexts()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            log("Could not refresh the search text of the learner's own cards", e)
        }
    }

    /** Copies from the cards that taught two phrases first: one of them has a new ID, and once it is moved nothing says what it was. */
    private suspend fun moveProgress(restored: Boolean = false) {
        pairs.run(notes = !restored)
        ids.update()
    }

    /**
     * Puts the sentences an update adds to passed lessons in the new cards. One that was there [before] and
     * isn't among them was taken out by the learner, or its lesson passed while Sentences as cards was off.
     */
    private suspend fun addNewLessonSentences(before: Set<String>) {
        if (!settings.current().lessonCards) return
        val renamed = content.idChanges().entries
        study.addLessonSentencesWithDeck(lessonProgress.passed, except = before.mapTo(HashSet(), renamed::current) + settings.sentencesOut())
    }

    private suspend fun hasCards(): Boolean = try {
        database.cards().count() > 0
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        false
    }

    /**
     * Replaces progress with a backup. The sorting history goes too: its undo would put back cards
     * from before the restore.
     */
    override suspend fun restore(source: String, password: CharArray?, withoutCopy: Boolean): Int =
        replaceWith(withoutCopy) { backups.readBackup(source, password) }

    override suspend fun goBack(copy: RestoreCopy, withoutCopy: Boolean): Int =
        replaceWith(withoutCopy) { backups.readBackup(checkNotNull(copies), copy) }

    /** The backup is read before the copy is made, so a wrong password or a file that is no backup leaves none. */
    private suspend fun replaceWith(withoutCopy: Boolean, read: suspend () -> Backup): Int = replacingData {
        routine.beforeRestore()
        try {
            val backup = read()
            val copy = if (withoutCopy) null else copies?.let { backups.saveCopy(it) }
            try {
                replaceWith(backup)
            } catch (e: RestoreNotSavedException) {
                // Nothing was changed, so there is nothing to go back to.
                copy?.let { copies?.delete(it) }
                throw e
            } finally {
                // Also after any other failure, or trying again would add a copy each time.
                copies?.thin(copy)
            }
        } finally {
            routine.afterRestore()
        }
    }

    private suspend fun replaceWith(backup: Backup): Int =
        backups.import(backup, replaced = ::forgetPlaces) {
            // The backup is in by now, so a step that fails is left to the next start.
            // A backup from an older version can use IDs that have been renamed since.
            val moved = tried("move progress to renamed IDs") { moveProgress(restored = true) }
            val raised = tried("put the words asked for first") { earlierAsks.run() }
            // One from before 2.0.0 has two words on one card.
            val split = tried("copy progress to the cards that were split") { splitter.run() }
            val marked = tried("mark the small words known") { knownSmallWords.run() }
            val added = tried("add the sentences of passed lessons") { addPassedLessonSentences() }
            // A backup made before the days the goal was met were kept has them worked out from its reviews.
            tried("work out the days the daily goal was met") { routine.catchUpDays() }
            // The learner's own cards are the backup's now.
            tried("take deleted cards off the words looked up") { forgetGoneLookUps() }
            moved && raised && split && marked && added
        }

    /** Takes the settings of a restore that was closed after its cards were in. Returns whether there were any. */
    private suspend fun finishRestore(): Boolean {
        var taken = false
        tried("take the settings of a restored backup") {
            if (settings.isRestoring()) taken = settings.finishRestore(progress.activity.restored(), trainers::restore)
        }
        return taken
    }

    /**
     * Tries again until there is room, as a restore that wasn't cut short does. What the learner changes
     * in Settings meanwhile waits behind it, or the backup's settings would replace it on the next start.
     */
    private fun finishRestoreLater() = scope.launch {
        var given = false
        tried("take the settings of a restored backup") {
            val taken = writer.save {
                settings.finishRestore(progress.activity.restored()) { choices ->
                    // Once only, or trying again would undo what the learner chooses meanwhile.
                    if (!given) trainers.restore(choices)
                    given = true
                }
            }
            if (taken) settingsCameLate()
        }
    }

    /** What a restore does by its settings, for those taken after the decks were installed. */
    private suspend fun settingsCameLate() {
        forgetPlaces()
        tried("add the cards the restored settings ask for") {
            if (settings.current().listeningCards) study.addListeningCards()
            addPassedLessonSentences()
        }
    }

    /** What the device keeps about progress that a restore or a reset has replaced. */
    private fun forgetPlaces() {
        triageHistory.clear()
        lastActivity.clear()
        readingPositions.clear()
        told.clear()
        askedQuestions.clear()
    }

    /** A looked-up word whose card is gone can't be shown, so it couldn't be removed or cleared either. */
    private suspend fun forgetGoneLookUps() {
        val cards = lookUps.current.filterNotNull().first().filter { it.kind == LookedUpKind.Card }
        val there = cards.map { it.word }.chunked(DeckRepository.QUERY_CHUNK).flatMapTo(HashSet()) { database.entries().presentAmong(it) }
        val gone = cards.filter { it.word !in there }
        if (gone.isNotEmpty()) lookUps.remove(gone).join()
    }

    /** Runs a step that may fail, and says whether it worked. */
    private suspend fun tried(what: String, step: suspend () -> Unit): Boolean = try {
        step()
        true
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        log("Could not $what", e)
        false
    }

    /**
     * Puts the sentences of passed lessons in the new cards when Sentences as cards is on. Lessons
     * passed before an update that brought the setting, or in a restored backup, would otherwise
     * never give theirs; sentences already there are left as they are, and those that the backup says
     * were taken out stay out.
     */
    suspend fun addPassedLessonSentences() {
        if (settings.current().lessonCards) study.addLessonSentences(lessonProgress.passed, except = settings.sentencesOut())
    }

    /** Back to a fresh install; the platform then shows setup again. */
    override suspend fun resetEverything() = replacingData {
        routine.whileErasing { backups.reset() }
        forgetPlaces()
        conjugationSetup.clear()
        phraseSetup.clear()
        genderSetup.clear()
        smallWordsSetup.clear()
        whichTenseSetup.clear()
        waitingTexts.clear()
        updateReminder.clear()
        forms.clear()
        lookUps.clear()
        databaseFile?.deleteKept()
        copies?.clear()
        val _ = tried("wipe what was deleted") { database.wipeDeleted() }
    }

    override suspend fun retryUnsaved(): Boolean = writer.retry()

    private val replacing = Mutex()

    /** Keeps a backup from reading the database while a restore or reset replaces it. */
    suspend fun <T> withDataLock(block: suspend () -> T): T = replacing.withLock { block() }

    /**
     * Runs a restore or reset in the app's scope, one at a time. Leaving Settings halfway would
     * otherwise stop it after the cards were replaced but before the lesson scores and settings.
     */
    private suspend fun <R> replacingData(block: suspend () -> R): R = scope.async { replacing.withLock { block() } }.await()

    /**
     * Lets the last progress saves finish and copies the log into the database file, for an app that
     * is quitting. The database stays open: a page may still be reading, Room doesn't wait for it
     * before closing, and SQLite then crashes.
     */
    suspend fun finish() {
        val _ = forms.saveNow()
        withTimeoutOrNull(FINISH_WAIT_MILLIS) {
            // First, as it tries again what waited for room. Until that is saved, a note would wait in vain.
            progress.flush()
            if (!unsaved.value) drafts.flush()
            try {
                database.copyLog()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                log("Could not copy the log into the database file", e)
            }
        }
        // A card or text that waited for room may just have been saved, and its draft is no longer one.
        val _ = forms.saveNow()
    }

    companion object {
        /** The preference stores' names, as they are on Android (docs/DATA.md). */
        const val TRIAGE = "triage"
        const val CONJUGATION = "conjugation_practice"
        const val PHRASES = "phrase_practice"
        const val GENDER = "gender_practice"
        const val SMALL_WORDS = "small_words_practice"
        const val WHICH_TENSE = "which_tense_practice"
        const val LAST_ACTIVITY = "last_activity"
        const val READING_POSITIONS = "reading_positions"
        const val WAITING_TEXTS = "waiting_texts"
        const val TOLD = "told"
        const val ASKED_QUESTIONS = "asked_questions"
        const val UPDATE_REMINDER = "update_reminder"
        const val LOOKED_UP = "looked_up"
        const val FORM_DRAFTS = "form_drafts"

        private const val FINISH_WAIT_MILLIS = 3_000L
    }
}
