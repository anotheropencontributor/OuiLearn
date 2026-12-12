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

package app.ouilearn.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.data.Settings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Somewhere else in the app that goes with what the learner is looking at. */
enum class LinkKind { Lesson, Situation, Mistake, Reading, Topic }

data class AppLink(val kind: LinkKind, val id: String, val label: String)

/** A row of links to related lessons, situations, mistakes, texts and topics, with a heading. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelatedLinks(title: String, links: List<AppLink>, onOpen: (AppLink) -> Unit, modifier: Modifier = Modifier) {
    if (links.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            links.forEach { link ->
                AssistChip(
                    onClick = { onOpen(link) },
                    label = { Text(link.label) },
                    leadingIcon = {
                        Icon(
                            when (link.kind) {
                                LinkKind.Lesson -> Icons.Outlined.School
                                LinkKind.Situation -> Icons.Outlined.ChatBubbleOutline
                                LinkKind.Mistake -> Icons.Outlined.ReportProblem
                                LinkKind.Reading -> Icons.AutoMirrored.Outlined.MenuBook
                                LinkKind.Topic -> Icons.Outlined.Category
                            },
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize),
                        )
                    },
                )
            }
        }
    }
}

/** A boolean setting that can be toggled right from a feature's info sheet. */
enum class InfoSetting(val title: Int, val summary: Int, val get: (Settings) -> Boolean, val set: (Settings, Boolean) -> Settings) {
    LessonRewards(R.string.settings_lesson_rewards, R.string.settings_lesson_rewards_summary, { it.lessonRewards }, { s, v -> s.copy(lessonRewards = v) }),
    MarkWords(R.string.settings_mark_words, R.string.settings_mark_words_summary, { it.markHardWords }, { s, v -> s.copy(markHardWords = v) }),
    OtherRegion(R.string.settings_show_other_region, R.string.settings_show_other_region_help, { it.showOtherRegion }, { s, v -> s.copy(showOtherRegion = v) }),
    MixEasier(R.string.settings_mix_easier, R.string.settings_mix_easier_help, { it.mixEasierWords }, { s, v -> s.copy(mixEasierWords = v) }),
    StrictAccents(R.string.settings_strict_accents, R.string.settings_strict_accents_help, { it.strictAccents }, { s, v -> s.copy(strictAccents = v) }),
    ShowRegister(R.string.settings_show_register, R.string.settings_show_register_help, { it.showRegister }, { s, v -> s.copy(showRegister = v) }),
    SoundEffects(R.string.settings_sounds, R.string.settings_sounds_help, { it.soundEffects }, { s, v -> s.copy(soundEffects = v) }),
    KeepScreenOn(R.string.settings_keep_screen_on, R.string.settings_keep_screen_on_help, { it.keepScreenOn }, { s, v -> s.copy(keepScreenOn = v) }),
}

/** A continuous setting (slider) that can be adjusted right from a feature's info sheet. */
enum class InfoSlider(
    val title: Int,
    val range: ClosedFloatingPointRange<Float>,
    val steps: Int,
    val format: (Float) -> String,
    val get: (Settings) -> Float,
    val set: (Settings, Float) -> Settings,
) {
    UiTextScale(
        title = R.string.settings_ui_text_size,
        range = 0.85f..1.4f,
        steps = 10,
        format = { "${kotlin.math.round(it * 100).toInt()}%" },
        get = { it.uiTextScale },
        set = { s, v -> s.copy(uiTextScale = (kotlin.math.round(v * 100) / 100f).coerceIn(0.85f, 1.4f)) },
    ),
    SpeechRate(
        title = R.string.settings_speech_rate,
        range = 0.5f..1.5f,
        steps = 9,
        format = { v ->
            val tenths = kotlin.math.round(v * 10).toInt()
            "${tenths / 10}.${tenths % 10}×"
        },
        get = { it.speechRate },
        set = { s, v -> s.copy(speechRate = (kotlin.math.round(v * 10) / 10f).coerceIn(0.5f, 1.5f)) },
    ),
}

/** What the info button next to a feature explains, and the settings it offers. */
enum class FeatureInfo(
    val title: Int,
    val body: Int,
    val settings: List<InfoSetting> = emptyList(),
    val sliders: List<InfoSlider> = emptyList(),
) {
    Lessons(
        R.string.info_lessons_title,
        R.string.info_lessons_body,
        listOf(InfoSetting.MarkWords, InfoSetting.LessonRewards, InfoSetting.StrictAccents),
        listOf(InfoSlider.SpeechRate),
    ),
    Situations(
        R.string.info_situations_title,
        R.string.info_situations_body,
        listOf(InfoSetting.MarkWords, InfoSetting.OtherRegion, InfoSetting.ShowRegister),
        listOf(InfoSlider.SpeechRate),
    ),
    Reading(
        R.string.info_reading_title,
        R.string.info_reading_body,
        listOf(InfoSetting.MarkWords, InfoSetting.KeepScreenOn),
        listOf(InfoSlider.UiTextScale, InfoSlider.SpeechRate),
    ),
    EasierWords(R.string.info_easier_title, R.string.info_easier_body, listOf(InfoSetting.MixEasier)),
    Mistakes(R.string.info_mistakes_title, R.string.info_mistakes_body, listOf(InfoSetting.StrictAccents, InfoSetting.SoundEffects)),
    Gender(R.string.info_gender_title, R.string.info_gender_body, listOf(InfoSetting.SoundEffects, InfoSetting.OtherRegion)),
    Topics(R.string.info_topics_title, R.string.info_topics_body, listOf(InfoSetting.OtherRegion)),
    Conjugation(R.string.info_conj_title, R.string.info_conj_body, listOf(InfoSetting.StrictAccents, InfoSetting.SoundEffects)),
}

class InfoViewModel(private val container: AppContainer) : ViewModel() {
    val settings: StateFlow<Settings?> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun set(setting: InfoSetting, on: Boolean) = viewModelScope.launch { container.settings.update { setting.set(it, on) } }
    fun setSlider(slider: InfoSlider, value: Float) = viewModelScope.launch { container.settings.update { slider.set(it, value) } }
}

/** A small (i) button that opens a sheet explaining [info], with its settings to hand. */
@Composable
fun InfoButton(info: FeatureInfo, tint: Color = Color.Unspecified) {
    var open by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(
            Icons.Outlined.Info,
            contentDescription = stringResource(R.string.info_about, stringResource(info.title)),
            tint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else tint,
        )
    }
    if (open) InfoSheet(info, onDismiss = { open = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoSheet(info: FeatureInfo, onDismiss: () -> Unit) {
    val vm = appViewModel(key = "feature-info") { InfoViewModel(it) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(info.title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(stringResource(info.body), style = MaterialTheme.typography.bodyLarge)
            val s = settings
            if ((info.settings.isNotEmpty() || info.sliders.isNotEmpty()) && s != null) {
                Text(
                    stringResource(R.string.info_settings),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp),
                )
                info.settings.forEach { setting ->
                    val on = setting.get(s)
                    ListItem(
                        headlineContent = { Text(stringResource(setting.title)) },
                        supportingContent = { Text(stringResource(setting.summary)) },
                        trailingContent = { Switch(checked = on, onCheckedChange = null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.toggleable(value = on, role = Role.Switch, onValueChange = { vm.set(setting, it) }),
                    )
                }
                info.sliders.forEach { slider ->
                    val current = slider.get(s).coerceIn(slider.range.start, slider.range.endInclusive)
                    var local by androidx.compose.runtime.remember(current) { androidx.compose.runtime.mutableFloatStateOf(current) }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        androidx.compose.foundation.layout.Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(stringResource(slider.title), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                slider.format(local),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        androidx.compose.material3.Slider(
                            value = local,
                            onValueChange = { local = it },
                            onValueChangeFinished = { vm.setSlider(slider, local) },
                            valueRange = slider.range,
                            steps = slider.steps,
                        )
                    }
                }
                Text(
                    stringResource(R.string.info_settings_elsewhere),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
