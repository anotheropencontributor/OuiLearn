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

import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.practice.LevelMix
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.together
import app.ouilearn.data.db.Direction
import kotlin.math.abs

enum class StudyDirections(val directions: List<Direction>) {
    Both(listOf(Direction.Recognition, Direction.Production)),
    FrenchToEnglish(listOf(Direction.Recognition)),
    EnglishToFrench(listOf(Direction.Production)),
}

enum class AnswerMode { Flip, Type }

enum class Autoplay { Never, WhenShown, AfterReveal }

enum class VoiceAccent { FollowRegion, France, Quebec }

enum class ThemeMode { System, Light, Dark }

/**
 * How new cards are picked within the learner's levels. Stored by name, so never rename one.
 * [ByLevel] is the recommended order, chosen by hand ([app.ouilearn.core.deck.Entry.place]), and
 * [ByFrequency] takes the most frequent words first. Both put an expression or idiom after every few
 * words ([Settings.phraseEvery]). [Random] shuffles the cards of each level.
 */
enum class NewCardOrder { ByLevel, ByFrequency, Random }

enum class CardFont { Serif, Sans }

/** Which side of a wide screen the tabs go down, whatever the language's reading direction. */
enum class RailSide { Left, Right }

enum class AnimationSpeed(val factor: Float) { Quick(0.6f), Normal(1f), Relaxed(1.5f) }

/** The app's colours when wallpaper colours are off or not available. Stored by name, so never rename one. */
enum class Palette { Classic, Lavender, Maple, Riviera, Pistachio, Raspberry, CafeAuLait, Sunflower, Tricolore }

data class Settings(
    val onboarded: Boolean = false,
    val tutorialSeen: Boolean = false,
    val region: Region = Region.France,
    val showOtherRegion: Boolean = true,
    val studyOtherRegion: Boolean = true,
    val directions: StudyDirections = StudyDirections.Both,
    val staggerDirections: Boolean = true,
    val answerMode: AnswerMode = AnswerMode.Flip,
    val strictAccents: Boolean = false,
    /** Browse finds a word only with the accents typed: « pâte » doesn't find « pâté », nor « ete » « été ». */
    val strictAccentsSearch: Boolean = false,
    val newPerDay: Int = 15,
    val maxReviewsPerDay: Int = 200,
    val dailyGoal: Int = 25,
    val desiredRetention: Float = 0.9f,
    val levels: Set<Level> = Level.entries.toSet(),
    val startLevel: Level = Level.A1,
    val types: Set<EntryType> = EntryType.studied,
    val newCardOrder: NewCardOrder = NewCardOrder.ByLevel,
    /** Except with [NewCardOrder.Random], one new card in this many is an expression or idiom. */
    val phraseEvery: Int = PHRASE_EVERY,
    /**
     * Share a level's expressions and idioms out over its new cards, instead of one in [phraseEvery]. Null until the
     * learner chooses: those who had chosen their own [phraseEvery] before there was this keep it ([sharesPhrases]).
     */
    val sharePhrases: Boolean? = null,
    val reviewMastered: Boolean = true,
    /** Let a few unsorted easier words take some of each day's new-card slots. */
    val mixEasierWords: Boolean = true,
    val easierPerDay: Int = EASIER_AT_FIRST,
    /**
     * Whether easier words also take no more than about a third of the day's new cards, however few those are
     * ([mostEasier]). On for new learners, and false once a learner has set [easierPerDay] themselves. Null for
     * anyone who studied before it existed: their days stay as they were until they change [newPerDay].
     */
    val easierFollowsPace: Boolean? = true,
    /** Count the time between reviews in study days, as Anki does, rather than by the clock. */
    val studyDayIntervals: Boolean = true,
    /** No new cards on a day when more reviews are due than the daily review limit leaves room for. */
    val pauseNewWhenBehind: Boolean = true,
    /**
     * With [pauseNewWhenBehind], no new cards after a break either, until the reviews waiting are down to
     * the daily goal ([AfterBreak]). On for new learners. Null for anyone who studied before it existed:
     * new cards go on as before until they answer the question Today asks at their first break.
     */
    val newWaitAfterBreak: Boolean? = true,
    /**
     * When the last answer before a break was given, noted by the app from the learner's return until the
     * break is over ([BreakTracker]).
     */
    val afterBreak: Long? = null,
    /** The break after which the learner asked for new words again, as [afterBreak] had it. It holds for that one only. */
    val newWordsBack: Long? = null,
    /** When the learner last let new words wait during a break, by a "not yet" or by choosing the wait. */
    val newWordsLater: Long? = null,
    /** The break after which the learner has said whether to spread the reviews that waited ([Spread]), as [afterBreak] has it. */
    val spreadAfter: Long? = null,
    /** The reviews of a day while they are spread after the break of [spreadAfter], or null when the learner said no. */
    val spreadPerDay: Int? = null,
    /** Practising a topic grades its cards as usual. Turned off, topic practice is a free run that changes no progress. */
    val topicPracticeCounts: Boolean = true,
    /**
     * Le or la also teaches and asks the exceptions met at C1 and C2 (le trampoline, la brebis). Unset, it
     * follows [startLevel]: on from C1. Read it through [genderAdvancedExceptionsOn].
     */
    val genderAdvancedExceptions: Boolean? = null,
    /** At B1 and B2, the trainers ask a question from the level below or above now and then. Read it through [mixesAt]. */
    val mixLevels: Boolean = true,
    /** Stars, points and a celebration in lessons. On by default; can be turned off in Settings or on Lessons. */
    val lessonRewards: Boolean = true,
    /** The English under each line of a lesson. Off, a tap on a line shows it. */
    val lessonTranslations: Boolean = true,
    /** From B1, gap exercises in lessons are typed instead of picked from three. */
    val lessonTypedGaps: Boolean = false,
    /** Sentences from a lesson done with two stars join the review queue as cards with a gap to fill. */
    val lessonCards: Boolean = true,
    /** Nouns on cards are shown and spoken with their article. */
    val showArticles: Boolean = true,
    /**
     * A typed noun needs un, une, le, la or the article on its card. On for new learners; off for anyone who studied before it
     * existed, so typing doesn't change under them (see SettingsRepository.read).
     */
    val genderWhenTyping: Boolean = true,
    /** A third kind of card for words and expressions: hear the French, then say what it means. */
    val listeningCards: Boolean = false,
    /** Reaching the end of a text in Reading marks it as read. It can always be marked by hand. */
    val autoMarkReadings: Boolean = true,
    /** A flag on cards, words, lessons, texts and other pages that opens a pre-filled report on GitHub. */
    val reportButtons: Boolean = true,
    /** On a tablet or a phone on its side: the tabs down the side, Today in two columns, and other screens kept to a readable width. */
    val wideLayout: Boolean = true,
    /** With [wideLayout], the side the tabs go down: left by default, right for someone who holds a tablet in their right hand. */
    val railSide: RailSide = RailSide.Left,
    /** On a device that folds, a page that has two parts splits at the hinge while the device stands half open. */
    val followFold: Boolean = true,
    /** On a phone, the floating tabs slide away while scrolling down a page and come back on scrolling up. */
    val hideTabsOnScroll: Boolean = true,
    /** On a phone, the floating tabs are icons alone, without their names. */
    val smallTabs: Boolean = false,
    /** With a keyboard attached, buttons show the keys that work for them. The keys work either way. */
    val keyHints: Boolean = true,
    /** The names of the tabs down the side of a wide screen grow and shrink with [uiTextScale]; off, they keep the device's text size. */
    val tabsFollowTextSize: Boolean = true,
    /**
     * The tiles on Today, by [TodayTile][app.ouilearn.core.today.TodayTile] name in the order they stand.
     * Empty until the learner changes one, and then the level decides.
     */
    val todayTiles: List<String> = emptyList(),
    /**
     * Whether Today may start with the page for the first days. False for someone who set the app up
     * before that page existed, whatever they have done since.
     */
    val firstDays: Boolean = true,
    /**
     * Whether the page about what moved in 2.0.0 has been shown. False only for someone who used the
     * app, or made the backup it was restored from, before 2.0.0.
     */
    val movedSeen: Boolean = true,
    /** The learner, whose tiles on Today are their own, has been offered one for My notes. It is offered once. */
    val notesTileOffered: Boolean = false,
    /** The section of Learn opened last, by its name, or null before the first. Learn opens on it again; Settings has no row for it. */
    val learnSection: String? = null,
    /** On a wide screen, the overview beside a study card is folded down to the day's goal. Set by the arrow on it; Settings has no row for it. */
    val studyOverviewFolded: Boolean = false,
    /** The Culture bar on Reading was left open. Set by the bar itself; Settings has no row for it. */
    val cultureOpen: Boolean = false,
    /** A dashed underline under words at or above the learner's level, in lessons, reading and situations. */
    val markHardWords: Boolean = true,
    /** Focused topics whose words come before any other new card until they have all been started. Always among [topics]. */
    val firstTopics: Set<String> = emptySet(),
    /** The offers already answered, such as the next level, the plan for the first weeks, fewer new cards, or rating the app, so each is made once. */
    val declinedOffers: Set<String> = emptySet(),
    /** The levels whose words the learner has finished, which they stay when an update adds words to them ([FinishedLevels]). */
    val finishedLevels: Set<Level> = emptySet(),
    val autoplay: Autoplay = Autoplay.WhenShown,
    val voiceAccent: VoiceAccent = VoiceAccent.FollowRegion,
    /** On Linux, reads with this computer's voice instead of the one the app brings. It stays with the device. */
    val computerVoice: Boolean = false,
    val speechRate: Float = 1.0f,
    /** The learner's own speed for texts read aloud. Unset until they choose one. Read it through [textSpeed]. */
    val textRate: Float? = null,
    /**
     * Texts are read more slowly at A1 and A2 until the learner chooses a speed for them. On for new learners;
     * off for anyone who studied before it existed, so their texts go on at [speechRate].
     */
    val slowerAtFirst: Boolean = true,
    val showExamples: Boolean = true,
    val showRegister: Boolean = true,
    /** Vulgar and sexual meanings of ordinary words, on their cards and in searches. */
    val showExplicit: Boolean = false,
    val showIntervals: Boolean = true,
    val cardTextScale: Float = 1.0f,
    val dayStartHour: Int = 4,
    val theme: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = false,
    /** Used when [dynamicColor] is off, or on Android 11 and older, which have no wallpaper colours. */
    val palette: Palette = Palette.Classic,
    val pureBlack: Boolean = false,
    val highContrast: Boolean = false,
    val uiTextScale: Float = 1.0f,
    val cardFont: CardFont = CardFont.Serif,
    val animations: Boolean = true,
    val animationSpeed: AnimationSpeed = AnimationSpeed.Normal,
    /** Confetti for the daily goal, a new best streak, a finished routine, and a lesson finished with stars. */
    val celebrations: Boolean = true,
    val haptics: Boolean = true,
    val soundEffects: Boolean = true,
    /** How loud the sound effects are, from 0.1 to 1. */
    val soundVolume: Float = 0.7f,
    /** Swiping sideways changes tabs, leaves a screen, or moves on to the next question. */
    val swipeGestures: Boolean = true,
    val keepScreenOn: Boolean = false,
    val remindersEnabled: Boolean = false,
    /** Today says once a month how long the app hasn't been updated, in a copy that no store updates ([UpdateReminder]). */
    val updateReminder: Boolean = true,
    /** Daily backup into [autoBackupFolder], a folder the learner picked (a document tree URI). */
    val autoBackup: Boolean = false,
    val autoBackupFolder: String = "",
    val lastAutoBackup: Long = 0L,
    /** What sets this device's automatic backups apart from another's in the same folder: a part of their names. Made with the first one. */
    val autoBackupTag: String = "",
    /** How long the words looked up stay in their list on this device (see [LookUps]). */
    val lookUpsKept: LookUpsKept = LookUpsKept.Week,
    /** Backups without a password are gzipped, which versions before 1.1.0 can't restore. */
    val compressBackups: Boolean = true,
    val reminderMinutes: Int = 19 * 60,
    val reminderTimes: List<Int> = listOf(reminderMinutes),
    /** Daily items, days of the week and long-term goals shown at the top of Progress. */
    val routine: Routine = Routine(),
    /** Routines kept besides the one in use, the last one used first: names, steps, and days only. */
    val savedRoutines: List<Routine> = emptyList(),
    /** Routines in use at the same time as [routine], each with its number ([Routine.beside]): names, steps, and days only. */
    val besideRoutines: List<Routine> = emptyList(),
    val decks: Set<String> = setOf("core", "frequency"),
    val topics: Set<String> = emptySet(),
    /** How the last round of each trainer went, for its first page. Set by the app; Settings has no row for it. */
    val trainerResults: Map<Trainer, TrainerResult> = emptyMap(),
    val deckVersions: Map<String, Int> = emptyMap(),
) {
    val decksToStudy: List<String>
        get() = (decks + DeckRepository.CUSTOM_DECK + DeckRepository.TOPICS_DECK).toList()

    /** The routines in use, the learner's first one first. */
    val routinesInUse: List<Routine>
        get() = listOf(routine) + besideRoutines

    /** What all of [routinesInUse] ask for, each step once. */
    val allRoutines: Routine
        get() = together(routinesInUse)

    /** The directions studied: the ones chosen in [directions], and [Direction.Listening] when it is on. */
    val studyDirections: List<Direction>
        get() = if (listeningCards) directions.directions + Direction.Listening else directions.directions

    /** Whether a level's expressions and idioms are shared out over its new cards ([sharePhrases]). */
    val sharesPhrases: Boolean
        get() = sharePhrases ?: (phraseEvery == PHRASE_EVERY)

    /** The learner's own [phraseEvery]. It is their choice even when it is the usual one, which would otherwise turn [sharesPhrases] on. */
    fun withPhraseEvery(every: Int): Settings = copy(phraseEvery = every, sharePhrases = false)

    /** Whether Le or la includes the C1 and C2 exceptions: as set, or from C1 when never set. */
    val genderAdvancedExceptionsOn: Boolean
        get() = genderAdvancedExceptions ?: (startLevel >= Level.C1)

    /** The learner's level while the trainers mix easier and harder questions into it, or null while they don't. */
    val mixesAt: Level?
        get() = startLevel.takeIf { mixLevels && LevelMix.appliesTo(it) }

    /** Whether the learner has finished the level they are at, which brings more questions from beside it. */
    val levelDone: Boolean
        get() = startLevel in finishedLevels

    /** How fast a whole text is read, which is harder to follow than a word: as chosen, or by the level at first. */
    val textSpeed: Float
        get() = textRate ?: if (slowerAtFirst) minOf(speechRate, TextSpeeds.at(startLevel) ?: speechRate) else speechRate

    /** How many of the [places] for new cards on the study day numbered [day] easier words can take. */
    fun mostEasier(places: Int, day: Long): Int = minOf(
        easierPerDay,
        // A third over any three days, so that it holds for two cards a day too. Otherwise a third is left at
        // least, or someone with three new cards a day would never see a word of their own level. A single card
        // is always of their level.
        if (easierFollowsPace == true && places > 1) (places + day.mod(3)) / 3 else places - (places + 2) / 3,
    )

    /** [easierPerDay] as Settings shows it: with [easierFollowsPace], no more than a day has room for. */
    val easierShown: Int
        get() = if (easierFollowsPace == true) minOf(easierPerDay, maxOf(1, (newPerDay + 1) / 3)) else easierPerDay

    /**
     * Another number of new cards a day. Easier words follow it from then on, unless the learner has set how
     * many. Someone from before [easierFollowsPace] did when they have another number than the app started with.
     */
    fun withNewPerDay(count: Int): Settings =
        if (count == newPerDay) this else copy(newPerDay = count, easierFollowsPace = easierFollowsPace ?: (easierPerDay == EASIER_AT_FIRST))

    /** The learner's own number of easier words a day, which another pace leaves as it is. */
    fun withEasierPerDay(count: Int): Settings = if (count == easierShown) this else copy(easierPerDay = count, easierFollowsPace = false)

    /**
     * Another level, in the levels studied as well: with it left out there, as after choosing only a few in
     * Settings, no new word of it would come.
     */
    fun withStartLevel(level: Level): Settings = copy(startLevel = level, levels = levels + level)

    val regionsToStudy: List<Region>
        get() = if (studyOtherRegion) Region.entries else listOf(Region.All, region)

    /**
     * True when a word of [entryRegion] (a [Region] name) is left out of new cards and reviews because the
     * learner doesn't study the other region, unless they added it on purpose ([priority] above 0).
     */
    fun excludes(entryRegion: String, priority: Int = 0): Boolean =
        priority <= 0 && regionsToStudy.none { it.name == entryRegion }

    /**
     * These settings with every one that only changes how the app looks, sounds, and is held at its
     * default. Nothing about cards or progress goes by those, so whatever counts them follows this
     * ([SettingsRepository.counted]) and isn't worked out again for another colour. A setting left out
     * here costs time; one that a count goes by must never be here.
     */
    fun counted(): Settings = copy(
        reportButtons = DEFAULTS.reportButtons,
        wideLayout = DEFAULTS.wideLayout,
        railSide = DEFAULTS.railSide,
        followFold = DEFAULTS.followFold,
        hideTabsOnScroll = DEFAULTS.hideTabsOnScroll,
        smallTabs = DEFAULTS.smallTabs,
        keyHints = DEFAULTS.keyHints,
        tabsFollowTextSize = DEFAULTS.tabsFollowTextSize,
        learnSection = DEFAULTS.learnSection,
        studyOverviewFolded = DEFAULTS.studyOverviewFolded,
        cultureOpen = DEFAULTS.cultureOpen,
        autoplay = DEFAULTS.autoplay,
        voiceAccent = DEFAULTS.voiceAccent,
        computerVoice = DEFAULTS.computerVoice,
        speechRate = DEFAULTS.speechRate,
        textRate = DEFAULTS.textRate,
        slowerAtFirst = DEFAULTS.slowerAtFirst,
        cardTextScale = DEFAULTS.cardTextScale,
        theme = DEFAULTS.theme,
        dynamicColor = DEFAULTS.dynamicColor,
        palette = DEFAULTS.palette,
        pureBlack = DEFAULTS.pureBlack,
        highContrast = DEFAULTS.highContrast,
        uiTextScale = DEFAULTS.uiTextScale,
        cardFont = DEFAULTS.cardFont,
        animations = DEFAULTS.animations,
        animationSpeed = DEFAULTS.animationSpeed,
        celebrations = DEFAULTS.celebrations,
        haptics = DEFAULTS.haptics,
        soundEffects = DEFAULTS.soundEffects,
        soundVolume = DEFAULTS.soundVolume,
        swipeGestures = DEFAULTS.swipeGestures,
        keepScreenOn = DEFAULTS.keepScreenOn,
        updateReminder = DEFAULTS.updateReminder,
    )

    /** Sets one or more daily reminder times (minutes from midnight), keeping [reminderMinutes] in sync. */
    fun withReminderTimes(times: List<Int>): Settings {
        val clean = times.map { it.coerceIn(0, 24 * 60 - 1) }.distinct().sorted().take(5)
            .ifEmpty { listOf(reminderMinutes.coerceIn(0, 24 * 60 - 1)) }
        return copy(reminderTimes = clean, reminderMinutes = clean.first())
    }

    /**
     * Turns automatic backups on, into [folder]. Another folder gets a new tag. So does the same one when
     * the app had [lost] the right to write there: Android copies the settings to a new phone but not that
     * right, and the old phone may go on saving into the folder under the tag they share.
     */
    fun withAutoBackupIn(folder: String, lost: Boolean = false): Settings =
        copy(autoBackup = true, autoBackupFolder = folder, autoBackupTag = if (folder == autoBackupFolder && !lost) autoBackupTag else "")

    /**
     * The same settings with focused topics, chosen decks, and what the routine names under their
     * current IDs, for those renamed in `deck/ids.json`. A renamed deck is installed again under its new ID.
     */
    fun withCurrentIds(changes: IdChanges): Settings = copy(
        decks = decks.mapTo(LinkedHashSet()) { changes.decks.current(it) },
        topics = topics.mapTo(LinkedHashSet()) { changes.topics.current(it) },
        firstTopics = firstTopics.mapTo(LinkedHashSet()) { changes.topics.current(it) },
        deckVersions = deckVersions.filterKeys { !changes.decks.isOld(it) },
        routine = routine.withCurrentIds(changes),
        savedRoutines = savedRoutines.map { it.withCurrentIds(changes) },
        besideRoutines = besideRoutines.map { it.withCurrentIds(changes) },
    )

    /**
     * The same settings with every number in a range the app can work with. A damaged or hand-edited
     * backup could otherwise hold a day that starts at 30 o'clock, or text scaled ten times.
     */
    fun sanitized(): Settings {
        val d = Settings()
        fun Float.clamp(min: Float, max: Float, fallback: Float) = if (isNaN()) fallback else coerceIn(min, max)
        val fallbackMinutes = reminderMinutes.coerceIn(0, 24 * 60 - 1)
        val cleanTimes = reminderTimes.map { it.coerceIn(0, 24 * 60 - 1) }.distinct().sorted().take(5)
            .ifEmpty { listOf(fallbackMinutes) }
        val used = besideRoutines.map { it.sanitized() }
        // A course is in use once. Undo can bring back a week of one that has another in use since.
        val besides = used.filter { it.beside != null && (it.course == null || it.course != routine.course) }.distinctBy { it.beside }
            .let { all -> all.filterIndexed { i, one -> one.course == null || all.take(i).none { it.course == one.course } } }.take(Routine.MAX_IN_USE - 1)
        return copy(
            newPerDay = newPerDay.coerceIn(0, 1_000),
            maxReviewsPerDay = maxReviewsPerDay.coerceIn(0, 10_000),
            dailyGoal = dailyGoal.coerceIn(1, 10_000),
            spreadPerDay = spreadPerDay?.coerceIn(1, 10_000),
            routine = routine.sanitized(),
            besideRoutines = besides,
            // One too many to be in use is still saved, before the others, and so is a second one with the same number.
            savedRoutines = (used.filter { one -> besides.none { it === one } } + savedRoutines).map { it.sanitized().plan() }
                .filter { it.items.isNotEmpty() }.take(Routine.MAX_SAVED - besides.size),
            desiredRetention = desiredRetention.clamp(0.7f, 0.99f, d.desiredRetention),
            easierPerDay = easierPerDay.coerceIn(0, 100),
            phraseEvery = phraseEvery.coerceIn(2, 10),
            speechRate = speechRate.clamp(0.5f, 1.5f, d.speechRate),
            textRate = textRate?.takeUnless { it.isNaN() }?.coerceIn(0.5f, 1.5f),
            soundVolume = soundVolume.clamp(0.1f, 1f, d.soundVolume),
            cardTextScale = cardTextScale.clamp(0.8f, 1.5f, d.cardTextScale),
            uiTextScale = uiTextScale.clamp(0.85f, 1.75f, d.uiTextScale),
            dayStartHour = dayStartHour.coerceIn(0, 23),
            reminderMinutes = cleanTimes.first(),
            reminderTimes = cleanTimes,
            // A topic can only come first while it is focused.
            firstTopics = firstTopics.intersect(topics),
            todayTiles = todayTiles.map { it.trim() }.filter { it.isNotEmpty() && ',' !in it }.distinct().take(MOST_TILES),
        )
    }

    private companion object {
        /** More than there are tiles, with room for those of a newer version. */
        const val MOST_TILES = 40

        /** The number of easier words a day before the learner sets one. */
        const val EASIER_AT_FIRST = 5

        val DEFAULTS = Settings()
    }
}

/** The speeds the slider for texts stops at, and where it starts. */
object TextSpeeds {
    val ALL = listOf(0.6f, 0.8f, 1f, 1.2f, 1.4f)

    /** The speed texts start at for a beginner at [level], or null from B1, where they are as fast as everything else. */
    fun at(level: Level): Float? = when (level) {
        Level.A1 -> 0.6f
        Level.A2 -> 0.8f
        else -> null
    }

    /** The stop nearest to [speed]. */
    fun nearest(speed: Float): Float = ALL.minBy { abs(it - speed) }
}

/** The usual [Settings.phraseEvery]. Another one was chosen by the learner. */
internal const val PHRASE_EVERY = 5
