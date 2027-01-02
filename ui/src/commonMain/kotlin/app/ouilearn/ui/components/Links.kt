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

package app.ouilearn.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.phrases.LinkingWords
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.TextSpeeds
import app.ouilearn.data.routineKind
import app.ouilearn.ui.phrases.title
import app.ouilearn.ui.platform.KeepScreenOn
import app.ouilearn.ui.platform.percent
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.conj_card_two
import app.ouilearn.ui.res.culture_title
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.info_about
import app.ouilearn.ui.res.info_conj_body
import app.ouilearn.ui.res.info_conj_title
import app.ouilearn.ui.res.info_constructions_body
import app.ouilearn.ui.res.info_culture_body
import app.ouilearn.ui.res.info_easier_body
import app.ouilearn.ui.res.info_easier_title
import app.ouilearn.ui.res.info_expressions_body
import app.ouilearn.ui.res.info_gender_body
import app.ouilearn.ui.res.info_gender_title
import app.ouilearn.ui.res.info_grammar_body
import app.ouilearn.ui.res.info_lessons_body
import app.ouilearn.ui.res.info_lessons_title
import app.ouilearn.ui.res.info_linking_body
import app.ouilearn.ui.res.info_mistakes_body
import app.ouilearn.ui.res.info_mistakes_title
import app.ouilearn.ui.res.info_practice_body
import app.ouilearn.ui.res.info_reading_body
import app.ouilearn.ui.res.info_reading_title
import app.ouilearn.ui.res.info_settings
import app.ouilearn.ui.res.info_settings_elsewhere
import app.ouilearn.ui.res.info_situations_body
import app.ouilearn.ui.res.info_situations_title
import app.ouilearn.ui.res.info_small_words_body
import app.ouilearn.ui.res.info_small_words_title
import app.ouilearn.ui.res.info_topics_body
import app.ouilearn.ui.res.info_topics_title
import app.ouilearn.ui.res.info_which_tense_body
import app.ouilearn.ui.res.info_which_tense_title
import app.ouilearn.ui.res.lesson_practise_step
import app.ouilearn.ui.res.lesson_practise_tense
import app.ouilearn.ui.res.links_conjugation_tenses
import app.ouilearn.ui.res.links_family
import app.ouilearn.ui.res.phrase_constructions_title
import app.ouilearn.ui.res.phrase_expressions_title
import app.ouilearn.ui.res.phrase_linking_title
import app.ouilearn.ui.res.sayit_tab_practice
import app.ouilearn.ui.res.search_expressions
import app.ouilearn.ui.res.settings_auto_mark_readings
import app.ouilearn.ui.res.settings_auto_mark_readings_help
import app.ouilearn.ui.res.settings_gender_advanced
import app.ouilearn.ui.res.settings_gender_advanced_help
import app.ouilearn.ui.res.settings_keep_screen_on
import app.ouilearn.ui.res.settings_lesson_rewards
import app.ouilearn.ui.res.settings_lesson_rewards_summary
import app.ouilearn.ui.res.settings_mark_words
import app.ouilearn.ui.res.settings_mark_words_summary
import app.ouilearn.ui.res.settings_mix_easier
import app.ouilearn.ui.res.settings_mix_easier_help
import app.ouilearn.ui.res.settings_mix_levels
import app.ouilearn.ui.res.settings_mix_levels_help
import app.ouilearn.ui.res.settings_show_other_region
import app.ouilearn.ui.res.settings_show_other_region_help
import app.ouilearn.ui.res.settings_show_register
import app.ouilearn.ui.res.settings_show_register_help
import app.ouilearn.ui.res.settings_sounds
import app.ouilearn.ui.res.settings_sounds_help
import app.ouilearn.ui.res.settings_speech_rate
import app.ouilearn.ui.res.settings_strict_accents
import app.ouilearn.ui.res.settings_strict_accents_help
import app.ouilearn.ui.res.settings_text_rate
import app.ouilearn.ui.res.settings_topic_practice_counts
import app.ouilearn.ui.res.settings_topic_practice_counts_help
import app.ouilearn.ui.res.settings_ui_text_size
import app.ouilearn.ui.res.which_tense_link
import app.ouilearn.ui.res.words_link
import app.ouilearn.ui.routine.activity
import app.ouilearn.ui.smallwords.title
import app.ouilearn.ui.theme.LARGEST_PAGES
import app.ouilearn.ui.theme.LARGEST_TEXT
import app.ouilearn.ui.theme.LocalPageZoom
import app.ouilearn.ui.theme.SMALLEST_TEXT
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.whichtense.title
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Somewhere else in the app that goes with what the learner is looking at. Conjugation to
 * LinkingWords open a trainer: [AppLink.id] holds the tenses (Conjugation), the groups or a part of one
 * (Small words), or the cards to ask first (phrase trainers). Word opens the card [AppLink.id].
 */
enum class LinkKind(val routine: RoutineKind? = null) {
    Lesson(RoutineKind.Lessons),
    Situation(RoutineKind.Situations),
    Mistake(RoutineKind.Mistakes),
    Reading(RoutineKind.Readings),
    /** The page of the texts about culture. */
    Culture(RoutineKind.Culture),
    /** A topic's page. */
    Topic,
    Grammar,
    Conjugation(RoutineKind.Conjugation),
    /** Questions on one verb. */
    Verb,
    Gender(RoutineKind.LeOuLa),
    SmallWords(RoutineKind.SmallWords),
    /** A round on the groups in [AppLink.id], or the first page without any. */
    WhichTense(RoutineKind.WhichTense),
    CompareTenses,
    Expressions(RoutineKind.Expressions),
    Constructions(RoutineKind.Constructions),
    LinkingWords(RoutineKind.LinkingWords),
    Word,
    /** The cards of a [PhraseFamily], in the word list. */
    Family,
    /** A small word such as « dont », by its term. */
    GrammarWord,
}

/** [asWritten] keeps the label as the deck has it, for the one title that shows both regions' punctuation. */
data class AppLink(val kind: LinkKind, val id: String, val label: String, val asWritten: Boolean = false)

/** A row of links to related lessons, situations, mistakes, texts and topics, with a heading. */
@Composable
fun RelatedLinks(title: String, links: List<AppLink>, onOpen: (AppLink) -> Unit, modifier: Modifier = Modifier) {
    if (links.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        LinkChips(links, onOpen)
    }
}

/** The chips of [RelatedLinks], for a place that has its heading already. */
@Composable
fun LinkChips(links: List<AppLink>, onOpen: (AppLink) -> Unit) {
    ChipRows {
        links.forEach { link ->
            AssistChip(
                onClick = { onOpen(link) },
                modifier = Modifier.chipHeight(over = 6.dp),
                // A chip is as tall as one line; the padding keeps a title that wraps clear of its edges.
                label = {
                    val shown = if (link.asWritten) link.label else fr(link.label)
                    Text(if (link.kind == LinkKind.Word || link.kind == LinkKind.Reading || link.kind == LinkKind.GrammarWord) saidInFrench(shown) else AnnotatedString(shown), modifier = Modifier.padding(vertical = 6.dp))
                },
                leadingIcon = {
                    Icon(
                        link.kind.routine?.activity?.icon ?: when (link.kind) {
                            LinkKind.Topic -> Icons.Outlined.Category
                            LinkKind.Grammar -> Icons.Outlined.Spellcheck
                            LinkKind.Family -> Icons.Outlined.FormatQuote
                            LinkKind.CompareTenses -> Icons.Outlined.Timeline
                            LinkKind.Word, LinkKind.GrammarWord -> Icons.Outlined.Style
                            else -> Icons.Outlined.Translate
                        },
                        contentDescription = null,
                        modifier = Modifier.size(AssistChipDefaults.IconSize),
                    )
                },
            )
        }
    }
}

/**
 * The "Practise it" links for a lesson or a mistake: Conjugation with its tenses, Le or la, Small words with
 * what is taught, the phrase trainers with its own cards first. Labels are already in the interface's language and
 * spacing, so they are shown as written.
 */
@Composable
fun practiceLinks(practice: Practice): List<AppLink> {
    val tenses = practice.verbTenses
    val tenseNames = tenses.map { tenseLabel(it) }.joinToString(", ")
    val links = mutableListOf<AppLink>()
    if (tenses.isNotEmpty()) {
        links += AppLink(LinkKind.Conjugation, Practice.tenseKey(tenses), stringResource(Res.string.links_conjugation_tenses, tenseNames), asWritten = true)
    }
    if (practice.gender) links += AppLink(LinkKind.Gender, "", stringResource(Res.string.gender_title), asWritten = true)
    // One link for each group, which names what it asks.
    practice.wordChoices.forEach { links += AppLink(LinkKind.SmallWords, it.toString(), stringResource(Res.string.words_link, stringResource(it.group.title)), asWritten = true) }
    practice.tenseGroups.forEach { links += AppLink(LinkKind.WhichTense, it.id, stringResource(Res.string.which_tense_link, stringResource(it.title)), asWritten = true) }
    PhraseKind.entries.forEach { kind ->
        val ids = practice.phrases(kind)
        if (ids.isNotEmpty()) {
            val linkKind = LinkKind.entries.first { it.routine == kind.routineKind }
            links += AppLink(linkKind, Practice.idKey(ids), stringResource(kind.title), asWritten = true)
        }
    }
    return links
}

/** The families of expressions and constructions a lesson teaches some of, by their tags. */
@Composable
fun familyLinks(tags: List<String>): List<AppLink> = PhraseFamily.among(tags).map { family ->
    val kind = PhraseKind.entries.first { family.group.type in it.types }
    // Shorter than the trainer's own name, which takes in the idioms.
    val cards = if (kind == PhraseKind.Expressions) Res.string.search_expressions else kind.title
    AppLink(LinkKind.Family, family.name, stringResource(Res.string.links_family, stringResource(cards), familyLabel(family)), asWritten = true)
}

/**
 * The first trainer a passed lesson leads to, named as the thing to do, or null when it has none.
 */
@Composable
fun practiceStep(practice: Practice): AppLink? {
    val link = practiceLinks(practice).firstOrNull() ?: return null
    val tenses = practice.verbTenses.map { tenseLabel(it).replaceFirstChar(Char::lowercase) }
    if (tenses.isEmpty()) return link.copy(label = stringResource(Res.string.lesson_practise_step, link.label))
    val names = if (tenses.size == 2) stringResource(Res.string.conj_card_two, tenses[0], tenses[1]) else tenses.joinToString(", ")
    return link.copy(label = stringResource(Res.string.lesson_practise_tense, names))
}

/** A boolean setting that can be toggled right from a feature's info sheet. */
enum class InfoSetting(val title: StringResource, val summary: StringResource?, val get: (Settings) -> Boolean, val set: (Settings, Boolean) -> Settings) {
    LessonRewards(Res.string.settings_lesson_rewards, Res.string.settings_lesson_rewards_summary, { it.lessonRewards }, { s, v -> s.copy(lessonRewards = v) }),
    MarkWords(Res.string.settings_mark_words, Res.string.settings_mark_words_summary, { it.markHardWords }, { s, v -> s.copy(markHardWords = v) }),
    OtherRegion(Res.string.settings_show_other_region, Res.string.settings_show_other_region_help, { it.showOtherRegion }, { s, v -> s.copy(showOtherRegion = v) }),
    MixEasier(Res.string.settings_mix_easier, Res.string.settings_mix_easier_help, { it.mixEasierWords }, { s, v -> s.copy(mixEasierWords = v) }),
    StrictAccents(Res.string.settings_strict_accents, Res.string.settings_strict_accents_help, { it.strictAccents }, { s, v -> s.copy(strictAccents = v) }),
    ShowRegister(Res.string.settings_show_register, Res.string.settings_show_register_help, { it.showRegister }, { s, v -> s.copy(showRegister = v) }),
    SoundEffects(Res.string.settings_sounds, Res.string.settings_sounds_help, { it.soundEffects }, { s, v -> s.copy(soundEffects = v) }),
    KeepScreenOn(Res.string.settings_keep_screen_on, null, { it.keepScreenOn }, { s, v -> s.copy(keepScreenOn = v) }),
    AutoMarkReadings(Res.string.settings_auto_mark_readings, Res.string.settings_auto_mark_readings_help, { it.autoMarkReadings }, { s, v -> s.copy(autoMarkReadings = v) }),
    TopicPracticeCounts(Res.string.settings_topic_practice_counts, Res.string.settings_topic_practice_counts_help, { it.topicPracticeCounts }, { s, v -> s.copy(topicPracticeCounts = v) }),
    GenderAdvancedExceptions(Res.string.settings_gender_advanced, Res.string.settings_gender_advanced_help, { it.genderAdvancedExceptionsOn }, { s, v -> s.copy(genderAdvancedExceptions = v) }),
    MixLevels(Res.string.settings_mix_levels, Res.string.settings_mix_levels_help, { it.mixLevels }, { s, v -> s.copy(mixLevels = v) }),
}

/** A continuous setting (slider) that can be adjusted right from a feature's info sheet. */
enum class InfoSlider(
    val title: StringResource,
    val range: ClosedFloatingPointRange<Float>,
    val steps: Int,
    val format: @Composable (Float) -> String,
    val get: (Settings) -> Float,
    val set: (Settings, Float) -> Settings,
) {
    UiTextScale(
        title = Res.string.settings_ui_text_size,
        range = SMALLEST_TEXT..LARGEST_TEXT,
        steps = 10,
        format = { percent(it.toDouble()) },
        get = { it.uiTextScale },
        set = { s, v -> s.copy(uiTextScale = (kotlin.math.round(v * 100) / 100f).coerceIn(SMALLEST_TEXT, LARGEST_PAGES)) },
    ),
    SpeechRate(
        title = Res.string.settings_speech_rate,
        range = 0.5f..1.5f,
        steps = 9,
        format = { speedLabel(it, interfaceLocale().language == "fr") },
        get = { it.speechRate },
        set = { s, v -> s.copy(speechRate = (kotlin.math.round(v * 10) / 10f).coerceIn(0.5f, 1.5f)) },
    ),
    TextRate(
        title = Res.string.settings_text_rate,
        range = TextSpeeds.ALL.first()..TextSpeeds.ALL.last(),
        steps = TextSpeeds.ALL.size - 2,
        format = { speedLabel(it, interfaceLocale().language == "fr") },
        get = { it.textSpeed },
        set = { s, v -> s.copy(textRate = TextSpeeds.nearest(v)) },
    ),
}

/** What the info button next to a feature explains, and the settings it offers. */
enum class FeatureInfo(
    val title: StringResource,
    val body: StringResource,
    val settings: List<InfoSetting> = emptyList(),
    val sliders: List<InfoSlider> = emptyList(),
) {
    Lessons(
        Res.string.info_lessons_title,
        Res.string.info_lessons_body,
        listOf(InfoSetting.MarkWords, InfoSetting.LessonRewards, InfoSetting.StrictAccents),
        listOf(InfoSlider.SpeechRate),
    ),
    Practice(Res.string.sayit_tab_practice, Res.string.info_practice_body, listOf(InfoSetting.StrictAccents, InfoSetting.SoundEffects)),
    Grammar(Res.string.grammar_title, Res.string.info_grammar_body),
    Situations(
        Res.string.info_situations_title,
        Res.string.info_situations_body,
        listOf(InfoSetting.MarkWords, InfoSetting.OtherRegion, InfoSetting.ShowRegister),
        listOf(InfoSlider.SpeechRate),
    ),
    Reading(
        Res.string.info_reading_title,
        Res.string.info_reading_body,
        listOf(InfoSetting.MarkWords, InfoSetting.KeepScreenOn, InfoSetting.AutoMarkReadings),
        listOf(InfoSlider.UiTextScale, InfoSlider.TextRate),
    ),
    Culture(Res.string.culture_title, Res.string.info_culture_body, listOf(InfoSetting.MarkWords), listOf(InfoSlider.SpeechRate)),
    EasierWords(Res.string.info_easier_title, Res.string.info_easier_body, listOf(InfoSetting.MixEasier)),
    Mistakes(Res.string.info_mistakes_title, Res.string.info_mistakes_body, listOf(InfoSetting.MixLevels, InfoSetting.StrictAccents, InfoSetting.SoundEffects)),
    SmallWords(Res.string.info_small_words_title, Res.string.info_small_words_body, listOf(InfoSetting.MixLevels, InfoSetting.StrictAccents, InfoSetting.SoundEffects)),
    WhichTense(Res.string.info_which_tense_title, Res.string.info_which_tense_body, listOf(InfoSetting.MixLevels, InfoSetting.StrictAccents, InfoSetting.SoundEffects)),
    Gender(Res.string.info_gender_title, Res.string.info_gender_body, listOf(InfoSetting.GenderAdvancedExceptions, InfoSetting.MixLevels, InfoSetting.SoundEffects, InfoSetting.OtherRegion)),
    Topics(Res.string.info_topics_title, Res.string.info_topics_body, listOf(InfoSetting.TopicPracticeCounts, InfoSetting.OtherRegion)),
    Conjugation(Res.string.info_conj_title, Res.string.info_conj_body, listOf(InfoSetting.MixLevels, InfoSetting.StrictAccents, InfoSetting.SoundEffects)),
    Expressions(Res.string.phrase_expressions_title, Res.string.info_expressions_body, listOf(InfoSetting.MixLevels, InfoSetting.StrictAccents, InfoSetting.SoundEffects)),
    Constructions(Res.string.phrase_constructions_title, Res.string.info_constructions_body, listOf(InfoSetting.MixLevels, InfoSetting.StrictAccents, InfoSetting.SoundEffects)),
    LinkingWords(Res.string.phrase_linking_title, Res.string.info_linking_body, listOf(InfoSetting.MixLevels, InfoSetting.StrictAccents, InfoSetting.SoundEffects)),
}

class InfoViewModel(private val settingsRepo: SettingsRepository) : ViewModel() {
    val settings: StateFlow<Settings?> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun set(setting: InfoSetting, on: Boolean) = viewModelScope.launch { settingsRepo.update { setting.set(it, on) } }
    fun setSlider(slider: InfoSlider, value: Float) = viewModelScope.launch { settingsRepo.update { slider.set(it, value) } }
}

/** A small (i) button that opens a sheet explaining [info], with its settings to hand. */
@Composable
fun InfoButton(info: FeatureInfo, tint: Color = Color.Unspecified) {
    val item = infoItem(info)
    BarButton(item.label, item.symbol, onClick = item.onClick) {
        Tip(item.label) {
            IconButton(onClick = item.onClick) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = item.label,
                    tint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else tint,
                )
            }
        }
    }
}

/** The same as an entry of a page's ⋮ menu. It shows the sheet itself. */
@Composable
fun infoItem(info: FeatureInfo): MenuItem {
    var open by rememberSaveable { mutableStateOf(false) }
    if (open) InfoSheet(info, onDismiss = { open = false })
    return MenuItem(stringResource(Res.string.info_about, stringResource(info.title)), "info.circle") { open = true }
}

/** An (i) that opens a sheet with [title] and the paragraphs of [body], for help that would otherwise sit on the page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextInfoButton(title: String, body: List<String>) {
    var open by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(Res.string.info_about, title)
    BarButton(label, "info.circle", onClick = { open = true }) {
        Tip(label) {
            IconButton(onClick = { open = true }) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (open) {
        AppSheet(
            onDismissRequest = { open = false },
            title = title,
            fullHeight = true,
            size = WindowSize.Compact,
            selectable = true,
        ) {
            val cueScroll = androidx.compose.foundation.rememberScrollState()
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(cueScroll).padding(start = 24.dp, end = 24.dp, bottom = sheetEnd()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SheetTitle()
                    body.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoSheet(info: FeatureInfo, onDismiss: () -> Unit) {
    val vm = appViewModel(key = "feature-info") { InfoViewModel(it.settings) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val settable = info.settings.size + info.sliders.size
    AppSheet(
        onDismissRequest = onDismiss,
        title = stringResource(info.title),
        fullHeight = true,
        size = if (settable == 0) WindowSize.Compact else WindowSize.Regular,
        selectable = true,
    ) {
        val cueScroll = androidx.compose.foundation.rememberScrollState()
        ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(cueScroll).padding(start = 24.dp, end = 24.dp, bottom = sheetEnd()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SheetTitle()
                Text(stringResource(pointerWording(info.body)), style = MaterialTheme.typography.bodyLarge)
                val s = settings
                if ((info.settings.isNotEmpty() || info.sliders.isNotEmpty()) && s != null) {
                    Text(
                        stringResource(Res.string.info_settings),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    // Settings leaves this one out on a computer too.
                    val switches = info.settings.filterNot { it == InfoSetting.KeepScreenOn && pointsWithMouse() }
                    if (switches.isNotEmpty()) {
                        Column { switches.forEach { setting -> InfoSwitch(setting, setting.get(s)) { vm.set(setting, it) } } }
                    }
                    info.sliders.forEach { slider ->
                        // A computer's window goes further with the size than a phone does.
                        val pages = slider == InfoSlider.UiTextScale && LocalPageZoom.current != null
                        val range = if (pages) SMALLEST_TEXT..LARGEST_PAGES else slider.range
                        val steps = if (pages) sizeSteps(LARGEST_PAGES) else slider.steps
                        val current = slider.get(s).coerceIn(range.start, range.endInclusive)
                        var local by androidx.compose.runtime.remember(current) { androidx.compose.runtime.mutableFloatStateOf(current) }
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(stringResource(if (pages) appSizeName() else slider.title), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    slider.format(local),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            StepSlider(
                                value = local,
                                steps = steps,
                                range = range,
                                onValueChange = { local = it },
                                onValueChangeFinished = { vm.setSlider(slider, local) },
                            )
                        }
                    }
                    Text(
                        stringResource(Res.string.info_settings_elsewhere),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** One of [FeatureInfo.settings]. A list row would be as high as its line count asks, and the gaps between the settings uneven. */
@Composable
private fun InfoSwitch(setting: InfoSetting, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth()
        .bleed(Spacing.s)
        .clip(MaterialTheme.shapes.medium)
        .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
        .heightIn(min = 48.dp)
        .padding(Spacing.s),
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(stringResource(setting.title), style = MaterialTheme.typography.bodyLarge)
        setting.summary?.let {
            Text(stringResource(pointerWording(it)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Switch(checked = on, onCheckedChange = null)
}
