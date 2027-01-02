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

package app.ouilearn.ui.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.placement.VocabularyCheck
import app.ouilearn.data.Settings
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.components.ChangingContent
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.LocalOpenedBackup
import app.ouilearn.ui.platform.interfaceInCanada
import app.ouilearn.ui.platform.phoneInCanada
import app.ouilearn.ui.platform.rememberNotificationPermission
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.setup_skip
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.animMs
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** By then a page of setup has slid in. */
private const val SLIDE_MS = 350

private enum class Page { Welcome, Level, Check, Word, Pace }

/**
 * The first start: the French to learn, the level, one word learned, and then the pace.
 *
 * Nothing is saved before the word is answered, so closing the app earlier starts setup again. The answer
 * saves the choices with it, and from then on the app is set up: what the last page changes is saved as it
 * is changed. **Skip** saves what was chosen so far.
 *
 * With progress here from before, only the settings are asked for, and the level leads to the last page.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val container = appContainer()
    val vm = appViewModel { c -> SetupViewModel(c, c.speaker, c.answerClock) }
    val scope = rememberCoroutineScope()
    var page by rememberSaveable { mutableStateOf(Page.Welcome) }
    // People in Canada most likely want Québec French; everyone else starts on France. Either can be changed.
    val inCanadaBySystem = phoneInCanada()
    val inCanada = interfaceInCanada() || inCanadaBySystem
    var region by rememberSaveable { mutableStateOf(if (inCanada) Region.Quebec else Region.France) }
    var regionTouched by rememberSaveable { mutableStateOf(false) }
    var level by rememberSaveable { mutableStateOf(Level.A1) }

    var checkSeed by rememberSaveable { mutableIntStateOf(0) }
    var checkPage by rememberSaveable { mutableIntStateOf(0) }
    var known by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var suggested by rememberSaveable { mutableStateOf<Level?>(null) }
    val check by vm.check.collectAsStateWithLifecycle()

    val word by vm.word.collectAsStateWithLifecycle()
    val noWord by vm.none.collectAsStateWithLifecycle()
    val saving by vm.saving.collectAsStateWithLifecycle()
    var learned by rememberSaveable { mutableStateOf("") }
    var back by rememberSaveable { mutableLongStateOf(0L) }

    var pace by rememberSaveable { mutableStateOf(Pace.Steady) }
    var remind by rememberSaveable { mutableStateOf(false) }
    var refused by rememberSaveable { mutableStateOf(false) }
    fun change(to: (Settings) -> Settings) {
        scope.launch { container.settings.update(to) }
    }
    fun setReminder(on: Boolean) {
        remind = on
        change { it.copy(remindersEnabled = on) }
    }
    val permission = rememberNotificationPermission { granted ->
        refused = !granted
        setReminder(granted)
    }

    val progress by vm.progress.collectAsStateWithLifecycle()
    // Someone whose settings were lost has had a first card, and the tour.
    val returning = progress == true

    // The page can still be tapped while it slides away. Skip would then save over a backup just restored.
    var leaving by remember { mutableStateOf(false) }
    fun finish() {
        if (leaving) return
        leaving = true
        onDone()
    }
    fun skip() {
        if (leaving || saving) return
        leaving = true
        scope.launch {
            container.settings.update { it.setUp(level, region, returning) }
            onDone()
        }
    }
    val waiting by container.waitingTexts.current.collectAsStateWithLifecycle()
    val restore = rememberRestore(progress, onRestored = { finish() })
    val enabled = !leaving && !saving && !restore.busy

    // A backup opened from outside the app is the one to start from. Once a word has been studied here
    // there is something to replace, so the file waits for Settings, which asks first. So does a second
    // file, opened while the first is being read in.
    val opened = LocalOpenedBackup.current
    LaunchedEffect(opened.file, page, restore.busy) {
        val file = opened.file ?: return@LaunchedEffect
        if (leaving || restore.busy || page == Page.Word || page == Page.Pace) return@LaunchedEffect
        opened.file = null
        page = Page.Welcome
        restore.open(file)
    }

    // A device that dropped the page keeps where setup was, but not the words.
    LaunchedEffect(page, checkSeed) { if (page == Page.Check && check.isEmpty()) vm.startCheck(checkSeed, region) }
    // Looked up while the level is being chosen, so that the card slides in whole.
    LaunchedEffect(page, level, region) { if (page == Page.Level || page == Page.Word) vm.find(level, region) }
    LaunchedEffect(noWord, page) { if (noWord && page == Page.Word) skip() }

    fun next() {
        if (!enabled) return
        when (page) {
            Page.Welcome -> page = Page.Level
            Page.Level -> if (returning) vm.save(level, region) { page = Page.Pace } else page = Page.Word
            Page.Check -> {
                val asked = check.take(checkPage + 1).flatten().map { it.word }
                val settled = VocabularyCheck.settled(asked, known.toSet())
                if (settled == null && checkPage < check.lastIndex) {
                    checkPage++
                } else if (asked.isNotEmpty()) {
                    level = settled ?: Level.C2
                    suggested = level
                    page = Page.Level
                }
            }
            // An answer moves on from the word, and nothing else does.
            Page.Word -> Unit
            Page.Pace -> finish()
        }
    }
    val canGoBack = enabled && page != Page.Welcome && page != Page.Pace
    fun goBack() {
        when (page) {
            Page.Level -> page = Page.Welcome
            Page.Check -> if (checkPage > 0) checkPage-- else page = Page.Level
            Page.Word -> page = Page.Level
            Page.Welcome, Page.Pace -> Unit
        }
    }

    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    BackHandler(enabled = resumed && canGoBack, onBack = { goBack() })
    // Enter does what the main button does, unless a focused button or field takes it first.
    KeyHandler(enabled = resumed && enabled && page != Page.Word) { event ->
        val enter = event.isPlainPress() && (event.key == Key.Enter || event.key == Key.NumPadEnter)
        if (enter) next()
        enter
    }

    val animate = LocalAnimations.current
    val speed = LocalAnimationSpeed.current
    // Starting the phone's voice takes a moment, which would stop the slide half-way.
    val slide = if (animate) animMs(SLIDE_MS).toLong() else 0L
    LaunchedEffect(page) {
        if (page != Page.Word) return@LaunchedEffect
        delay(slide)
        vm.word.first { it != null }
        vm.sayWord()
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding().fillMaxSize()) {
            // Its room stays on the last page, so nothing jumps.
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                if (page != Page.Welcome && page != Page.Pace) {
                    val label = stringResource(Res.string.action_back)
                    Tip(label) { IconButton(onClick = { goBack() }, enabled = canGoBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = label) } }
                }
                Spacer(Modifier.weight(1f))
                if (page != Page.Pace) {
                    TextButton(onClick = { skip() }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.setup_skip)) }
                }
            }
            ChangingContent(
                page to checkPage,
                label = "setup page",
                // The check stands to the side of the level, which it comes back to with an answer.
                change = { sideStep(forward = compareValuesBy(targetState, initialState, { it.first }, { it.second }) > 0, speed) },
                // A swipe goes back a page, and on from the first. The others need their button.
                modifier = Modifier.weight(1f).sideSwipe(accepts = { if (it == Swipe.Next) enabled && page == Page.Welcome else canGoBack }) {
                    if (it == Swipe.Next) next() else goBack()
                },
            ) { (shown, shownCheck) ->
                // What is saved still has the French from before, and « Ça va ? » is written as the one chosen here.
                CompositionLocalProvider(LocalRegion provides region) {
                    when (shown) {
                        Page.Welcome -> WelcomePage(
                            region = region,
                            enabled = enabled,
                            onLanguage = { language ->
                                if (!regionTouched) {
                                    if (language == AppLanguage.QuebecFrench) region = Region.Quebec
                                    else if (language == AppLanguage.French && !inCanadaBySystem) region = Region.France
                                }
                            },
                            onRegion = {
                                region = it
                                regionTouched = true
                            },
                            restore = restore,
                            shared = waiting.isNotEmpty(),
                            progress = progress == true,
                            onContinue = { next() },
                        )
                        Page.Level -> LevelPage(
                            level = level,
                            suggested = suggested,
                            enabled = enabled,
                            returning = returning,
                            onLevel = {
                                level = it
                                suggested = null
                            },
                            onCheck = {
                                checkSeed = Random.nextInt()
                                checkPage = 0
                                known = emptyList()
                                vm.startCheck(checkSeed, region)
                                page = Page.Check
                            },
                            onContinue = { next() },
                        )
                        Page.Check -> CheckPage(
                            words = check.getOrNull(shownCheck).orEmpty(),
                            page = shownCheck,
                            pages = check.size,
                            known = known,
                            enabled = enabled && check.isNotEmpty(),
                            onKnown = { known = it },
                            onContinue = { next() },
                        )
                        Page.Word -> WordPage(word, saving = !enabled, keys = resumed && page == Page.Word, onSpeak = vm::speak) { rating, shownAt ->
                            vm.answer(rating, shownAt) { term, interval ->
                                learned = term
                                back = interval.inWholeMilliseconds
                                page = Page.Pace
                            }
                        }
                        Page.Pace -> PacePage(
                            word = learned,
                            back = back.milliseconds,
                            pace = pace,
                            remind = remind,
                            refused = refused,
                            onPace = {
                                pace = it
                                change { s -> s.withNewPerDay(it.newPerDay).copy(dailyGoal = it.goal) }
                            },
                            onRemind = { on ->
                                refused = false
                                if (on && permission.needsAsking()) permission.ask() else setReminder(on)
                            },
                            onContinue = { finish() },
                        )
                    }
                }
            }
        }
    }
}
