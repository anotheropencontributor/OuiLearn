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

package app.ouilearn.ui.study

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Level
import app.ouilearn.data.StudyMode
import app.ouilearn.data.TodayProgress
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.CentredOverviewFrame
import app.ouilearn.ui.components.ChangingContent
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.ComingBar
import app.ouilearn.ui.components.Confetti
import app.ouilearn.ui.components.ConnectedChoice
import app.ouilearn.ui.components.ConnectedChoices
import app.ouilearn.ui.components.FocusWidth
import app.ouilearn.ui.components.GoalNote
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.LocalNativeBar
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.NativeBarButton
import app.ouilearn.ui.components.NewUnderFinger
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.OverviewBox
import app.ouilearn.ui.components.OverviewPlace
import app.ouilearn.ui.components.OverviewProgress
import app.ouilearn.ui.components.OverviewSection
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PassingNote
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.centredPage
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.isCommandPress
import app.ouilearn.ui.components.lowWindow
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.springProgress
import app.ouilearn.ui.entry.ReportDialog
import app.ouilearn.ui.entry.reportButtonsOn
import app.ouilearn.ui.feedback.rememberFeedback
import app.ouilearn.ui.platform.KeepScreenOn
import app.ouilearn.ui.wordlist.isOwn
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.action_more
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.action_undo
import app.ouilearn.ui.res.cards_left
import app.ouilearn.ui.res.celebrate_streak
import app.ouilearn.ui.res.flag_ignored_action
import app.ouilearn.ui.res.flag_mastered_action
import app.ouilearn.ui.res.flag_shaky_action
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.report_title
import app.ouilearn.ui.res.settings_daily_goal
import app.ouilearn.ui.res.settings_directions
import app.ouilearn.ui.res.settings_mix_easier
import app.ouilearn.ui.res.shortcut_study
import app.ouilearn.ui.res.study_goal_folded
import app.ouilearn.ui.res.study_mode_all
import app.ouilearn.ui.res.study_mode_new
import app.ouilearn.ui.res.study_mode_new_short
import app.ouilearn.ui.res.study_mode_practice
import app.ouilearn.ui.res.study_mode_reviews
import app.ouilearn.ui.res.study_overview_fold
import app.ouilearn.ui.res.today_due
import app.ouilearn.ui.res.today_goal_met
import app.ouilearn.ui.res.today_goal_progress
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** How far into a session the texts are read: once the first card is on screen and answered. */
private const val TEXTS_AFTER_MS = 5_000L

/** A shorter line than this says nothing of how far the session is. */
private val SHORTEST_LINE = 40.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(
    topic: String?,
    mode: app.ouilearn.data.StudyMode = app.ouilearn.data.StudyMode.All,
    /** Opened to keep going after the day's cards: the session starts with the next batch past the day's limits. */
    more: Boolean = false,
    onClose: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onOpenText: (String) -> Unit = {},
    onOpenLesson: (String) -> Unit = {},
    onOpenLink: (AppLink) -> Unit = {},
    /** Opens another session in this one's place; true to start it with the next batch past the day's limits. */
    onStudyMode: (app.ouilearn.data.StudyMode, Boolean) -> Unit = { _, _ -> },
    /** Words to practise freely, joined by commas, instead of the day's cards. */
    words: String? = null,
    /** After a break, all of the day's cards rather than as many as the daily goal at a time. */
    whole: Boolean = false,
    /** The one direction to ask, or null for those of the settings. */
    direction: Direction? = null,
    /** Practises known words freely in [direction] instead of studying the day's cards. */
    practise: Boolean = false,
    /** Goes straight through the cards in their first steps when no other is ready. */
    ahead: Boolean = false,
    /** Opens a session in one direction, or in those of the settings for null, in this one's place; true for free practice. */
    onDirection: (Direction?, Boolean) -> Unit = { _, _ -> },
) {
    val vm = appViewModel(key = "study-$topic-${mode.name}-$more-${words.orEmpty()}-$whole-$direction-$practise-$ahead") {
        StudyViewModel(it.deck, it.deckReady, it.settings, it.sounds, it.speaker, it.stats, it.study, topic, mode, startWithMore = more, onPractised = it.activityProgress::recordTopicPractised, words = words?.split(',').orEmpty(), whole = whole, direction = direction, practisesDirection = practise, startAhead = ahead, clock = it.answerClock)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(vm) {
        vm.onScreen(true)
        onStopOrDispose { vm.onScreen(false) }
    }
    val container = appContainer()
    // Which text uses which word takes a while to work out on a slow phone: it is ready by the end of the session this way.
    // The cards may still be on their way in after an update, and the word finder is kept as it was first built.
    LaunchedEffect(Unit) {
        container.deckReady.first { it }
        delay(TEXTS_AFTER_MS)
        container.deck.finder.prepareTexts(container.settings.current().startLevel, container.activityProgress.totals.value.readingsDone)
    }
    // A card has the session's overview beside it. The end of a session and the wait for a
    // learning step are pages of their own, with nothing to put there.
    CentredOverviewFrame(FocusWidth, overview = !state.finished && state.waitingUntil == null) { beside, column ->
        StudyPage(vm, topic, mode, beside, column, onClose, onOpenEntry, onOpenText, onOpenLesson, onOpenLink, onStudyMode, onDirection)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyPage(
    vm: StudyViewModel,
    topic: String?,
    mode: StudyMode,
    beside: Boolean,
    column: Dp,
    onClose: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onOpenText: (String) -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onStudyMode: (StudyMode, Boolean) -> Unit,
    onDirection: (Direction?, Boolean) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var reportOpen by rememberSaveable { mutableStateOf(false) }
    val feedback = rememberFeedback()
    ComeInWith(ready = !state.loading)
    KeepScreenOn(state.settings.keepScreenOn)
    // With a keyboard, Ctrl Z takes back the last answer or mark, like the undo button above.
    KeyHandler { event ->
        if (event.isCommandPress() && event.key == Key.Z && state.canUndo) {
            vm.undo()
            true
        } else {
            false
        }
    }

    // Reviews only or new cards only, switched at the top of a session that has both.
    val container = app.ouilearn.ui.components.appContainer()
    // Back from another page, the counts last seen stand there at once. Without them the end of a session
    // was shorter for a moment, and its list lost its place.
    val todayCounts by remember { container.stats.today() }.collectAsStateWithLifecycle(vm.countsSeen)
    val counts = todayCounts
    SideEffect { vm.countsSeen = counts }
    val both = counts != null && counts.dueNow > 0 && counts.newAlone > 0
    // Once on screen the switch stays for the session. Going away when the last review was answered,
    // it moved the card and its buttons.
    var switchSeen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(both) { if (both) switchSeen = true }
    val directionShown = vm.ofTheDay || vm.practisesDirection
    val directionCounts by vm.directions.collectAsStateWithLifecycle()
    val switchShown = topic == null && vm.direction == null && !state.practice && !state.batch && !state.finished && !state.loading && state.waitingUntil == null &&
        counts != null && (both || switchSeen || mode != app.ouilearn.data.StudyMode.All)
    var finishes by rememberSaveable { mutableIntStateOf(0) }
    // Folded, the overview keeps the day's goal only. Free practice doesn't count towards the goal
    // and has nothing to fold down to.
    val folded = state.settings.studyOverviewFolded && !state.practice && counts != null
    // The whole overview has the cards left and the session's switch, and the bar then names the page.
    val panel = beside && !folded
    val animate = LocalAnimations.current
    // The middle of the buttons under the card, down from the top of the window, for the overview to stand level with.
    var footLine by remember { mutableStateOf<Float?>(null) }

    // How far through the session: answered cards out of answered plus those left.
    val showCard = !state.finished && !state.loading && state.waitingUntil == null
    val done = state.reviewed.toFloat() / (state.reviewed + state.remaining).coerceAtLeast(1)
    // A phone has one line above the card, with the switch in its menu. On its side or half folded too,
    // where a second line would take the card's room.
    val slim = !LocalWideLayout.current || LocalFold.current != null || (lowWindow() && !beside)

    PageScaffold(
        topBar = { Column {
            val left = pluralStringResource(Res.plurals.cards_left, state.remaining, grouped(state.remaining))
            // With the switch below the bar, the mode is already on screen, and a free practice's cards say so themselves.
            val kind = when (mode) {
                app.ouilearn.data.StudyMode.ReviewsOnly -> stringResource(Res.string.study_mode_reviews)
                app.ouilearn.data.StudyMode.NewOnly -> stringResource(Res.string.study_mode_new)
                app.ouilearn.data.StudyMode.All -> null
            }
            val prefix = when {
                state.practice -> if (slim) null else stringResource(Res.string.study_mode_practice)
                // The switch is away meanwhile, so the title says both.
                vm.direction != null -> listOfNotNull(stringResource(vm.direction.label), kind).joinToString(" · ")
                switchShown && !slim -> null
                else -> kind
            }
            val page = stringResource(Res.string.shortcut_study)
            val titleWith: (Boolean) -> String = { whole ->
                when {
                    state.finished || state.loading || state.waitingUntil != null -> ""
                    whole -> prefix ?: page
                    prefix != null -> "$prefix · $left"
                    else -> left
                }
            }
            val title = titleWith(panel)
            // On a narrow screen the bar keeps to how far the session is, Undo and the menu, which has the rest.
            val fewButtons = slim
            // Nobody else can correct a card of the learner's own, and its word is theirs to share.
            val reports = reportButtonsOn() && state.entry?.isOwn != true
            // While an answer waits to be saved, on a full device say, nothing here can change it.
            val canUndo = state.canUndo && !state.saving
            val directions = if (directionShown) directionChoices(state.settings, vm.direction, vm.practisesDirection, state.remaining.takeUnless { state.practice }, directionCounts) else emptyList()
            val practice = vm.practiceDirection(state.settings)
            val ownBar = LocalNativeBar.current != null
            val directionMenu = if (directionShown && ownBar) directionButtons(directions, practice, vm.practisesDirection, directionCounts, onDirection) else emptyList()
            // A menu the platform draws says nothing when it opens, so its counts are taken with each card.
            if (directionShown && ownBar) LaunchedEffect(state.cardToken) { if (state.card != null) vm.countDirections() }
            val actions: @Composable RowScope.() -> Unit = {
                // The iPhone's bar has no room for a third button, and its menu has these.
                if (directionShown && (state.card != null || state.loading) && !(ownBar && fewButtons)) {
                    BarButton(stringResource(Res.string.settings_directions), "arrow.left.arrow.right", {}, enabled = state.card != null, menu = directionMenu) {
                        DirectionButton(state.settings, directions, practice, vm.practisesDirection, directionCounts, enabled = state.card != null && !state.saving, onOpen = vm::countDirections, onDirection = onDirection)
                    }
                }
                BarButton(stringResource(Res.string.action_undo), "arrow.uturn.backward", vm::undo, enabled = canUndo) {
                    Tip(stringResource(Res.string.action_undo)) {
                        IconButton(onClick = vm::undo, enabled = canUndo) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = stringResource(Res.string.action_undo))
                        }
                    }
                }
                // While the session is put together these two have their places already, so that the buttons before them don't move.
                if (state.card != null || state.loading) {
                    if (reports && !fewButtons && (state.entry != null || state.loading)) {
                        BarButton(stringResource(Res.string.report_title), "flag", { reportOpen = true }, enabled = state.entry != null) {
                            Tip(stringResource(Res.string.report_title)) {
                                IconButton(onClick = { reportOpen = true }, enabled = state.entry != null) {
                                    Icon(Icons.Outlined.Flag, contentDescription = stringResource(Res.string.report_title))
                                }
                            }
                        }
                    }
                    val mix = state.settings.mixEasierWords
                    // Nothing is easier than the first level.
                    val mixShown = topic == null && !state.practice && state.settings.startLevel > Level.A1
                    val sessions = if (switchShown && fewButtons) {
                        studyModes(counts, mode, state.remaining, state.newLeft).map { c ->
                            SessionChoice(stringResource(c.label) + " · " + grouped(c.count), c.mode == mode, c.enabled) { if (c.mode != mode) onStudyMode(c.mode, false) }
                        }
                    } else {
                        emptyList()
                    }
                    val menu = buildList {
                        if (fewButtons) addAll(directionMenu)
                        sessions.forEach { add(NativeBarButton(it.label, "", it.enabled, it.chosen, it.onChoose)) }
                        add(NativeBarButton(stringResource(Res.string.flag_mastered_action), "checkmark.seal", !state.saving, false, { vm.flag(Flag.Mastered) }))
                        add(NativeBarButton(stringResource(Res.string.flag_shaky_action), "exclamationmark.triangle", !state.saving, false, { vm.flag(Flag.Shaky) }))
                        add(NativeBarButton(stringResource(Res.string.flag_ignored_action), "eye.slash", !state.saving, false, { vm.flag(Flag.Ignored) }))
                        add(NativeBarButton(stringResource(Res.string.action_open_entry), "book", true, false, { state.entry?.let { onOpenEntry(it.id) } }))
                        if (mixShown) {
                            add(NativeBarButton(stringResource(Res.string.settings_mix_easier), "", true, mix, { vm.setMixEasier(!mix) }))
                        }
                        if (fewButtons && reports && state.entry != null) {
                            add(NativeBarButton(stringResource(Res.string.report_title), "flag", true, false, { reportOpen = true }))
                        }
                    }
                    BarButton(stringResource(Res.string.action_more), "ellipsis.circle", {}, enabled = state.card != null, menu = menu) {
                        Box {
                            Tip(stringResource(Res.string.action_more)) {
                                IconButton(onClick = { menuOpen = true }, enabled = state.card != null) {
                                    Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(Res.string.action_more))
                                }
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, shape = MaterialTheme.shapes.large) {
                                if (sessions.isNotEmpty()) {
                                    Column(Modifier.selectableGroup()) {
                                        sessions.forEach { choice ->
                                            DropdownMenuItem(
                                                text = { Text(choice.label) },
                                                leadingIcon = { RadioButton(selected = choice.chosen, onClick = null, enabled = choice.enabled) },
                                                enabled = choice.enabled,
                                                onClick = { menuOpen = false; choice.onChoose() },
                                                modifier = Modifier.semantics {
                                                    role = Role.RadioButton
                                                    selected = choice.chosen
                                                },
                                            )
                                        }
                                    }
                                    HorizontalDivider(Modifier.padding(vertical = Spacing.xs))
                                }
                                if (mixShown) {
                                    MenuCheck(stringResource(Res.string.settings_mix_easier), mix) { menuOpen = false; vm.setMixEasier(!mix) }
                                }
                                if (mixShown) HorizontalDivider(Modifier.padding(vertical = Spacing.xs))
                                listOf(Res.string.flag_mastered_action to Flag.Mastered, Res.string.flag_shaky_action to Flag.Shaky, Res.string.flag_ignored_action to Flag.Ignored).forEach { (label, flag) ->
                                    DropdownMenuItem(text = { Text(stringResource(label)) }, enabled = !state.saving, onClick = { menuOpen = false; vm.flag(flag) })
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.action_open_entry)) },
                                    onClick = { menuOpen = false; state.entry?.let { onOpenEntry(it.id) } },
                                )
                                if (fewButtons && reports && state.entry != null) {
                                    DropdownMenuItem(text = { Text(stringResource(Res.string.report_title)) }, onClick = { menuOpen = false; reportOpen = true })
                                }
                            }
                        }
                    }
                }
            }
            ScreenBar(title, actions, onBack = onClose) { barActions ->
                TopAppBar(
                    title = {
                        if (slim) {
                            if (showCard) SessionLine(done, title, left, grouped(state.remaining))
                            return@TopAppBar
                        }
                        // The page's name and the count of cards change places as the overview opens and folds.
                        val effects = MaterialTheme.motionScheme
                        ChangingContent(panel, label = "study title", change = { fadeIn(effects.defaultEffectsSpec()) togetherWith fadeOut(effects.fastEffectsSpec()) }) { whole ->
                            // A smaller style than a screen title: the bar also holds three buttons, and at
                            // large text a title-sized count broke mid-word.
                            val text = titleWith(whole)
                            if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                        }
                    },
                    navigationIcon = {
                        Tip(stringResource(Res.string.action_close)) {
                            IconButton(onClick = onClose) {
                                Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.action_close))
                            }
                        }
                    },
                    actions = barActions,
                )
            }
            if (switchShown && !slim) {
                // The overview has the switch while it is whole. It unfolds here as the overview folds.
                Unfold(!panel) {
                    Box(Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = column)) {
                        StudyModeSwitch(mode, studyModes(counts, mode, state.remaining, state.newLeft)) { if (it != mode) onStudyMode(it, false) }
                    }
                }
            }
        } },
    ) { padding ->
        // Until the page's counts change again, those made after the last answer are the newer ones. Without
        // them the last card would be offered once more for a moment.
        val counted = state.counted
        val whenCounted = remember(counted) { todayCounts }
        val today = if (counted != null && todayCounts === whenCounted) counted else todayCounts
        // The Scaffold's padding already clears the navigation bar, which the buttons' own padding then leaves alone.
        OverviewBox(Modifier.padding(padding).consumeWindowInsets(padding)) {
            // Without the overview's room, a hairline under the bar shows how far the session is. It runs
            // across the whole page, as the bar does: kept to a column in the middle, it stopped short of
            // the screen's edges like a stray rule. It stands above the card, whose fade under the bar would
            // otherwise hide it over the column once a long card scrolls and leave it only at the sides.
            if (showCard && !beside && (!slim || LocalNativeBar.current != null)) {
                LinearProgressIndicator(
                    progress = springProgress(done),
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).zIndex(1f),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                )
            }
            // The page's column, which tells the page where it is so the empty sides scroll the card too.
            Box(Modifier.centredPage(halves = true)) {
                // What the end of the day's cards offers: the rest of them in another session, or a few past
                // the day's limits. Topic sessions and chosen words end as they are.
                val plain = vm.ofTheDay
                val onward = if (vm.direction != null && today != null && (counted != null || state.practice)) onwardFromDirection(today, state.settings.dailyGoal, mode) else if (plain && today != null && counted != null) onwardFrom(mode, today, state.noMore, state.batch, state.settings.dailyGoal, waiting = !state.finished) else Onward()
                val onMore: () -> Unit = {
                    val elsewhere = onward.extraIn
                    if (elsewhere != null) onStudyMode(elsewhere, true) else vm.more()
                }
                val goalDay = today.takeUnless { state.practice }
                NewUnderFinger(state.cardToken, state.revealed)
                when {
                    state.loading -> ComingBar()
                    state.finished -> {
                        // Confetti for the first finish only: each batch asked for after it ends quietly.
                        // Nor after the goal's own, for a card that ends the session and reaches the goal.
                        var own by rememberSaveable { mutableStateOf(finishes == 0) }
                        if (state.celebration != null) own = false
                        LaunchedEffect(Unit) {
                            finishes++
                            if (vm.direction != null && !state.practice) vm.countDirections()
                        }
                        Finished(
                            state.reviewed,
                            state.cardsDone,
                            if (vm.practisesDirection) StudyMode.All else mode,
                            state.practice,
                            dayQueue = plain,
                            celebrations = state.settings.celebrations && own,
                            hapticsEnabled = state.settings.haptics,
                            goalDay = goalDay,
                            dailyGoal = state.settings.dailyGoal,
                            onward = onward,
                            onClose = onClose,
                            onNext = { onStudyMode(it, false) },
                            onMore = onMore,
                            slipped = state.slippedWords.size,
                            onPractise = vm::practiseSlipped,
                            direction = vm.direction,
                            practiseDirection = vm.direction?.takeIf { !state.practice && (directionCounts?.practice ?: 0) > 0 }?.let { { onDirection(it, true) } },
                            words = {
                                SessionWords(state, onOpenEntry, onOpenLink)
                                WhatNext(state, onOpenText, onOpenLesson)
                            },
                        )
                    }
                    state.waitingUntil != null -> Waiting(
                        until = state.waitingUntil ?: 0L,
                        left = state.remaining,
                        goalDay = goalDay,
                        dailyGoal = state.settings.dailyGoal,
                        onward = onward,
                        onStudyNow = vm::studyAhead,
                        onNext = { onStudyMode(it, false) },
                        onMore = onMore,
                        onClose = onClose,
                        words = { SessionWords(state, onOpenEntry, onOpenLink, last = true) },
                    )
                    else -> StudyCardMenu(state, vm, onOpenEntry) { CardView(state, vm, afloat = column.isSpecified, underSwitch = switchShown && !panel && !slim, onOpenEntry = onOpenEntry, onOpenGrammar = { onOpenLink(AppLink(LinkKind.GrammarWord, it, it)) }, onFoot = { footLine = it }) }
                }
                // An end screen says the goal is reached in its own panel, and a banner would sit on its heading.
                val onEnd = goalDay != null && !state.loading && (state.finished || state.waitingUntil != null)
                // The paper falls on when the note is put away.
                var burst by remember { mutableStateOf(state.celebration) }
                state.celebration?.let { burst = it }
                burst?.let { if (state.settings.celebrations) Confetti(trigger = it) }
                state.celebration?.let { c ->
                    val haptics = rememberHaptics(state.settings.haptics)
                    var felt by rememberSaveable(c) { mutableStateOf(false) }
                    LaunchedEffect(c) {
                        if (!felt) haptics.confirm()
                        felt = true
                    }
                    if (onEnd) {
                        LaunchedEffect(c) {
                            delay(4_000)
                            vm.dismissCelebration()
                        }
                    }
                }
                val goalNote = state.celebration != null && !onEnd
                DisposableEffect(goalNote) {
                    GoalNote.shown = goalNote
                    onDispose { GoalNote.shown = false }
                }
                PassingNote(state.celebration.takeIf { !onEnd }, Modifier.align(Alignment.TopCenter)) { c ->
                    CelebrationBanner(c, left = if (state.card != null) state.remaining else 0, onDismiss = vm::dismissCelebration)
                }
            }
            if (showCard) {
                Overview(beside, level = { footLine }) {
                    // One child, so the panel's own spacing doesn't come between the parts that fold away.
                    Column {
                        StudyOverview(
                            left = state.remaining,
                            newLeft = state.newLeft,
                            done = done,
                            mode = mode,
                            counts = today.takeIf { switchShown },
                            goalDay = today.takeUnless { state.practice },
                            dailyGoal = state.settings.dailyGoal,
                            folded = folded,
                            onFold = vm::setOverviewFolded,
                            onMode = { if (it != mode) onStudyMode(it, false) },
                        )
                    }
                }
            }
        }
    }

    if (reportOpen) {
        state.entry?.let { entry ->
            ReportDialog(
                onDismiss = { reportOpen = false },
                onSend = { problem, comment ->
                    reportOpen = false
                    feedback.reportCard(entry, problem, comment)
                },
            )
        }
    }
}

/** One of the session's three choices in the menu of a narrow page. */
private class SessionChoice(val label: String, val chosen: Boolean, val enabled: Boolean, val onChoose: () -> Unit)

/** A line of the session's menu that is on or off. */
@Composable
private fun MenuCheck(label: String, on: Boolean, onToggle: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        trailingIcon = { androidx.compose.material3.Checkbox(checked = on, onCheckedChange = null) },
        onClick = onToggle,
        modifier = Modifier.semantics {
            role = Role.Checkbox
            toggleableState = androidx.compose.ui.state.ToggleableState(on)
        },
    )
}

/**
 * How far the session is, in the top bar of a narrow page: a bar and how many cards are left. It says that in the
 * longest way that leaves the bar some room, [title] or [words] or, with large text say, [count] alone.
 */
@Composable
private fun SessionLine(done: Float, title: String, words: String, count: String) = BoxWithConstraints {
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val room = constraints.maxWidth - with(LocalDensity.current) { (SHORTEST_LINE + Spacing.m).roundToPx() }
    val text = listOf(title, words).firstOrNull { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width <= room } ?: count
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        LinearProgressIndicator(
            progress = springProgress(done),
            modifier = Modifier.weight(1f).clearAndSetSemantics {},
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
        )
        Text(
            text,
            style = style,
            maxLines = 1,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}

/**
 * The overview beside the card on a wide page: how far the session is, the switch between all the
 * day's cards, its reviews and its new cards when the day has both, and the day's goal. The arrow
 * at its top folds it down to the goal's bar, for a learner who wants the card alone but still to
 * see the day fill up. A session that doesn't count towards the goal has nothing to fold down to.
 */
@Composable
private fun ColumnScope.StudyOverview(
    left: Int,
    newLeft: Int,
    done: Float,
    mode: StudyMode,
    counts: TodayProgress?,
    goalDay: TodayProgress?,
    dailyGoal: Int,
    folded: Boolean,
    onFold: (Boolean) -> Unit,
    onMode: (StudyMode) -> Unit,
) {
    val small = folded && goalDay != null
    val turn by animateFloatAsState(
        if (small) 1f else 0f,
        if (LocalAnimations.current) MaterialTheme.motionScheme.defaultSpatialSpec() else snap(),
        label = "fold arrow",
    )
    val arrow: @Composable RowScope.() -> Unit = {
        if (goalDay != null) {
            val label = stringResource(Res.string.study_overview_fold)
            // The button takes its icon's width in the line and none of its height, so the line stands as
            // far from the panel's top edge as the panel's last line from its bottom. Its 48 dp to press
            // reach out around that.
            Box(Modifier.width(24.dp).height(0.dp).wrapContentSize(unbounded = true)) {
                Tip(label) {
                    // The panel stands at the foot of the page, so it folds downwards and opens upwards.
                    IconToggleButton(checked = small, onCheckedChange = onFold) {
                        Icon(Icons.Outlined.ExpandMore, contentDescription = label, modifier = Modifier.graphicsLayer { rotationZ = turn * 180f })
                    }
                }
            }
        }
    }
    Unfold(!small) {
        Column {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            pluralStringResource(Res.plurals.cards_left, left, grouped(left)),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        arrow()
                    }
                    OverviewProgress(done, label = null)
                }
                if (counts != null) {
                    OverviewSection(stringResource(Res.string.nav_today)) {
                        Column(Modifier.selectableGroup()) {
                            studyModes(counts, mode, left, newLeft).forEach { c ->
                                OverviewPlace(
                                    stringResource(c.label),
                                    open = c.mode == mode,
                                    count = c.count,
                                    enabled = c.enabled,
                                    role = Role.RadioButton,
                                    onClick = { onMode(c.mode) },
                                )
                            }
                        }
                    }
                }
            }
            if (goalDay != null) {
                Text(
                    stringResource(Res.string.settings_daily_goal),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = Spacing.xl, bottom = Spacing.s).semantics { heading() },
                )
            }
        }
    }
    if (goalDay != null) {
        val goal = dailyGoal.coerceAtLeast(1)
        val met = goalDay.streak.goalMetToday
        val streak = goalDay.streak.current
        val days = if (streak > 0) pluralStringResource(Res.plurals.celebrate_streak, streak, grouped(streak)) else null
        val note = if (met) listOfNotNull(stringResource(Res.string.today_goal_met), days.takeIf { streak > 1 }).joinToString(" · ") else days
        val reviewed = pluralStringResource(Res.plurals.today_goal_progress, goal, grouped(goalDay.reviewedToday), grouped(goal))
        OverviewProgress(
            goalDay.reviewedToday.toFloat() / goal,
            // Folded, the heading that says what the count is for has gone, so the line says it.
            if (small) stringResource(Res.string.study_goal_folded, reviewed) else reviewed,
            trailing = { if (small) arrow() },
        )
        Unfold(!small && note != null) {
            Row(Modifier.padding(top = Spacing.s), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Icon(
                    Icons.Outlined.LocalFireDepartment,
                    contentDescription = null,
                    tint = if (met) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(note.orEmpty(), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** One of the session's three choices, with how many cards it holds. */
internal class ModeChoice(val mode: StudyMode, val label: StringResource, val count: Int, val enabled: Boolean)

/**
 * The session's three choices. New cards that wait are only in New. A session that went on past the day's limits
 * holds cards the day no longer counts, so for the session that is open its own cards ([left], and [newLeft]
 * of them new) count when they are more. Another session wouldn't have those, and can't be chosen for them.
 */
internal fun studyModes(today: TodayProgress, open: StudyMode, left: Int, newLeft: Int): List<ModeChoice> {
    fun choice(mode: StudyMode, label: StringResource, ofDay: Int, inSession: Int) = ModeChoice(mode, label, maxOf(ofDay, inSession), enabled = ofDay > 0 || mode == open)
    return listOf(
        choice(StudyMode.All, Res.string.study_mode_all, today.dueNow + today.newAvailable, if (open == StudyMode.All) left else 0),
        choice(StudyMode.ReviewsOnly, Res.string.today_due, today.dueNow, left - newLeft),
        choice(StudyMode.NewOnly, Res.string.study_mode_new_short, today.newAlone, newLeft),
    )
}

/**
 * All, reviews only or new cards only, each with how many are waiting today, in the same connected
 * group as Learn's sections. Read out as radio buttons: it picks what the session holds.
 */
@Composable
private fun StudyModeSwitch(
    mode: StudyMode,
    modes: List<ModeChoice>,
    onMode: (StudyMode) -> Unit,
) {
    val choices = modes.map { c ->
        val icon = when (c.mode) {
            StudyMode.All -> Icons.Outlined.Style
            StudyMode.ReviewsOnly -> Icons.Outlined.Replay
            StudyMode.NewOnly -> Icons.Outlined.AutoAwesome
        }
        ConnectedChoice(stringResource(c.label), icon, c.count, enabled = c.enabled)
    }
    ConnectedChoices(
        choices = choices,
        selected = modes.indexOfFirst { it.mode == mode },
        onSelect = { onMode(modes[it].mode) },
        padding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 8.dp),
        role = Role.RadioButton,
    )
}
