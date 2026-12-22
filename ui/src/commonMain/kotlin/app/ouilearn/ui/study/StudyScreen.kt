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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.answer.DiffWord
import app.ouilearn.core.answer.SentenceDiff
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.srs.Rating
import app.ouilearn.core.text.SoundsLike
import app.ouilearn.data.Extra
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyMode
import app.ouilearn.data.TodayProgress
import app.ouilearn.data.TypedWord
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.CentredOverviewFrame
import app.ouilearn.ui.components.Confetti
import app.ouilearn.ui.components.ConnectedChoice
import app.ouilearn.ui.components.ConnectedChoices
import app.ouilearn.ui.components.EndPage
import app.ouilearn.ui.components.EntryDetails
import app.ouilearn.ui.components.FocusWidth
import app.ouilearn.ui.components.FootOfPage
import app.ouilearn.ui.components.Headword
import app.ouilearn.ui.components.NativeBarButton
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.VerdictIcon
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.headwordFor
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.LocalNativeBar
import app.ouilearn.ui.components.LocalShowShortcuts
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.OverviewBox
import app.ouilearn.ui.components.OverviewPlace
import app.ouilearn.ui.components.OverviewProgress
import app.ouilearn.ui.components.OverviewSection
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RegionTag
import app.ouilearn.ui.components.RegisterTag
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ShortcutHint
import app.ouilearn.ui.components.PosTag
import app.ouilearn.ui.components.ReviewItem
import app.ouilearn.ui.components.ReviewList
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.centredPage
import app.ouilearn.ui.components.cornerOverview
import app.ouilearn.ui.components.formatInterval
import app.ouilearn.ui.components.isCommandPress
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberArrival
import app.ouilearn.ui.components.rememberEntrance
import app.ouilearn.ui.components.spokenInterval
import app.ouilearn.ui.components.springProgress
import app.ouilearn.ui.components.tabletScreen
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.labelsFit
import app.ouilearn.ui.components.sharedLabelSize
import app.ouilearn.ui.components.typeLabel
import app.ouilearn.ui.components.verdictContainer
import app.ouilearn.ui.components.verdictInk
import app.ouilearn.ui.entry.ReportDialog
import app.ouilearn.ui.entry.reportButtonsOn
import app.ouilearn.ui.feedback.rememberFeedback
import app.ouilearn.ui.platform.KeepScreenOn
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.action_more
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.action_undo
import app.ouilearn.ui.res.cards_left
import app.ouilearn.ui.res.celebrate_goal
import app.ouilearn.ui.res.celebrate_more
import app.ouilearn.ui.res.celebrate_record
import app.ouilearn.ui.res.celebrate_streak
import app.ouilearn.ui.res.flag_ignored_action
import app.ouilearn.ui.res.flag_mastered_action
import app.ouilearn.ui.res.flag_shaky_action
import app.ouilearn.ui.res.gender_to_review
import app.ouilearn.ui.res.rate_spoken
import app.ouilearn.ui.res.rate_suggested
import app.ouilearn.ui.res.word_copy_french
import app.ouilearn.ui.res.key_space
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.note_hint
import app.ouilearn.ui.res.rate_again
import app.ouilearn.ui.res.rate_easy
import app.ouilearn.ui.res.rate_good
import app.ouilearn.ui.res.rate_hard
import app.ouilearn.ui.res.report_title
import app.ouilearn.ui.res.section_my_note
import app.ouilearn.ui.res.settings_daily_goal
import app.ouilearn.ui.res.settings_mix_easier
import app.ouilearn.ui.res.shortcut_study
import app.ouilearn.ui.res.study_add_note
import app.ouilearn.ui.res.study_check
import app.ouilearn.ui.res.study_done_body
import app.ouilearn.ui.res.study_done_met
import app.ouilearn.ui.res.study_done_new
import app.ouilearn.ui.res.study_done_reviews
import app.ouilearn.ui.res.study_done_title
import app.ouilearn.ui.res.study_done_today
import app.ouilearn.ui.res.study_easier_body
import app.ouilearn.ui.res.study_easier_keep
import app.ouilearn.ui.res.study_easier_label
import app.ouilearn.ui.res.study_easier_stop
import app.ouilearn.ui.res.study_easier_title
import app.ouilearn.ui.res.study_edit_note
import app.ouilearn.ui.res.study_goal_folded
import app.ouilearn.ui.res.study_in_french
import app.ouilearn.ui.res.study_listening_play
import app.ouilearn.ui.res.study_listening_homophone
import app.ouilearn.ui.res.study_listening_prompt
import app.ouilearn.ui.res.study_listening_show_word
import app.ouilearn.ui.res.study_mode_all
import app.ouilearn.ui.res.study_more_new
import app.ouilearn.ui.res.study_more_new_note
import app.ouilearn.ui.res.study_more_reviews
import app.ouilearn.ui.res.study_more_reviews_note
import app.ouilearn.ui.res.study_mode_new
import app.ouilearn.ui.res.study_mode_new_short
import app.ouilearn.ui.res.study_mode_practice
import app.ouilearn.ui.res.study_mode_reviews
import app.ouilearn.ui.res.study_new_other
import app.ouilearn.ui.res.study_new_word
import app.ouilearn.ui.res.study_next_new
import app.ouilearn.ui.res.study_next_reviews
import app.ouilearn.ui.res.study_nothing_due
import app.ouilearn.ui.res.study_overview_fold
import app.ouilearn.ui.res.study_practice_done_body
import app.ouilearn.ui.res.study_practice_empty
import app.ouilearn.ui.res.study_practice_label
import app.ouilearn.ui.res.study_show_answer
import app.ouilearn.ui.res.study_sounds_like
import app.ouilearn.ui.res.study_type_answers
import app.ouilearn.ui.res.study_type_english
import app.ouilearn.ui.res.study_type_french
import app.ouilearn.ui.res.study_type_heard
import app.ouilearn.ui.res.study_wait_body
import app.ouilearn.ui.res.study_wait_later
import app.ouilearn.ui.res.study_wait_go
import app.ouilearn.ui.res.study_wait_title
import app.ouilearn.ui.res.today_due
import app.ouilearn.ui.res.today_goal_left
import app.ouilearn.ui.res.today_goal_met
import app.ouilearn.ui.res.today_goal_progress
import app.ouilearn.ui.res.verdict_accents
import app.ouilearn.ui.res.verdict_alternative
import app.ouilearn.ui.res.verdict_article
import app.ouilearn.ui.res.verdict_close
import app.ouilearn.ui.res.verdict_correct
import app.ouilearn.ui.res.verdict_gender
import app.ouilearn.ui.res.verdict_same_english
import app.ouilearn.ui.res.verdict_same_sound
import app.ouilearn.ui.res.verdict_typed_means
import app.ouilearn.ui.res.verdict_wrong
import app.ouilearn.ui.res.verdict_wrong_accents
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.animSpring
import app.ouilearn.ui.theme.screenSpring
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(
    topic: String?,
    mode: app.ouilearn.data.StudyMode = app.ouilearn.data.StudyMode.All,
    /** Opened to keep going after the day's cards: the session starts with the next batch past the day's limits. */
    more: Boolean = false,
    onClose: () -> Unit,
    onOpenEntry: (String) -> Unit,
    /** Opens another session in this one's place; true to start it with the next batch past the day's limits. */
    onStudyMode: (app.ouilearn.data.StudyMode, Boolean) -> Unit = { _, _ -> },
) {
    val vm = appViewModel(key = "study-$topic-${mode.name}-$more") {
        StudyViewModel(it.deck, it.deckReady, it.settings, it.sounds, it.speaker, it.stats, it.study, topic, mode, startWithMore = more)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    // A card has the session's overview beside it. The end of a session and the wait for a
    // learning step are pages of their own, with nothing to put there.
    CentredOverviewFrame(FocusWidth, overview = !state.finished && state.waitingUntil == null) { beside, column ->
        StudyPage(vm, topic, mode, beside, column, onClose, onOpenEntry, onStudyMode)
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
    onStudyMode: (StudyMode, Boolean) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var reportOpen by rememberSaveable { mutableStateOf(false) }
    val feedback = rememberFeedback()
    KeepScreenOn(state.settings.keepScreenOn)
    // With a keyboard, Ctrl Z takes back the last grade, like the undo button above.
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
    val todayCounts by remember { container.stats.today() }.collectAsStateWithLifecycle(null)
    val counts = todayCounts
    val both = counts != null && counts.dueNow > 0 && counts.newAvailable > 0
    // Once on screen the switch stays for the session. Going away when the last review was answered,
    // it moved the card and its buttons.
    var switchSeen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(both) { if (both) switchSeen = true }
    val switchShown = topic == null && !state.practice && !state.finished && !state.loading && state.waitingUntil == null &&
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
    // A phone has one line above the card, with the switch in its menu.
    val slim = !LocalWideLayout.current

    PageScaffold(
        topBar = { Column {
            val left = pluralStringResource(Res.plurals.cards_left, state.remaining, grouped(state.remaining))
            // With the switch below the bar, the mode is already on screen, and a free practice's cards say so themselves.
            val prefix = if (state.practice) (if (slim) null else stringResource(Res.string.study_mode_practice)) else if (switchShown && !slim) null else when (mode) {
                app.ouilearn.data.StudyMode.ReviewsOnly -> stringResource(Res.string.study_mode_reviews)
                app.ouilearn.data.StudyMode.NewOnly -> stringResource(Res.string.study_mode_new)
                app.ouilearn.data.StudyMode.All -> null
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
            val fewButtons = !LocalWideLayout.current
            val reports = reportButtonsOn()
            val actions: @Composable RowScope.() -> Unit = {
                // One tap between flipping the card and typing the answer, saved for next time too.
                if (!fewButtons) BarButton(stringResource(Res.string.study_type_answers), if (state.typing) "keyboard.fill" else "keyboard", { vm.setTyping(!state.typing) }, on = state.typing) {
                    Tip(stringResource(Res.string.study_type_answers)) {
                        androidx.compose.material3.IconToggleButton(
                            checked = state.typing,
                            onCheckedChange = vm::setTyping,
                        ) {
                            Icon(Icons.Outlined.Keyboard, contentDescription = stringResource(Res.string.study_type_answers))
                        }
                    }
                }
                BarButton(stringResource(Res.string.action_undo), "arrow.uturn.backward", vm::undo, enabled = state.canUndo) {
                    Tip(stringResource(Res.string.action_undo)) {
                        IconButton(onClick = vm::undo, enabled = state.canUndo) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = stringResource(Res.string.action_undo))
                        }
                    }
                }
                if (state.card != null) {
                    if (state.entry != null) {
                        if (reports && !fewButtons) {
                            BarButton(stringResource(Res.string.report_title), "flag", { reportOpen = true }) {
                                Tip(stringResource(Res.string.report_title)) {
                                    IconButton(onClick = { reportOpen = true }) {
                                        Icon(Icons.Outlined.Flag, contentDescription = stringResource(Res.string.report_title))
                                    }
                                }
                            }
                        }
                    }
                    val mix = state.settings.mixEasierWords
                    val sessions = if (switchShown && fewButtons) {
                        studyModes(counts.dueNow, counts.newAvailable).map { (option, label, count) ->
                            SessionChoice(stringResource(label) + " · " + grouped(count), option == mode, count > 0 || option == mode) { if (option != mode) onStudyMode(option, false) }
                        }
                    } else {
                        emptyList()
                    }
                    val menu = buildList {
                        sessions.forEach { add(NativeBarButton(it.label, "", it.enabled, it.chosen, it.onChoose)) }
                        if (fewButtons) {
                            add(NativeBarButton(stringResource(Res.string.study_type_answers), "keyboard", true, state.typing, { vm.setTyping(!state.typing) }))
                        }
                        add(NativeBarButton(stringResource(Res.string.flag_mastered_action), "checkmark.seal", true, false, { vm.flag(Flag.Mastered) }))
                        add(NativeBarButton(stringResource(Res.string.flag_shaky_action), "exclamationmark.triangle", true, false, { vm.flag(Flag.Shaky) }))
                        add(NativeBarButton(stringResource(Res.string.flag_ignored_action), "eye.slash", true, false, { vm.flag(Flag.Ignored) }))
                        add(NativeBarButton(stringResource(Res.string.action_open_entry), "book", true, false, { state.entry?.let { onOpenEntry(it.id) } }))
                        if (topic == null) {
                            add(NativeBarButton(stringResource(Res.string.settings_mix_easier), "", true, mix, { vm.setMixEasier(!mix) }))
                        }
                        if (fewButtons && reports && state.entry != null) {
                            add(NativeBarButton(stringResource(Res.string.report_title), "flag", true, false, { reportOpen = true }))
                        }
                    }
                    BarButton(stringResource(Res.string.action_more), "ellipsis.circle", {}, menu = menu) {
                        Box {
                            Tip(stringResource(Res.string.action_more)) {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(Res.string.action_more))
                                }
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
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
                                if (fewButtons) {
                                    MenuCheck(stringResource(Res.string.study_type_answers), state.typing) { menuOpen = false; vm.setTyping(!state.typing) }
                                }
                                if (topic == null) {
                                    MenuCheck(stringResource(Res.string.settings_mix_easier), mix) { menuOpen = false; vm.setMixEasier(!mix) }
                                }
                                if (fewButtons || topic == null) HorizontalDivider(Modifier.padding(vertical = Spacing.xs))
                                listOf(Res.string.flag_mastered_action to Flag.Mastered, Res.string.flag_shaky_action to Flag.Shaky, Res.string.flag_ignored_action to Flag.Ignored).forEach { (label, flag) ->
                                    DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = { menuOpen = false; vm.flag(flag) })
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
                            if (showCard) SessionLine(done, title)
                            return@TopAppBar
                        }
                        // The page's name and the count of cards change places as the overview opens and folds.
                        val effects = MaterialTheme.motionScheme
                        AnimatedContent(
                            targetState = panel,
                            transitionSpec = {
                                if (animate) fadeIn(effects.defaultEffectsSpec()) togetherWith fadeOut(effects.fastEffectsSpec())
                                else EnterTransition.None togetherWith ExitTransition.None
                            },
                            label = "study title",
                        ) { whole ->
                            // A smaller style than a screen title: the bar also holds four buttons, and at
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
                        StudyModeSwitch(mode, counts.dueNow, counts.newAvailable) { if (it != mode) onStudyMode(it, false) }
                    }
                }
            }
        } },
    ) { padding ->
        val today = todayCounts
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
            Box(Modifier.centredPage()) {
                // What the end of the day's cards offers: the rest of them in another session, or a few past
                // the day's limits. Topic sessions and free practice end as they are.
                val plain = topic == null && !state.practice
                val onward = if (plain && today != null) onwardFrom(mode, today, state.noMore) else Onward()
                val onMore: () -> Unit = {
                    val elsewhere = onward.extraIn
                    if (elsewhere != null) onStudyMode(elsewhere, true) else vm.more()
                }
                val goalDay = today.takeUnless { state.practice }
                when {
                    state.loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    state.finished -> {
                        // Confetti for the first finish only: each batch asked for after it ends quietly.
                        val first = remember { finishes == 0 }
                        LaunchedEffect(Unit) { finishes++ }
                        Finished(
                            state.reviewed,
                            mode,
                            state.practice,
                            dayQueue = plain,
                            celebrations = state.settings.celebrations && state.celebration == null && first,
                            hapticsEnabled = state.settings.haptics,
                            goalDay = goalDay,
                            dailyGoal = state.settings.dailyGoal,
                            onward = onward,
                            onClose = onClose,
                            onNext = { onStudyMode(it, false) },
                            onMore = onMore,
                            words = { SessionWords(state, onOpenEntry) },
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
                        words = { SessionWords(state, onOpenEntry) },
                    )
                    else -> StudyCardMenu(state, vm, onOpenEntry) { CardView(state, vm, afloat = column.isSpecified, underSwitch = switchShown && !panel && !slim, onFoot = { footLine = it }) }
                }
                state.celebration?.let { c ->
                    val haptics = rememberHaptics(state.settings.haptics)
                    LaunchedEffect(c) { haptics.confirm() }
                    if (state.settings.celebrations) Confetti(trigger = c)
                    // An end screen says the goal is reached in its own panel, and a banner would sit on its heading.
                    if (goalDay != null && !state.loading && (state.finished || state.waitingUntil != null)) {
                        LaunchedEffect(c) {
                            delay(4_000)
                            vm.dismissCelebration()
                        }
                    } else {
                        CelebrationBanner(
                            c,
                            left = if (state.card != null) state.remaining else 0,
                            onDismiss = vm::dismissCelebration,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    }
                }
            }
            if (showCard) {
                Overview(beside, level = { footLine }) {
                    // One child, so the panel's own spacing doesn't come between the parts that fold away.
                    Column {
                        StudyOverview(
                            left = state.remaining,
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
        modifier = Modifier.semantics { toggleableState = androidx.compose.ui.state.ToggleableState(on) },
    )
}

/** How far the session is, in the top bar of a narrow page: a bar and how many cards are [left]. */
@Composable
private fun SessionLine(done: Float, left: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        LinearProgressIndicator(
            progress = springProgress(done),
            modifier = Modifier.weight(1f).clearAndSetSemantics {},
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            drawStopIndicator = {},
        )
        Text(left, style = MaterialTheme.typography.labelLarge, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            studyModes(counts.dueNow, counts.newAvailable).forEach { (option, label, count) ->
                                OverviewPlace(
                                    stringResource(label),
                                    open = option == mode,
                                    count = count,
                                    enabled = count > 0 || option == mode,
                                    role = Role.RadioButton,
                                    onClick = { onMode(option) },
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

/** The session's three choices with their names and how many cards each holds today. */
private fun studyModes(due: Int, fresh: Int): List<Triple<StudyMode, StringResource, Int>> = listOf(
    Triple(StudyMode.All, Res.string.study_mode_all, due + fresh),
    Triple(StudyMode.ReviewsOnly, Res.string.today_due, due),
    Triple(StudyMode.NewOnly, Res.string.study_mode_new_short, fresh),
)

/**
 * The day's goal is reached. With cards still [left] in the session, it also says that stopping
 * here or going on are both fine. The end screens have [GoalPanel] instead.
 */
@Composable
private fun CelebrationBanner(c: Celebration, left: Int, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(c) {
        delay(if (left > 0) 6_000 else 4_000)
        onDismiss()
    }
    Surface(
        onClick = onDismiss,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = MaterialTheme.shapes.large,
        shadowElevation = 4.dp,
        modifier = modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(Res.string.celebrate_goal), style = MaterialTheme.typography.titleMedium)
            if (c.streak > 1) {
                Text(
                    if (c.record) stringResource(Res.string.celebrate_record) + " · " + pluralStringResource(Res.plurals.celebrate_streak, c.streak, grouped(c.streak))
                    else pluralStringResource(Res.plurals.celebrate_streak, c.streak, grouped(c.streak)),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (left > 0) {
                Text(
                    pluralStringResource(Res.plurals.celebrate_more, left, left),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * What an end screen offers besides stopping: the rest of the day's cards when the session took
 * only a part ([next]), or cards past the day's limits ([extra]). Those join this session, unless
 * they belong in another one ([extraIn]).
 */
private data class Onward(val next: Pair<StudyMode, Int>? = null, val extra: Extra = Extra(), val extraIn: StudyMode? = null)

private fun onwardFrom(mode: StudyMode, today: TodayProgress, noMore: Boolean): Onward {
    val next = when (mode) {
        // The whole queue rather than new cards only, so the cards in their steps come back in it.
        StudyMode.ReviewsOnly -> today.newAvailable.takeIf { it > 0 }?.let { StudyMode.All to it }
        StudyMode.NewOnly -> today.dueReady.takeIf { it > 0 }?.let { StudyMode.ReviewsOnly to it }
        StudyMode.All -> null
    }
    if (next != null || noMore) return Onward(next)
    val here = today.more(mode)
    if (!here.none) return Onward(extra = here)
    if (mode == StudyMode.ReviewsOnly) {
        val all = today.more(StudyMode.All)
        if (!all.none) return Onward(extra = all, extraIn = StudyMode.All)
    }
    return Onward()
}

private val END_BUTTON = Modifier.fillMaxWidth().heightIn(min = 52.dp)

/**
 * The day's goal on an end screen, as Today's panel shows it: reached, with the streak, or how many
 * cards it still takes, over the same bar.
 */
@Composable
private fun GoalPanel(today: TodayProgress, dailyGoal: Int, modifier: Modifier = Modifier) {
    val goal = dailyGoal.coerceAtLeast(1)
    val met = today.streak.goalMetToday
    val streak = today.streak.current
    val text = when {
        met && streak > 1 -> stringResource(Res.string.today_goal_met) + " · " + pluralStringResource(Res.plurals.celebrate_streak, streak, grouped(streak))
        met -> stringResource(Res.string.today_goal_met)
        else -> (goal - today.reviewedToday).coerceAtLeast(1).let { pluralStringResource(Res.plurals.today_goal_left, it, grouped(it)) }
    }
    val reviewed = pluralStringResource(Res.plurals.today_goal_progress, goal, grouped(today.reviewedToday), grouped(goal))
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Spacing.l, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.LocalFireDepartment,
                    contentDescription = null,
                    tint = if (met) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(Spacing.s))
                // Announced, as the banner is during a session.
                Text(text, style = MaterialTheme.typography.titleSmall, modifier = if (met) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)
            }
            LinearProgressIndicator(
                progress = springProgress(today.reviewedToday.toFloat() / goal),
                modifier = Modifier.fillMaxWidth().height(6.dp).semantics { contentDescription = reviewed },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

/** The buttons that carry on from an end screen. */
@Composable
private fun OnwardButtons(onward: Onward, onNext: (StudyMode) -> Unit, onMore: () -> Unit) {
    onward.next?.let { (nextMode, count) ->
        FilledTonalButton(onClick = { onNext(nextMode) }, shapes = pressShapes(), modifier = END_BUTTON) {
            Text(
                pluralStringResource(
                    if (nextMode == StudyMode.ReviewsOnly) Res.plurals.study_next_reviews else Res.plurals.study_next_new,
                    count,
                    count,
                ),
                textAlign = TextAlign.Center,
            )
        }
    }
    val extra = onward.extra
    if (!extra.none) {
        val reviews = extra.reviews > 0
        val count = if (reviews) extra.reviews else extra.fresh
        FilledTonalButton(onClick = onMore, shapes = pressShapes(), modifier = END_BUTTON) {
            Text(
                pluralStringResource(if (reviews) Res.plurals.study_more_reviews else Res.plurals.study_more_new, count, count),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Says what the extra cards are, under the buttons: they go past a limit the learner set. */
@Composable
private fun OnwardNote(onward: Onward) {
    if (onward.extra.none) return
    Text(
        stringResource(if (onward.extra.reviews > 0) Res.string.study_more_reviews_note else Res.string.study_more_new_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/**
 * Only cards in their learning steps are left, and none is due yet. The learner can go through them
 * now, carry on with other cards while they wait, or stop; the next one shows by itself when due.
 */
@Composable
private fun Waiting(
    until: Long,
    left: Int,
    goalDay: TodayProgress?,
    dailyGoal: Int,
    onward: Onward,
    onStudyNow: () -> Unit,
    onNext: (StudyMode) -> Unit,
    onMore: () -> Unit,
    onClose: () -> Unit,
    words: @Composable () -> Unit,
) {
    var now by remember { mutableLongStateOf(nowMillis()) }
    LaunchedEffect(until) {
        while (true) {
            now = nowMillis()
            delay(1_000)
        }
    }
    val seconds = ((until - now) / 1000).coerceAtLeast(0)
    EndPage(
        foot = {
            Button(onClick = onStudyNow, shapes = pressShapes(), modifier = END_BUTTON) {
                Text(pluralStringResource(Res.plurals.study_wait_go, left), textAlign = TextAlign.Center)
            }
            OnwardButtons(onward, onNext, onMore)
            OutlinedButton(onClick = onClose, shapes = pressShapes(), modifier = END_BUTTON) {
                Text(stringResource(Res.string.study_wait_later))
            }
            OnwardNote(onward)
        },
    ) {
        Column(Modifier.entrance(rememberEntrance(0)), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(Res.string.study_wait_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Spacing.s))
            Text(
                pluralStringResource(Res.plurals.study_wait_body, left, left, "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        goalDay?.let { GoalPanel(it, dailyGoal, Modifier.entrance(rememberEntrance(1))) }
        words()
    }
}

/** What the session was about: the words met for the first time, then the ones that slipped. Each opens its page. */
@Composable
private fun SessionWords(state: StudyUiState, onOpenEntry: (String) -> Unit) {
    @Composable
    fun items(entries: List<Entry>) = entries.map {
        ReviewItem(AnnotatedString(fr(it.headwordFor(state.settings))), it.en.take(PROMPT_GLOSSES).map { gloss -> en(gloss) }.joinToString("; "), onOpen = { onOpenEntry(it.id) })
    }
    Column(Modifier.entrance(rememberEntrance(2)), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
        ReviewList(stringResource(Res.string.study_done_met), items(state.metWords))
        ReviewList(stringResource(Res.string.gender_to_review), items(state.slippedWords))
    }
}

@Composable
private fun Finished(
    reviewed: Int,
    mode: app.ouilearn.data.StudyMode,
    practice: Boolean,
    /** The session was the day's own queue, not a topic's or free practice. */
    dayQueue: Boolean,
    celebrations: Boolean,
    hapticsEnabled: Boolean,
    goalDay: TodayProgress?,
    dailyGoal: Int,
    onward: Onward,
    onClose: () -> Unit,
    onNext: (StudyMode) -> Unit,
    onMore: () -> Unit,
    words: @Composable () -> Unit,
) {
    // A check mark that springs into place above the summary, with confetti when cards were completed.
    // Once per session: turning the device shows the summary in place, without a second buzz.
    val animate = LocalAnimations.current
    var played by rememberSaveable { mutableStateOf(false) }
    val badge = remember { Animatable(if (animate && !played) 0f else 1f) }
    val bounce = animSpring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
    val haptics = rememberHaptics(hapticsEnabled)
    LaunchedEffect(Unit) {
        if (!played) {
            if (reviewed > 0) haptics.confirm()
            badge.animateTo(1f, bounce)
        }
        played = true
    }
    val titleRes = when {
        reviewed == 0 -> Res.string.study_done_title
        mode == app.ouilearn.data.StudyMode.ReviewsOnly -> Res.string.study_done_reviews
        mode == app.ouilearn.data.StudyMode.NewOnly -> Res.string.study_done_new
        dayQueue -> Res.string.study_done_today
        else -> Res.string.study_done_title
    }
    Box(Modifier.fillMaxSize()) {
        if (reviewed > 0 && celebrations) {
            Confetti(trigger = "study-finished-${mode.name}-$reviewed")
        }
        EndPage(
            foot = {
                Button(onClick = onClose, shapes = pressShapes(), modifier = END_BUTTON) { Text(stringResource(Res.string.action_done)) }
                OnwardButtons(onward, onNext, onMore)
                OnwardNote(onward)
            },
        ) {
            Icon(
                Icons.Outlined.TaskAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp).graphicsLayer {
                    scaleX = badge.value
                    scaleY = badge.value
                    alpha = badge.value.coerceIn(0f, 1f)
                },
            )
            Column(Modifier.entrance(rememberEntrance(0)), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(titleRes), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Spacer(Modifier.height(Spacing.s))
                Text(
                    when {
                        practice && reviewed == 0 -> stringResource(Res.string.study_practice_empty)
                        practice -> pluralStringResource(Res.plurals.study_practice_done_body, reviewed, reviewed)
                        reviewed == 0 -> stringResource(Res.string.study_nothing_due)
                        else -> pluralStringResource(Res.plurals.study_done_body, reviewed, grouped(reviewed))
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            goalDay?.let { GoalPanel(it, dailyGoal, Modifier.entrance(rememberEntrance(1))) }
            words()
        }
    }
}

/**
 * The card's right-click menu on the desktop: the same marks as the ⋮ menu, the word's page, and,
 * once the answer shows, the French to copy. Before that, copying could give the answer away.
 */
@Suppress("DEPRECATION")
@Composable
private fun StudyCardMenu(state: StudyUiState, vm: StudyViewModel, onOpenEntry: (String) -> Unit, content: @Composable () -> Unit) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val mastered = stringResource(Res.string.flag_mastered_action)
    val shaky = stringResource(Res.string.flag_shaky_action)
    val ignored = stringResource(Res.string.flag_ignored_action)
    val open = stringResource(Res.string.action_open_entry)
    val copy = stringResource(Res.string.word_copy_french)
    val current by androidx.compose.runtime.rememberUpdatedState(state)
    app.ouilearn.ui.components.RightClickMenu(
        actions = {
            val entry = current.entry ?: return@RightClickMenu emptyList()
            buildList {
                add(app.ouilearn.ui.components.MenuAction(mastered) { vm.flag(Flag.Mastered) })
                add(app.ouilearn.ui.components.MenuAction(shaky) { vm.flag(Flag.Shaky) })
                add(app.ouilearn.ui.components.MenuAction(ignored) { vm.flag(Flag.Ignored) })
                add(app.ouilearn.ui.components.MenuAction(open) { onOpenEntry(entry.id) })
                if (current.revealed) {
                    add(app.ouilearn.ui.components.MenuAction(copy) { clipboard.setText(androidx.compose.ui.text.AnnotatedString(entry.term)) })
                }
            }
        },
        content = content,
    )
}

@Composable
private fun CardView(state: StudyUiState, vm: StudyViewModel, afloat: Boolean, underSwitch: Boolean, onFoot: (Float?) -> Unit) {
    val entry = state.entry ?: return
    val card = state.card ?: return
    val settings = state.settings
    val haptics = rememberHaptics(settings.haptics)
    val animate = LocalAnimations.current
    // With a keyboard, Space or Enter shows the answer and 1 to 4 grade it. While an answer is being
    // typed the keys stay in the field.
    KeyHandler { event ->
        if (!event.isPlainPress()) return@KeyHandler false
        if (!state.revealed) {
            val show = !state.asksTyping && (event.key == Key.Spacebar || event.key == Key.Enter || event.key == Key.NumPadEnter)
            if (show) vm.reveal()
            return@KeyHandler show
        }
        val rating = when (event.key) {
            Key.One, Key.NumPad1 -> Rating.Again
            Key.Two, Key.NumPad2 -> Rating.Hard
            Key.Three, Key.NumPad3 -> Rating.Good
            Key.Four, Key.NumPad4 -> Rating.Easy
            else -> return@KeyHandler false
        }
        if (state.saving) return@KeyHandler true
        haptics.answer(rating != Rating.Again)
        vm.grade(rating)
        true
    }
    // A typed answer gets the same right-or-wrong vibration as an answer in a lesson, once: not
    // again when the card comes back on screen after the word's page or a rotation.
    val verdict = state.answer?.verdict
    var buzzed by rememberSaveable(state.cardToken) { mutableStateOf(false) }
    LaunchedEffect(card.entryId, card.direction, verdict) {
        if (verdict != null && !buzzed) {
            buzzed = true
            haptics.answer(verdict.countsAsRight())
        }
    }
    // Each card slides in once and starts at the top, also when the same card comes straight back;
    // turning the device keeps it where it was.
    var settled by rememberSaveable { mutableLongStateOf(-1L) }
    val enter = remember(state.cardToken) { Animatable(if (animate && settled != state.cardToken) 0f else 1f) }
    val scroll = rememberScrollState()
    val motion = MaterialTheme.motionScheme
    val speed = LocalAnimationSpeed.current
    LaunchedEffect(state.cardToken) {
        if (settled != state.cardToken) scroll.scrollTo(0)
        settled = state.cardToken
        enter.animateTo(1f, motion.defaultSpatialSpec())
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScrollCueBox(
            state = scroll,
            fadeColor = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = enter.value.coerceIn(0f, 1f)
                    translationX = (1f - enter.value) * 32.dp.toPx()
                },
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CardLead(state, scroll, least = if (afloat && underSwitch) 0.dp else if (state.easier) 8.dp else 24.dp)
                if (state.easier) {
                    EasierWordLabel(onKnown = { vm.flag(Flag.Mastered) }, onStop = { vm.setMixEasier(false) })
                    Spacer(Modifier.height(8.dp))
                }
                if (state.practice) {
                    // Said on every card, so a learner who forgot turning the setting off isn't surprised.
                    Text(
                        stringResource(Res.string.study_practice_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (state.newWord && !state.easier) {
                    Tag(
                        stringResource(if (entry.type == EntryType.Word) Res.string.study_new_word else Res.string.study_new_other),
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                when (card.direction) {
                    Direction.Recognition -> Headword(entry, settings, vm::speak)
                    Direction.Production -> ProductionPrompt(entry, settings)
                    Direction.Listening -> ListeningPrompt(
                        key = "${card.entryId}/${state.cardToken}",
                        revealed = state.revealed,
                        word = { Headword(entry, settings, vm::speak) },
                        onPlay = { vm.speak(entry.headwordFor(settings)) },
                        soundsLike = state.soundsLike,
                        sameSpelling = state.sameSpelling,
                        pos = entry.pos,
                    )
                }
                Spacer(Modifier.height(24.dp))

                if (state.asksTyping && !state.revealed) {
                    TypedAnswer(state, vm)
                }

                AnimatedVisibility(
                    visible = state.revealed,
                    enter = if (animate) fadeIn(motion.defaultEffectsSpec()) + expandVertically(screenSpring(speed, IntSize.VisibilityThreshold)) else EnterTransition.None,
                    exit = ExitTransition.None,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        state.answer?.let {
                            val matched = if (it.verdict == Verdict.MissingArticle) Articles.withArticle(entry, settings.region) else it.matched
                            VerdictBanner(it.verdict, matched, state.typed, sentence = entry.termFor(settings.region).takeIf { entry.type == EntryType.Sentence }, accentsOnly = it.accentsOnly, typedWord = state.typedWord)
                        }
                        if (card.direction == Direction.Production) {
                            Headword(entry, settings, vm::speak)
                            Spacer(Modifier.height(16.dp))
                        }
                        EntryDetails(
                            entry, settings, vm::speak, Modifier.fillMaxWidth(),
                            note = state.note,
                            // The card asked with the first ones.
                            meanings = if (card.direction == Direction.Production) entry.en.drop(PROMPT_GLOSSES) else entry.en,
                            centred = true,
                            // The answer above already said it.
                            differences = state.typedWord?.difference == null,
                        )
                        NoteButton(state.note, entry.id, vm::saveNote)
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }

        if (state.revealed || !state.asksTyping) {
            val buttons: @Composable () -> Unit = {
                if (!state.revealed) {
                    Button(onClick = vm::reveal, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text(stringResource(Res.string.study_show_answer))
                        ShortcutHint(
                            stringResource(Res.string.key_space),
                            Modifier.padding(start = 12.dp),
                            color = LocalContentColor.current.copy(alpha = 0.75f),
                        )
                    }
                } else {
                    RatingBar(state) { rating ->
                        haptics.answer(rating != Rating.Again)
                        vm.grade(rating)
                    }
                }
            }
            if (afloat) {
                // A phone on its side has little height for the card, so there the buttons keep the room the bar
                // gave them. A window with the panel beside them keeps the margin the folded panel is level with.
                val foot = if (tabletScreen() || cornerOverview()) FOOT_MARGIN else FOOT_MARGIN_SHORT
                // A shaded bar under a column in the middle of the page stops short of the screen's
                // edges and looks cut off. The buttons stand on the page, in line with the card's text.
                // They stand a little clear of the foot, so the folded overview beside them can be level with
                // them, and as clear of the card, which fades out above them when it is longer than the page.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = foot)
                        .onGloballyPositioned { onFoot(it.boundsInRoot().center.y) },
                ) {
                    buttons()
                }
                DisposableEffect(Unit) { onDispose { onFoot(null) } }
            } else {
                Surface(tonalElevation = 2.dp) {
                    FootOfPage()
                    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp)) { buttons() }
                }
            }
        }
    }
}

/** How much of the page's height stands above a card that is waiting to be turned over. */
private const val CARD_LEAD = 0.2f
private val CARD_LEAD_MOST = 180.dp

/**
 * The room above a card's word. A card with only its question stands down the page, where the eyes
 * rest, and moves up to the [least] room as its answer opens. One that is typed keeps to the top,
 * clear of the keyboard.
 */
@Composable
private fun CardLead(state: StudyUiState, scroll: ScrollState, least: Dp) {
    val page = with(LocalDensity.current) { scroll.viewportSize.toDp() }
    val target = if (state.revealed || state.asksTyping) least else maxOf(least, minOf(page * CARD_LEAD, CARD_LEAD_MOST))
    val spec: AnimationSpec<Dp> = if (LocalAnimations.current) screenSpring(LocalAnimationSpeed.current, Dp.VisibilityThreshold) else snap()
    // The next card comes in at its place. One on screen moves as it is turned over, and as the panel beside it folds.
    val lead = remember(state.cardToken) { Animatable(target, Dp.VectorConverter) }
    LaunchedEffect(target) {
        if (state.revealed || state.asksTyping) lead.animateTo(target, spec) else lead.snapTo(target)
    }
    Spacer(Modifier.height(lead.value))
}

/**
 * Adds or changes the learner's note on the word once its answer is shown, the same note the word's
 * page keeps. The note shows above, under "My note", as soon as it's saved.
 */
@Composable
private fun NoteButton(note: String?, entryId: String, onSave: (String) -> Unit) {
    var open by rememberSaveable(entryId) { mutableStateOf(false) }
    TextButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(if (note == null) Res.string.study_add_note else Res.string.study_edit_note))
    }
    if (open) {
        var draft by rememberSaveable(entryId) { mutableStateOf(note.orEmpty()) }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { val _ = runCatching { focus.requestFocus() } }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(Res.string.section_my_note)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    placeholder = { Text(stringResource(Res.string.note_hint)) },
                    minLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        open = false
                        onSave(draft)
                    },
                    enabled = draft.trim() != note.orEmpty(),
                ) { Text(stringResource(Res.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(Res.string.action_cancel)) }
            },
        )
    }
}

/**
 * The front of a listening card: the French is played when the card comes up, and again on the big
 * button. Without sound (no French voice, or somewhere quiet) the learner can read the word instead;
 * the meaning still waits for the answer. Once answered, the written word takes the button's place.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListeningPrompt(
    key: String,
    revealed: Boolean,
    word: @Composable () -> Unit,
    onPlay: () -> Unit,
    soundsLike: SoundsLike?,
    sameSpelling: Boolean,
    pos: String?,
) {
    var shown by rememberSaveable(key) { mutableStateOf(false) }
    if (revealed || shown) {
        word()
        // Hearing « vert », the learner may have thought of « verre »: the answer names the others.
        if (revealed && soundsLike != null && soundsLike.like.isNotEmpty()) {
            Text(
                stringResource(Res.string.study_sounds_like, soundsLike.like.map { fr(it) }.joinToString(", ")),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(Res.string.study_listening_prompt),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        // A word with a homophone can't be told by ear alone, and neither can « avoir » the noun from
        // the verb, so the prompt says so and gives the part of speech to go on.
        if (soundsLike != null || sameSpelling) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.study_listening_homophone),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                pos?.let { PosTag(it) }
            }
        }
        FilledTonalIconButton(onClick = onPlay, modifier = Modifier.size(88.dp)) {
            Icon(
                Icons.AutoMirrored.Outlined.VolumeUp,
                contentDescription = stringResource(Res.string.study_listening_play),
                modifier = Modifier.size(40.dp),
            )
        }
        TextButton(onClick = { shown = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.study_listening_show_word))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductionPrompt(entry: Entry, settings: Settings) {
    val style = MaterialTheme.typography.headlineMedium
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // The first meanings only: a list that runs to a watering can's nozzle makes a guessing game.
        // The rest are on the back with the answer.
        Text(
            entry.en.take(PROMPT_GLOSSES).joinToString("; ") { en(it) },
            style = style.copy(
                fontSize = style.fontSize * settings.cardTextScale,
                lineHeight = style.lineHeight * settings.cardTextScale,
            ),
            textAlign = TextAlign.Center,
        )
        // A long part of speech (« loc. impersonnelle · impersonal phrase ») wraps rather than running off a phone.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                typeLabel(entry.type),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Says whether "patient" wants the noun or the adjective.
            entry.pos?.let { PosTag(it) }
            val register = entry.registerFor(settings.region)
            if (settings.showRegister && register != Register.Neutral) RegisterTag(register)
            RegionTag(entry.regionFor(settings.region))
        }
        Text(
            stringResource(Res.string.study_in_french),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** How many meanings an English to French card asks with. */
private const val PROMPT_GLOSSES = 2

@Composable
private fun TypedAnswer(state: StudyUiState, vm: StudyViewModel) {
    val production = state.card?.direction == Direction.Production
    // Typing a listening card means writing down the French that was heard.
    val french = production || state.card?.direction == Direction.Listening
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // Each new card puts the cursor in the answer field, so the keyboard is ready without a tap.
    val focus = remember { FocusRequester() }
    LaunchedEffect(state.card?.entryId, state.card?.direction, state.cardToken) {
        val _ = runCatching { focus.requestFocus() }
    }
    // Kept with its cursor, so an accent button types at the cursor and the next letter goes after it.
    var field by remember(state.card?.entryId, state.card?.direction, state.cardToken) {
        mutableStateOf(TextFieldValue(state.typed, TextRange(state.typed.length)))
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = field,
            onValueChange = {
                field = it
                vm.onTyped(it.text)
            },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            singleLine = true,
            label = {
                Text(
                    stringResource(
                        when {
                            production -> Res.string.study_type_french
                            french -> Res.string.study_type_heard
                            else -> Res.string.study_type_english
                        },
                    ),
                )
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
                hintLocales = LocaleList(if (!french) "en" else if (state.settings.region == Region.Quebec) "fr-CA" else "fr-FR"),
            ),
            keyboardActions = KeyboardActions(onDone = {
                keyboard?.hide()
                vm.check()
            }),
        )
        if (french) {
            app.ouilearn.ui.components.FrenchAccentBar(
                onInsert = { accent ->
                    field = app.ouilearn.ui.components.insertAccent(field, accent)
                    vm.onTyped(field.text)
                },
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                keyboard?.hide()
                vm.reveal()
            }) {
                Text(stringResource(Res.string.study_show_answer))
            }
            Button(
                onClick = {
                    keyboard?.hide()
                    vm.check()
                },
                shapes = pressShapes(),
                modifier = Modifier.weight(1f),
                enabled = state.typed.isNotBlank(),
            ) {
                Text(stringResource(Res.string.study_check))
            }
        }
    }
}

@Composable
private fun VerdictBanner(verdict: Verdict, matched: String?, typed: String, sentence: String? = null, accentsOnly: Boolean = false, typedWord: TypedWord? = null) {
    val good = verdict.countsAsRight()
    // The answer as the card shows it; what was typed stays as typed.
    val answer = fr(matched.orEmpty())
    val text = when (verdict) {
        Verdict.Correct -> stringResource(Res.string.verdict_correct)
        Verdict.CorrectWithAccentSlip -> stringResource(Res.string.verdict_accents, answer)
        Verdict.WrongGender -> stringResource(Res.string.verdict_gender)
        Verdict.MissingArticle -> stringResource(Res.string.verdict_article, answer)
        Verdict.Alternative -> stringResource(Res.string.verdict_alternative, answer)
        Verdict.SameEnglish -> stringResource(Res.string.verdict_same_english, answer)
        Verdict.SameSound -> stringResource(Res.string.verdict_same_sound, answer)
        Verdict.Close -> stringResource(Res.string.verdict_close, answer)
        Verdict.Wrong -> if (accentsOnly) stringResource(Res.string.verdict_wrong_accents, answer) else stringResource(Res.string.verdict_wrong)
    }
    Surface(
        color = verdictContainer(good),
        contentColor = verdictInk(good),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).entrance(rememberArrival(), rise = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VerdictIcon(good)
                Text(text, style = MaterialTheme.typography.bodyLarge)
            }
            // What was typed stays visible, so the learner can compare it with the answer below.
            if (verdict != Verdict.Correct && typed.isNotBlank()) {
                val answered = stringResource(Res.string.mistakes_you_answered, typed.trim())
                // In a sentence, the words that differ from the card's are underlined, so ten words
                // don't have to be compared by eye.
                val marks = if (sentence == null || verdict.countsAsRight()) emptyList() else SentenceDiff.typed(typed, matched ?: sentence)
                Text(markWords(answered, typed.trim(), marks), style = MaterialTheme.typography.bodyMedium)
            }
            typedWord?.let {
                val about = it.difference?.let { line -> fr(line) }
                    ?: stringResource(Res.string.verdict_typed_means, fr(it.term), en(it.meanings.joinToString(", ")))
                Text(about, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** [text] with the words of [marks] that didn't match, found in order inside [typed], in bold and underlined. */
private fun markWords(text: String, typed: String, marks: List<DiffWord>): androidx.compose.ui.text.AnnotatedString =
    androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        var at = text.indexOf(typed).coerceAtLeast(0)
        for (word in marks) {
            val start = text.indexOf(word.text, at)
            if (start < 0) break
            if (!word.matched) {
                addStyle(
                    androidx.compose.ui.text.SpanStyle(
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                    ),
                    start,
                    start + word.text.length,
                )
            }
            at = start + word.text.length
        }
    }

@Composable
private fun RatingBar(state: StudyUiState, onRate: (Rating) -> Unit) {
    val suggested = when (state.answer?.verdict) {
        null -> null
        Verdict.Correct, Verdict.SameSound -> Rating.Good
        Verdict.CorrectWithAccentSlip, Verdict.Alternative, Verdict.SameEnglish, Verdict.Close, Verdict.MissingArticle -> Rating.Hard
        Verdict.WrongGender, Verdict.Wrong -> Rating.Again
    }
    val keys = LocalShowShortcuts.current
    val names = Rating.entries.map { rating ->
        stringResource(
            when (rating) {
                Rating.Again -> Res.string.rate_again
                Rating.Hard -> Res.string.rate_hard
                Rating.Good -> Res.string.rate_good
                Rating.Easy -> Res.string.rate_easy
            },
        )
    }
    val labels = Rating.entries.map { rating -> if (keys) "${rating.grade}  ${names[rating.ordinal]}" else names[rating.ordinal] }
    // What a screen reader says for each button: the interval in words, not "3 d", and no key number.
    val spoken = Rating.entries.map { rating ->
        val interval = state.intervals[rating]?.takeIf { state.settings.showIntervals }
        if (interval == null) names[rating.ordinal] else stringResource(Res.string.rate_spoken, names[rating.ordinal], spokenInterval(interval))
    }
    val suggestedLabel = stringResource(Res.string.rate_suggested)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // A long label (French, large text) shrinks rather than clips, and the other three shrink
        // with it. At the largest system text sizes the four don't fit side by side even at their
        // smallest, and the buttons go two and two.
        val padding = ButtonDefaults.TextButtonContentPadding
        val direction = LocalLayoutDirection.current
        val style = MaterialTheme.typography.labelLarge
        val width = maxWidth
        fun room(inARow: Int): Dp =
            (width - RATING_GAP * (inARow - 1)) / inARow - padding.calculateStartPadding(direction) - padding.calculateEndPadding(direction) - 1.dp
        val inARow = if (labelsFit(labels, room(labels.size), style)) labels.size else 2
        val labelSize = sharedLabelSize(labels, room(inARow), style)
        Column(verticalArrangement = Arrangement.spacedBy(RATING_GAP)) {
            Rating.entries.chunked(inARow).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RATING_GAP)) {
                    row.forEach { rating ->
                        // The colour shows which rating the typed answer suggests; a screen reader is told in words.
                        val isSuggested = rating == suggested
                        val colors = if (isSuggested || (suggested == null && rating == Rating.Good)) {
                            ButtonDefaults.buttonColors()
                        } else if (rating == Rating.Again) {
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        } else {
                            ButtonDefaults.filledTonalButtonColors()
                        }
                        Button(
                            onClick = { onRate(rating) },
                            enabled = !state.saving,
                            shapes = pressShapes(),
                            colors = colors,
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp).semantics {
                                if (isSuggested) stateDescription = suggestedLabel
                            },
                            contentPadding = padding,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clearAndSetSemantics { contentDescription = spoken[rating.ordinal] },
                            ) {
                                Text(labels[rating.ordinal], fontSize = labelSize, maxLines = 1)
                                if (state.settings.showIntervals) {
                                    state.intervals[rating]?.let {
                                        Text(
                                            formatInterval(it),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.Unspecified,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val RATING_GAP = 8.dp

/** Above and below the buttons under the card where they stand on the page of a wide screen. */
private val FOOT_MARGIN = 32.dp

/** The same on a screen shorter than a tablet's, such as a phone on its side: the shaded bar's own padding. */
private val FOOT_MARGIN_SHORT = 12.dp

/**
 * Marks a card that is an easier word mixed in to check the learner knows it. Tapping it explains
 * why it's there and offers to stop mixing them in, without leaving the session.
 */
@Composable
private fun EasierWordLabel(onKnown: () -> Unit, onStop: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        androidx.compose.material3.AssistChip(
            onClick = { open = true },
            label = { Text(stringResource(Res.string.study_easier_label)) },
            leadingIcon = {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    modifier = Modifier.size(androidx.compose.material3.AssistChipDefaults.IconSize),
                )
            },
        )
        // Settles the word in both directions with one tap, without turning the card.
        androidx.compose.material3.AssistChip(
            onClick = onKnown,
            label = { Text(stringResource(Res.string.flag_mastered_action)) },
            leadingIcon = {
                Icon(
                    Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(androidx.compose.material3.AssistChipDefaults.IconSize),
                )
            },
        )
    }
    if (open) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(Res.string.study_easier_title)) },
            text = { Text(stringResource(Res.string.study_easier_body)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { open = false }) { Text(stringResource(Res.string.study_easier_keep)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { open = false; onStop() }) { Text(stringResource(Res.string.study_easier_stop)) }
            },
        )
    }
}

/**
 * All, reviews only or new cards only, each with how many are waiting today, in the same connected
 * group as Learn's sections. Read out as radio buttons: it picks what the session holds.
 */
@Composable
private fun StudyModeSwitch(
    mode: app.ouilearn.data.StudyMode,
    due: Int,
    fresh: Int,
    onMode: (app.ouilearn.data.StudyMode) -> Unit,
) {
    val modes = listOf(app.ouilearn.data.StudyMode.All, app.ouilearn.data.StudyMode.ReviewsOnly, app.ouilearn.data.StudyMode.NewOnly)
    val choices = modes.map { option ->
        val (label, icon, count) = when (option) {
            app.ouilearn.data.StudyMode.All -> Triple(Res.string.study_mode_all, Icons.Outlined.Style, due + fresh)
            app.ouilearn.data.StudyMode.ReviewsOnly -> Triple(Res.string.today_due, Icons.Outlined.Replay, due)
            app.ouilearn.data.StudyMode.NewOnly -> Triple(Res.string.study_mode_new_short, Icons.Outlined.AutoAwesome, fresh)
        }
        ConnectedChoice(stringResource(label), icon, count, enabled = count > 0 || option == mode)
    }
    ConnectedChoices(
        choices = choices,
        selected = modes.indexOf(mode),
        onSelect = { onMode(modes[it]) },
        padding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 8.dp),
        role = Role.RadioButton,
    )
}
