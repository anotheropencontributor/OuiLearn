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

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/**
 * The learner's data as the screens and their view models see it: the repositories and progress
 * stores, and the steps that replace all of it. [AppData] is the one implementation; the interface
 * lets a platform's container hand it on as part of the screens' services.
 */
interface DataServices {
    /** True in a beta, whose backup files have names of their own (see [isBeta]). */
    val beta: Boolean
    val settings: SettingsRepository

    /** The latest settings, kept warm so a recreated screen has them from its first frame. */
    val settingsState: StateFlow<Settings?>
    val content: ContentRepository
    val deck: DeckRepository

    /** The notes open in an editor, saved as they are typed. */
    val drafts: NoteDrafts

    /** What was written on a page and not saved yet: a card, a text, a list of words, or a routine's message. */
    val forms: FormDrafts

    /** The texts the learner added to Reading. */
    val texts: OwnTexts

    /** The routines that change from week to week. */
    val courses: Courses
    val study: StudyRepository

    /** The levels whose words the learner has finished, to tell them about. */
    val finishedLevels: FinishedLevels
    val stats: StatsRepository
    val activityProgress: ActivityProgress
    val lessonProgress: LessonProgress
    val genderHistory: GenderHistory

    /**
     * Has what follows the day in the background see at once whether a new one has started. Its timer
     * stops while the device sleeps, so it could be a minute late.
     */
    fun lookAtClock()

    /** Today's routine, followed while the app runs. */
    val routine: RoutineTracker

    /** Changes from one routine to another. */
    val routines: Routines

    /** What the picture of progress is made of. */
    val share: ShareRepository

    /** True once the deck is installed and up to date. */
    val deckReady: StateFlow<Boolean>

    /** For small writes that must finish even when the screen that started them closes. */
    val scope: CoroutineScope
    val lastActivity: LastActivityStore

    /** Where the learner stopped in each long text. */
    val readingPositions: ReadingPositions

    /** What was shared from other apps before setup was done. */
    val waitingTexts: WaitingTexts
    val told: Told
    val askedQuestions: AskedQuestions

    /** How long this version has been here, for a copy that no store updates. */
    val updateReminder: UpdateReminder
    val triageHistory: TriageHistory

    /** The words looked up lately, kept on this device for as long as the learner chose. */
    val lookUps: LookUps
    val conjugationSetup: ConjugationSetup
    val phraseSetup: PhraseSetup
    val genderSetup: GenderSetup
    val smallWordsSetup: SmallWordsSetup
    val whichTenseSetup: WhichTenseSetup

    /** Backups and exports, to files named the way the platform names them, as text: a content URI on Android. */
    val backups: BackupManager<String>

    /** Writes a file the learner chose a place for, named as for [backups]. */
    val files: DocumentFiles<String>

    /** True while a change the learner made couldn't be saved, on a full disk say. It is kept and tried again. */
    val unsaved: StateFlow<Boolean>

    /** Tries to save what is [unsaved] now. True if nothing is left to save. */
    suspend fun retryUnsaved(): Boolean

    /**
     * Replaces progress with the backup in [source]. Notes that the backup doesn't have stay, and this
     * returns how many there were. The progress here is saved in [restoreCopies] first, unless the learner
     * goes on [withoutCopy].
     *
     * @throws CopyNotSavedException when that copy couldn't be saved, and everything stays as it was.
     */
    suspend fun restore(source: String, password: CharArray?, withoutCopy: Boolean = false): Int

    /** The copies of progress made before a restore, the newest first. */
    val restoreCopies: StateFlow<List<RestoreCopy>>

    /** Goes back to the progress in [copy], as [restore] does with a backup. What is here now is saved first too. */
    suspend fun goBack(copy: RestoreCopy, withoutCopy: Boolean = false): Int

    /** Back to a fresh install. */
    suspend fun resetEverything()
}
