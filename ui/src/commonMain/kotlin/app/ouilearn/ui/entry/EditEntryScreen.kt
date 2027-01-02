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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Example
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.deck.TypedNoun
import app.ouilearn.core.notes.NoteLimits
import app.ouilearn.data.FormKind
import app.ouilearn.ui.DraftBar
import app.ouilearn.ui.FormKeeper
import app.ouilearn.ui.HeldKeeper
import app.ouilearn.ui.Written
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ChipRows
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.FoldRow
import app.ouilearn.ui.components.FrenchAccentBar
import app.ouilearn.ui.components.LevelChips
import app.ouilearn.ui.components.LocalNativeBar
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MOST_LINES
import app.ouilearn.ui.components.PageRow
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.TrainerColumnsWidth
import app.ouilearn.ui.components.TwoColumnsMaxWidth
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.insertAccent
import app.ouilearn.ui.components.keepsScrollArrowOff
import app.ouilearn.ui.components.onOneLine
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.components.registerLabel
import app.ouilearn.ui.components.rememberFoldColumns
import app.ouilearn.ui.components.tabLeavesField
import app.ouilearn.ui.components.typeLabel
import app.ouilearn.ui.components.within
import app.ouilearn.ui.notes.NoteTooLong
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.reading.Foot
import app.ouilearn.ui.rememberKeeping
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.edit_english
import app.ouilearn.ui.res.edit_english_help
import app.ouilearn.ui.res.edit_example_alone
import app.ouilearn.ui.res.edit_example_en
import app.ouilearn.ui.res.edit_example_fr
import app.ouilearn.ui.res.edit_french
import app.ouilearn.ui.res.edit_gender_ask
import app.ouilearn.ui.res.edit_gender_both
import app.ouilearn.ui.res.edit_gender_help
import app.ouilearn.ui.res.edit_gender_shown
import app.ouilearn.ui.res.edit_level
import app.ouilearn.ui.res.edit_more
import app.ouilearn.ui.res.edit_new_title
import app.ouilearn.ui.res.edit_notes
import app.ouilearn.ui.res.edit_region
import app.ouilearn.ui.res.edit_register
import app.ouilearn.ui.res.edit_title
import app.ouilearn.ui.res.edit_type
import app.ouilearn.ui.res.gender_feminine
import app.ouilearn.ui.res.gender_masculine
import app.ouilearn.ui.res.list_make
import app.ouilearn.ui.res.list_make_line
import app.ouilearn.ui.theme.Spacing
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The form for a card of the learner's own: a new one, or the one with [id]. The French and the English
 * are all a card needs, and a noun its gender. The rest is under **More details**, which is open from
 * the start on a card that has some, and with [forSentence], for a card that lacks an example. A wide
 * window shows it beside them instead, with nothing to open. [onList] goes to the page for a whole list
 * instead, and is offered until something is written here, or beside a draft, which waits.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditEntryScreen(id: String?, initialTerm: String? = null, forSentence: Boolean = false, onList: (() -> Unit)? = null, onDone: (String?) -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val region = LocalRegion.current

    var loaded by rememberSaveable { mutableStateOf(false) }
    var term by rememberSaveable { mutableStateOf("") }
    var english by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(EntryType.Word) }
    // Masculine, feminine, or both. « Des » or « les » in front of the noun makes it plural.
    var gender by rememberSaveable { mutableStateOf<Gender?>(null) }
    var plural by rememberSaveable { mutableStateOf(false) }
    var pluralBefore by rememberSaveable { mutableStateOf(false) }
    // The gender was read from un or une, so it goes again with the article.
    var genderRead by rememberSaveable { mutableStateOf(false) }
    var level by rememberSaveable { mutableStateOf(Level.A1) }
    var register by rememberSaveable { mutableStateOf(Register.Neutral) }
    var usedIn by rememberSaveable { mutableStateOf(Region.All) }
    var exampleFr by rememberSaveable { mutableStateOf("") }
    var exampleEn by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var original by rememberSaveable { mutableStateOf<String?>(null) }
    var baseline by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf(forSentence) }
    var draftId by rememberSaveable { mutableStateOf<String?>(null) }
    val keeper = appViewModel(key = "card-$id") { HeldKeeper(FormKeeper(it.forms, FormKind.Card, id, initialTerm, draftId)) }.keeper
    // Counts what is put in the fields other than by typing, for those that keep a cursor.
    var filled by remember { mutableIntStateOf(0) }

    fun fields() = mapOf(
        TERM to term, ENGLISH to english, TYPE to type.name, GENDER to gender?.name.orEmpty(), PLURAL to plural.toString(), LEVEL to level.name,
        REGISTER to register.name, REGION to usedIn.name, EXAMPLE to exampleFr, EXAMPLE_ENGLISH to exampleEn, NOTES to notes,
    )

    fun fill(fields: Map<String, String>) {
        fun <T : Enum<T>> named(entries: List<T>, field: String): T? = entries.firstOrNull { it.name == fields[field] }
        term = fields[TERM].orEmpty()
        english = fields[ENGLISH].orEmpty()
        type = named(EntryType.entries, TYPE) ?: EntryType.Word
        gender = named(Gender.entries, GENDER)
        genderRead = gender != null && TypedNoun.read(term).gender == gender
        plural = fields[PLURAL].toBoolean()
        level = named(Level.entries, LEVEL) ?: level
        register = named(Register.entries, REGISTER) ?: Register.Neutral
        usedIn = named(Region.entries, REGION) ?: Region.All
        exampleFr = fields[EXAMPLE].orEmpty()
        exampleEn = fields[EXAMPLE_ENGLISH].orEmpty()
        notes = fields[NOTES].orEmpty()
        details = details || type.category != EntryType.Word || register != Register.Neutral || usedIn != Region.All ||
            exampleFr.isNotEmpty() || exampleEn.isNotEmpty() || notes.isNotEmpty()
        filled++
    }

    fun typeTerm(typed: String) {
        val before = TypedNoun.read(term)
        val now = TypedNoun.read(typed)
        term = typed
        // The plural goes again with the article too, unless the card had it before.
        if (now.article) plural = now.plural else if (before.article) plural = pluralBefore
        if (now.gender == before.gender) return
        if (now.gender != null) {
            gender = now.gender
            genderRead = true
        } else if (genderRead) {
            gender = null
            genderRead = false
        }
    }

    val saved = remember(baseline) { if (baseline.isEmpty()) emptyMap() else Json.decodeFromString<Map<String, String>>(baseline) }
    LaunchedEffect(id) {
        if (!loaded) {
            if (id != null) {
                container.deck.get(id)?.let { e ->
                    term = e.term
                    english = e.en.joinToString("; ")
                    type = e.type
                    plural = e.gender == Gender.MasculinePlural || e.gender == Gender.FemininePlural
                    pluralBefore = plural
                    gender = when (e.gender) {
                        Gender.MasculinePlural -> Gender.Masculine
                        Gender.FemininePlural -> Gender.Feminine
                        else -> e.gender
                    }
                    level = e.level
                    register = e.register
                    usedIn = e.region
                    exampleFr = e.examples.firstOrNull()?.fr.orEmpty()
                    exampleEn = e.examples.firstOrNull()?.en.orEmpty()
                    notes = e.notes.orEmpty()
                    original = id
                    details = forSentence || type.category != EntryType.Word || register != Register.Neutral || usedIn != Region.All ||
                        exampleFr.isNotEmpty() || notes.isNotEmpty()
                }
            } else {
                level = container.settings.current().startLevel
                // A word looked up from another app and not found arrives here already filled in.
                typeTerm(initialTerm.orEmpty())
            }
            baseline = Json.encodeToString(fields())
            keeper.begin(fields().takeIf { original != null })?.let(::fill)
            loaded = true
        } else {
            // A page that waited in its tab while the system closed the app. Its draft may have been gone on with elsewhere since.
            keeper.begin(saved.takeIf { original != null })?.takeIf { it != fields() }?.let(::fill)
        }
    }

    val dirty = loaded && fields() != saved
    val meanings = meaningsIn(english)
    val valid = term.isNotBlank() && meanings.isNotEmpty()
    // A second tap while the first save is still running would add the same new card twice.
    var saving by remember { mutableStateOf(false) }
    // On a new card, a level or a label alone is nothing to lose.
    fun written() = fields().takeIf { now -> if (original != null) now != saved else WRITTEN.any { now[it].orEmpty() != saved[it].orEmpty() } }
        ?.let { Written(term.trim().ifEmpty { english.trim() }, it, saved.takeIf { original != null }) }
    val leave = rememberKeeping(keeper, ::fill, loaded, ::written)
    SideEffect { draftId = keeper.id }
    val handleClose: () -> Unit = {
        leave()
        onDone(null)
    }
    val lifecycleState by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    app.ouilearn.ui.platform.BackHandler(enabled = dirty && resumed, onBack = handleClose)

    val frenchHint = KeyboardOptions(
        autoCorrectEnabled = false,
        hintLocales = androidx.compose.ui.text.intl.LocaleList(if (region == Region.Quebec) "fr-CA" else "fr-FR"),
    )

    /** The card as the form has it, on top of what [base] holds that the form doesn't show, such as more examples and tags. */
    fun filledIn(base: Entry): Entry {
        val noun = TypedNoun.read(term)
        val asNoun = type == EntryType.Word && gender != null
        return base.copy(
            type = type,
            level = level,
            term = if (asNoun) noun.word else term.trim(),
            en = meanings,
            gender = if (asNoun) noun.copy(plural = plural).keeps(gender) else null,
            register = register,
            region = usedIn,
            examples = (if (exampleFr.isBlank()) emptyList() else listOf(Example(exampleFr.trim(), exampleEn.trim()))) + base.examples.drop(1),
            notes = notes.trim().ifEmpty { null },
        )
    }

    val saveLabel = stringResource(Res.string.action_save)
    val save: () -> Unit = {
        saving = true
        scope.launch {
            try {
                val previous = original?.let { container.deck.get(it) }
                val entry = filledIn(previous ?: Entry(id = "", type = type, level = level, term = "", en = emptyList())).let {
                    it.copy(id = original.orEmpty(), tags = (it.tags + "custom").distinct())
                }
                // A new card goes to the front of the learner's next session, also when the
                // page closes while it is being saved.
                val savedId = keeper.saving {
                    container.deck.own.save(entry).also { if (original == null) container.study.prioritise(it) }
                }
                // Still saving as far as the button goes: a tap while the page slides away would add the card again.
                onDone(savedId)
            } catch (e: Throwable) {
                saving = false
                throw e
            }
        }
    }
    // A phone has it at the foot, in reach of the thumb, as the pages for a text and for a list do.
    val atFoot = !LocalWideLayout.current && LocalNativeBar.current == null

    PageScaffold(
        topBar = {
            val title = stringResource(if (id == null) Res.string.edit_new_title else Res.string.edit_title)
            ScreenBar(
                title,
                actions = {
                    if (!atFoot) {
                        BarButton(saveLabel, "", onClick = save, enabled = valid && !saving) {
                            TextButton(enabled = valid && !saving, onClick = save) { Text(saveLabel) }
                        }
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
        if (!loaded) return@PageScaffold StillReading(padding)
        var termField by remember(filled) { mutableStateOf(TextFieldValue(term, TextRange(term.length))) }
        var exampleField by remember(filled) { mutableStateOf(TextFieldValue(exampleFr, TextRange(exampleFr.length))) }
        val frenchFocus = remember { FocusRequester() }
        val englishFocus = remember { FocusRequester() }
        val exampleFocus = remember { FocusRequester() }
        val translationFocus = remember { FocusRequester() }
        // The cursor goes to what is missing as the page opens. An open card shows itself first.
        var focused by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            if (focused) return@LaunchedEffect
            focused = true
            withFrameNanos {}
            val first = when {
                forSentence -> exampleFocus
                id != null -> return@LaunchedEffect
                term.isBlank() -> frenchFocus
                english.isBlank() -> englishFocus
                // A draft can have both.
                else -> return@LaunchedEffect
            }
            val _ = runCatching { first.requestFocus() }
        }
        val cueScroll = rememberScrollState()
        BoxWithConstraints(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding()) {
            val columns = LocalWideLayout.current && maxWidth >= TrainerColumnsWidth * readingScale()
            // A window made narrow folds the second column away, but not what is written in it, or the field with the cursor.
            var atMore by remember { mutableStateOf(false) }
            val written = exampleFr.isNotBlank() || exampleEn.isNotBlank() || notes.isNotBlank()
            LaunchedEffect(columns, columns && (written || atMore)) { if (written || columns && atMore) details = true }
            val needed: @Composable ColumnScope.() -> Unit = {
                DraftBar(keeper) { fill(saved) }
                FrenchField(termField, Res.string.edit_french, frenchHint, Modifier.focusRequester(frenchFocus).focusProperties { next = englishFocus }, onNext = { englishFocus.requestFocus() }) {
                    termField = it.onOneLine().within(term)
                    typeTerm(termField.text)
                }
                OutlinedTextField(
                    english, { english = it.within(english) }, Modifier.fillMaxWidth().focusRequester(englishFocus).tabLeavesField(),
                    label = { Text(stringResource(Res.string.edit_english)) },
                    supportingText = { Text(stringResource(Res.string.edit_english_help)) },
                    maxLines = MOST_LINES,
                )
                Unfold(type == EntryType.Word && (gender != null || TypedNoun.mayBe(term, english))) {
                    // Chips have room of their own above the next heading, which the hint over this one lacks.
                    Choices(stringResource(Res.string.edit_gender_ask), Modifier.padding(top = Spacing.s)) {
                        listOf(
                            Gender.Masculine to Res.string.gender_masculine,
                            Gender.Feminine to Res.string.gender_feminine,
                            Gender.Both to Res.string.edit_gender_both,
                        ).forEach { (g, name) ->
                            // A second tap takes it back, for a word that isn't a noun.
                            ChoiceChip(gender == g, { gender = g.takeIf { gender != g }; genderRead = false }, { Text(stringResource(name)) })
                        }
                        // With both genders the card shows the word alone.
                        val shown = filledIn(Entry(id = "", type = type, level = level, term = "", en = emptyList()))
                            .takeIf { it.gender != null && it.term.isNotEmpty() }?.let { Articles.withArticle(it) ?: it.term }
                        Text(
                            if (shown == null) stringResource(Res.string.edit_gender_help) else stringResource(Res.string.edit_gender_shown, fr(shown)),
                            Modifier.fillMaxWidth().padding(top = Spacing.xs),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            val list: @Composable () -> Unit = {
                if (onList != null && id == null && (!dirty || keeper.shown != null)) {
                    PageRow(Icons.Outlined.Checklist, stringResource(Res.string.list_make), {
                        // The draft waits for the next card. Discard over the list would read as being about the list.
                        keeper.keep(written())
                        keeper.leave()
                        onList()
                    }, detail = stringResource(Res.string.list_make_line))
                }
            }
            val more: @Composable ColumnScope.() -> Unit = {
                Choices(stringResource(Res.string.edit_type)) {
                    EntryType.categories.forEach { t -> ChoiceChip(type.category == t, { type = t }, { Text(typeLabel(t)) }) }
                }
                Choices(stringResource(Res.string.edit_level)) { LevelChips(level, onPick = { level = it }, tick = false) }
                Choices(stringResource(Res.string.edit_register)) {
                    Register.entries.forEach { r -> ChoiceChip(register == r, { register = r }, { Text(registerLabel(r)) }) }
                }
                Choices(stringResource(Res.string.edit_region)) {
                    Region.entries.forEach { r -> ChoiceChip(usedIn == r, { usedIn = r }, { Text(regionLabel(r)) }) }
                }
                FrenchField(exampleField, Res.string.edit_example_fr, frenchHint, Modifier.focusRequester(exampleFocus).focusProperties { next = translationFocus }.tabLeavesField()) {
                    exampleField = it.within(exampleFr)
                    exampleFr = exampleField.text
                }
                // A card shows an example by its French, so a translation alone has nowhere to go.
                val alone = exampleEn.isNotBlank() && exampleFr.isBlank()
                OutlinedTextField(
                    exampleEn, { exampleEn = it.within(exampleEn) }, Modifier.fillMaxWidth().focusRequester(translationFocus).tabLeavesField(),
                    label = { Text(stringResource(Res.string.edit_example_en)) },
                    supportingText = if (alone) ({ Text(stringResource(Res.string.edit_example_alone), Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }) else null,
                    maxLines = MOST_LINES,
                )
                var tooLong by remember { mutableStateOf(false) }
                OutlinedTextField(
                    notes,
                    {
                        if (it != notes) tooLong = it.length > NoteLimits.TEXT && it.length > notes.length
                        if (!tooLong) notes = it
                    },
                    Modifier.fillMaxWidth().tabLeavesField(),
                    label = { Text(stringResource(Res.string.edit_notes)) },
                    supportingText = if (tooLong) ({ NoteTooLong() }) else null,
                    maxLines = MOST_LINES,
                )
            }
            // Over the keyboard of a small phone it goes to the end of the form, or it would cover the English.
            val footStays = maxHeight / LocalDensity.current.fontScale >= FORM_AND_FOOT
            val foot: @Composable () -> Unit = {
                Button(save, shapes = pressShapes(), enabled = valid && !saving, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).keepsScrollArrowOff()) { Text(saveLabel) }
            }
            Column(Modifier.fillMaxSize()) {
                ScrollCueBox(cueScroll, MaterialTheme.colorScheme.background, Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.fillMaxSize().verticalScroll(cueScroll), contentAlignment = Alignment.TopCenter) {
                        // What is typed in the first column keeps its place when the window changes its width, and the cursor with it.
                        TwoOrOne(
                            columns,
                            if (columns) Modifier.widthIn(max = TwoColumnsMaxWidth * readingScale()).fillMaxWidth().padding(horizontal = 20.dp, vertical = Spacing.l)
                            else Modifier.widthIn(max = ReadableWidth * readingScale()).fillMaxWidth().padding(Spacing.l),
                        ) {
                            // A screen reader reads one column to its end before the other.
                            Column(Modifier.semantics { isTraversalGroup = columns }, verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                                needed()
                                if (columns) list()
                            }
                            Column(Modifier.semantics { isTraversalGroup = columns }, verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                                val filled = listOfNotNull(
                                    typeLabel(type),
                                    level.name,
                                    registerLabel(register).takeIf { register != Register.Neutral },
                                    regionLabel(usedIn).takeIf { usedIn != Region.All },
                                )
                                // The same place in both layouts, or the cursor would leave these fields when a phone is folded.
                                FoldRow(
                                    Icons.Outlined.Tune,
                                    stringResource(Res.string.edit_more),
                                    open = details,
                                    onToggle = { details = !details },
                                    Modifier.onFocusChanged { atMore = it.hasFocus },
                                    detail = filled.joinToString(" · ").takeIf { !details },
                                    folds = !columns,
                                ) { more() }
                                if (!columns) list()
                                if (!columns && atFoot && !footStays) foot()
                            }
                        }
                    }
                }
                if (atFoot && footStays) Foot { foot() }
            }
        }
    }
}

// The names of the fields in a draft. They are stored.
private const val TERM = "term"
private const val ENGLISH = "english"
private const val TYPE = "type"
private const val GENDER = "gender"
private const val PLURAL = "plural"
private const val LEVEL = "level"
private const val REGISTER = "register"
private const val REGION = "region"
private const val EXAMPLE = "example"
private const val EXAMPLE_ENGLISH = "exampleEnglish"
private const val NOTES = "notes"

/** Keeps the page of a card, its top bar included, to the width of its columns in a window that is wider still. */
@Composable
fun CardPageColumn(page: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val columns = maxWidth >= TrainerColumnsWidth * readingScale()
    PageColumn((if (columns) TwoColumnsMaxWidth else ReadableWidth) * readingScale(), content = page)
}

/** Those that are written, not picked. */
private val WRITTEN = listOf(TERM, ENGLISH, EXAMPLE, EXAMPLE_ENGLISH, NOTES)

/** Two parts of a form, side by side in [columns] or one under the other. */
@Composable
private fun TwoOrOne(columns: Boolean, modifier: Modifier, parts: @Composable () -> Unit) {
    val sides = rememberFoldColumns(Spacing.xl)
    Layout(parts, modifier.then(sides.modifier)) { (first, second), constraints ->
        val gap = (if (columns) sides.gap else Spacing.m).roundToPx()
        val atFold = columns && sides.meetAtFold
        val width = if (atFold) sides.first.roundToInt() else if (columns) (constraints.maxWidth - gap) / 2 else constraints.maxWidth
        val left = first.measure(Constraints.fixedWidth(width))
        val right = second.measure(Constraints.fixedWidth(if (atFold) constraints.maxWidth - gap - width else width))
        layout(constraints.maxWidth, if (columns) maxOf(left.height, right.height) else left.height + gap + right.height) {
            left.placeRelative(0, 0)
            if (columns) right.placeRelative(width + gap, 0) else right.placeRelative(0, left.height + gap)
        }
    }
}

/** The French with its accents, the English, and Save under them. */
private val FORM_AND_FOOT = 320.dp

/** The meanings written in the English field: one after each semicolon, or on each line. */
internal fun meaningsIn(english: String): List<String> = english.split(';', '\n').map { it.trim() }.filter { it.isNotEmpty() }

/**
 * A field for French, with the accents to tap under it. Tab goes past them to the English, and Shift Tab
 * from there comes back to them. With [onNext] it has one line, and the keyboard's key goes on from it.
 */
@Composable
private fun FrenchField(
    value: TextFieldValue,
    label: StringResource,
    keyboard: KeyboardOptions,
    modifier: Modifier,
    onNext: (() -> Unit)? = null,
    onChange: (TextFieldValue) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        OutlinedTextField(
            value,
            onChange,
            modifier.fillMaxWidth(),
            label = { Text(stringResource(label)) },
            singleLine = onNext != null,
            maxLines = if (onNext != null) 1 else MOST_LINES,
            keyboardOptions = if (onNext != null) keyboard.copy(imeAction = ImeAction.Next) else keyboard,
            keyboardActions = KeyboardActions(onNext = { onNext?.invoke() }),
        )
        FrenchAccentBar(onInsert = { onChange(insertAccent(value, it)) }, wrap = pointsWithMouse() || LocalWideLayout.current)
    }
}

/** The [chips] of one choice under its name. */
@Composable
private fun Choices(name: String, modifier: Modifier = Modifier, chips: @Composable () -> Unit) {
    Column(modifier) {
        Text(name, Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge)
        ChipRows { chips() }
    }
}
