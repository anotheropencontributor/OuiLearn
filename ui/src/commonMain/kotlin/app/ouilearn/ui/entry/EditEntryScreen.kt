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

package app.ouilearn.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Example
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Register
import app.ouilearn.ui.AskBeforeLeaving
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.ConfirmDialog
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.genderLabel
import app.ouilearn.ui.components.registerLabel
import app.ouilearn.ui.components.typeLabel
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_discard
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.edit_discard_body
import app.ouilearn.ui.res.edit_discard_title
import app.ouilearn.ui.res.edit_english
import app.ouilearn.ui.res.edit_english_help
import app.ouilearn.ui.res.edit_example_en
import app.ouilearn.ui.res.edit_example_fr
import app.ouilearn.ui.res.edit_french
import app.ouilearn.ui.res.edit_gender
import app.ouilearn.ui.res.edit_gender_none
import app.ouilearn.ui.res.edit_level
import app.ouilearn.ui.res.edit_new_title
import app.ouilearn.ui.res.edit_notes
import app.ouilearn.ui.res.edit_register
import app.ouilearn.ui.res.edit_title
import app.ouilearn.ui.res.edit_type
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditEntryScreen(id: String?, initialTerm: String? = null, onDone: (String?) -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()

    var loaded by rememberSaveable { mutableStateOf(false) }
    // A word looked up from another app and not found arrives here already filled in.
    var term by rememberSaveable { mutableStateOf(if (id == null) initialTerm.orEmpty() else "") }
    var english by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(EntryType.Word) }
    var gender by rememberSaveable { mutableStateOf<Gender?>(null) }
    var level by rememberSaveable { mutableStateOf(Level.A1) }
    var register by rememberSaveable { mutableStateOf(Register.Neutral) }
    var exampleFr by rememberSaveable { mutableStateOf("") }
    var exampleEn by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var original by rememberSaveable { mutableStateOf<String?>(null) }
    var baseline by rememberSaveable { mutableStateOf("") }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    fun snapshot() = listOf(term, english, type.name, gender?.name.orEmpty(), level.name, register.name, exampleFr, exampleEn, notes).joinToString("\u0000")

    LaunchedEffect(id) {
        if (!loaded) {
            if (id != null) {
                container.deck.get(id)?.let { e ->
                    term = e.term
                    english = e.en.joinToString("; ")
                    type = e.type
                    gender = e.gender
                    level = e.level
                    register = e.register
                    exampleFr = e.examples.firstOrNull()?.fr.orEmpty()
                    exampleEn = e.examples.firstOrNull()?.en.orEmpty()
                    notes = e.notes.orEmpty()
                    original = id
                }
            } else {
                level = container.settings.current().startLevel
            }
            baseline = snapshot()
            loaded = true
        }
    }

    val dirty = loaded && snapshot() != baseline
    val valid = term.isNotBlank() && english.split(';').any { it.isNotBlank() }
    // A second tap while the first save is still running would add the same new card twice.
    var saving by remember { mutableStateOf(false) }
    val handleClose: () -> Unit = {
        if (dirty) confirmDiscard = true else onDone(null)
    }
    val lifecycleState by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    app.ouilearn.ui.platform.BackHandler(enabled = dirty && resumed) { confirmDiscard = true }
    AskBeforeLeaving(enabled = dirty && resumed) { confirmDiscard = true }

    val frenchHint = androidx.compose.foundation.text.KeyboardOptions(
        hintLocales = androidx.compose.ui.text.intl.LocaleList(
            if (app.ouilearn.ui.components.LocalRegion.current == app.ouilearn.core.deck.Region.Quebec) "fr-CA" else "fr-FR",
        ),
    )

    PageScaffold(
        topBar = {
            val title = stringResource(if (id == null) Res.string.edit_new_title else Res.string.edit_title)
            val saveLabel = stringResource(Res.string.action_save)
            val save: () -> Unit = {
                saving = true
                scope.launch {
                    try {
                        val previous = original?.let { container.deck.get(it) }
                        // An edit keeps what the form doesn't show, such as the region, extra examples and tags.
                        val base = previous ?: Entry(id = "", type = type, level = level, term = "", en = emptyList())
                        val entry = base.copy(
                            id = original.orEmpty(),
                            type = type,
                            level = level,
                            term = term.trim(),
                            en = english.split(';').map { it.trim() }.filter { it.isNotEmpty() },
                            gender = gender.takeIf { type == EntryType.Word },
                            register = register,
                            examples = if (exampleFr.isNotBlank()) {
                                listOf(Example(exampleFr.trim(), exampleEn.trim())) + previous?.examples.orEmpty().drop(1)
                            } else {
                                previous?.examples.orEmpty().drop(1)
                            },
                            notes = notes.trim().ifEmpty { null },
                            tags = (base.tags + "custom").distinct(),
                        )
                        // A new card goes to the front of the learner's next session, also when the
                        // page closes while it is being saved.
                        val savedId = withContext(NonCancellable) {
                            container.deck.own.save(entry).also { if (original == null) container.study.prioritise(it) }
                        }
                        onDone(savedId)
                    } finally {
                        saving = false
                    }
                }
            }
            ScreenBar(
                title,
                actions = {
                    BarButton(saveLabel, "", onClick = save, enabled = valid && !saving) {
                        TextButton(enabled = valid && !saving, onClick = save) { Text(saveLabel) }
                    }
                },
                onBack = handleClose,
            ) { barActions ->
                TopAppBar(
                    title = { BarTitle(title) },
                    navigationIcon = {
                        Tip(stringResource(Res.string.action_cancel)) {
                            IconButton(onClick = handleClose) {
                                Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.action_cancel))
                            }
                        }
                    },
                    actions = barActions,
                )
            }
        },
    ) { padding ->
        if (!loaded) return@PageScaffold
        var termField by remember(loaded) {
            mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(term, androidx.compose.ui.text.TextRange(term.length)))
        }
        var exampleFrField by remember(loaded) {
            mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(exampleFr, androidx.compose.ui.text.TextRange(exampleFr.length)))
        }
        val cueScroll = rememberScrollState()
        ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(cueScroll).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = termField,
                    onValueChange = {
                        termField = it
                        term = it.text
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(Res.string.edit_french)) },
                    singleLine = true,
                    keyboardOptions = frenchHint,
                )
                app.ouilearn.ui.components.FrenchAccentBar(
                    onInsert = { accent ->
                        termField = app.ouilearn.ui.components.insertAccent(termField, accent)
                        term = termField.text
                    },
                )
                OutlinedTextField(
                    english, { english = it }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(Res.string.edit_english)) },
                    supportingText = { Text(stringResource(Res.string.edit_english_help)) },
                )

                Label(stringResource(Res.string.edit_type))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EntryType.categories.forEach { t -> ChoiceChip(type.category == t, { type = t }, { Text(typeLabel(t)) }) }
                }
                if (type == EntryType.Word) {
                    Label(stringResource(Res.string.edit_gender))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceChip(gender == null, { gender = null }, { Text(stringResource(Res.string.edit_gender_none)) })
                        listOf(Gender.Masculine, Gender.Feminine, Gender.Both).forEach { g ->
                            ChoiceChip(gender == g, { gender = g }, { Text(genderLabel(g)) })
                        }
                    }
                }
                Label(stringResource(Res.string.edit_level))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Level.entries.forEach { l -> ChoiceChip(level == l, { level = l }, { Text(l.name) }, tick = true) }
                }
                Label(stringResource(Res.string.edit_register))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Register.entries.forEach { r -> ChoiceChip(register == r, { register = r }, { Text(registerLabel(r)) }) }
                }
                OutlinedTextField(
                    value = exampleFrField,
                    onValueChange = {
                        exampleFrField = it
                        exampleFr = it.text
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(Res.string.edit_example_fr)) },
                    keyboardOptions = frenchHint,
                )
                app.ouilearn.ui.components.FrenchAccentBar(
                    onInsert = { accent ->
                        exampleFrField = app.ouilearn.ui.components.insertAccent(exampleFrField, accent)
                        exampleFr = exampleFrField.text
                    },
                )
                OutlinedTextField(exampleEn, { exampleEn = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.edit_example_en)) })
                OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(Res.string.edit_notes)) })
            }
        }
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = stringResource(Res.string.edit_discard_title),
            text = stringResource(Res.string.edit_discard_body),
            confirm = stringResource(Res.string.action_discard),
            cancel = stringResource(Res.string.action_cancel),
            onConfirm = {
                confirmDiscard = false
                onDone(null)
            },
            onCancel = { confirmDiscard = false },
            destructive = true,
        )
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}
