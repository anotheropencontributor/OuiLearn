/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.study

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.R
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.Settings
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.feedback.Feedback
import app.ouilearn.ui.components.Confetti
import app.ouilearn.ui.components.EntryDetails
import app.ouilearn.ui.components.Headword
import app.ouilearn.ui.components.IconBadge
import app.ouilearn.ui.components.RegionTag
import app.ouilearn.ui.components.RegisterTag
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.formatInterval
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.typeLabel
import app.ouilearn.ui.entry.ReportDialog
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import app.ouilearn.ui.theme.animSpring
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(
    topic: String?,
    mode: app.ouilearn.data.StudyMode = app.ouilearn.data.StudyMode.All,
    onClose: () -> Unit,
    onOpenEntry: (String) -> Unit,
) {
    val vm = appViewModel(key = "study-$topic-${mode.name}") { StudyViewModel(it, topic, mode) }
    val state by vm.state.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var reportOpen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(state.settings.keepScreenOn) {
        view.keepScreenOn = state.settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (!state.finished && !state.loading && state.waitingUntil == null) {
                        val left = pluralStringResource(R.plurals.cards_left, state.remaining, state.remaining)
                        val prefix = when (mode) {
                            app.ouilearn.data.StudyMode.ReviewsOnly -> stringResource(R.string.study_mode_reviews)
                            app.ouilearn.data.StudyMode.NewOnly -> stringResource(R.string.study_mode_new)
                            app.ouilearn.data.StudyMode.All -> null
                        }
                        Text(if (prefix != null) "$prefix · $left" else left)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                    }
                },
                actions = {
                    IconButton(onClick = vm::undo, enabled = state.canUndo) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = stringResource(R.string.action_undo))
                    }
                    if (state.card != null) {
                        if (state.entry != null) {
                            IconButton(onClick = { reportOpen = true }) {
                                Icon(Icons.Outlined.Flag, contentDescription = stringResource(R.string.report_title))
                            }
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.action_more))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.flag_mastered_action)) },
                                    onClick = { menuOpen = false; vm.flag(Flag.Mastered) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.flag_shaky_action)) },
                                    onClick = { menuOpen = false; vm.flag(Flag.Shaky) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.flag_ignored_action)) },
                                    onClick = { menuOpen = false; vm.flag(Flag.Ignored) },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_open_entry)) },
                                    onClick = { menuOpen = false; state.entry?.let { onOpenEntry(it.id) } },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            // How far through the session: answered cards out of answered plus those left.
            val showProgress = !state.finished && !state.loading && state.waitingUntil == null
            if (showProgress) {
                val done = state.reviewed.toFloat() / (state.reviewed + state.remaining).coerceAtLeast(1)
                val shown by animateFloatAsState(done, if (LocalAnimations.current) tween(animMs(400)) else snap(), label = "session")
                LinearProgressIndicator(
                    progress = { shown },
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                )
            }
            when {
                state.loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                state.finished -> Finished(
                    state.reviewed,
                    mode,
                    state.settings.celebrations && state.celebration == null,
                    state.settings.haptics,
                    onClose,
                )
                state.waitingUntil != null -> Waiting(state.waitingUntil ?: 0L, state.remaining, vm::studyAhead, onClose)
                else -> CardView(state, vm)
            }
            state.celebration?.let { c ->
                val haptics = rememberHaptics(state.settings.haptics)
                LaunchedEffect(c) { haptics.confirm() }
                if (state.settings.celebrations) Confetti(trigger = c)
                CelebrationBanner(c, onDismiss = vm::dismissCelebration, modifier = Modifier.align(Alignment.TopCenter))
            }
        }
    }

    if (reportOpen) {
        state.entry?.let { entry ->
            ReportDialog(
                onDismiss = { reportOpen = false },
                onSend = { problem, comment ->
                    reportOpen = false
                    Feedback.reportCard(context, entry, problem, comment)
                },
            )
        }
    }
}

@Composable
private fun CelebrationBanner(c: Celebration, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(c) {
        delay(4_000)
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
            Text(stringResource(R.string.celebrate_goal), style = MaterialTheme.typography.titleMedium)
            if (c.streak > 1) {
                Text(
                    if (c.record) stringResource(R.string.celebrate_record) + " · " + pluralStringResource(R.plurals.celebrate_streak, c.streak, c.streak)
                    else pluralStringResource(R.plurals.celebrate_streak, c.streak, c.streak),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** Only cards in their learning steps are left, and none is due yet. */
@Composable
private fun Waiting(until: Long, left: Int, onStudyNow: () -> Unit, onClose: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(until) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val seconds = ((until - now) / 1000).coerceAtLeast(0)
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.study_wait_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            pluralStringResource(R.plurals.study_wait_body, left, left, "%d:%02d".format(seconds / 60, seconds % 60)),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onStudyNow, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.study_wait_now))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.study_wait_later))
        }
    }
}

@Composable
private fun Finished(
    reviewed: Int,
    mode: app.ouilearn.data.StudyMode,
    celebrations: Boolean,
    hapticsEnabled: Boolean,
    onClose: () -> Unit,
) {
    // A check mark that springs into place above the summary, with confetti when cards were completed.
    val animate = LocalAnimations.current
    val badge = remember { Animatable(if (animate) 0f else 1f) }
    val bounce = animSpring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
    val haptics = rememberHaptics(hapticsEnabled)
    LaunchedEffect(Unit) {
        if (reviewed > 0) haptics.confirm()
        badge.animateTo(1f, bounce)
    }
    val titleRes = when {
        reviewed == 0 -> R.string.study_done_title
        mode == app.ouilearn.data.StudyMode.ReviewsOnly -> R.string.study_done_reviews
        mode == app.ouilearn.data.StudyMode.NewOnly -> R.string.study_done_new
        else -> R.string.study_done_title
    }
    Box(Modifier.fillMaxSize()) {
        if (reviewed > 0 && celebrations) {
            Confetti(trigger = "study-finished-${mode.name}-$reviewed")
        }
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconBadge(
                Icons.Outlined.TaskAlt,
                container = MaterialTheme.colorScheme.primaryContainer,
                content = MaterialTheme.colorScheme.onPrimaryContainer,
                size = 96.dp,
                modifier = Modifier.graphicsLayer {
                    scaleX = badge.value
                    scaleY = badge.value
                    alpha = badge.value.coerceIn(0f, 1f)
                },
            )
            Spacer(Modifier.height(24.dp))
            Text(stringResource(titleRes), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                if (reviewed == 0) stringResource(R.string.study_nothing_due)
                else pluralStringResource(R.plurals.study_done_body, reviewed, reviewed),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onClose) { Text(stringResource(R.string.action_done)) }
        }
    }
}

@Composable
private fun CardView(state: StudyUiState, vm: StudyViewModel) {
    val entry = state.entry ?: return
    val card = state.card ?: return
    val settings = state.settings
    val haptics = rememberHaptics(settings.haptics)
    val animate = LocalAnimations.current
    // A typed answer gets the same right-or-wrong vibration as an answer in a lesson.
    val verdict = state.answer?.verdict
    LaunchedEffect(card.entryId, card.direction, verdict) {
        if (verdict != null) haptics.answer(verdict.countsAsRight())
    }
    val enter = remember(card.entryId, card.direction) { Animatable(if (animate) 0f else 1f) }
    val scroll = rememberScrollState()
    val enterMs = animMs(240)
    val revealMs = animMs(200)
    LaunchedEffect(card.entryId, card.direction) {
        scroll.scrollTo(0)
        enter.animateTo(1f, tween(enterMs))
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = enter.value
                    translationX = (1f - enter.value) * 32.dp.toPx()
                }
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            if (card.direction == Direction.Recognition) {
                Headword(entry, settings, vm::speak)
            } else {
                ProductionPrompt(entry, settings)
            }
            Spacer(Modifier.height(24.dp))

            if (state.typing && !state.revealed) {
                TypedAnswer(state, vm)
            }

            AnimatedVisibility(
                visible = state.revealed,
                enter = if (animate) fadeIn(tween(revealMs)) + expandVertically(tween(enterMs)) else EnterTransition.None,
                exit = ExitTransition.None,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    state.answer?.let { VerdictBanner(it.verdict, it.matched, state.typed) }
                    if (card.direction == Direction.Production) {
                        Headword(entry, settings, vm::speak)
                        Spacer(Modifier.height(16.dp))
                    }
                    EntryDetails(entry, settings, vm::speak, Modifier.fillMaxWidth(), note = state.note)
                    Spacer(Modifier.height(24.dp))
                }
            }
        }

        if (state.revealed || !state.typing) {
            Surface(tonalElevation = 2.dp) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp)) {
                    if (!state.revealed) {
                        Button(onClick = vm::reveal, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                            Text(stringResource(R.string.study_show_answer))
                        }
                    } else {
                        RatingBar(state) { rating ->
                            haptics.answer(rating != Rating.Again)
                            vm.grade(rating)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductionPrompt(entry: Entry, settings: Settings) {
    val style = MaterialTheme.typography.headlineMedium
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            entry.en.joinToString("; "),
            style = style.copy(
                fontSize = style.fontSize * settings.cardTextScale,
                lineHeight = style.lineHeight * settings.cardTextScale,
            ),
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                typeLabel(entry.type),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val register = entry.registerFor(settings.region)
            if (settings.showRegister && register != Register.Neutral) RegisterTag(register)
            RegionTag(entry.regionFor(settings.region))
        }
        Text(
            stringResource(R.string.study_in_french),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TypedAnswer(state: StudyUiState, vm: StudyViewModel) {
    val production = state.card?.direction == Direction.Production
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // Each new card puts the cursor in the answer field, so the keyboard is ready without a tap.
    val focus = remember { FocusRequester() }
    LaunchedEffect(state.card?.entryId, state.card?.direction, state.cardToken) {
        runCatching { focus.requestFocus() }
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
            label = { Text(stringResource(if (production) R.string.study_type_french else R.string.study_type_english)) },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done,
                hintLocales = LocaleList(if (!production) "en" else if (state.settings.region == Region.Quebec) "fr-CA" else "fr-FR"),
            ),
            keyboardActions = KeyboardActions(onDone = {
                keyboard?.hide()
                vm.check()
            }),
        )
        if (production) {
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
                Text(stringResource(R.string.study_show_answer))
            }
            Button(
                onClick = {
                    keyboard?.hide()
                    vm.check()
                },
                modifier = Modifier.weight(1f),
                enabled = state.typed.isNotBlank(),
            ) {
                Text(stringResource(R.string.study_check))
            }
        }
    }
}

@Composable
private fun VerdictBanner(verdict: Verdict, matched: String?, typed: String) {
    val colors = MaterialTheme.colorScheme
    val good = verdict.countsAsRight()
    val text = when (verdict) {
        Verdict.Correct -> stringResource(R.string.verdict_correct)
        Verdict.CorrectWithAccentSlip -> stringResource(R.string.verdict_accents, matched.orEmpty())
        Verdict.WrongGender -> stringResource(R.string.verdict_gender)
        Verdict.Alternative -> stringResource(R.string.verdict_alternative, matched.orEmpty())
        Verdict.Close -> stringResource(R.string.verdict_close, matched.orEmpty())
        Verdict.Wrong -> stringResource(R.string.verdict_wrong)
    }
    Surface(
        color = if (good) colors.secondaryContainer else colors.errorContainer,
        contentColor = if (good) colors.onSecondaryContainer else colors.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            // What was typed stays visible, so the learner can compare it with the answer below.
            if (verdict != Verdict.Correct && typed.isNotBlank()) {
                Text(stringResource(R.string.mistakes_you_answered, typed.trim()), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun RatingBar(state: StudyUiState, onRate: (Rating) -> Unit) {
    val suggested = when (state.answer?.verdict) {
        null -> null
        Verdict.Correct -> Rating.Good
        Verdict.CorrectWithAccentSlip, Verdict.Alternative, Verdict.Close -> Rating.Hard
        Verdict.WrongGender, Verdict.Wrong -> Rating.Again
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Rating.entries.forEach { rating ->
            val label = stringResource(
                when (rating) {
                    Rating.Again -> R.string.rate_again
                    Rating.Hard -> R.string.rate_hard
                    Rating.Good -> R.string.rate_good
                    Rating.Easy -> R.string.rate_easy
                },
            )
            val colors = if (rating == suggested || (suggested == null && rating == Rating.Good)) {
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
                colors = colors,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                contentPadding = ButtonDefaults.TextButtonContentPadding,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Shrinks rather than clips when a label is long (French, large font sizes).
                    Text(
                        label,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 10.sp,
                            maxFontSize = MaterialTheme.typography.labelLarge.fontSize,
                        ),
                    )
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
