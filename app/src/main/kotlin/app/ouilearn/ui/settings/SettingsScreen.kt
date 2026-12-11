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

package app.ouilearn.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.R
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.data.AnimationSpeed
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.AutoBackup
import app.ouilearn.data.Autoplay
import app.ouilearn.data.CardFont
import app.ouilearn.data.NewCardOrder
import app.ouilearn.data.Palette
import app.ouilearn.data.StudyDirections
import app.ouilearn.data.ThemeMode
import app.ouilearn.data.VoiceAccent
import app.ouilearn.feedback.Feedback
import app.ouilearn.reminders.Reminders
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.components.typeLabel
import app.ouilearn.ui.findActivity
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberCoroutineScope
import app.ouilearn.ui.components.ReminderTimeDialog
import app.ouilearn.ui.components.ReminderTimesRow
import app.ouilearn.ui.components.openNotificationSettings
import kotlinx.coroutines.launch
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import app.ouilearn.ui.theme.paletteScheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onAbout: () -> Unit,
    onTriage: () -> Unit,
    onTopics: () -> Unit,
    onTutorial: () -> Unit,
    onResetDone: () -> Unit,
    resetTick: Int = 0,
) {
    val vm = appViewModel { SettingsViewModel(it) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val prompt by vm.prompt.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val resetDone by vm.resetDone.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var language by remember { mutableStateOf(AppLanguage.current(context)) }

    LaunchedEffect(resetDone) {
        if (resetDone) {
            vm.resetHandled()
            onResetDone()
        }
    }

    val messageText = message?.let { stringResource(it) }
    LaunchedEffect(messageText) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText)
            vm.messageShown()
        }
    }

    var exportExpectEncrypted by rememberSaveable { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val encrypted = exportExpectEncrypted
        exportExpectEncrypted = false
        if (uri != null) vm.export(uri, expectEncrypted = encrypted) else vm.setExportPassword(null)
    }
    val ankiLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let(vm::exportAnki)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::pickedImport)
    }
    val scope = rememberCoroutineScope()
    val permDeniedMsg = stringResource(R.string.reminder_permission_denied)
    val openSettingsLabel = stringResource(R.string.action_open_settings)
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.update { it.copy(remindersEnabled = granted) }
        if (!granted) {
            scope.launch {
                val res = snackbar.showSnackbar(message = permDeniedMsg, actionLabel = openSettingsLabel)
                if (res == SnackbarResult.ActionPerformed) openNotificationSettings(context)
            }
        }
    }

    var exportDialog by rememberSaveable { mutableStateOf(false) }
    var editingReminderIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var resetDialog by rememberSaveable { mutableStateOf(false) }
    var levelCheckDialog by rememberSaveable { mutableStateOf(false) }
    var feedbackDialog by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            try {
                context.contentResolver.takePersistableUriPermission(uri, flags)
                // Android keeps a limited number of these grants per app: give back the old folder's.
                val previous = settings?.autoBackupFolder.orEmpty()
                if (previous.isNotEmpty() && previous != uri.toString()) {
                    runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(previous), flags) }
                }
                vm.setAutoBackupFolder(uri.toString())
            } catch (_: SecurityException) {
                vm.showMessage(R.string.auto_backup_failed)
            }
        }
    }

    var query by remember { mutableStateOf("") }
    val trimmedQuery = query.trim()
    var openName by remember { mutableStateOf<String?>(null) }
    val openFolder = SettingsFolder.entries.firstOrNull { it.name == openName }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            query = ""
            openName = null
        }
    }
    var handledResetTick by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(resetTick) }
    LaunchedEffect(resetTick) {
        if (resetTick != handledResetTick) {
            handledResetTick = resetTick
            query = ""
            openName = null
        }
    }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    BackHandler(enabled = resumed && (trimmedQuery.isNotEmpty() || openFolder != null)) {
        if (trimmedQuery.isNotEmpty()) query = "" else openName = null
    }
    val animate = LocalAnimations.current
    val ms = animMs(300)

    Scaffold(
        modifier = Modifier.sideSwipe(accepts = { it == Swipe.Previous && (openFolder != null || trimmedQuery.isNotEmpty()) }) {
            if (trimmedQuery.isNotEmpty()) query = "" else openName = null
        },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(openFolder?.title ?: R.string.nav_settings)) },
                navigationIcon = {
                    if (openFolder != null && trimmedQuery.isEmpty()) {
                        IconButton(onClick = { openName = null }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val s = settings ?: return@Scaffold
        // A folder slides in from the side and back out, like the app's other screens.
        AnimatedContent(
            targetState = openFolder,
            transitionSpec = {
                if (animate) sideStep(forward = targetState != null, ms) else EnterTransition.None togetherWith ExitTransition.None
            },
            label = "settings folder",
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .fillMaxSize(),
        ) { shown ->
            val match = SearchMatch()
            val nav = SettingsNav(trimmedQuery, shown, match)
            val scroll = rememberScrollState()
            app.ouilearn.ui.components.ScrollCueBox(
                state = scroll,
                fadeColor = MaterialTheme.colorScheme.background,
                showScrollbar = false,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(scroll)
                        .padding(bottom = 24.dp),
                ) {
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

                if (shown == null) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.settings_search)) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Outlined.Clear, contentDescription = stringResource(R.string.settings_search_clear))
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                if (nav.query.isEmpty() && shown == null) {
                    SettingsFolder.entries.forEach { folder ->
                        ListItem(
                            leadingContent = { Icon(folder.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            headlineContent = { Text(stringResource(folder.title)) },
                            supportingContent = { Text(stringResource(folder.summary)) },
                            modifier = Modifier.clickable { openName = folder.name },
                        )
                    }
                }

                Folder(SettingsFolder.General, nav) {
                    ChoiceRow(
                        stringResource(R.string.settings_language),
                        language,
                        AppLanguage.entries,
                        { stringResource(it.label) },
                    ) { l ->
                        language = l
                        context.findActivity()?.let { AppLanguage.set(it, l) }
                    }
                    ChoiceRow(
                        stringResource(R.string.settings_region_primary),
                        s.region,
                        listOf(Region.France, Region.Quebec),
                        { regionLabel(it) },
                    ) { r -> vm.update { it.copy(region = r) } }
                    SwitchRow(
                        stringResource(R.string.settings_show_other_region),
                        s.showOtherRegion,
                        { v -> vm.update { it.copy(showOtherRegion = v) } },
                        stringResource(R.string.settings_show_other_region_help),
                    )
                    SwitchRow(
                        stringResource(R.string.settings_study_other_region),
                        s.studyOtherRegion,
                        { v -> vm.update { it.copy(studyOtherRegion = v) } },
                        stringResource(R.string.settings_study_other_region_help),
                    )
                    SwitchRow(
                        stringResource(R.string.settings_swipe),
                        s.swipeGestures,
                        { v -> vm.update { it.copy(swipeGestures = v) } },
                        stringResource(R.string.settings_swipe_help),
                    )
                    SwitchRow(
                        stringResource(R.string.settings_keep_screen_on),
                        s.keepScreenOn,
                        { v -> vm.update { it.copy(keepScreenOn = v) } },
                        stringResource(R.string.settings_keep_screen_on_help),
                    )
                    SectionHeader(stringResource(R.string.settings_reminders))
                    SwitchRow(
                        stringResource(R.string.settings_reminder_enabled),
                        s.remindersEnabled,
                        { v ->
                            if (v && !Reminders.canNotify(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                vm.update { it.copy(remindersEnabled = v) }
                            }
                        },
                        stringResource(R.string.settings_reminder_help),
                    )
                    if (s.remindersEnabled && visible(stringResource(R.string.settings_reminder_time))) {
                        ReminderTimesRow(
                            times = s.reminderTimes,
                            onEdit = { editingReminderIndex = it },
                            onRemove = { idx ->
                                vm.update { cur ->
                                    cur.withReminderTimes(cur.reminderTimes.filterIndexed { i, _ -> i != idx })
                                }
                            },
                            onAdd = { editingReminderIndex = -1 },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                }
                Folder(SettingsFolder.Study, nav) {
                    ChoiceRow(
                        stringResource(R.string.settings_directions),
                        s.directions,
                        StudyDirections.entries,
                        { directionsLabel(it) },
                    ) { d -> vm.update { it.copy(directions = d) } }
                    if (s.directions == StudyDirections.Both) {
                        SwitchRow(
                            stringResource(R.string.settings_stagger),
                            s.staggerDirections,
                            { v -> vm.update { it.copy(staggerDirections = v) } },
                            stringResource(R.string.settings_stagger_help),
                        )
                    }
                    ChoiceRow(
                        stringResource(R.string.settings_answer_mode),
                        s.answerMode,
                        AnswerMode.entries,
                        { stringResource(if (it == AnswerMode.Flip) R.string.answer_flip else R.string.answer_type) },
                    ) { m -> vm.update { it.copy(answerMode = m) } }
                    if (s.answerMode == AnswerMode.Type) {
                        SwitchRow(
                            stringResource(R.string.settings_strict_accents),
                            s.strictAccents,
                            { v -> vm.update { it.copy(strictAccents = v) } },
                            stringResource(R.string.settings_strict_accents_help),
                        )
                    }
                    SliderRow(
                        stringResource(R.string.settings_retention),
                        s.desiredRetention,
                        0.80f..0.97f,
                        16,
                        { "${(it * 100).roundToInt()}%" },
                        summary = stringResource(R.string.settings_retention_help),
                    ) { v -> vm.update { it.copy(desiredRetention = (v * 100).roundToInt() / 100f) } }
                    SectionHeader(stringResource(R.string.settings_limits))
                    SliderRow(stringResource(R.string.settings_new_per_day), s.newPerDay.toFloat(), 0f..60f, 59, { "${it.roundToInt()}" }) { v ->
                        vm.update { it.copy(newPerDay = v.roundToInt()) }
                    }
                    SliderRow(stringResource(R.string.settings_daily_goal), s.dailyGoal.toFloat(), 5f..200f, 38, { "${it.roundToInt()}" }) { v ->
                        vm.update { it.copy(dailyGoal = v.roundToInt()) }
                    }
                    SliderRow(stringResource(R.string.settings_max_reviews), s.maxReviewsPerDay.toFloat(), 50f..1000f, 18, { "${it.roundToInt()}" }) { v ->
                        vm.update { it.copy(maxReviewsPerDay = v.roundToInt()) }
                    }
                    val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
                    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
                    SliderRow(
                        stringResource(R.string.settings_day_start),
                        s.dayStartHour.toFloat(),
                        0f..8f,
                        7,
                        { app.ouilearn.ui.components.formatTimeOfDay(it.roundToInt() * 60, is24Hour, locale) },
                    ) { v ->
                        vm.update { it.copy(dayStartHour = v.roundToInt()) }
                    }
                }
                Folder(SettingsFolder.Content, nav) {
                    ChoiceRow(
                        stringResource(R.string.settings_start_level),
                        s.startLevel,
                        Level.entries,
                        { "${it.name} · ${levelTitle(it)}" },
                    ) { l -> vm.update { it.copy(startLevel = l) } }
                    ActionRow(
                        stringResource(R.string.selfcheck_title),
                        stringResource(R.string.settings_level_check_summary),
                    ) { levelCheckDialog = true }
                    ActionRow(stringResource(R.string.topics_title), stringResource(R.string.settings_topics_summary), onTopics)
                    if (s.startLevel > Level.A1) {
                        ActionRow(stringResource(R.string.today_triage_title), stringResource(R.string.settings_triage_summary), onTriage)
                        SwitchRow(
                            stringResource(R.string.settings_mix_easier),
                            s.mixEasierWords,
                            { v -> vm.update { it.copy(mixEasierWords = v) } },
                            stringResource(R.string.settings_mix_easier_help),
                        )
                        if (s.mixEasierWords) {
                            SliderRow(stringResource(R.string.settings_easier_per_day), s.easierPerDay.toFloat(), 1f..20f, 18, { "${it.roundToInt()}" }) { v ->
                                vm.update { it.copy(easierPerDay = v.roundToInt()) }
                            }
                        }
                    }
                    ChipsRow(stringResource(R.string.settings_levels), Level.entries, s.levels, { it.name }) { v ->
                        vm.update { it.copy(levels = v) }
                    }
                    ChipsRow(
                        stringResource(R.string.settings_decks),
                        listOf("core", "frequency"),
                        s.decks,
                        { stringResource(if (it == "core") R.string.deck_core else R.string.deck_frequency) },
                    ) { v -> vm.update { it.copy(decks = v) } }
                    ChipsRow(stringResource(R.string.settings_types), EntryType.entries, s.types, { typeLabel(it) }) { v ->
                        vm.update { it.copy(types = v) }
                    }
                    ChoiceRow(
                        stringResource(R.string.settings_order),
                        s.newCardOrder,
                        NewCardOrder.entries,
                        { stringResource(if (it == NewCardOrder.ByLevel) R.string.order_level else R.string.order_random) },
                    ) { o -> vm.update { it.copy(newCardOrder = o) } }
                    SwitchRow(
                        stringResource(R.string.settings_review_mastered),
                        s.reviewMastered,
                        { v -> vm.update { it.copy(reviewMastered = v) } },
                        stringResource(R.string.settings_review_mastered_help),
                    )
                }
                Folder(SettingsFolder.Cards, nav) {
                    SwitchRow(stringResource(R.string.settings_show_examples), s.showExamples, { v -> vm.update { it.copy(showExamples = v) } })
                    SwitchRow(
                        stringResource(R.string.settings_show_register),
                        s.showRegister,
                        { v -> vm.update { it.copy(showRegister = v) } },
                        stringResource(R.string.settings_show_register_help),
                    )
                    SwitchRow(stringResource(R.string.settings_show_intervals), s.showIntervals, { v -> vm.update { it.copy(showIntervals = v) } })
                    SwitchRow(
                        stringResource(R.string.settings_lesson_rewards),
                        s.lessonRewards,
                        { v -> vm.update { it.copy(lessonRewards = v) } },
                        stringResource(R.string.settings_lesson_rewards_summary),
                    )
                    SwitchRow(
                        stringResource(R.string.settings_mark_words),
                        s.markHardWords,
                        { v -> vm.update { it.copy(markHardWords = v) } },
                        stringResource(R.string.settings_mark_words_summary),
                    )
                }
                Folder(SettingsFolder.Pronunciation, nav) {
                    ChoiceRow(
                        stringResource(R.string.settings_autoplay),
                        s.autoplay,
                        Autoplay.entries,
                        { autoplayLabel(it) },
                    ) { a -> vm.update { it.copy(autoplay = a) } }
                    ChoiceRow(
                        stringResource(R.string.settings_voice),
                        s.voiceAccent,
                        VoiceAccent.entries,
                        { voiceLabel(it, s.region) },
                    ) { a -> vm.update { it.copy(voiceAccent = a) } }
                    SliderRow(stringResource(R.string.settings_speech_rate), s.speechRate, 0.5f..1.5f, 9, { "%.1f×".format(it) }) { v ->
                        vm.update { it.copy(speechRate = (v * 10).roundToInt() / 10f) }
                    }
                    ActionRow(stringResource(R.string.settings_test_voice)) { vm.testVoice() }
                    ActionRow(stringResource(R.string.settings_tts_system), stringResource(R.string.settings_tts_system_help)) {
                        try {
                            context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: ActivityNotFoundException) {
                            vm.showMessage(R.string.settings_tts_unavailable)
                        }
                    }
                    SwitchRow(
                        stringResource(R.string.settings_sounds),
                        s.soundEffects,
                        { v ->
                            vm.update { it.copy(soundEffects = v) }
                            if (v) vm.previewSound(s.soundVolume)
                        },
                        stringResource(R.string.settings_sounds_help),
                    )
                    if (s.soundEffects) {
                        SliderRow(stringResource(R.string.settings_sound_volume), s.soundVolume, 0.1f..1f, 8, { "${(it * 100).roundToInt()}%" }) { v ->
                            val volume = (v * 10).roundToInt() / 10f
                            vm.update { it.copy(soundVolume = volume) }
                            vm.previewSound(volume)
                        }
                        ActionRow(stringResource(R.string.settings_test_sound)) { vm.previewSound(s.soundVolume) }
                    }
                }
                Folder(SettingsFolder.Appearance, nav) {
                    ChoiceRow(
                        stringResource(R.string.settings_theme),
                        s.theme,
                        ThemeMode.entries,
                        { themeLabel(it) },
                    ) { t -> vm.update { it.copy(theme = t) } }
                    // Swatches in the current mode's colours, so dark mode shows how each set looks in the dark.
                    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                    val wallpaper = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                        listOf(ColourChoice(WALLPAPER, stringResource(R.string.colours_wallpaper), scheme.swatch()))
                    } else {
                        emptyList()
                    }
                    val palettes = Palette.entries.map { p -> ColourChoice(p.name, paletteLabel(p), paletteScheme(p, dark).swatch()) }
                    ColoursRow(
                        stringResource(R.string.settings_colours),
                        wallpaper + palettes,
                        selected = if (s.dynamicColor && wallpaper.isNotEmpty()) WALLPAPER else s.palette.name,
                    ) { key ->
                        if (key == WALLPAPER) {
                            vm.update { it.copy(dynamicColor = true) }
                        } else {
                            vm.update { it.copy(dynamicColor = false, palette = Palette.valueOf(key)) }
                        }
                    }
                    if (s.theme != ThemeMode.Light) {
                        SwitchRow(
                            stringResource(R.string.settings_pure_black),
                            s.pureBlack,
                            { v -> vm.update { it.copy(pureBlack = v) } },
                            stringResource(R.string.settings_pure_black_help),
                        )
                    }
                    SwitchRow(
                        stringResource(R.string.settings_high_contrast),
                        s.highContrast,
                        { v -> vm.update { it.copy(highContrast = v) } },
                        stringResource(R.string.settings_high_contrast_help),
                    )
                    if (nav.query.isEmpty()) {
                        AppearancePreviewCard(s)
                    }
                    SliderRow(stringResource(R.string.settings_ui_text_size), s.uiTextScale, 0.85f..1.4f, 10, { "${(it * 100).roundToInt()}%" }) { v ->
                        vm.update { it.copy(uiTextScale = (v * 100).roundToInt() / 100f) }
                    }
                    SliderRow(stringResource(R.string.settings_text_size), s.cardTextScale, 0.8f..1.5f, 13, { "${(it * 100).roundToInt()}%" }) { v ->
                        vm.update { it.copy(cardTextScale = (v * 20).roundToInt() / 20f) }
                    }
                    ChoiceRow(
                        stringResource(R.string.settings_card_font),
                        s.cardFont,
                        CardFont.entries,
                        { stringResource(if (it == CardFont.Serif) R.string.font_serif else R.string.font_sans) },
                    ) { f -> vm.update { it.copy(cardFont = f) } }
                }
                Folder(SettingsFolder.Effects, nav) {
                    SwitchRow(
                        stringResource(R.string.settings_haptics),
                        s.haptics,
                        { v -> vm.update { it.copy(haptics = v) } },
                        stringResource(R.string.settings_haptics_help),
                    )
                    SwitchRow(
                        stringResource(R.string.settings_animations),
                        s.animations,
                        { v -> vm.update { it.copy(animations = v) } },
                        stringResource(R.string.settings_animations_help),
                    )
                    if (s.animations) {
                        ChoiceRow(
                            stringResource(R.string.settings_animation_speed),
                            s.animationSpeed,
                            AnimationSpeed.entries,
                            { speedLabel(it) },
                        ) { a -> vm.update { it.copy(animationSpeed = a) } }
                    }
                    SwitchRow(
                        stringResource(R.string.settings_celebrations),
                        s.celebrations,
                        { v -> vm.update { it.copy(celebrations = v) } },
                        stringResource(R.string.settings_celebrations_help),
                    )
                }
                Folder(SettingsFolder.Data, nav) {
                    ActionRow(stringResource(R.string.backup_export), stringResource(R.string.backup_export_help)) { exportDialog = true }
                    SwitchRow(
                        stringResource(R.string.auto_backup),
                        s.autoBackup,
                        { on ->
                            if (on && s.autoBackupFolder.isEmpty()) {
                                try {
                                    folderLauncher.launch(null)
                                } catch (_: android.content.ActivityNotFoundException) {
                                    vm.showMessage(R.string.auto_backup_failed)
                                }
                            } else {
                                vm.update { it.copy(autoBackup = on) }
                            }
                        },
                        stringResource(R.string.auto_backup_help, AutoBackup.KEEP),
                    )
                    if (s.autoBackup) {
                        ActionRow(
                            stringResource(R.string.auto_backup_folder),
                            AutoBackup.folderLabel(s.autoBackupFolder) + "\n" + if (s.lastAutoBackup > 0) {
                                stringResource(R.string.auto_backup_last, dateTimeLabel(s.lastAutoBackup))
                            } else {
                                stringResource(R.string.auto_backup_never)
                            },
                        ) {
                            try {
                                folderLauncher.launch(null)
                            } catch (_: android.content.ActivityNotFoundException) {
                                vm.showMessage(R.string.auto_backup_failed)
                            }
                        }
                        ActionRow(stringResource(R.string.auto_backup_now)) { vm.backupNow() }
                    }
                    ActionRow(stringResource(R.string.backup_import), stringResource(R.string.backup_import_help)) {
                        try {
                            importLauncher.launch(arrayOf("*/*"))
                        } catch (_: android.content.ActivityNotFoundException) {
                            vm.showMessage(R.string.backup_failed)
                        }
                    }
                    ActionRow(stringResource(R.string.anki_export), stringResource(R.string.anki_export_help)) {
                        try {
                            ankiLauncher.launch("ouilearn-anki-${LocalDate.now()}.txt")
                        } catch (_: android.content.ActivityNotFoundException) {
                            vm.showMessage(R.string.backup_failed)
                        }
                    }
                    ActionRow(stringResource(R.string.reset_title), stringResource(R.string.reset_summary)) { resetDialog = true }
                }
                Folder(SettingsFolder.About, nav) {
                    ActionRow(stringResource(R.string.feedback_feature), stringResource(R.string.feedback_help)) {
                        feedbackDialog = true
                    }
                    ActionRow(stringResource(R.string.feedback_bug), stringResource(R.string.feedback_help)) {
                        feedbackDialog = false
                    }
                    ActionRow(stringResource(R.string.settings_replay_tour), stringResource(R.string.settings_replay_tour_summary)) {
                        vm.update { it.copy(tutorialSeen = false) }
                        onTutorial()
                    }
                    ActionRow(stringResource(R.string.about_title), stringResource(R.string.about_summary), onAbout)
                }
                if (nav.query.isNotEmpty() && !match.any) {
                    Text(
                        stringResource(R.string.settings_search_none, nav.query),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                }
            }
        }
    }

    if (exportDialog) {
        ExportDialog(
            onDismiss = { exportDialog = false },
            onConfirm = { password ->
                exportDialog = false
                exportExpectEncrypted = password != null
                vm.setExportPassword(password)
                try {
                    exportLauncher.launch("ouilearn-${LocalDate.now()}.ouilearn")
                } catch (_: android.content.ActivityNotFoundException) {
                    exportExpectEncrypted = false
                    vm.setExportPassword(null)
                    vm.showMessage(R.string.backup_failed)
                }
            },
        )
    }

    if (resetDialog) {
        ResetDialog(
            onDismiss = { resetDialog = false },
            onBackUpFirst = {
                resetDialog = false
                exportDialog = true
            },
            onConfirm = {
                resetDialog = false
                vm.resetEverything()
            },
        )
    }

    editingReminderIndex?.let { idx ->
        val times = settings?.reminderTimes ?: listOf(19 * 60)
        val initial = if (idx in times.indices) times[idx] else ((times.lastOrNull() ?: (19 * 60)) + 60) % (24 * 60)
        ReminderTimeDialog(
            initialMinutes = initial,
            onDismiss = { editingReminderIndex = null },
            onSave = { minutes ->
                editingReminderIndex = null
                vm.update { cur ->
                    val updated = if (idx in cur.reminderTimes.indices) {
                        cur.reminderTimes.toMutableList().apply { this[idx] = minutes }
                    } else {
                        cur.reminderTimes + minutes
                    }
                    cur.withReminderTimes(updated)
                }
            },
        )
    }

    if (levelCheckDialog) {
        val current = settings?.startLevel ?: Level.A1
        app.ouilearn.ui.components.LevelCheckDialog(
            current = current,
            onDismiss = { levelCheckDialog = false },
            onApply = { level ->
                levelCheckDialog = false
                vm.update { it.copy(startLevel = level) }
            },
        )
    }

    feedbackDialog?.let { isFeature ->
        FeedbackDialog(
            featureRequest = isFeature,
            onDismiss = { feedbackDialog = null },
            onSend = { title, details ->
                feedbackDialog = null
                Feedback.general(context, featureRequest = isFeature, title = title, details = details)
            },
        )
    }

    when (val p = prompt) {
        is BackupPrompt.ImportPassword -> PasswordDialog(
            wrong = p.wrong,
            onDismiss = vm::dismissPrompt,
            onConfirm = { vm.confirmPassword(p.uri, it) },
        )
        is BackupPrompt.ConfirmImport -> AlertDialog(
            onDismissRequest = vm::dismissPrompt,
            title = { Text(stringResource(R.string.backup_confirm_title)) },
            text = { Text(stringResource(R.string.backup_confirm_body)) },
            confirmButton = { TextButton(onClick = { vm.import(p.uri, p.password) }) { Text(stringResource(R.string.backup_replace)) } },
            dismissButton = { TextButton(onClick = vm::dismissPrompt) { Text(stringResource(R.string.action_cancel)) } },
        )
        null -> Unit
    }
}

/** The groups Settings is split into, in the order they're listed. */
private enum class SettingsFolder(val title: Int, val summary: Int, val icon: ImageVector) {
    General(R.string.settings_general, R.string.settings_folder_general, Icons.Outlined.Tune),
    Study(R.string.settings_study, R.string.settings_folder_study, Icons.Outlined.School),
    Content(R.string.settings_content, R.string.settings_folder_content, Icons.Outlined.Category),
    Cards(R.string.settings_cards, R.string.settings_folder_cards, Icons.Outlined.Style),
    Pronunciation(R.string.settings_pronunciation, R.string.settings_folder_pronunciation, Icons.AutoMirrored.Outlined.VolumeUp),
    Appearance(R.string.settings_appearance, R.string.settings_folder_appearance, Icons.Outlined.Palette),
    Effects(R.string.settings_effects, R.string.settings_folder_effects, Icons.Outlined.Vibration),
    Data(R.string.settings_data, R.string.settings_folder_data, Icons.Outlined.Backup),
    About(R.string.settings_about, R.string.settings_folder_about, Icons.Outlined.Info),
}

/** The colour choice that follows the wallpaper (Android 12 and later). */
private const val WALLPAPER = "wallpaper"

/** A colour set's main colour, its second colour and its accent, for its swatch. */
private fun ColorScheme.swatch(): List<Color> = listOf(primary, secondaryContainer, tertiary)

private class SettingsNav(val query: String, val open: SettingsFolder?, val match: SearchMatch)

/** Shows a folder's rows when it is open, or the rows that match while searching. */
@Composable
private fun Folder(folder: SettingsFolder, nav: SettingsNav, content: @Composable () -> Unit) {
    when {
        nav.query.isNotEmpty() -> {
            val filter = SettingsFilter(nav.query, stringResource(folder.title), nav.match)
            CompositionLocalProvider(LocalSettingsFilter provides filter) { content() }
        }
        nav.open == folder -> content()
    }
}

@Composable
private fun ExportDialog(onDismiss: () -> Unit, onConfirm: (CharArray?) -> Unit) {
    var encrypt by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val tooShort = encrypt && password.length < 8
    val mismatch = encrypt && password != repeat
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_export)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SwitchRow(stringResource(R.string.backup_encrypt), encrypt, { encrypt = it }, stringResource(R.string.backup_encrypt_help))
                if (encrypt) {
                    OutlinedTextField(
                        password, { password = it },
                        label = { Text(stringResource(R.string.backup_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        supportingText = { if (tooShort) Text(stringResource(R.string.backup_password_short)) },
                    )
                    OutlinedTextField(
                        repeat, { repeat = it },
                        label = { Text(stringResource(R.string.backup_password_repeat)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        isError = mismatch && repeat.isNotEmpty(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !tooShort && !mismatch, onClick = { onConfirm(if (encrypt) password.toCharArray() else null) }) {
                Text(stringResource(R.string.backup_choose_file))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Erasing everything needs a deliberate tick, and offers a backup first. */
@Composable
private fun ResetDialog(onDismiss: () -> Unit, onBackUpFirst: () -> Unit, onConfirm: () -> Unit) {
    var understood by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(stringResource(R.string.reset_confirm_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.reset_confirm_body))
                OutlinedButton(onClick = onBackUpFirst, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.reset_backup_first))
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(understood, role = Role.Checkbox) { understood = it },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = understood, onCheckedChange = null)
                    Text(stringResource(R.string.reset_understand), Modifier.padding(start = 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = understood,
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.reset_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun PasswordDialog(wrong: Boolean, onDismiss: () -> Unit, onConfirm: (CharArray) -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_password_title)) },
        text = {
            OutlinedTextField(
                password, { password = it },
                label = { Text(stringResource(R.string.backup_password)) },
                singleLine = true,
                isError = wrong,
                supportingText = { if (wrong) Text(stringResource(R.string.backup_wrong_password)) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
        },
        confirmButton = {
            TextButton(enabled = password.isNotEmpty(), onClick = { onConfirm(password.toCharArray()) }) {
                Text(stringResource(R.string.action_continue))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
fun directionsLabel(d: StudyDirections) = stringResource(
    when (d) {
        StudyDirections.Both -> R.string.directions_both
        StudyDirections.FrenchToEnglish -> R.string.direction_fr_en
        StudyDirections.EnglishToFrench -> R.string.direction_en_fr
    },
)

@Composable
private fun autoplayLabel(a: Autoplay) = stringResource(
    when (a) {
        Autoplay.Never -> R.string.autoplay_never
        Autoplay.WhenShown -> R.string.autoplay_shown
        Autoplay.AfterReveal -> R.string.autoplay_reveal
    },
)

@Composable
private fun voiceLabel(v: VoiceAccent, region: Region) = when (v) {
    VoiceAccent.FollowRegion -> stringResource(R.string.voice_follow_region, regionLabel(region))
    VoiceAccent.France -> stringResource(R.string.region_france)
    VoiceAccent.Quebec -> stringResource(R.string.region_quebec)
}

@Composable
private fun speedLabel(a: AnimationSpeed) = stringResource(
    when (a) {
        AnimationSpeed.Quick -> R.string.speed_quick
        AnimationSpeed.Normal -> R.string.speed_normal
        AnimationSpeed.Relaxed -> R.string.speed_relaxed
    },
)

@Composable
private fun themeLabel(t: ThemeMode) = stringResource(
    when (t) {
        ThemeMode.System -> if (androidx.compose.foundation.isSystemInDarkTheme()) R.string.theme_system_dark else R.string.theme_system_light
        ThemeMode.Light -> R.string.theme_light
        ThemeMode.Dark -> R.string.theme_dark
    },
)

@Composable
private fun paletteLabel(p: Palette) = stringResource(
    when (p) {
        Palette.Classic -> R.string.palette_classic
        Palette.Lavender -> R.string.palette_lavender
        Palette.Maple -> R.string.palette_maple
        Palette.Riviera -> R.string.palette_riviera
        Palette.Pistachio -> R.string.palette_pistachio
        Palette.Raspberry -> R.string.palette_raspberry
        Palette.CafeAuLait -> R.string.palette_cafe
        Palette.Sunflower -> R.string.palette_sunflower
        Palette.Tricolore -> R.string.palette_tricolore
    },
)

@Composable
private fun AppearancePreviewCard(settings: app.ouilearn.data.Settings) {
    val headStyle = MaterialTheme.typography.headlineSmall
    val exampleStyle = app.ouilearn.ui.theme.ExampleStyle
    val cardFont = app.ouilearn.ui.theme.LocalCardFont.current
    androidx.compose.material3.OutlinedCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(R.string.settings_appearance_preview),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    app.ouilearn.ui.components.fr("la maison"),
                    style = headStyle.copy(
                        fontFamily = cardFont,
                        fontSize = headStyle.fontSize * settings.cardTextScale,
                        lineHeight = headStyle.lineHeight * settings.cardTextScale,
                    ),
                )
                app.ouilearn.ui.components.GenderTag(app.ouilearn.core.deck.Gender.Feminine)
            }
            Text(
                "house; home",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                app.ouilearn.ui.components.fr("Notre maison est près de la gare."),
                style = exampleStyle.copy(
                    fontFamily = cardFont,
                    fontSize = exampleStyle.fontSize * settings.cardTextScale,
                    lineHeight = exampleStyle.lineHeight * settings.cardTextScale,
                ),
            )
        }
    }
}

@Composable
private fun dateTimeLabel(millis: Long): String {
    val context = LocalContext.current
    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
    val zdt = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault())
    val date = zdt.toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    val time = app.ouilearn.ui.components.formatTimeOfDay(
        zdt.hour * 60 + zdt.minute,
        android.text.format.DateFormat.is24HourFormat(context),
        locale,
    )
    return "$date, $time"
}

