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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Interests
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingLibrary
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.LessonProgress
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StatsRepository
import app.ouilearn.data.StudyDay
import app.ouilearn.data.StudyMode
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.TodayProgress
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.EmphasizedDecelerateEasing
import app.ouilearn.ui.components.LocalSidebar
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.OfferRow
import app.ouilearn.ui.components.Offers
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.rememberEntrance
import app.ouilearn.ui.components.tabletScreen
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.lessons.LessonLibrary
import app.ouilearn.ui.lessons.LessonsUi
import app.ouilearn.ui.phrases.title
import app.ouilearn.ui.phrases.todayBody
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.reading.label
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_add_card
import app.ouilearn.ui.res.conj_title
import app.ouilearn.ui.res.conj_today_body
import app.ouilearn.ui.res.gender_mode_endings
import app.ouilearn.ui.res.gender_mode_infinite
import app.ouilearn.ui.res.gender_mode_round
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.gender_today_body
import app.ouilearn.ui.res.lessons_known_words
import app.ouilearn.ui.res.mistakes_title
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.routine_done_today
import app.ouilearn.ui.res.routine_title
import app.ouilearn.ui.res.routine_today_progress
import app.ouilearn.ui.res.sayit_tab_lessons
import app.ouilearn.ui.res.sayit_tab_situations
import app.ouilearn.ui.res.streak_best
import app.ouilearn.ui.res.streak_days
import app.ouilearn.ui.res.streak_none
import app.ouilearn.ui.res.today_all_caught_up
import app.ouilearn.ui.res.today_all_done_short
import app.ouilearn.ui.res.today_new_none_left
import app.ouilearn.ui.res.today_continue_where_left_off
import app.ouilearn.ui.res.today_done_more
import app.ouilearn.ui.res.today_due
import app.ouilearn.ui.res.today_goal_left
import app.ouilearn.ui.res.today_goal_met
import app.ouilearn.ui.res.today_goal_progress
import app.ouilearn.ui.res.today_keep_going
import app.ouilearn.ui.res.today_lessons_all
import app.ouilearn.ui.res.today_more_new
import app.ouilearn.ui.res.today_more_reviews
import app.ouilearn.ui.res.today_new
import app.ouilearn.ui.res.today_new_only
import app.ouilearn.ui.res.today_new_paused
import app.ouilearn.ui.res.today_reading_meta
import app.ouilearn.ui.res.today_reading_meta_retold
import app.ouilearn.ui.res.today_reading_meta_written
import app.ouilearn.ui.res.today_reading_title
import app.ouilearn.ui.res.today_review_only
import app.ouilearn.ui.res.today_section_explore
import app.ouilearn.ui.res.today_section_learn
import app.ouilearn.ui.res.today_steps_waiting
import app.ouilearn.ui.res.today_study
import app.ouilearn.ui.res.today_study_new
import app.ouilearn.ui.res.today_study_reviews
import app.ouilearn.ui.res.today_study_split
import app.ouilearn.ui.res.today_tile_more
import app.ouilearn.ui.res.today_topics_focus
import app.ouilearn.ui.res.today_topics_none
import app.ouilearn.ui.res.today_triage_body
import app.ouilearn.ui.res.today_triage_count
import app.ouilearn.ui.res.today_triage_title
import app.ouilearn.ui.res.topics_title
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.animMs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

data class TodayUi(
    val settings: Settings,
    val today: TodayProgress,
    val untriaged: Int,
    val topics: List<Topic>,
    val lessons: LessonsUi?,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(
    private val activityProgress: ActivityProgress,
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val lessonProgress: LessonProgress,
    private val settingsRepo: SettingsRepository,
    private val stats: StatsRepository,
    private val study: StudyRepository,
) : ViewModel() {
    fun tutorialDone() = viewModelScope.launch { settingsRepo.update { it.copy(tutorialSeen = true) } }

    private val lessons = LessonLibrary(content, deck, deckReady, lessonProgress, settingsRepo, viewModelScope)

    val offers = Offers(deckReady, settingsRepo, study, viewModelScope)

    /** Words studied since the last visit change which lesson fits best, and what the app has to offer. */
    fun refresh() {
        lessons.refresh()
        offers.refresh()
    }

    /** A short text ([ReadingLibrary.daily]), a different one each study day. */
    val reading: StateFlow<ReadingText?> = combine(
        settingsRepo.settings.map { it.startLevel to it.dayStartHour }.distinctUntilChanged(),
        activityProgress.totals.map { it.readingsDone }.distinctUntilChanged(),
    ) { level, read -> level to read }
        .flatMapLatest { (levelAndHour, read) ->
            val (startLevel, dayStartHour) = levelAndHour
            flow {
                deckReady.first { it }
                val texts = ReadingLibrary.daily(content.reading().texts, startLevel, read)
                if (texts.isEmpty()) return@flow emit(null)
                val day = StudyDay(dayStartHour)
                while (true) {
                    val now = nowMillis()
                    emit(texts[day.dayNumber(now).mod(texts.size.toLong()).toInt()])
                    // In steps, as a coroutine's delay stops counting while the phone sleeps.
                    delay((day.end(now) - now + 1_000).coerceIn(1_000L, 60_000L))
                }
            }.distinctUntilChanged()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Situations and Common mistakes by ID, to name the one to pick up again. */
    val situations: StateFlow<Map<String, app.ouilearn.core.deck.Situation>> = flow {
        emit(content.situations().associateBy { it.id })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val mistakes: StateFlow<Map<String, app.ouilearn.core.mistakes.Mistake>> = flow {
        emit(content.mistakes().mistakes.associateBy { it.id })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val readingTitles: StateFlow<Map<String, String>> = flow {
        deckReady.first { it }
        emit(content.reading().texts.associate { it.id to it.title })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val state: StateFlow<TodayUi?> =
        combine(
            settingsRepo.settings,
            stats.today(),
            settingsRepo.settings
                .distinctUntilChangedBy { listOf(it.startLevel, it.decksToStudy, it.topics, it.regionsToStudy) }
                .flatMapLatest { study.observeUntriaged(it) },
            flow { emit(content.topics()) },
            lessons.state,
        ) { s, t, u, topics, l -> TodayUi(s, t, u, topics, l) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    onStudy: () -> Unit,
    onStudyReviews: () -> Unit = onStudy,
    onStudyNew: () -> Unit = onStudy,
    /** Opens a session that starts with the next batch past the day's limits. */
    onStudyMore: (StudyMode) -> Unit = { onStudy() },
    onStudyTopic: (String) -> Unit = {},
    onTriage: () -> Unit,
    /** Opens the easier words of a level the learner seems to know, all ticked. */
    onKnownWords: (level: String) -> Unit = {},
    onTopics: () -> Unit,
    onGender: () -> Unit,
    onGenderDrill: (infinite: Boolean, endingsMode: Boolean) -> Unit = { _, _ -> onGender() },
    onConjugation: () -> Unit = {},
    onPhrases: (PhraseKind) -> Unit = {},
    onLesson: (String) -> Unit,
    onLessons: () -> Unit,
    onReading: (String) -> Unit = {},
    onAddCard: () -> Unit = {},
    onRoutine: () -> Unit = {},
    onSituation: (String) -> Unit = {},
    onSituations: () -> Unit = onLessons,
    onMistake: (String?) -> Unit = {},
) {
    val container = app.ouilearn.ui.components.appContainer()
    val vm = appViewModel { TodayViewModel(it.activityProgress, it.content, it.deck, it.deckReady, it.lessonProgress, it.settings, it.stats, it.study) }
    val data by vm.state.collectAsStateWithLifecycle()
    val reading by vm.reading.collectAsStateWithLifecycle()
    val offer by vm.offers.current.collectAsStateWithLifecycle()
    val readingTitles by vm.readingTitles.collectAsStateWithLifecycle()
    val situations by vm.situations.collectAsStateWithLifecycle()
    val mistakes by vm.mistakes.collectAsStateWithLifecycle()
    val lastActivity by container.lastActivity.current.collectAsStateWithLifecycle()
    val routine by container.routine.today.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }

    PageScaffold(
        topBar = {
            val title = stringResource(Res.string.nav_today)
            ScreenBar(
                title,
                actions = {
                    val add = stringResource(Res.string.action_add_card)
                    BarButton(add, "plus", onClick = onAddCard) {
                        Tip(add) {
                            IconButton(onClick = onAddCard) {
                                Icon(Icons.Outlined.Add, contentDescription = add)
                            }
                        }
                    }
                },
            ) { actions -> TopAppBar(title = { BarTitle(title) }, actions = actions) }
        },
    ) { padding ->
        val (settings, today, untriaged, topics, lessons) = data ?: return@PageScaffold
        val french = frenchUi()
        val resume = lastActivity?.let { last ->
            when (last.kind) {
                app.ouilearn.data.ActivityKind.Gender -> when (last.targetId) {
                    "endings" -> "${stringResource(Res.string.gender_title)} · ${stringResource(Res.string.gender_mode_endings)}" to { onGenderDrill(false, true) }
                    "infinite" -> "${stringResource(Res.string.gender_title)} · ${stringResource(Res.string.gender_mode_infinite)}" to { onGenderDrill(true, false) }
                    "round" -> "${stringResource(Res.string.gender_title)} · ${stringResource(Res.string.gender_mode_round)}" to { onGenderDrill(false, false) }
                    else -> stringResource(Res.string.gender_title) to onGender
                }
                app.ouilearn.data.ActivityKind.Topic -> {
                    val t = topics.firstOrNull { it.id == last.targetId }
                    val name = t?.let { "${stringResource(Res.string.topics_title)} · ${fr(it.title(french))}" }
                        ?: stringResource(Res.string.topics_title)
                    name to { if (t != null) onStudyTopic(t.id) else onTopics() }
                }
                app.ouilearn.data.ActivityKind.Conjugation -> stringResource(Res.string.conj_title) to onConjugation
                app.ouilearn.data.ActivityKind.Phrases -> {
                    val kind = PhraseKind.entries.firstOrNull { it.name == last.targetId } ?: PhraseKind.Expressions
                    stringResource(kind.title) to { onPhrases(kind) }
                }
                app.ouilearn.data.ActivityKind.Lesson -> {
                    val l = lessons?.lessons?.firstOrNull { it.id == last.targetId }
                    val name = l?.let { fr(it.title(french)) } ?: stringResource(Res.string.sayit_tab_lessons)
                    name to { if (l != null) onLesson(l.id) else onLessons() }
                }
                app.ouilearn.data.ActivityKind.Reading -> {
                    val id = last.targetId
                    val title = id?.let { readingTitles[it] } ?: reading?.takeIf { it.id == id }?.title
                    val name = title?.let { fr(it) } ?: stringResource(Res.string.today_reading_title)
                    val target = id ?: reading?.id
                    val action: () -> Unit = { if (target != null) onReading(target) }
                    name to action
                }
                app.ouilearn.data.ActivityKind.Situation -> {
                    val situation = last.targetId?.let { situations[it] }
                    val name = situation?.let { "${stringResource(Res.string.sayit_tab_situations)} · ${fr(it.title(french))}" }
                        ?: stringResource(Res.string.sayit_tab_situations)
                    val action: () -> Unit = { if (situation != null) onSituation(situation.id) else onSituations() }
                    name to action
                }
                app.ouilearn.data.ActivityKind.Mistake -> {
                    val title = last.targetId?.let { mistakes[it] }?.shownTitle()
                    val name = title?.let { "${stringResource(Res.string.mistakes_title)} · $it" }
                        ?: stringResource(Res.string.mistakes_title)
                    val action: () -> Unit = { onMistake(last.targetId?.takeIf { title != null }) }
                    name to action
                }
            }
        }
        // The routine shows only when it holds more than the reviews and new words, which Study covers.
        val routineToday = routine?.takeIf { r ->
            r.routine.enabled && r.status.routineDay &&
                r.routine.items.any { it.kind != RoutineKind.Reviews && it.kind != RoutineKind.NewWords }
        }?.status

        // A tablet has room for the two counts as their own buttons: reviews only, or new cards only.
        val tablet = LocalWideLayout.current && tabletScreen()
        val studyPanel: @Composable (Modifier) -> Unit = { modifier ->
            StudyPanel(
                settings = settings,
                today = today,
                resume = resume,
                counts = tablet,
                sidebar = LocalSidebar.current,
                routine = routineToday?.let { status ->
                    if (status.complete) stringResource(Res.string.routine_done_today)
                    else status.items.count { it.complete }.let { done -> pluralStringResource(Res.plurals.routine_today_progress, done, done, status.items.size) }
                },
                onStudy = onStudy,
                onStudyReviews = onStudyReviews,
                onStudyNew = onStudyNew,
                onStudyMore = onStudyMore,
                onRoutine = onRoutine,
                modifier = modifier.entrance(rememberEntrance(0)),
            )
        }
        val suggestion: @Composable () -> Unit = {
            offer?.let { OfferRow(it, vm.offers, onKnownWords) }
        }
        val practice: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier.entrance(rememberEntrance(1))) {
                SectionHeading(stringResource(Res.string.today_section_explore))
                TodayRow(
                    icon = Icons.Outlined.SwapHoriz,
                    title = stringResource(Res.string.gender_title),
                    body = stringResource(Res.string.gender_today_body),
                    onClick = onGender,
                )
                if (untriaged > 0) {
                    RowDivider()
                    TodayRow(
                        icon = Icons.Outlined.FilterList,
                        title = "${stringResource(Res.string.today_triage_title)} (${pluralStringResource(Res.plurals.today_triage_count, untriaged, grouped(untriaged))})",
                        body = stringResource(Res.string.today_triage_body),
                        onClick = onTriage,
                    )
                }
                RowDivider()
                val focused = topics.filter { it.id in settings.topics }.joinToString(", ") { it.title(french) }
                TodayRow(
                    icon = Icons.Outlined.Interests,
                    title = stringResource(Res.string.topics_title),
                    body = if (focused.isEmpty()) stringResource(Res.string.today_topics_none)
                    else stringResource(Res.string.today_topics_focus, focused),
                    onClick = onTopics,
                )
                RowDivider()
                TodayRow(
                    icon = Icons.Outlined.Translate,
                    title = stringResource(Res.string.conj_title),
                    body = stringResource(Res.string.conj_today_body),
                    onClick = onConjugation,
                )
                PhraseKind.entries.forEach { kind ->
                    RowDivider()
                    TodayRow(
                        icon = when (kind) {
                            PhraseKind.Expressions -> Icons.Outlined.FormatQuote
                            PhraseKind.Constructions -> Icons.Outlined.Extension
                            PhraseKind.LinkingWords -> Icons.Outlined.Link
                        },
                        title = stringResource(kind.title),
                        body = stringResource(kind.todayBody),
                        onClick = { onPhrases(kind) },
                    )
                }
            }
        }
        val lesson = lessons?.suggested?.firstOrNull()
        val learn: @Composable (Modifier) -> Unit = { modifier ->
            if (lesson != null || reading != null) {
                LearnSection(
                    lesson = lesson,
                    lessons = lessons,
                    reading = reading,
                    french = french,
                    onLesson = { lesson?.let { onLesson(it.id) } },
                    onLessons = onLessons,
                    onReading = { reading?.let { onReading(it.id) } },
                    modifier = modifier.entrance(rememberEntrance(2)),
                )
            }
        }

        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
            val wide = LocalWideLayout.current
            val twoColumns = wide && maxWidth >= TWO_COLUMNS
            val scroll = rememberScrollState()
            app.ouilearn.ui.components.ScrollToTopOnReselect(scroll)
            ScrollCueBox(
                state = scroll,
                fadeColor = MaterialTheme.colorScheme.background,
                showScrollbar = false,
                showArrow = false,
                bottomInset = LocalTabBarClearance.current,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .padding(horizontal = Spacing.l)
                        .padding(top = Spacing.xs, bottom = tabPageBottom(Spacing.xxl)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        Modifier
                            .widthIn(max = if (twoColumns) PAGE_WIDTH else if (wide) ONE_COLUMN_WIDTH else Dp.Unspecified)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(if (wide) SECTION_GAP else PHONE_SECTION_GAP),
                    ) {
                        if (twoColumns) {
                            // Studying with Learn under it, beside practice. Each column keeps its own
                            // height, so the study panel never stretches to match the rows beside it.
                            Row(horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SECTION_GAP)) {
                                    studyPanel(Modifier)
                                    suggestion()
                                    learn(Modifier)
                                }
                                practice(Modifier.weight(1f))
                            }
                        } else {
                            studyPanel(Modifier)
                            suggestion()
                            practice(Modifier)
                            learn(Modifier)
                        }
                    }
                }
            }
        }
    }
}

/** From this width, on the wide layout, Today shows two columns: tablets in landscape and desktop windows. */
private val TWO_COLUMNS = 840.dp

/** The widest Today gets with two columns. */
private val PAGE_WIDTH = 1180.dp

/** One column on the wide layout keeps to this width, so lines stay readable. */
private val ONE_COLUMN_WIDTH = 688.dp

private val SECTION_GAP = 28.dp
private val PHONE_SECTION_GAP = 20.dp
private val COLUMN_GAP = 40.dp

/**
 * Studying: how far the day's goal is, the button that studies everything waiting, a way back to
 * the last practice, and the routine when it has more in it than Study covers. With [counts], the
 * reviews and new cards also show as two squares that study only those. Beside the [sidebar], which
 * shows the streak, the line under the goal shows the routine instead.
 *
 * The button counts the cards a session shows at once. With the day's cards done it turns into
 * Keep going, which opens a few cards past the day's limits, and a line says how many cards in
 * their learning steps come back shortly.
 */
@Composable
private fun StudyPanel(
    settings: Settings,
    today: TodayProgress,
    resume: Pair<String, () -> Unit>?,
    routine: String?,
    counts: Boolean,
    sidebar: Boolean,
    onStudy: () -> Unit,
    onStudyReviews: () -> Unit,
    onStudyNew: () -> Unit,
    onStudyMore: (StudyMode) -> Unit,
    onRoutine: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        GoalMeter(settings, today, routine = if (sidebar) routine else null, showStreak = !sidebar, onRoutine = onRoutine)
        Spacer(Modifier.height(Spacing.xl))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val fresh = today.newAvailable
            val waiting = today.waiting
            val more = today.more()
            // Cards in a step that isn't over don't count until nothing else is left to offer: opening
            // a session for them alone only shows when they come back.
            val due = if (today.dueReady + fresh == 0 && more.none) today.dueNow else today.dueReady
            val total = due + fresh
            val keepGoing = total == 0 && !more.none
            if (counts) {
                val moreReviews = today.more(StudyMode.ReviewsOnly).reviews.takeIf { today.dueNow == 0 } ?: 0
                val moreNew = today.more(StudyMode.NewOnly).fresh.takeIf { fresh == 0 } ?: 0
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CountSquare(
                        value = today.dueNow,
                        label = stringResource(Res.string.today_due),
                        action = when {
                            today.dueNow > 0 -> stringResource(Res.string.today_review_only)
                            moreReviews > 0 -> pluralStringResource(Res.plurals.today_tile_more, moreReviews, grouped(moreReviews))
                            else -> null
                        },
                        icon = Icons.Outlined.Replay,
                        onClick = { if (today.dueNow > 0) onStudyReviews() else onStudyMore(StudyMode.ReviewsOnly) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    CountSquare(
                        value = fresh,
                        label = stringResource(Res.string.today_new),
                        action = when {
                            fresh > 0 -> stringResource(Res.string.today_new_only)
                            moreNew > 0 -> pluralStringResource(Res.plurals.today_tile_more, moreNew, grouped(moreNew))
                            else -> null
                        },
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = { if (fresh > 0) onStudyNew() else onStudyMore(StudyMode.NewOnly) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
            Button(
                onClick = { if (keepGoing) onStudyMore(StudyMode.All) else onStudy() },
                enabled = total > 0 || keepGoing,
                shapes = pressShapes(MaterialTheme.shapes.medium),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                // Keep going is an extra, so it is quieter than the day's own Study button.
                colors = if (keepGoing) ButtonDefaults.filledTonalButtonColors() else ButtonDefaults.buttonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            ) {
                Icon(
                    when {
                        total > 0 -> Icons.Outlined.PlayArrow
                        keepGoing -> Icons.Outlined.Add
                        else -> Icons.Outlined.Check
                    },
                    contentDescription = null,
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            total > 0 -> pluralStringResource(Res.plurals.today_study, total, grouped(total))
                            keepGoing -> stringResource(Res.string.today_keep_going)
                            else -> stringResource(Res.string.today_all_done_short)
                        },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (total > 0 || keepGoing) {
                        Text(
                            when {
                                due > 0 && fresh > 0 -> pluralStringResource(Res.plurals.today_study_split, fresh, grouped(due), grouped(fresh))
                                due > 0 -> pluralStringResource(Res.plurals.today_study_reviews, due, grouped(due))
                                fresh > 0 -> pluralStringResource(Res.plurals.today_study_new, fresh, grouped(fresh))
                                more.reviews > 0 -> pluralStringResource(Res.plurals.today_more_reviews, more.reviews, grouped(more.reviews))
                                else -> pluralStringResource(Res.plurals.today_more_new, more.fresh, grouped(more.fresh))
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalContentColor.current.copy(alpha = 0.85f),
                        )
                    }
                }
            }
            val note = when {
                today.newPaused -> Res.string.today_new_paused
                keepGoing -> Res.string.today_done_more
                total == 0 && today.newNoneLeft -> Res.string.today_new_none_left
                total == 0 -> Res.string.today_all_caught_up
                else -> null
            }
            if (note != null) {
                Text(stringResource(note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (keepGoing && waiting > 0) {
                Text(
                    pluralStringResource(Res.plurals.today_steps_waiting, waiting, waiting),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            resume?.let { (label, onResume) ->
                FilledTonalButton(
                    onClick = onResume,
                    shapes = pressShapes(MaterialTheme.shapes.medium),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                ) {
                    Icon(Icons.Outlined.History, contentDescription = null)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(Res.string.today_continue_where_left_off), style = MaterialTheme.typography.labelMedium)
                        Text(label, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            routine?.takeUnless { sidebar }?.let { progress ->
                TodayRow(
                    icon = Icons.Outlined.TaskAlt,
                    title = stringResource(Res.string.routine_title),
                    body = progress,
                    onClick = onRoutine,
                )
            }
        }
    }
}

/**
 * One of the two counts on a tablet: how many cards wait, and a tap that studies only those. Read
 * as one item: "12, To review, Review only". With none waiting, [action] can offer a few more past
 * the day's limits; without one the square only says that these are done.
 */
@Composable
private fun CountSquare(value: Int, label: String, action: String?, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val active = action != null
    Surface(
        onClick = onClick,
        enabled = active,
        shape = MaterialTheme.shapes.medium,
        color = if (active) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (active) icon else Icons.Outlined.Check,
                    contentDescription = null,
                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(grouped(value), style = MaterialTheme.typography.headlineMedium)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                action ?: stringResource(Res.string.today_all_done_short),
                style = MaterialTheme.typography.labelMedium,
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The day's goal as a bar, with the streak under it, or with [routine] where the streak shows
 * elsewhere ([showStreak] false).
 */
@Composable
private fun GoalMeter(settings: Settings, today: TodayProgress, routine: String? = null, showStreak: Boolean = true, onRoutine: () -> Unit = {}) {
    val goal = settings.dailyGoal.coerceAtLeast(1)
    val target = (today.reviewedToday.toFloat() / goal).coerceIn(0f, 1f)
    // The bar fills from empty the first time the screen shows, and from where it was after a
    // study session, so the progress just made is visible.
    val animate = LocalAnimations.current
    var shown by rememberSaveable { mutableFloatStateOf(0f) }
    val progress = remember { Animatable(if (animate) shown else target) }
    val fillMs = animMs(800)
    LaunchedEffect(target, animate) {
        if (animate) progress.animateTo(target, tween(fillMs, easing = EmphasizedDecelerateEasing)) else progress.snapTo(target)
        shown = target
    }
    val met = today.streak.goalMetToday
    val goalText = if (met) stringResource(Res.string.today_goal_met)
    else (goal - today.reviewedToday).coerceAtLeast(1).let { left -> pluralStringResource(Res.plurals.today_goal_left, left, grouped(left)) }
    val reviewed = pluralStringResource(Res.plurals.today_goal_progress, goal, grouped(today.reviewedToday), grouped(goal))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(goalText, style = MaterialTheme.typography.titleSmall)
        LinearProgressIndicator(
            progress = { progress.value },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .semantics { contentDescription = reviewed },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        if (routine != null) {
            Row(
                Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button, onClick = onRoutine)
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.TaskAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(Spacing.xs))
                Text("${stringResource(Res.string.routine_title)} · $routine", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (showStreak) Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.LocalFireDepartment,
                contentDescription = null,
                tint = if (today.streak.current > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(Spacing.xs))
            val streak = if (today.streak.current > 0) pluralStringResource(Res.plurals.streak_days, today.streak.current, grouped(today.streak.current))
            else stringResource(Res.string.streak_none)
            val best = if (today.streak.best > today.streak.current) " · " + pluralStringResource(Res.plurals.streak_best, today.streak.best, grouped(today.streak.best)) else ""
            Text(streak + best, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A heading over a group of rows, with an optional link at its end. */
@Composable
private fun SectionHeading(text: String, link: String? = null, onLink: () -> Unit = {}) {
    // Only a heading with a link needs the height of a touch target; a plain one sits close to its rows.
    val height = if (link != null) Modifier.heightIn(min = 48.dp) else Modifier.padding(top = Spacing.s, bottom = 6.dp)
    Row(Modifier.fillMaxWidth().then(height), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (link != null) {
            androidx.compose.material3.TextButton(onClick = onLink) { Text(link) }
        }
    }
}

/** One thing to open from Today: an icon, a title and a line about it. */
@Composable
private fun TodayRow(
    icon: ImageVector,
    title: String,
    body: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 1.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (note != null) Text(note, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RowDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

/**
 * Learn: the lesson that fits the learner best right now and a text at their level, a different one
 * each study day, with a way into the whole lesson library.
 */
@Composable
private fun LearnSection(
    lesson: Lesson?,
    lessons: LessonsUi?,
    reading: ReadingText?,
    french: Boolean,
    onLesson: () -> Unit,
    onLessons: () -> Unit,
    onReading: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val level = lesson?.level ?: reading?.level
    Column(modifier) {
        SectionHeading(
            listOfNotNull(stringResource(Res.string.today_section_learn), level?.name).joinToString(" · "),
            link = stringResource(Res.string.today_lessons_all),
            onLink = onLessons,
        )
        if (lesson != null) {
            val known = lessons?.known?.get(lesson.id) ?: 0
            TodayRow(
                icon = Icons.Outlined.School,
                title = fr(lesson.title(french)),
                body = fr(lesson.goal(french)),
                onClick = onLesson,
                note = if (known > 0) pluralStringResource(Res.plurals.lessons_known_words, known, known, lesson.words.size) else null,
            )
        }
        if (lesson != null && reading != null) RowDivider()
        if (reading != null) {
            val meta = when (reading.kind) {
                ReadingKind.Retold -> stringResource(Res.string.today_reading_meta_retold, reading.author, reading.minutes)
                ReadingKind.Original -> stringResource(Res.string.today_reading_meta, reading.author, reading.minutes)
                ReadingKind.Written -> stringResource(Res.string.today_reading_meta_written, stringResource(reading.form.label), reading.minutes)
            }
            TodayRow(
                icon = Icons.Outlined.AutoStories,
                title = fr(reading.title),
                // The heading names the lesson's level; a text at another level says its own.
                body = if (reading.level != level) "${reading.level.name} · $meta" else meta,
                onClick = onReading,
            )
        }
    }
}
