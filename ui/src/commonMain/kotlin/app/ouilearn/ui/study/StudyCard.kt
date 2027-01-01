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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import app.ouilearn.core.answer.CardPrompt
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.notes.NoteLimits
import app.ouilearn.core.srs.Rating
import app.ouilearn.core.text.SoundsLike
import app.ouilearn.data.Settings
import app.ouilearn.data.WordInContext
import app.ouilearn.data.WordsNamed
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.components.AnswerInView
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.CardTags
import app.ouilearn.ui.components.CentredLine
import app.ouilearn.ui.components.ChipRows
import app.ouilearn.ui.components.EntryDetails
import app.ouilearn.ui.components.Fold
import app.ouilearn.ui.components.FoldHalves
import app.ouilearn.ui.components.FootOfPage
import app.ouilearn.ui.components.HalfColumn
import app.ouilearn.ui.components.HalfPanel
import app.ouilearn.ui.components.Haptics
import app.ouilearn.ui.components.Headword
import app.ouilearn.ui.components.KeyHint
import app.ouilearn.ui.components.LARGER_WORD_GAP
import app.ouilearn.ui.components.MOST_LINES
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.components.TonalIconButton
import app.ouilearn.ui.components.WORD_GAP
import app.ouilearn.ui.components.arrowsMove
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.asTallAsLetters
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.headwordFor
import app.ouilearn.ui.components.rememberAnswerInView
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.LocalCentredColumn
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.LocalShowShortcuts
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.TagRow
import app.ouilearn.ui.components.chipHeight
import app.ouilearn.ui.components.cornerOverview
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.formatInterval
import app.ouilearn.ui.components.isNextKey
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.keepingWhole
import app.ouilearn.ui.components.keepsTyped
import app.ouilearn.ui.components.keyboardFillsHalf
import app.ouilearn.ui.components.pageFoot
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.replacingAlpha
import app.ouilearn.ui.components.spokenInterval
import app.ouilearn.ui.components.tabletScreen
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.labelsFit
import app.ouilearn.ui.components.largerInHalf
import app.ouilearn.ui.components.registerShown
import app.ouilearn.ui.components.rememberArrival
import app.ouilearn.ui.components.sharedLabelSize
import app.ouilearn.ui.components.tabLeavesField
import app.ouilearn.ui.components.wordsNamed
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.NoteTooLong
import app.ouilearn.ui.platform.setText
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.flag_ignored_action
import app.ouilearn.ui.res.flag_mastered_action
import app.ouilearn.ui.res.flag_shaky_action
import app.ouilearn.ui.res.note_deleted
import app.ouilearn.ui.res.rate_spoken
import app.ouilearn.ui.res.rate_suggested
import app.ouilearn.ui.res.word_copy_french
import app.ouilearn.ui.res.key_space
import app.ouilearn.ui.res.note_hint
import app.ouilearn.ui.res.rate_again
import app.ouilearn.ui.res.rate_easy
import app.ouilearn.ui.res.rate_good
import app.ouilearn.ui.res.rate_hard
import app.ouilearn.ui.res.section_my_note
import app.ouilearn.ui.res.study_add_note
import app.ouilearn.ui.res.study_easier_body
import app.ouilearn.ui.res.study_easier_keep
import app.ouilearn.ui.res.study_easier_label
import app.ouilearn.ui.res.study_easier_stop
import app.ouilearn.ui.res.study_easier_title
import app.ouilearn.ui.res.study_edit_note
import app.ouilearn.ui.res.study_in_context
import app.ouilearn.ui.res.study_in_french
import app.ouilearn.ui.res.study_listening_play
import app.ouilearn.ui.res.study_listening_homophone
import app.ouilearn.ui.res.study_listening_prompt
import app.ouilearn.ui.res.study_listening_show_word
import app.ouilearn.ui.res.study_practice_label
import app.ouilearn.ui.res.study_show_answer
import app.ouilearn.ui.res.study_sounds_like
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.screenSpring
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The card's right-click menu: the same marks as the ⋮ menu, the word's page, and,
 * once the answer shows, the French to copy. Before that, copying could give the answer away.
 */
@Composable
internal fun StudyCardMenu(state: StudyUiState, vm: StudyViewModel, onOpenEntry: (String) -> Unit, content: @Composable () -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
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
                    add(app.ouilearn.ui.components.MenuAction(copy) { scope.launch { val _ = clipboard.setText(entry.term) } })
                }
            }
        },
        ofPage = true,
        content = content,
    )
}

@Composable
internal fun CardView(state: StudyUiState, vm: StudyViewModel, afloat: Boolean, underSwitch: Boolean, onOpenEntry: (String) -> Unit, onOpenGrammar: (String) -> Unit, onFoot: (Float?) -> Unit) {
    val entry = state.entry ?: return
    val card = state.card ?: return
    val settings = state.settings
    val haptics = rememberHaptics(settings.haptics)
    val animate = LocalAnimations.current
    val focus = LocalFocusManager.current
    // With a keyboard, Space or Enter shows the answer and 1 to 4 grade it. While an answer is being
    // typed the keys stay in the field.
    KeyHandler { event ->
        // Ctrl T is the keyboard button. It works from the answer's field too, where a letter alone would be typed.
        if (!state.revealed && state.canType && AppShortcuts.match(event, listOf(ShortcutAction.TypeAnswers)) != null) {
            vm.setTyping(!state.typing)
            return@KeyHandler true
        }
        if (!event.isPlainPress()) return@KeyHandler false
        if (!state.revealed) {
            val show = !state.asksTyping && event.isNextKey()
            if (show) vm.reveal()
            return@KeyHandler show
        }
        // Nothing for them to do, but a button clicked before, which shows no frame, would take them.
        if (event.isNextKey()) return@KeyHandler true
        val rating = when (event.key) {
            Key.One, Key.NumPad1 -> Rating.Again
            Key.Two, Key.NumPad2 -> Rating.Hard
            Key.Three, Key.NumPad3 -> Rating.Good
            Key.Four, Key.NumPad4 -> Rating.Easy
            else -> return@KeyHandler false
        }
        if (state.saving) return@KeyHandler true
        haptics.answer(rating != Rating.Again)
        // What the arrows or Tab had selected on this card would take the next card's Space and Enter.
        focus.clearFocus()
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
    val moves = Modifier.graphicsLayer {
        alpha = replacingAlpha(enter.value)
        translationX = (1f - enter.value) * 32.dp.toPx()
    }
    val inView = rememberAnswerInView(state.cardToken) { scroll.viewportSize }
    val typed = if (state.asksTyping && !state.revealed) rememberTypedCardAnswer(state) else null
    // The two sides move between the layouts as they are, with the word shown on a listening card or a note half written.
    val openEntry by rememberUpdatedState(onOpenEntry)
    val openGrammar by rememberUpdatedState(onOpenGrammar)
    val density = LocalDensity.current
    val low by remember(density) { derivedStateOf { scroll.viewportSize > 0 && with(density) { scroll.viewportSize.toDp() } < LOW_CARD } }
    val cramped by rememberUpdatedState(low)
    val front = remember(vm) { movableContentOf<StudyUiState, Boolean> { shown, larger -> CardFront(shown, vm, inView, larger, cramped) } }
    // Read while the question is up, so that the words stand as they stay once the card is turned.
    val named by rememberUpdatedState(state.entry?.let { wordsNamed(it) })
    val back = remember(vm, state.cardToken) { movableContentOf<StudyUiState> { shown -> CardBack(shown, named, vm, { openEntry(it) }, { openGrammar(it) }) } }

    val fold = LocalFold.current
    if (fold != null) {
        FoldedCard(fold, state, vm, scroll, moves, inView, typed, front, back) { CardButtons(state, vm, haptics) }
        return
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScrollCueBox(
            state = scroll,
            fadeColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.weight(1f).fillMaxWidth().then(moves),
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CardLead(state, scroll, least = if (afloat && underSwitch) 0.dp else if (state.easier) 8.dp else 24.dp)
                front(state, false)
                // Over the keyboard of a phone on its side, less room between them keeps the word in sight with the field.
                Spacer(Modifier.height(if (state.asksTyping && low) 4.dp else 24.dp))

                if (typed != null) TypedAnswer(typed, state, vm, inView)

                var answerAt by remember { mutableFloatStateOf(0f) }
                // One for each card: an answer still opening as its card is graded would show the next one's.
                key(state.cardToken) {
                    AnimatedVisibility(
                        visible = state.revealed,
                        modifier = Modifier.onPlaced { answerAt = it.positionInParent().y },
                        enter = if (animate) fadeIn(motion.defaultEffectsSpec()) + expandVertically(screenSpring(speed, IntSize.VisibilityThreshold), expandFrom = Alignment.Top) else EnterTransition.None,
                        exit = ExitTransition.None,
                    ) {
                        // A long question fills a phone on its side, or any phone with large text, and its
                        // answer would open below the edge of the page.
                        val head = with(LocalDensity.current) { ANSWER_HEAD.toPx() }
                        LaunchedEffect(transition.isRunning) {
                            val least = (answerAt + head - scroll.viewportSize).roundToInt()
                            if (transition.isRunning || scroll.value >= least) return@LaunchedEffect
                            if (animate) scroll.animateScrollTo(least) else scroll.scrollTo(least)
                        }
                        back(state)
                    }
                }
            }
        }

        if (state.revealed || !state.asksTyping) {
            val buttons = @Composable { CardButtons(state, vm, haptics) }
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

/** The word or the meanings a card asks with, under what marks it as easier or only practised. */
@Composable
private fun CardFront(state: StudyUiState, vm: StudyViewModel, inView: AnswerInView, larger: Boolean, low: Boolean) {
    val entry = state.entry ?: return
    val card = state.card ?: return
    val settings = state.settings
    val gap = if (larger) LARGER_WORD_GAP else WORD_GAP
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (state.easier) {
            EasierWordLabel(onKnown = { vm.flag(Flag.Mastered) }, onStop = { vm.setMixEasier(false) })
            // Their touch area takes the first 4 dp. They are about the card and not the word, so they stand further
            // from it than its tags do, except where the keyboard leaves the page next to no height.
            Spacer(Modifier.height(if (low) gap - 8.dp else gap * 2 - 4.dp))
        }
        if (state.practice) {
            // Said on every card, so a learner who forgot turning the setting off isn't surprised.
            CentredLine(stringResource(Res.string.study_practice_label), MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(gap))
        }
        Spacer(inView.question())
        val new = state.isNew()
        when (card.direction) {
            Direction.Recognition -> {
                Headword(entry, settings, vm::speak, new = new, larger = larger)
                val animate = LocalAnimations.current
                val speed = LocalAnimationSpeed.current
                // One for each card, like the answer: a sentence still closing would show the next card's.
                key(state.cardToken) {
                    state.inContext?.let {
                        // The back has the example with its English, so there the front's copy gives way to it,
                        // at the pace the answer opens.
                        AnimatedVisibility(
                            visible = !state.revealed || !settings.showExamples,
                            enter = EnterTransition.None,
                            exit = if (animate) fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + shrinkVertically(screenSpring(speed, IntSize.VisibilityThreshold), shrinkTowards = Alignment.Top) else ExitTransition.None,
                        ) {
                            InContext(it, settings, Modifier.padding(top = if (larger) Spacing.l else Spacing.xl))
                        }
                    }
                }
            }
            Direction.Production -> ProductionPrompt(entry, settings, state.revealed, new, larger)
            Direction.Listening -> ListeningPrompt(
                key = "${card.entryId}/${state.cardToken}",
                revealed = state.revealed,
                word = { Headword(entry, settings, vm::speak, new = new, larger = larger) },
                onPlay = { vm.speak(entry.headwordFor(settings)) },
                soundsLike = state.soundsLike,
                sameSpelling = state.sameSpelling,
                pos = entry.pos,
                new = new,
            )
        }
    }
}

/**
 * The example under a word that isn't clear by itself, with a line that says to go by it. Its words don't
 * open anything: the card is still asking what this one means.
 */
@Composable
private fun InContext(example: WordInContext, settings: Settings, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        val accent = MaterialTheme.colorScheme.primary
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Outlined.FormatQuote, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(stringResource(Res.string.study_in_context), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val style = ExampleStyle.copy(
            fontFamily = LocalCardFont.current,
            fontSize = ExampleStyle.fontSize * settings.cardTextScale,
            lineHeight = ExampleStyle.lineHeight * settings.cardTextScale,
        )
        val shown = fr(example.sentence)
        val said = saidInFrench(shown)
        val sentence = buildAnnotatedString {
            append(said)
            for (word in example.places(shown)) addStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold), word.first, word.last + 1)
        }
        Text(sentence, style = style, textAlign = TextAlign.Center)
    }
}

/** The answer: how a typed one did, and everything there is on the word. */
@Composable
private fun CardBack(state: StudyUiState, named: WordsNamed?, vm: StudyViewModel, onOpenEntry: (String) -> Unit, onOpenGrammar: (String) -> Unit) {
    val entry = state.entry ?: return
    val settings = state.settings
    val production = state.card?.direction == Direction.Production
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        state.answer?.let {
            val matched = if (it.verdict == Verdict.MissingArticle) Articles.inList(entry) else it.matched
            VerdictBanner(it.verdict, matched, state.typed, sentence = entry.term.takeIf { entry.type == EntryType.Sentence }, accentsOnly = it.accentsOnly, typedWord = state.typedWord)
        }
        if (production) {
            Headword(entry, settings, vm::speak, Modifier.padding(top = Spacing.m), new = state.isNew())
            Spacer(Modifier.height(16.dp))
        }
        EntryDetails(
            entry, settings, vm::speak, Modifier.fillMaxWidth(),
            note = state.note,
            // The card asked with the first ones.
            meanings = if (production) entry.en.drop(PROMPT_GLOSSES) else entry.en,
            centred = true,
            // The answer above already said it.
            differences = state.typedWord?.difference == null,
            // Only here, below the answer. The view model keeps the card while the other word is open.
            onOpenEntry = { id, _ -> onOpenEntry(id) },
            onOpenGrammar = onOpenGrammar,
            ownPage = false,
            named = named,
        )
        val notes = LocalOpenNotes.current
        NoteButton(state.note, entry.id) { text -> vm.saveNote(text) { undo -> notes?.say(Res.string.note_deleted, undo) } }
        Spacer(Modifier.height(16.dp))
    }
}

/** **Show answer**, and the ratings once it is shown. */
@Composable
private fun CardButtons(state: StudyUiState, vm: StudyViewModel, haptics: Haptics) {
    Box(Modifier.pageFoot()) {
        if (!state.revealed) {
            BesideTyping(state, vm, least = 56.dp) { place ->
                Button(onClick = vm::reveal, shapes = pressShapes(), modifier = place) {
                    Text(stringResource(Res.string.study_show_answer), textAlign = TextAlign.Center)
                    KeyHint(stringResource(Res.string.key_space), Modifier.padding(start = 12.dp))
                }
            }
        } else {
            RatingBar(state) { rating ->
                haptics.answer(rating != Rating.Again)
                vm.grade(rating)
            }
        }
    }
}

/**
 * The card of a device that stands half open: what it asks in the half that is read, and the answer
 * with its buttons in the half under the thumbs, where a tap anywhere turns the card over.
 */
@Composable
private fun FoldedCard(
    fold: Fold,
    state: StudyUiState,
    vm: StudyViewModel,
    scroll: ScrollState,
    moves: Modifier,
    inView: AnswerInView,
    typed: TypedCardAnswer?,
    front: @Composable (StudyUiState, Boolean) -> Unit,
    back: @Composable (StudyUiState) -> Unit,
    buttons: @Composable () -> Unit,
) {
    val keysAbove = keyboardFillsHalf(fold)
    val arrival = rememberArrival()
    FoldHalves(fold, Modifier.imePadding().entrance(arrival, rise = 0.dp, inPlace = true), first = {
        HalfColumn(scroll, moves) {
            front(state, typed == null || !keysAbove)
            if (typed != null) {
                if (keysAbove) TypedAnswer(typed, state, vm, inView, oneRow = true) else TypedField(typed, state, vm, inView)
            }
        }
    }) {
        if (typed != null) {
            if (!keysAbove) HalfColumn(rememberScrollState(), moves, middle = !fold.across) { TypedKeys(typed, state, vm) }
            return@FoldHalves
        }
        val panel = MaterialTheme.colorScheme.surfaceContainerLow
        HalfPanel(
            Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(start = if (fold.across) 12.dp else 0.dp, end = 12.dp, bottom = 12.dp)
                // Only for a finger. The button below is what a screen reader and the keyboard find.
                .then(if (state.revealed) Modifier else Modifier.pointerInput(vm) { detectTapGestures { vm.reveal() } }),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (state.revealed) {
                        key(state.cardToken) {
                            HalfColumn(rememberScrollState(), Modifier.entrance(rememberArrival(), rise = 12.dp), middle = !fold.across, fadeColor = panel) {
                                // From the top of its panel, the answer stands as far below the edge as the buttons stand over it.
                                Box(Modifier.padding(top = if (fold.across) Spacing.m else 0.dp)) { back(state) }
                            }
                        }
                    }
                }
                Box(Modifier.widthIn(max = LocalCentredColumn.current).fillMaxWidth().padding(12.dp)) { buttons() }
            }
        }
    }
}

/** How much of the page's height stands above a card that is waiting to be turned over. */
private const val CARD_LEAD = 0.2f

private val CARD_LEAD_MOST = 180.dp

/** How much of a card's answer is in view as soon as it opens: the word, below what a typed answer was. */
private val ANSWER_HEAD = 120.dp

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
    val moves = LocalAnimations.current
    // The height is read as the page is laid out, so nothing is composed again on each frame of the movement.
    // The effect runs after a frame is drawn, so without a movement the new place is taken here.
    Spacer(
        Modifier.layout { _, room ->
            val height = (if (moves) lead.value else target).roundToPx()
            layout(room.minWidth, room.constrainHeight(height)) {}
        },
    )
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
        var typed by rememberSaveable(entryId, stateSaver = TextFieldValue.Saver) { mutableStateOf(note.orEmpty().let { TextFieldValue(it, TextRange(it.length)) }) }
        val draft = typed.text
        var tooLong by remember { mutableStateOf(false) }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { val _ = runCatching { focus.requestFocus() } }
        androidx.compose.material3.AlertDialog(
            modifier = Modifier.arrowsMove(),
            onDismissRequest = { open = false },
            properties = keepsTyped(draft != note.orEmpty()),
            title = { Text(stringResource(Res.string.section_my_note)) },
            text = {
                OutlinedTextField(
                    value = typed,
                    onValueChange = {
                        val longer = it.text.length > NoteLimits.TEXT && it.text.length > draft.length
                        if (it.text != draft) tooLong = longer
                        if (!longer) typed = it
                    },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus).tabLeavesField(),
                    supportingText = if (tooLong) ({ NoteTooLong() }) else null,
                    placeholder = { Text(stringResource(Res.string.note_hint)) },
                    minLines = 3,
                    maxLines = MOST_LINES,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false),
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

/** Whether the card is marked as one never studied before. An easier word mixed in has a label of its own over the card. */
private fun StudyUiState.isNew(): Boolean = newWord && !easier

/**
 * The front of a listening card: the French is played when the card comes up, and again on the big
 * button. Without sound (no French voice, or somewhere quiet) the learner can read the word instead;
 * the meaning still waits for the answer. Once answered, the written word takes the button's place.
 */
@Composable
private fun ListeningPrompt(
    key: String,
    revealed: Boolean,
    word: @Composable () -> Unit,
    onPlay: () -> Unit,
    soundsLike: SoundsLike?,
    sameSpelling: Boolean,
    pos: String?,
    new: Boolean,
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
        CentredLine(stringResource(Res.string.study_listening_prompt), MaterialTheme.typography.titleMedium)
        // A word with a homophone can't be told by ear alone, and neither can « avoir » the noun from
        // the verb, so the prompt says so and gives the part of speech to go on.
        if (soundsLike != null || sameSpelling) {
            Text(
                stringResource(Res.string.study_listening_homophone),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        val kind = pos.takeIf { soundsLike != null || sameSpelling }
        if (new || kind != null) TagRow { CardTags(new, pos = kind) }
        TonalIconButton(onClick = onPlay, modifier = Modifier.size(88.dp)) {
            Icon(
                Icons.AutoMirrored.Outlined.VolumeUp,
                contentDescription = stringResource(Res.string.study_listening_play),
                modifier = Modifier.size(40.dp),
            )
        }
        TextButton(onClick = { shown = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.study_listening_show_word), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ProductionPrompt(entry: Entry, settings: Settings, revealed: Boolean, new: Boolean, larger: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (larger) LARGER_WORD_GAP else WORD_GAP)) {
        // The first meanings only: a list that runs to a watering can's nozzle makes a guessing game.
        // The rest are on the back with the answer.
        val answer = entry.en.take(PROMPT_GLOSSES)
        val asked = if (revealed) answer else remember(entry) { CardPrompt.meanings(entry, PROMPT_GLOSSES) }
        val meanings = asked.joinToString("; ") { en(it) }
        // A gap that the answer fills makes the text longer. Its size is right for both from the start.
        val whole = answer.joinToString("; ") { en(it) }
        val base = MaterialTheme.typography.headlineMedium
        val usual = base.copy(fontSize = base.fontSize * settings.cardTextScale, lineHeight = base.lineHeight * settings.cardTextScale)
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            val style = if (larger && whole.length <= SHORT_MEANING) usual.largerInHalf(whole, maxWidth) else usual
            val fitting = style.keepingWhole(meanings, maxWidth)
            Text(meanings, style = fitting, textAlign = TextAlign.Center, modifier = Modifier.asTallAsLetters(meanings, fitting, balanced = true))
        }
        // The part of speech says whether "patient" wants the noun or the adjective. The gender would give the article
        // away. Once the answer is there, all of them stand under it.
        if (!revealed) TagRow {
            CardTags(new, entry.level, entry.region, entry.registerShown(settings), pos = entry.pos, type = entry.type.takeIf { it != EntryType.Word })
        }
        CentredLine(stringResource(Res.string.study_in_french), MaterialTheme.typography.bodyMedium)
    }
}

/**
 * False for the length of a double tap after this comes onto the page. The ratings take the place of
 * **Show answer**, where the second tap of a double one would grade a card before its answer is read.
 * In setup, the button of the next page is where the last one was.
 */
@Composable
internal fun rememberSettled(): () -> Boolean {
    var settled by remember { mutableStateOf(false) }
    val doubleTap = LocalViewConfiguration.current.doubleTapTimeoutMillis
    LaunchedEffect(Unit) {
        // Counted in frames, so a test that waits for the page to come to rest waits for this too.
        val start = withFrameMillis { it }
        var now = start
        while (now - start < doubleTap) now = withFrameMillis { it }
        settled = true
    }
    return { settled }
}

/** A card with less height than this has the keyboard under it on a phone on its side, or a very low window. */
private val LOW_CARD = 200.dp

/** A meaning up to this long is taken in at a glance, and drawn larger where it has half of the screen. */
private const val SHORT_MEANING = 60

/** How many meanings an English to French card asks with. */
internal const val PROMPT_GLOSSES = 2

@Composable
internal fun RatingBar(state: StudyUiState, onRate: (Rating) -> Unit) {
    val settled = rememberSettled()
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
        val small = MaterialTheme.typography.labelSmall
        val intervals = if (state.settings.showIntervals) state.intervals.mapValues { formatInterval(it.value) } else emptyMap()
        val shown = intervals.values.toList()
        val inARow = if (labelsFit(labels, room(labels.size), style) && labelsFit(shown, room(labels.size), small)) labels.size else 2
        val labelSize = sharedLabelSize(labels, room(inARow), style)
        val intervalSize = sharedLabelSize(shown, room(inARow), small)
        Column(verticalArrangement = Arrangement.spacedBy(RATING_GAP)) {
            Rating.entries.chunked(inARow).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RATING_GAP)) {
                    row.forEach { rating ->
                        // The colour shows which rating the typed answer suggests; a screen reader is told in words.
                        val isSuggested = rating == suggested
                        val main = isSuggested || (suggested == null && rating == Rating.Good)
                        val colors = if (main) {
                            ButtonDefaults.buttonColors()
                        } else if (rating == Rating.Again) {
                            ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.againContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)
                        } else {
                            ButtonDefaults.filledTonalButtonColors()
                        }
                        Button(
                            onClick = { if (settled()) onRate(rating) },
                            enabled = !state.saving,
                            shapes = pressShapes(),
                            colors = colors,
                            border = if (main) null else panelOutline(),
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                            contentPadding = padding,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clearAndSetSemantics {
                                    contentDescription = if (isSuggested) "${spoken[rating.ordinal]}, $suggestedLabel" else spoken[rating.ordinal]
                                },
                            ) {
                                Text(labels[rating.ordinal], fontSize = labelSize, maxLines = 1)
                                intervals[rating]?.let { Text(it, style = small, fontSize = intervalSize, maxLines = 1, color = Color.Unspecified) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** In the dark, the full red of an error would be the strongest thing on the page after every card, so it is mixed with the page's own grey. */
internal val ColorScheme.againContainer: Color
    get() = if (surface.luminance() > 0.5f) errorContainer else errorContainer.copy(alpha = AGAIN_IN_THE_DARK).compositeOver(surfaceContainerHigh)

private const val AGAIN_IN_THE_DARK = 0.45f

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
    ChipRows(side = Alignment.CenterHorizontally) {
        androidx.compose.material3.AssistChip(
            onClick = { open = true },
            modifier = Modifier.chipHeight(),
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
            modifier = Modifier.chipHeight(),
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
            modifier = Modifier.arrowsMove(),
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
