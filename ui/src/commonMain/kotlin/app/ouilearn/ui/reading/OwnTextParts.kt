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

package app.ouilearn.ui.reading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.reading.TextProblem
import app.ouilearn.core.text.PastedError
import app.ouilearn.ui.components.SelectableText
import app.ouilearn.ui.components.ShownError
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.own_error_end
import app.ouilearn.ui.res.own_error_english
import app.ouilearn.ui.res.own_error_french
import app.ouilearn.ui.res.own_error_level
import app.ouilearn.ui.res.own_error_line_long
import app.ouilearn.ui.res.own_error_more
import app.ouilearn.ui.res.own_error_title
import app.ouilearn.ui.res.own_error_twice
import app.ouilearn.ui.res.own_error_word
import app.ouilearn.ui.res.own_no_level
import app.ouilearn.ui.res.own_too_long
import app.ouilearn.ui.res.own_with_english
import app.ouilearn.ui.res.reading_card_written
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The level of a text the learner added and how long it is, and with [more] whether it has English and where it is from. */
@Composable
internal fun ownMeta(text: ReadingText, more: Boolean = false, english: Boolean = more): String {
    val own = text.own ?: return ""
    return listOfNotNull(
        own.level?.name ?: stringResource(Res.string.own_no_level),
        stringResource(Res.string.reading_card_written, text.minutes),
        if (english && own.hasEnglish) stringResource(Res.string.own_with_english) else null,
        own.from?.takeIf { more },
    ).joinToString(" · ")
}

/** The title of a text the learner added, in both languages, over what [ownMeta] says of it. */
@Composable
internal fun OwnTextHead(text: ReadingText, english: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            saidInFrench(fr(text.title)),
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current),
            modifier = Modifier.semantics { heading() },
        )
        if (text.titleEn.isNotEmpty()) Text(en(text.titleEn), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(ownMeta(text, more = true, english = english), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A text before it is added: its head, and its paragraphs with their English. */
internal fun LazyListScope.ownTextPreview(text: OwnText) {
    val reading = text.asReading("")
    item(key = "head") { SelectableText { OwnTextHead(reading, english = true) } }
    itemsIndexed(text.paragraphs, key = { i, _ -> i }) { _, paragraph ->
        SelectableText(copy = fr(paragraph.fr)) {
            Column(Modifier.padding(top = Spacing.xs), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(saidInFrench(fr(paragraph.fr)), style = readerStyle())
                paragraph.en?.let { Text(en(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

/** What [errors] says, in words. */
@Composable
internal fun shownErrors(errors: List<PastedError<TextProblem>>): List<ShownError> = errors.map { ShownError(it.line, it.at, reason(it.problem)) }

@Composable
private fun reason(problem: TextProblem): String = when (problem) {
    is TextProblem.NoSuchLevel -> stringResource(Res.string.own_error_level, problem.level.quoted())
    is TextProblem.NoSuchWord -> stringResource(Res.string.own_error_word, problem.word)
    is TextProblem.Twice -> stringResource(Res.string.own_error_twice, problem.word)
    is TextProblem.LineTooLong -> stringResource(Res.string.own_error_line_long, problem.word, problem.length, problem.most)
    is TextProblem.TooLong -> stringResource(Res.string.own_too_long, grouped(problem.length), grouped(OwnText.LENGTH))
    TextProblem.EnglishAlone -> stringResource(Res.string.own_error_english)
    TextProblem.NoTitle -> stringResource(Res.string.own_error_title)
    TextProblem.NoEnd -> stringResource(Res.string.own_error_end)
    TextProblem.NoFrench -> stringResource(Res.string.own_error_french)
    is TextProblem.More -> pluralStringResource(Res.plurals.own_error_more, problem.count, grouped(problem.count))
}

/** Short enough to stand in a sentence, whatever was written in its place. */
private fun String.quoted() = if (length <= 20) this else take(20).trimEnd() + "…"
