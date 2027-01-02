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

package app.ouilearn.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.reading.Culture
import app.ouilearn.core.reading.KnownWords
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.routine.ItemStatus
import app.ouilearn.core.today.TodayTile
import app.ouilearn.core.today.TodayTiles
import app.ouilearn.data.ActivityTotals
import app.ouilearn.data.CardPace
import app.ouilearn.data.DataServices
import app.ouilearn.data.DaysStudied
import app.ouilearn.data.FewerNew
import app.ouilearn.data.FirstWeeksOffer
import app.ouilearn.data.FormDraft
import app.ouilearn.data.LastActivity
import app.ouilearn.data.Offer
import app.ouilearn.data.ReadingPosition
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDay
import app.ouilearn.data.TodayProgress
import app.ouilearn.data.offersFirstWeeks
import app.ouilearn.ui.browse.SlippingWord
import app.ouilearn.ui.browse.slippingWords
import app.ouilearn.ui.components.Offers
import app.ouilearn.ui.lessons.LessonLibrary
import app.ouilearn.ui.lessons.LessonsUi
import app.ouilearn.ui.notes.NoteLine
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.notes.noteLines
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.reading.countKnownInTexts
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.today_taken_off
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** What the study panel says. */
data class StudyUi(
    val settings: Settings,
    val today: TodayProgress,
    val pace: CardPace? = null,
    val tomorrow: Int = 0,
    /** The study days before today with a review, up to where the first days end; null for someone past them. */
    val firstDays: Int? = null,
    /** The first cards are still being put in place. */
    val loading: Boolean = false,
)

/** What Next for you, Continue, and the page for the first days choose from. */
data class StepsUi(
    val lessons: LessonsUi,
    /** When each finished lesson was last done, by its ID. */
    val finished: Map<String, Long>,
    val texts: List<ReadingText>,
    /** The texts the learner added. One left halfway is offered to finish, and none is ever suggested. */
    val ownTexts: List<ReadingText>,
    val totals: ActivityTotals,
    val positions: Map<String, ReadingPosition>,
    /** The texts left halfway in the last two weeks, by ID, the one read last first. */
    val unfinished: List<String>,
    /** The lesson left halfway in the last two weeks, by ID. */
    val leftLesson: String?,
    /** Whether the first of [unfinished] was left on a later day than [leftLesson]. */
    val textIsLater: Boolean,
    /** What was picked under Something else today. */
    val chosen: LastActivity?,
    val offer: Offer?,
    val day: Long,
    /** How many words of each text at a beginner's level they know, by its ID. */
    val known: Map<String, KnownWords> = emptyMap(),
    /** What was being written on a page when the app closed. */
    val draft: FormDraft? = null,
    /** For the name of one that the routine asks for. */
    val topics: List<Topic> = emptyList(),
)

/** What the tiles say under their names. */
data class TilesUi(
    val level: Level,
    val untriaged: Int,
    val topics: List<Topic>,
    /** The levels each phrase trainer asks about. */
    val phraseLevels: Map<PhraseKind, Set<Level>>,
    val tenses: TileTenses,
    /** The note changed last, or null before the first. */
    val note: NoteLine? = null,
    /** The very short text for today, or null once the learner has read them all. */
    val text: ReadingText? = null,
    /** The next text about culture, while there is a tile for it. Null once they are all read. */
    val culture: ReadingText? = null,
)

/** The study days that still count as the first ones. */
private const val FIRST_DAYS = 6

/** Finished lessons, texts, and rounds of practice after which the page for the first days has done its work. */
private const val FIRST_DAYS_DONE = 10

/** How long Today offers a draft: two weeks, as it does an unfinished text. It then waits on its page. */
private const val OFFERED_MILLIS = 14 * 24 * 60 * 60 * 1000L

/** Whether the learner still sees the page for the first days: up to study day six, unless they have found their way already. */
internal fun inFirstDays(settings: Settings, studiedBefore: Int, practised: Int): Boolean =
    settings.firstDays && studiedBefore < FIRST_DAYS && practised < FIRST_DAYS_DONE

/** How many days the learner studied before today, while they still see the page for the first days. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun DataServices.firstDays(): Flow<Int?> = combine(
    settings.settings.map { it.firstDays }.distinctUntilChanged().flatMapLatest { if (it) stats.daysStudiedBefore() else flowOf(0) },
    settings.settings,
    activityProgress.totals,
    lessonProgress.finishedFlow(),
) { before, settings, totals, lessons -> before.takeIf { inFirstDays(settings, it, totals.practiceStars + lessons.size) } }
    .distinctUntilChanged()

private fun app.ouilearn.data.LessonProgress.finishedFlow(): Flow<Map<String, Long>> = combine(records, marks) { records, marks -> finished(records, marks) }

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(private val data: DataServices) : ViewModel() {
    private val settings = data.settings.settings
    private val lessons = LessonLibrary(data.content, data.deck, data.deckReady, data.lessonProgress, data.settings, viewModelScope)

    val offers = Offers(data.deckReady, data.settings, data.study, viewModelScope, data.deck.paused)

    private var looking: Job? = null
    private val _finished = MutableStateFlow<List<Level>?>(null)

    /** The levels to say now that their words are finished, or null while that is being looked up. */
    val finished: StateFlow<List<Level>?> = _finished.asStateFlow()

    /** Takes [finished], for the page that says so. Not shown after all, they are there again on the next visit. */
    fun takeFinished(): List<Level> = _finished.value.orEmpty().also { _finished.value = emptyList() }

    /** Whether to ask now about a plan for the first weeks. */
    val offersPlan: StateFlow<Boolean> = data.offersFirstWeeks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun answerPlan() {
        data.scope.launch { data.settings.update(FirstWeeksOffer::answered) }
    }

    /** What was being written on a page when the app closed, while Today still offers it. */
    val draft: StateFlow<FormDraft?> = data.forms.waiting.map(::offered).shared()

    private fun offered(drafts: List<FormDraft>): FormDraft? = drafts.firstOrNull { !it.left && nowMillis() - it.changedAt < OFFERED_MILLIS }

    /** Whether to change to [perDay] new cards a day, or keep the number for null ([FewerNew]). */
    fun answerFewerNew(perDay: Int?) {
        data.scope.launch { data.settings.update { FewerNew.choose(it, perDay) } }
    }

    /** Words studied since the last visit change which lesson fits best, and what the app has to offer. */
    fun refresh() {
        lessons.refresh()
        offers.refresh()
        viewModelScope.launch { data.countKnownInTexts() }
    }

    /** To call whenever Today comes to the front, as after a session. On an iPhone it can stay composed behind one. */
    fun lookForFinished() {
        // What an earlier visit found may not hold any more, and may have been told since.
        looking?.cancel()
        _finished.value = null
        looking = viewModelScope.launch {
            data.deckReady.first { it }
            _finished.value = data.finishedLevels.toTell()
        }
    }

    private val _notUpdated = MutableStateFlow<Int?>(null)

    /** The months without an update to tell now, or null ([app.ouilearn.data.UpdateReminder]). */
    val notUpdated: StateFlow<Int?> = _notUpdated.asStateFlow()

    /** To call whenever Today comes to the front, in a copy that no store updates. */
    fun lookForUpdateReminder() {
        lookingAtVersion?.cancel()
        _notUpdated.value = null
        lookingAtVersion = viewModelScope.launch {
            // First, since it starts the count, also while the reminder is off.
            val months = data.updateReminder.due() ?: return@launch
            val s = settings.first()
            if (!s.updateReminder) return@launch
            data.deckReady.first { it }
            // Read anew, since [study] and [steps] still hold what they had before a session.
            val today = data.stats.today().first()
            // Whoever opens the app has come to study, so the day's cards go before it.
            val waits = today.reviewedToday == 0 && (today.dueReady > 0 || today.newAvailable > 0)
            if (waits && !data.updateReminder.isLate()) return@launch
            // And so does anything else Today asks. This can wait for another visit.
            val asks = today.fewerNew != null || data.deck.paused.offer() != null || data.study.offer(s) != null || data.offersFirstWeeks().first()
            if (!asks) _notUpdated.value = months
        }
    }

    private var lookingAtVersion: Job? = null

    fun saidNotUpdated() {
        _notUpdated.value = null
        data.updateReminder.said()
    }

    /** The study day's number, and the next one's as soon as it starts. */
    private val day: Flow<Long> = settings.map { it.dayStartHour }.distinctUntilChanged().flatMapLatest { hour ->
        flow {
            while (true) {
                // Made again each time, as a trip changes the time zone.
                val day = StudyDay(hour)
                val now = nowMillis()
                emit(day.dayNumber(now))
                // In steps, as a coroutine's delay stops counting while the phone sleeps.
                delay((day.end(now) - now + 1_000).coerceIn(1_000L, 60_000L))
            }
        }
    }.distinctUntilChanged()

    private val firstDays: Flow<Int?> = data.firstDays()

    val study: StateFlow<StudyUi?> = combine(
        combine(settings, data.stats.today(), ::Pair),
        data.stats.pace(),
        data.stats.cardsTomorrow(),
        firstDays,
        data.deckReady,
    ) { (settings, today), pace, tomorrow, first, ready ->
        // An update of the cards keeps the ones there are, so only a first start has nothing to show.
        StudyUi(settings, today, pace, tomorrow, first, loading = !ready && settings.deckVersions.isEmpty())
    }.shared()

    /** The lower number of new cards a day to offer now, or null. What Today asks under Next for you comes first. */
    val fewerNew: StateFlow<Int?> = study.map { it?.today?.fewerNew }.distinctUntilChanged().flatMapLatest { fewer ->
        if (fewer == null) flowOf(null)
        else settings.map { s -> fewer.takeIf { data.deck.paused.offer() == null && data.study.offer(s) == null } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val steps: StateFlow<StepsUi?> = combine(
        combine(lessons.state, data.lessonProgress.finishedFlow(), ::Pair),
        combine(
            flow {
                data.deckReady.first { it }
                emit(data.content.reading().texts to data.content.topics())
            },
            data.texts.observe(),
            ::Pair,
        ),
        combine(data.activityProgress.totals, data.readingPositions.current, ::Pair),
        combine(data.lastActivity.lesson, data.lastActivity.chosen, data.lastActivity.knownInTexts, ::Triple),
        combine(day, offers.current, data.forms.waiting, ::Triple),
    ) { (lessons, finished), (content, own), (totals, positions), (_, chosen, known), (day, offer, drafts) ->
        lessons?.let {
            val unfinished = data.readingPositions.unfinished(totals.readingsDone)
            val left = data.lastActivity.leftLesson()
            val textDay = unfinished.firstOrNull()?.let(data.readingPositions::leftOn)
            StepsUi(
                it, finished, content.first, own, totals, positions, unfinished,
                left?.id, textIsLater = left != null && textDay != null && textDay > left.day,
                chosen?.takeIf { choice -> choice.day == day }?.activity, offer, day, known, offered(drafts), content.second,
            )
        }
    }.shared()

    val tiles: StateFlow<TilesUi?> = combine(
        settings.distinctUntilChangedBy { listOf(it.startLevel, it.decksToStudy, it.topics, it.regionsToStudy) }
            .flatMapLatest { data.study.observeUntriaged(it) },
        flow {
            data.deckReady.first { it }
            emit(PhraseKind.entries.associateWith { data.deck.trainers.phraseLevels(it) })
        },
        flow { emit(data.content.topics()) },
        combine(data.phraseSetup.choices, data.conjugationSetup.choices, ::Pair),
        combine(settings, data.lessonProgress.finishedFlow(), data.noteLines(), ::Triple),
    ) { untriaged, available, topics, (phrases, conjugation), (settings, finished, notes) ->
        TilesUi(
            level = settings.startLevel,
            untriaged = untriaged,
            topics = topics.filter { it.id in settings.topics },
            phraseLevels = PhraseKind.entries.associateWith { phrases.getValue(it).levelsFor(settings.startLevel, available.getValue(it), settings.mixesAt != null) },
            tenses = TileTenses.of(settings.startLevel, conjugation, data.content.lessons().lessons, finished, data.activityProgress.totals.value.conjugationRight),
            note = notes.firstOrNull(),
        )
    }.combine(
        combine(settings, data.activityProgress.totals) { s, totals -> Triple(s.startLevel, s.region, totals.readingsDone).takeIf { TodayTile.Culture.name in s.todayTiles } }.distinctUntilChanged(),
    ) { ui, wanted ->
        if (wanted == null) ui
        else wanted.let { (level, region, read) -> ui.copy(culture = Culture.next(data.content.reading().texts, level, read, region)) }
    }.shared()

    /** What the routine asks for today once the new week that waits is used. */
    val leftWithNewWeek: StateFlow<List<ItemStatus>?> = data.leftWithNewWeek().shared()

    /** For the routine's week, which a page wide enough for three cards shows. */
    val daysStudied: StateFlow<DaysStudied?> = data.stats.daysStudied().shared()

    /** The words that trip the learner up, as Browse and Progress list them. */
    val slipping: StateFlow<List<SlippingWord>> = data.stats.hardWords(SLIPPING).map { hard ->
        data.deckReady.first { it }
        slippingWords(hard, data.deck)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The words learned last, for the page of the first days from the second day on. */
    val words: StateFlow<List<SlippingWord>> = firstDays.flatMapLatest { before ->
        if (before == null || before == 0) return@flatMapLatest flowOf(emptyList())
        day.flatMapLatest { data.stats.learned(LocalDate.fromEpochDays(it - YEAR), LocalDate.fromEpochDays(it)) }
            .map { learned ->
                val last = learned.takeLast(WORDS).map { it.id }
                val entries = data.deck.getAll(last)
                last.mapNotNull { id -> entries[id]?.let { SlippingWord(id, Articles.inList(it) ?: it.shownTerm(), it.en.firstOrNull().orEmpty()) } }
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Expressions at the learner's level, for a large window on the first day, when there are no words to list yet. */
    val expressions: StateFlow<List<SlippingWord>?> = combine(
        settings.map { it.startLevel to it.region }.distinctUntilChanged(),
        day,
    ) { (level, region), day ->
        data.deckReady.first { it }
        data.deck.trainers.expressionsToRead(level, region, day, WORDS).map { SlippingWord(it.id, it.term, it.meanings.first()) }
    }.shared()

    /**
     * Works out the lists that a word's page and those behind [tiles] start from, for those that aren't kept already.
     * The first time takes up to a second or two, which the page would otherwise be opened with.
     */
    fun prepare(tiles: List<TodayTile>) {
        data.scope.launch {
            data.deckReady.first { it }
            data.deck.prepareWordPage()
            val trainers = data.deck.trainers
            val now = settings.first()
            for (tile in tiles) when (tile) {
                TodayTile.Gender -> trainers.allGenderWords(now)
                TodayTile.Conjugation -> trainers.verbMeanings(now)
                TodayTile.Expressions -> trainers.phraseItems(PhraseKind.Expressions, now.region)
                TodayTile.Constructions -> trainers.phraseItems(PhraseKind.Constructions, now.region)
                TodayTile.LinkingWords -> trainers.phraseItems(PhraseKind.LinkingWords, now.region)
                TodayTile.SituationDrill -> trainers.situationEntries()
                TodayTile.ShortText -> data.deck.finder.wordMarker()
                TodayTile.Mistakes, TodayTile.EasierWords, TodayTile.Topics, TodayTile.Notes, TodayTile.Listening, TodayTile.Culture, TodayTile.SmallWords, TodayTile.WhichTense -> Unit
            }
        }
    }

    /** Keeps [step] as the next step until the study day ends. */
    fun choose(step: LastActivity) {
        viewModelScope.launch { data.lastActivity.choose(step, day.first()) }
    }

    /** Saves [tiles] as the learner's own, in that order. */
    fun saveTiles(tiles: List<TodayTile>) = keepTiles { TodayTiles.saved(tiles, it) }

    /**
     * Takes [tile] off the learner's tiles, which are the ones [shown] until they change one, with a line that can put
     * all of them back as they were. This and [addTile] start from the change before, which may still wait to be
     * saved and so to be shown.
     */
    fun takeOff(shown: List<TodayTile>, tile: TodayTile, notes: OpenNotes?) {
        viewModelScope.launch {
            var before = emptyList<String>()
            var after = emptyList<String>()
            data.settings.update {
                before = it.todayTiles
                after = TodayTiles.saved(TodayTiles.own(before).ifEmpty { shown } - tile, before)
                it.copy(todayTiles = after)
            }
            if (after != before) notes?.sayTiles(data, Res.string.today_taken_off, before, after, tile.title)
        }
    }

    fun addTile(shown: List<TodayTile>, tile: TodayTile) = keepTiles { TodayTiles.saved(TodayTiles.own(it).ifEmpty { shown } - tile + tile, it) }

    private fun keepTiles(change: (List<String>) -> List<String>) {
        viewModelScope.launch { data.settings.update { it.copy(todayTiles = change(it.todayTiles)) } }
    }

    private fun <T> Flow<T>.shared(): StateFlow<T?> = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    internal companion object {
        /** The most words a wide window lists. A phone has room for the first three. */
        const val SLIPPING = 4

        /** The most words the page for the first days lists. */
        const val WORDS = 12
        const val YEAR = 365
    }
}
