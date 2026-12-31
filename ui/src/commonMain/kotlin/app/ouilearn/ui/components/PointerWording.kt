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

import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.info_culture_body
import app.ouilearn.ui.res.info_culture_body_click
import app.ouilearn.ui.res.info_lessons_body
import app.ouilearn.ui.res.info_lessons_body_click
import app.ouilearn.ui.res.info_reading_body
import app.ouilearn.ui.res.info_reading_body_click
import app.ouilearn.ui.res.info_situations_body
import app.ouilearn.ui.res.info_situations_body_click
import app.ouilearn.ui.res.lesson_build_move
import app.ouilearn.ui.res.lesson_build_move_click
import app.ouilearn.ui.res.lesson_build_tap
import app.ouilearn.ui.res.lesson_build_tap_click
import app.ouilearn.ui.res.lesson_tap_hint
import app.ouilearn.ui.res.lesson_tap_hint_click
import app.ouilearn.ui.res.listen_tap
import app.ouilearn.ui.res.listen_tap_click
import app.ouilearn.ui.res.listen_tap_word
import app.ouilearn.ui.res.listen_tap_word_click
import app.ouilearn.ui.res.note_word_hint
import app.ouilearn.ui.res.note_word_hint_click
import app.ouilearn.ui.res.reading_tap_hint
import app.ouilearn.ui.res.reading_tap_hint_click
import app.ouilearn.ui.res.reminder_times_hint
import app.ouilearn.ui.res.reminder_times_hint_click
import app.ouilearn.ui.res.settings_folder_general
import app.ouilearn.ui.res.settings_folder_general_click
import app.ouilearn.ui.res.settings_lesson_translations_help
import app.ouilearn.ui.res.settings_lesson_translations_help_click
import app.ouilearn.ui.res.settings_mark_words_summary
import app.ouilearn.ui.res.settings_mark_words_summary_click
import app.ouilearn.ui.res.settings_sounds_help
import app.ouilearn.ui.res.settings_sounds_help_click
import app.ouilearn.ui.res.share_tap_hint
import app.ouilearn.ui.res.share_tap_hint_click
import app.ouilearn.ui.res.stats_tap_day_hint
import app.ouilearn.ui.res.stats_tap_day_hint_click
import app.ouilearn.ui.res.tour_grading_body
import app.ouilearn.ui.res.tour_grading_body_click
import app.ouilearn.ui.res.tour_learn_body
import app.ouilearn.ui.res.tour_learn_body_click
import app.ouilearn.ui.res.tour_settings_body
import app.ouilearn.ui.res.tour_settings_body_click
import app.ouilearn.ui.res.tour_states_body
import app.ouilearn.ui.res.tour_states_body_click
import org.jetbrains.compose.resources.StringResource

/** The version of [text] for the device: where it says tap, the desktop says click. Other strings pass through. */
fun pointerWording(text: StringResource): StringResource = if (pointsWithMouse()) clickWording[text] ?: text else text

internal val clickWording: Map<StringResource, StringResource> by lazy {
    mapOf(
        Res.string.share_tap_hint to Res.string.share_tap_hint_click,
        Res.string.stats_tap_day_hint to Res.string.stats_tap_day_hint_click,
        Res.string.reminder_times_hint to Res.string.reminder_times_hint_click,
        Res.string.tour_grading_body to Res.string.tour_grading_body_click,
        Res.string.tour_learn_body to Res.string.tour_learn_body_click,
        Res.string.tour_states_body to Res.string.tour_states_body_click,
        Res.string.tour_settings_body to Res.string.tour_settings_body_click,
        Res.string.lesson_tap_hint to Res.string.lesson_tap_hint_click,
        Res.string.lesson_build_move to Res.string.lesson_build_move_click,
        Res.string.lesson_build_tap to Res.string.lesson_build_tap_click,
        Res.string.settings_lesson_translations_help to Res.string.settings_lesson_translations_help_click,
        Res.string.settings_mark_words_summary to Res.string.settings_mark_words_summary_click,
        Res.string.info_lessons_body to Res.string.info_lessons_body_click,
        Res.string.info_situations_body to Res.string.info_situations_body_click,
        Res.string.info_culture_body to Res.string.info_culture_body_click,
        Res.string.info_reading_body to Res.string.info_reading_body_click,
        Res.string.note_word_hint to Res.string.note_word_hint_click,
        Res.string.reading_tap_hint to Res.string.reading_tap_hint_click,
        Res.string.listen_tap to Res.string.listen_tap_click,
        Res.string.listen_tap_word to Res.string.listen_tap_word_click,
        Res.string.settings_folder_general to Res.string.settings_folder_general_click,
        Res.string.settings_sounds_help to Res.string.settings_sounds_help_click,
    )
}
