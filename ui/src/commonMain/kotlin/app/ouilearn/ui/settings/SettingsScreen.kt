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

package app.ouilearn.ui.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.ouilearn.data.FewerNew
import app.ouilearn.data.RateOffer
import app.ouilearn.data.Settings
import app.ouilearn.data.backupPrefix
import app.ouilearn.data.currentZone
import app.ouilearn.data.offersRating
import app.ouilearn.ui.components.ChangingContent
import app.ouilearn.ui.components.FocusComesBack
import app.ouilearn.ui.components.ListPane
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.MessageHost
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PagePane
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.PlaceRow
import app.ouilearn.ui.components.arrowsLeaveSearch
import app.ouilearn.ui.components.focusSpot
import app.ouilearn.ui.components.followsTabs
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.ReadableWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.data.AnimationSpeed
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Palette
import app.ouilearn.data.StudyDirections
import app.ouilearn.data.ThemeMode
import app.ouilearn.data.VoiceAccent
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ReminderTimeDialog
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.SearchHint
import app.ouilearn.ui.components.SearchInBar
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.keepsFocus
import app.ouilearn.ui.components.leavesFocus
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.pressInList
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.components.rememberKeptFocus
import app.ouilearn.ui.components.rememberPanes
import app.ouilearn.ui.components.rememberReminderChanges
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.showNow
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.components.within
import app.ouilearn.ui.feedback.rememberFeedback
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.DateStyle
import app.ouilearn.ui.platform.LocalOpenedBackup
import app.ouilearn.ui.platform.autoBackupResult
import app.ouilearn.ui.platform.deviceInDarkTheme
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.platform.rememberBackupFolderPicker
import app.ouilearn.ui.platform.rememberCreateDocument
import app.ouilearn.ui.platform.rememberDateFormatter
import app.ouilearn.ui.platform.rememberNotificationPermission
import app.ouilearn.ui.platform.rememberOpenDocument
import app.ouilearn.ui.platform.rememberSystemSettings
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.platform.timeOfDay
import app.ouilearn.ui.platform.today
import app.ouilearn.ui.rememberLanguageSettings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_open_settings
import app.ouilearn.ui.res.anki_exported
import app.ouilearn.ui.res.auto_backup_failed
import app.ouilearn.ui.res.auto_backup_kept
import app.ouilearn.ui.res.autoplay_never
import app.ouilearn.ui.res.autoplay_reveal
import app.ouilearn.ui.res.autoplay_shown
import app.ouilearn.ui.res.backup_exported
import app.ouilearn.ui.res.backup_incomplete
import app.ouilearn.ui.res.listen_busy
import app.ouilearn.ui.res.start_with_computer_refused
import app.ouilearn.ui.res.listen_no_voice
import app.ouilearn.ui.res.listen_voice_failed
import app.ouilearn.ui.res.reset_failed
import app.ouilearn.ui.res.restore_copy_back
import app.ouilearn.ui.res.restore_copy_back_notes_kept
import app.ouilearn.ui.res.restore_not_saved
import app.ouilearn.ui.res.backup_damaged
import app.ouilearn.ui.res.backup_failed
import app.ouilearn.ui.res.backup_imported
import app.ouilearn.ui.res.backup_imported_notes_kept
import app.ouilearn.ui.res.backup_newer
import app.ouilearn.ui.res.backup_unreadable
import app.ouilearn.ui.res.backup_unsupported
import app.ouilearn.ui.res.direction_en_fr
import app.ouilearn.ui.res.direction_fr_en
import app.ouilearn.ui.res.directions_both
import app.ouilearn.ui.res.nav_settings
import app.ouilearn.ui.res.palette_cafe
import app.ouilearn.ui.res.palette_classic
import app.ouilearn.ui.res.palette_lavender
import app.ouilearn.ui.res.palette_maple
import app.ouilearn.ui.res.palette_pistachio
import app.ouilearn.ui.res.palette_raspberry
import app.ouilearn.ui.res.palette_riviera
import app.ouilearn.ui.res.palette_sunflower
import app.ouilearn.ui.res.palette_tricolore
import app.ouilearn.ui.res.region_france
import app.ouilearn.ui.res.region_quebec
import app.ouilearn.ui.res.reminder_permission_denied
import app.ouilearn.ui.res.routine_paste
import app.ouilearn.ui.res.routine_paste_line
import app.ouilearn.ui.res.routine_share_copied
import app.ouilearn.ui.res.settings_about
import app.ouilearn.ui.res.settings_appearance
import app.ouilearn.ui.res.settings_appearance_preview
import app.ouilearn.ui.res.settings_cards
import app.ouilearn.ui.res.settings_content
import app.ouilearn.ui.res.settings_data
import app.ouilearn.ui.res.settings_effects
import app.ouilearn.ui.res.settings_folder_about
import app.ouilearn.ui.res.settings_folder_appearance
import app.ouilearn.ui.res.settings_folder_cards
import app.ouilearn.ui.res.settings_folder_content
import app.ouilearn.ui.res.settings_folder_data
import app.ouilearn.ui.res.settings_folder_effects
import app.ouilearn.ui.res.settings_folder_general
import app.ouilearn.ui.res.settings_folder_motion
import app.ouilearn.ui.res.settings_folder_pronunciation
import app.ouilearn.ui.res.settings_folder_study
import app.ouilearn.ui.res.settings_general
import app.ouilearn.ui.res.settings_motion
import app.ouilearn.ui.res.settings_pronunciation
import app.ouilearn.ui.res.settings_routine
import app.ouilearn.ui.res.settings_routine_summary
import app.ouilearn.ui.res.settings_search
import app.ouilearn.ui.res.settings_search_clear
import app.ouilearn.ui.res.settings_search_none
import app.ouilearn.ui.res.settings_study
import app.ouilearn.ui.res.settings_tts_unavailable
import app.ouilearn.ui.res.speed_normal
import app.ouilearn.ui.res.speed_quick
import app.ouilearn.ui.res.speed_relaxed
import app.ouilearn.ui.res.theme_dark
import app.ouilearn.ui.res.theme_light
import app.ouilearn.ui.res.theme_system_dark
import app.ouilearn.ui.res.theme_system_light
import app.ouilearn.ui.res.voice_follow_region
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.Spacing
import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The view model of Settings, which setup restores a backup with too. */
@Composable
internal fun settingsViewModel(): SettingsViewModel = appViewModel { c ->
    SettingsViewModel(
        c.settings, c.backups, c.speaker, c.sounds,
        autoBackup = c::autoBackupResult,
        restore = c::restore,
        resetAll = c::resetEverything,
        addPassedLessonSentences = { c.study.addLessonSentences(c.lessonProgress.passed) },
        addListeningCards = { c.study.addListeningCards() },
        scopeChanged = c.study::scopeChanged,
        regionPaused = { c.deck.paused.pausedByLearner() },
        newLowered = { FewerNew.lowered(c.settings, c.study) },
        handOver = c.files::handOver,
        offersRating = if (c.storeListing == null) flowOf(false) else c.offersRating(),
        restoreCopies = c.restoreCopies,
        goBack = c::goBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onAbout: () -> Unit,
    onTriage: () -> Unit,
    onTopics: () -> Unit,
    onTutorial: () -> Unit,
    onMoved: () -> Unit,
    onRoutine: () -> Unit,
    onPasteRoutine: () -> Unit,
    onResetDone: () -> Unit,
    resetTick: Int = 0,
    /** The folder to open at, by its name, or [DAILY_LIMITS], or null for the list. */
    startAt: String? = null,
) {
    val vm = settingsViewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val offersRating by vm.offersRating.collectAsStateWithLifecycle()
    ComeInWith(ready = settings != null && offersRating != null)
    val message by vm.message.collectAsStateWithLifecycle()
    val notesKept by vm.notesKept.collectAsStateWithLifecycle()
    val prompt by vm.prompt.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val resetDone by vm.resetDone.collectAsStateWithLifecycle()
    // Asked each time Settings opens, as a voice can be added while the app runs. The answer takes a moment. It
    // is read here and not in the row, so that a search which found nothing before it looks again.
    val offersComputerVoice = produceState(false, vm) { value = vm.offersComputerVoice() }.value
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val languages = rememberLanguageSettings()
    val system = rememberSystemSettings()
    val feedback = rememberFeedback()
    val languageState = remember { mutableStateOf(languages.language()) }
    val englishState = remember { mutableStateOf(languages.english()) }
    val container = appContainer()
    val deck = container.deck

    LaunchedEffect(resetDone) {
        if (resetDone) {
            vm.resetHandled()
            // Like a fresh install, the interface language and the spelling go back to following the
            // phone, so setup selects the device's language again. Setup opens first: if either
            // change restarts the screen, it comes back on setup.
            englishState.value = EnglishChoice.Default
            languageState.value = AppLanguage.System
            onResetDone()
            languages.setLanguage(AppLanguage.System)
            languages.setEnglish(EnglishChoice.Default, deck::spellingChanged)
        }
    }

    val openNotes = LocalOpenNotes.current
    LaunchedEffect(message) { if (message == SettingsMessage.BackupImported || message == SettingsMessage.WentBack) openNotes?.unsay() }
    val messageText = message?.let {
        val withNotes = when (it) {
            SettingsMessage.BackupImported -> Res.plurals.backup_imported_notes_kept
            SettingsMessage.WentBack -> Res.plurals.restore_copy_back_notes_kept
            else -> null
        }
        if (withNotes != null && notesKept > 0) pluralStringResource(withNotes, notesKept, grouped(notesKept)) else stringResource(it.text)
    }
    LaunchedEffect(messageText) {
        if (messageText != null) {
            val shown = message
            // Taken away as it is shown, or it would come up again whenever the learner is back in Settings.
            scope.launch { snackbar.showNow(messageText) }
            vm.messageShown(shown)
        }
    }

    var exportExpectEncrypted by rememberSaveable { mutableStateOf(false) }
    val exportLauncher = rememberCreateDocument("application/octet-stream") { uri ->
        val encrypted = exportExpectEncrypted
        exportExpectEncrypted = false
        if (uri != null) vm.export(uri, expectEncrypted = encrypted) else vm.setExportPassword(null)
    }
    val ankiLauncher = rememberCreateDocument("text/plain") { uri ->
        uri?.let(vm::exportAnki)
    }
    val importLauncher = rememberOpenDocument { uri ->
        uri?.let(vm::pickedImport)
    }
    // A backup opened from outside the app, or chosen in place of a damaged database, is asked about like a picked one.
    val opened = LocalOpenedBackup.current
    LaunchedEffect(opened.file, opened.waits) {
        val file = opened.file?.takeIf { !opened.waits } ?: return@LaunchedEffect
        opened.taken = true
        opened.file = null
        vm.pickedImport(file)
    }
    DisposableEffect(opened) { onDispose { opened.taken = false } }
    val permDeniedMsg = stringResource(Res.string.reminder_permission_denied)
    val openSettingsLabel = stringResource(Res.string.action_open_settings)
    val saidFor = if (screenReaderOn()) SnackbarDuration.Indefinite else SnackbarDuration.Long
    val notificationPermission = rememberNotificationPermission { granted ->
        vm.update { it.copy(remindersEnabled = granted) }
        if (!granted) {
            scope.launch {
                val res = snackbar.showNow(permDeniedMsg, openSettingsLabel, saidFor)
                if (res == SnackbarResult.ActionPerformed) system.openNotificationSettings()
            }
        }
    }

    val exportDialogState = rememberSaveable { mutableStateOf(false) }
    var exportDialog by exportDialogState
    val editingReminderIndexState = rememberSaveable { mutableStateOf<Int?>(null) }
    var editingReminderIndex by editingReminderIndexState
    val reminders = rememberReminderChanges(snackbar, vm::update)
    val resetDialogState = rememberSaveable { mutableStateOf(false) }
    var resetDialog by resetDialogState
    val levelCheckDialogState = rememberSaveable { mutableStateOf(false) }
    var levelCheckDialog by levelCheckDialogState
    val feedbackDialogState = rememberSaveable { mutableStateOf<Boolean?>(null) }
    var feedbackDialog by feedbackDialogState
    val folderLauncher = rememberBackupFolderPicker(
        previous = { settings?.autoBackupFolder.orEmpty() },
        onPicked = vm::setAutoBackupFolder,
        onFailed = { vm.showMessage(SettingsMessage.AutoBackupFailed) },
    )

    // Kept while a page opened from a folder is on top, so Back from the routine or About returns to
    // that folder. The tab itself opens on the list, unless a page led to one folder ([startAt]).
    var query by rememberSaveable { mutableStateOf("") }
    var openName by rememberSaveable { mutableStateOf(folderNamed(startAt)) }
    val toLimits = rememberSaveable { mutableStateOf(startAt == DAILY_LIMITS) }
    var handledResetTick by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(resetTick) }
    if (resetTick != handledResetTick) {
        handledResetTick = resetTick
        query = ""
        openName = folderNamed(startAt)
        toLimits.value = startAt == DAILY_LIMITS
    }
    val folderAt = rememberSaveable(openName) { mutableIntStateOf(0) }
    val limits = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val trimmedQuery = query.trim()
    val openFolder = SettingsFolder.entries.firstOrNull { it.name == openName }
    val speed = LocalAnimationSpeed.current

    val searchField: @Composable () -> Unit = { SettingsSearchField(query) { query = it } }
    val firstFolder = remember { FocusRequester() }
    val keys = LocalPageKeys.current
    val rateCard: @Composable ColumnScope.() -> Unit = {
        container.storeListing?.let { listing ->
            val answer = {
                vm.update(RateOffer::answered)
                // The button that was pressed goes with the card.
                if (keys?.byKeys == true) firstFolder.requestFocus()
            }
            Unfold(offersRating == true && trimmedQuery.isEmpty()) { RateCard(listing.store, onRate = { answer(); listing.rate() }, onClose = answer) }
        }
    }
    // The open folder's rows, or every row that matches while searching.
    val folders: @Composable (SettingsNav, Settings) -> Unit = { nav, s ->
        Folder(SettingsFolder.General, nav) { GeneralFolder(languages, deck, s, vm, notificationPermission, system, editingReminderIndexState, reminders, englishState, languageState) }
        if (nav.query.isNotEmpty()) {
            CompositionLocalProvider(LocalSettingsFilter provides SettingsFilter(nav.query, "", nav.match)) {
                ActionRow(stringResource(Res.string.settings_routine), stringResource(Res.string.settings_routine_summary), onRoutine)
                ActionRow(stringResource(Res.string.routine_paste), stringResource(Res.string.routine_paste_line), onPasteRoutine)
            }
        }
        Folder(SettingsFolder.Study, nav) { StudyFolder(s, vm, Modifier.onPlaced { limits.value = it }) }
        Folder(SettingsFolder.Content, nav) { ContentFolder(s, vm, onTopics, onTriage, levelCheckDialogState) }
        Folder(SettingsFolder.Cards, nav) { CardsFolder(s, vm) }
        Folder(SettingsFolder.Pronunciation, nav) { PronunciationFolder(system, offersComputerVoice, s, vm) }
        Folder(SettingsFolder.Appearance, nav) { AppearanceFolder(s, { vm.update(it) }, showPreview = nav.query.isEmpty()) }
        Folder(SettingsFolder.Effects, nav) { EffectsFolder(s, vm) }
        Folder(SettingsFolder.Data, nav) { DataFolder(s, vm, ankiLauncher, folderLauncher, importLauncher, exportDialogState, resetDialogState) }
        Folder(SettingsFolder.About, nav) { AboutFolder(vm, onAbout, onTutorial, onMoved, feedbackDialogState) }
        if (nav.query.isNotEmpty() && !nav.match.any) {
            Text(
                stringResource(Res.string.settings_search_none, nav.query),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
    // With room for both, the folders stay listed beside the open one, as in a desktop app's preferences.
    val twoPane = LocalWideLayout.current && maxWidth >= TWO_PANE_WIDTH
    // What a search finds stands beside the list whichever folder is open. Alone, it stands on the list's own page, under the field.
    LaunchedEffect(twoPane, trimmedQuery.isEmpty()) { if (!twoPane && trimmedQuery.isNotEmpty()) openName = null }
    // Beside the list, Back returns from a picked folder to the first one, then leaves Settings.
    BackInPlace(enabled = trimmedQuery.isNotEmpty() || openFolder != null) {
        if (trimmedQuery.isNotEmpty()) query = "" else openName = null
    }
    PageColumn(if (twoPane) TWO_PANE_MAX_WIDTH else ReadableWidth) {
    PageScaffold(
        modifier = Modifier.sideSwipe(accepts = { it == Swipe.Previous && ((openFolder != null && !twoPane) || trimmedQuery.isNotEmpty()) }) {
            if (trimmedQuery.isNotEmpty()) query = "" else openName = null
        },
        topBar = {
            val title = stringResource(openFolder?.takeIf { !twoPane }?.title ?: Res.string.nav_settings)
            val inFolder = openFolder != null && trimmedQuery.isEmpty() && !twoPane
            // In a folder, the bar goes back to the list of folders.
            ScreenBar(title, onBack = if (inFolder) ({ openName = null }) else null) { barActions ->
                TopAppBar(
                    title = { BarTitle(title) },
                    actions = barActions,
                    navigationIcon = {
                        if (inFolder) {
                            Tip(stringResource(Res.string.action_back)) {
                                IconButton(onClick = { openName = null }) {
                                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                                }
                            }
                        }
                    },
                )
            }
        },
        snackbarHost = { MessageHost(snackbar, Modifier.padding(bottom = LocalTabBarClearance.current).followsTabs()) },
    ) { padding ->
        val s = settings ?: return@PageScaffold
        // The card comes with the list, and not a moment later above what is about to be pressed.
        if (offersRating == null) return@PageScaffold
        if (twoPane) {
            val selected = openFolder ?: SettingsFolder.General
            val panes = rememberPanes(split = true)
            Row(
                Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .fillMaxSize(),
            ) {
                val listScroll = rememberScrollState()
                ListPane(panes, split = true, Modifier.width(FOLDER_LIST_WIDTH).fillMaxHeight()) {
                    ScrollCueBox(
                        state = listScroll,
                        fadeColor = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(listScroll)
                                .selectableGroup()
                                .padding(bottom = 24.dp),
                        ) {
                            searchField()
                            rateCard()
                            SettingsFolder.entries.forEach { folder ->
                                val first = if (folder == SettingsFolder.entries.first()) Modifier.focusRequester(firstFolder) else Modifier
                                FolderItem(folder, selected = trimmedQuery.isEmpty() && folder == selected, if (folder == selected) first.focusSpot(panes.openRow) else first) {
                                    query = ""
                                    openName = folder.name.takeUnless { folder == SettingsFolder.General }
                                }
                                if (folder == SettingsFolder.General) RoutineItem(onRoutine)
                            }
                        }
                    }
                }
                PagePane(panes, Modifier.weight(1f).fillMaxHeight()) {
                    // Searching shows the matching rows of every folder in place of the open one.
                    ChangingContent(
                        if (trimmedQuery.isEmpty()) selected else null,
                        label = "settings folder",
                        change = { sideStep(forward = (targetState?.ordinal ?: -1) > (initialState?.ordinal ?: -1), speed) },
                        modifier = Modifier.fillMaxSize(),
                    ) { shown ->
                        val match = SearchMatch()
                        val nav = SettingsNav(trimmedQuery, shown, match)
                        SettingsPage(rememberFolderScroll(shown, folderAt).also { if (shown == SettingsFolder.Study) StartAtLimits(toLimits, limits.value, it) }, busy) {
                            if (shown != null) {
                                Text(
                                    stringResource(shown.title),
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics { heading() },
                                )
                            }
                            folders(nav, s)
                        }
                    }
                }
            }
            return@PageScaffold
        }
        val kept = rememberKeptFocus()
        val leave = leavesFocus(kept)
        // A folder slides in from the side and back out, like the app's other screens.
        ChangingContent(
            openFolder,
            label = "settings folder",
            change = { sideStep(forward = targetState != null, speed) },
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
                .fillMaxSize(),
        ) { shown ->
            val match = SearchMatch()
            val nav = SettingsNav(trimmedQuery, shown, match)
            if (shown == null) FocusComesBack(kept)
            SettingsPage(rememberFolderScroll(shown, folderAt).also { if (shown == SettingsFolder.Study) StartAtLimits(toLimits, limits.value, it) }, busy, if (shown == null) Modifier.keepsFocus(kept) else Modifier) {
                if (shown == null) searchField()
                if (shown == null) rateCard()
                if (nav.query.isEmpty() && shown == null) FolderRows(firstFolder, onOpen = { folder -> leave { openName = folder.name } }, onRoutine)
                folders(nav, s)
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
                if (!exportLauncher.launch("${backupPrefix(container.beta)}${today()}.ouilearn")) {
                    exportExpectEncrypted = false
                    vm.setExportPassword(null)
                    vm.showMessage(SettingsMessage.BackupFailed)
                }
            },
        )
    }

    if (resetDialog) {
        ResetDialog(
            copies = vm.restoreCopies.collectAsStateWithLifecycle().value.isNotEmpty(),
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
                reminders.save(times, times.getOrNull(idx), minutes)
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
                vm.update { it.withStartLevel(level) }
            },
        )
    }

    feedbackDialog?.let { isFeature ->
        FeedbackDialog(
            featureRequest = isFeature,
            onDismiss = { feedbackDialog = null },
            onSend = { title, details ->
                feedbackDialog = null
                feedback.general(featureRequest = isFeature, title = title, details = details)
            },
        )
    }

    when (val p = prompt) {
        is BackupPrompt.ImportPassword -> PasswordDialog(
            wrong = p.wrong,
            onDismiss = vm::dismissPrompt,
            onConfirm = { vm.confirmPassword(p.uri, it) },
        )
        is BackupPrompt.ConfirmImport -> ConfirmRestore(
            p.look,
            onConfirm = { vm.import(p.uri, p.password) },
            onCancel = vm::dismissPrompt,
            onBackUpFirst = {
                vm.dismissPrompt()
                exportDialog = true
            },
        )
        is BackupPrompt.NoCopy -> NoCopyDialog(onConfirm = { vm.restoreWithoutCopy(p.source) }, onCancel = vm::dismissPrompt)
        null -> Unit
    }
}

/** Back inside a page that is in place. It stands alone, so that the page isn't composed again as its slide ends. */
@Composable
private fun BackInPlace(enabled: Boolean, onBack: () -> Unit) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    BackHandler(enabled && lifecycle.isAtLeast(Lifecycle.State.RESUMED), onBack = onBack)
}

/**
 * The scroll place of the folder [shown], or of the list when it is null. A folder has one page beside
 * the list and another alone, so its place is also kept [at], where both begin when the width changes.
 */
@Composable
private fun rememberFolderScroll(shown: SettingsFolder?, at: MutableIntState): ScrollState {
    val scroll = rememberScrollState(if (shown != null) at.intValue else 0)
    if (shown != null) LaunchedEffect(scroll) { snapshotFlow { scroll.value }.collect { at.intValue = it } }
    return scroll
}

/** Takes the Study folder to its [limits] once, when a page led to them ([asked]). They are further down than a phone shows. */
@Composable
private fun StartAtLimits(asked: MutableState<Boolean>, limits: LayoutCoordinates?, scroll: ScrollState) {
    if (!asked.value || limits == null) return
    LaunchedEffect(limits) {
        // The folder as it was last open is gone, and this one is about to say where its limits are.
        if (!limits.isAttached) return@LaunchedEffect
        // The folder can still be open from before, scrolled to any place.
        scroll.scrollTo(limits.positionInParent().y.roundToInt())
        asked.value = false
    }
}

/** What opens Settings at the daily limits of the Study folder, in place of a folder's name. */
internal const val DAILY_LIMITS = "DailyLimits"

private fun folderNamed(startAt: String?): String? = if (startAt == DAILY_LIMITS) SettingsFolder.Study.name else startAt

/** The groups Settings is split into, in the order they're listed. */
internal enum class SettingsFolder(val title: StringResource, val summary: StringResource, val icon: ImageVector) {
    General(Res.string.settings_general, Res.string.settings_folder_general, Icons.Outlined.Tune),
    Study(Res.string.settings_study, Res.string.settings_folder_study, Icons.Outlined.School),
    Content(Res.string.settings_content, Res.string.settings_folder_content, Icons.Outlined.Category),
    Cards(Res.string.settings_cards, Res.string.settings_folder_cards, Icons.Outlined.Style),
    Pronunciation(Res.string.settings_pronunciation, Res.string.settings_folder_pronunciation, Icons.AutoMirrored.Outlined.VolumeUp),
    Appearance(Res.string.settings_appearance, Res.string.settings_folder_appearance, Icons.Outlined.Palette),
    Effects(
        if (pointsWithMouse()) Res.string.settings_motion else Res.string.settings_effects,
        if (pointsWithMouse()) Res.string.settings_folder_motion else Res.string.settings_folder_effects,
        if (pointsWithMouse()) Icons.Outlined.AutoAwesome else Icons.Outlined.Vibration,
    ),
    Data(Res.string.settings_data, Res.string.settings_folder_data, Icons.Outlined.Backup),
    About(Res.string.settings_about, Res.string.settings_folder_about, Icons.Outlined.Info),
}

/** The colour choice that follows the wallpaper (Android 12 and later). */
internal const val WALLPAPER = "wallpaper"

/** A colour set's main colour, its second colour and its accent, for its swatch. */
internal fun ColorScheme.swatch(): List<Color> = listOf(primary, secondaryContainer, tertiary)

internal class SettingsNav(val query: String, val open: SettingsFolder?, val match: SearchMatch)

/** From this width Settings lists its folders beside the open one. */
private val TWO_PANE_WIDTH = 840.dp
private val TWO_PANE_MAX_WIDTH = 1360.dp
private val FOLDER_LIST_WIDTH = 320.dp

@Composable
private fun SettingsSearchField(query: String, onQuery: (String) -> Unit) {
    // iOS puts the search field in its navigation bar.
    if (SearchInBar(query, stringResource(Res.string.settings_search), onQuery)) return
    OutlinedTextField(
        value = query,
        onValueChange = { onQuery(it.within(query)) },
        placeholder = { SearchHint(stringResource(Res.string.settings_search)) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = if (query.isEmpty()) null else ({
            Tip(stringResource(Res.string.settings_search_clear)) {
                IconButton(onClick = { onQuery("") }) {
                    Icon(Icons.Outlined.Clear, contentDescription = stringResource(Res.string.settings_search_clear))
                }
            }
        }),
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).arrowsLeaveSearch(),
    )
}

/** A page of settings that scrolls: the list of folders, an open one, or what a search found. */
@Composable
private fun SettingsPage(scroll: ScrollState, busy: Boolean, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    ScrollToTopOnReselect(scroll)
    ScrollCueBox(
        state = scroll,
        fadeColor = MaterialTheme.colorScheme.background,
        bottomInset = LocalTabBarClearance.current,
        modifier = Modifier.fillMaxSize().then(modifier),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(scroll)
                .padding(bottom = tabPageBottom(24.dp)),
        ) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            content()
        }
    }
}

/** The folders as a list of their own, on a page too narrow to show the open one beside them. */
@Composable
private fun FolderRows(first: FocusRequester, onOpen: (SettingsFolder) -> Unit, onRoutine: () -> Unit) {
    Column(Modifier.padding(horizontal = Spacing.l - PLACE_INSET)) {
        SettingsFolder.entries.forEach { folder ->
            if (folder != SettingsFolder.entries.first()) PlaceDivider()
            val focus = if (folder == SettingsFolder.entries.first()) Modifier.focusRequester(first) else Modifier
            PlaceRow(folder.icon, stringResource(folder.title), stringResource(pointerWording(folder.summary)), { onOpen(folder) }, focus)
            if (folder == SettingsFolder.General) {
                PlaceDivider()
                PlaceRow(Icons.Outlined.EventRepeat, stringResource(Res.string.settings_routine), stringResource(Res.string.settings_routine_summary), onRoutine)
            }
        }
    }
}

/** A name in the list beside the open folder. In large text it can take two lines, which keep clear of the rows around them. */
@Composable
private fun ListName(name: String) = Text(name, Modifier.padding(vertical = Spacing.s))

/** A folder in the list beside the open one, marked while it is open. */
@Composable
private fun FolderItem(folder: SettingsFolder, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { ListName(stringResource(folder.title)) },
        icon = { Icon(folder.icon, contentDescription = null) },
        selected = selected,
        onClick = pressInList(selected, onClick),
        modifier = modifier.padding(horizontal = 12.dp),
    )
}

/** The routine in the list beside the open folder. It has a page of its own, so it is never the open one. */
@Composable
private fun RoutineItem(onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { ListName(stringResource(Res.string.settings_routine)) },
        icon = { Icon(Icons.Outlined.EventRepeat, contentDescription = null) },
        badge = { Chevron() },
        selected = false,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 12.dp),
    )
}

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
fun directionsLabel(d: StudyDirections) = stringResource(
    when (d) {
        StudyDirections.Both -> Res.string.directions_both
        StudyDirections.FrenchToEnglish -> Res.string.direction_fr_en
        StudyDirections.EnglishToFrench -> Res.string.direction_en_fr
    },
)

@Composable
internal fun autoplayLabel(a: Autoplay) = stringResource(
    when (a) {
        Autoplay.Never -> Res.string.autoplay_never
        Autoplay.WhenShown -> Res.string.autoplay_shown
        Autoplay.AfterReveal -> Res.string.autoplay_reveal
    },
)

@Composable
internal fun voiceLabel(v: VoiceAccent, region: Region) = when (v) {
    VoiceAccent.FollowRegion -> stringResource(Res.string.voice_follow_region, regionLabel(region))
    VoiceAccent.France -> stringResource(Res.string.region_france)
    VoiceAccent.Quebec -> stringResource(Res.string.region_quebec)
}

@Composable
internal fun speedLabel(a: AnimationSpeed) = stringResource(
    when (a) {
        AnimationSpeed.Quick -> Res.string.speed_quick
        AnimationSpeed.Normal -> Res.string.speed_normal
        AnimationSpeed.Relaxed -> Res.string.speed_relaxed
    },
)

@Composable
internal fun themeLabel(t: ThemeMode) = stringResource(
    when (t) {
        ThemeMode.System -> if (deviceInDarkTheme()) Res.string.theme_system_dark else Res.string.theme_system_light
        ThemeMode.Light -> Res.string.theme_light
        ThemeMode.Dark -> Res.string.theme_dark
    },
)

@Composable
internal fun paletteLabel(p: Palette) = stringResource(
    when (p) {
        Palette.Classic -> Res.string.palette_classic
        Palette.Lavender -> Res.string.palette_lavender
        Palette.Maple -> Res.string.palette_maple
        Palette.Riviera -> Res.string.palette_riviera
        Palette.Pistachio -> Res.string.palette_pistachio
        Palette.Raspberry -> Res.string.palette_raspberry
        Palette.CafeAuLait -> Res.string.palette_cafe
        Palette.Sunflower -> Res.string.palette_sunflower
        Palette.Tricolore -> Res.string.palette_tricolore
    },
)

@Composable
internal fun AppearancePreviewCard(settings: app.ouilearn.data.Settings) {
    val headStyle = MaterialTheme.typography.headlineSmall
    val exampleStyle = app.ouilearn.ui.theme.ExampleStyle
    val cardFont = app.ouilearn.ui.theme.LocalCardFont.current
    Panel(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(Res.string.settings_appearance_preview),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    // As a card shows the noun, with or without its article (Settings, Study).
                    saidInFrench(app.ouilearn.ui.components.fr(if (settings.showArticles) "une maison" else "maison")),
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
                saidInFrench(app.ouilearn.ui.components.fr("Notre maison est près de la gare.")),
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
internal fun dateTimeLabel(millis: Long): String {
    val local = Instant.fromEpochMilliseconds(millis).toLocalDateTime(currentZone())
    val date = rememberDateFormatter(DateStyle.Medium)(local.date)
    val time = timeOfDay(local.hour * 60 + local.minute)
    return "$date, $time"
}

/** The words for each message. */
internal val SettingsMessage.text: StringResource
    get() = when (this) {
        SettingsMessage.BackupExported -> Res.string.backup_exported
        SettingsMessage.BackupIncomplete -> Res.string.backup_incomplete
        SettingsMessage.AnkiExported -> Res.string.anki_exported
        SettingsMessage.MessageCopied -> Res.string.routine_share_copied
        SettingsMessage.BackupImported -> Res.string.backup_imported
        SettingsMessage.WentBack -> Res.string.restore_copy_back
        SettingsMessage.BackupFailed -> Res.string.backup_failed
        SettingsMessage.BackupUnreadable -> Res.string.backup_unreadable
        SettingsMessage.BackupUnsupported -> Res.string.backup_unsupported
        SettingsMessage.BackupNewer -> Res.string.backup_newer
        SettingsMessage.BackupDamaged -> Res.string.backup_damaged
        SettingsMessage.RestoreNotSaved -> Res.string.restore_not_saved
        SettingsMessage.ResetFailed -> Res.string.reset_failed
        SettingsMessage.AutoBackupFailed -> Res.string.auto_backup_failed
        SettingsMessage.AutoBackupKept -> Res.string.auto_backup_kept
        SettingsMessage.VoiceUnavailable -> Res.string.settings_tts_unavailable
        SettingsMessage.NoFrenchVoice -> Res.string.listen_no_voice
        SettingsMessage.VoiceFailed -> Res.string.listen_voice_failed
        SettingsMessage.SoundInUse -> Res.string.listen_busy
        SettingsMessage.StartRefused -> Res.string.start_with_computer_refused
    }
