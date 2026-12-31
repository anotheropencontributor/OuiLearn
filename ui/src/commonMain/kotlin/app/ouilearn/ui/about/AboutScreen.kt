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

package app.ouilearn.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.ArrowsScroll
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.FlowColumns
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.platform.appVersion
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.about_ai_body
import app.ouilearn.ui.res.about_ai_title
import app.ouilearn.ui.res.about_author
import app.ouilearn.ui.res.about_body
import app.ouilearn.ui.res.about_content_body
import app.ouilearn.ui.res.about_content_title
import app.ouilearn.ui.res.about_credit_compose_desktop
import app.ouilearn.ui.res.about_credit_dbus
import app.ouilearn.ui.res.about_credit_hifi_tts
import app.ouilearn.ui.res.about_credit_onnx
import app.ouilearn.ui.res.about_credit_piper
import app.ouilearn.ui.res.about_credit_siwis
import app.ouilearn.ui.res.about_credit_fsrs
import app.ouilearn.ui.res.about_credit_openjdk
import app.ouilearn.ui.res.about_credit_skia
import app.ouilearn.ui.res.about_credit_sqlite
import app.ouilearn.ui.res.licence_bsd3
import app.ouilearn.ui.res.licence_cc_by
import app.ouilearn.ui.res.licence_gpl2_ce
import app.ouilearn.ui.res.licence_gpl3
import app.ouilearn.ui.platform.bundlesSkia
import app.ouilearn.ui.platform.installedFrom
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.about_credit_icons
import app.ouilearn.ui.res.about_credit_inter
import app.ouilearn.ui.res.about_credit_jetpack
import app.ouilearn.ui.res.about_credit_kotlin
import app.ouilearn.ui.res.about_credit_lexique
import app.ouilearn.ui.res.about_credit_literata
import app.ouilearn.ui.res.about_credit_sounds
import app.ouilearn.ui.res.about_credit_wikisource
import app.ouilearn.ui.res.about_credit_wiktionary
import app.ouilearn.ui.res.about_credits
import app.ouilearn.ui.res.about_licensing
import app.ouilearn.ui.res.about_privacy
import app.ouilearn.ui.res.about_source
import app.ouilearn.ui.res.about_teacher
import app.ouilearn.ui.res.about_title
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.app_name
import app.ouilearn.ui.res.licence_apache
import app.ouilearn.ui.res.licence_cc0
import app.ouilearn.ui.res.licence_cc_by_sa
import app.ouilearn.ui.res.licence_mit
import app.ouilearn.ui.res.licence_ofl
import app.ouilearn.ui.res.licence_public_domain
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal const val SOURCE_URL = "https://github.com/anotheropencontributor/OuiLearn"

/** What changed in [version], on the page of its release. A build that was never released, such as a test build, gets the list of them all. */
internal fun releaseNotes(version: String): String =
    "$SOURCE_URL/releases" + if (RELEASED.matches(version)) "/tag/v$version" else ""

/** The page of the newest release, whichever that is. */
internal const val LATEST_URL = "$SOURCE_URL/releases/latest"

private val RELEASED = Regex("""\d+\.\d+\.\d+(-beta\.\d+)?""")

/** Opens a page in the browser. Without one, nothing happens. */
@Composable
internal fun rememberLinkOpener(): (String) -> Unit {
    val uriHandler = LocalUriHandler.current
    return remember(uriHandler) { { url -> val _ = runCatching { uriHandler.openUri(url) } } }
}

private const val TEACHER_URL = "$SOURCE_URL/blob/main/docs/TEACHERS.md"
private const val LICENSING_URL = "$SOURCE_URL/blob/main/docs/LICENSING.md"

/**
 * [url] with a zero-width space after each slash of its path, so at large text a long address wraps
 * between its parts rather than in the middle of a word. The link itself opens [url] unchanged.
 */
private fun wrapping(url: String): String {
    val path = url.indexOf("://").let { if (it < 0) 0 else it + 3 }
    return url.take(path) + url.drop(path).replace("/", "/\u200B")
}

private data class Credit(val name: StringResource, val license: StringResource, val url: String)

private val CREDITS = listOf(
    Credit(Res.string.about_credit_lexique, Res.string.licence_cc_by_sa, "http://www.lexique.org"),
    Credit(Res.string.about_credit_wiktionary, Res.string.licence_cc_by_sa, "https://kaikki.org/dictionary/French/"),
    Credit(Res.string.about_credit_wikisource, Res.string.licence_public_domain, "https://fr.wikisource.org"),
    Credit(Res.string.about_credit_fsrs, Res.string.licence_mit, "https://github.com/open-spaced-repetition/py-fsrs"),
    Credit(Res.string.about_credit_jetpack, Res.string.licence_apache, "https://developer.android.com/jetpack"),
    Credit(Res.string.about_credit_icons, Res.string.licence_apache, "https://fonts.google.com/icons"),
    Credit(Res.string.about_credit_literata, Res.string.licence_ofl, "https://github.com/googlefonts/literata"),
    Credit(Res.string.about_credit_inter, Res.string.licence_ofl, "https://rsms.me/inter/"),
    Credit(Res.string.about_credit_kotlin, Res.string.licence_apache, "https://kotlinlang.org"),
    Credit(Res.string.about_credit_sounds, Res.string.licence_cc0, "https://creativecommons.org/publicdomain/zero/1.0/"),
) + (if (bundlesSkia()) SKIA_CREDITS else emptyList()) + (if (pointsWithMouse()) DESKTOP_CREDITS else emptyList())

/** What the desktop app and the iPhone and iPad app carry that Android has in the system. */
private val SKIA_CREDITS
    get() = listOf(
        Credit(Res.string.about_credit_compose_desktop, Res.string.licence_apache, "https://github.com/JetBrains/compose-multiplatform"),
        Credit(Res.string.about_credit_skia, Res.string.licence_bsd3, "https://skia.org"),
        Credit(Res.string.about_credit_sqlite, Res.string.licence_public_domain, "https://sqlite.org"),
    )

/** What only the desktop app bundles. */
private val DESKTOP_CREDITS
    get() = listOf(
        Credit(Res.string.about_credit_dbus, Res.string.licence_mit, "https://github.com/hypfvieh/dbus-java"),
        Credit(Res.string.about_credit_openjdk, Res.string.licence_gpl2_ce, "https://openjdk.org"),
        Credit(Res.string.about_credit_siwis, Res.string.licence_cc_by, "https://datashare.ed.ac.uk/handle/10283/2353"),
        Credit(Res.string.about_credit_hifi_tts, Res.string.licence_cc_by, "https://www.openslr.org/109/"),
        Credit(Res.string.about_credit_piper, Res.string.licence_gpl3, "https://github.com/OHF-Voice/piper1-gpl"),
        Credit(Res.string.about_credit_onnx, Res.string.licence_mit, "https://onnxruntime.ai"),
    )

private const val AUTHOR = "Adil Amarsi"

/** The narrowest that columns of text stand side by side here. */
private val COLUMN_WIDTH = 440.dp
private val COLUMN_GAP = 40.dp

/** [name] as a link to a page of the repository. */
@Composable
private fun PageLink(name: String, url: String, style: TextLinkStyles, open: (String) -> Unit) {
    Text(
        buildAnnotatedString { withLink(LinkAnnotation.Url(url, style) { open(url) }) { append(name) } },
        style = MaterialTheme.typography.bodyMedium,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val version = appVersion()
    val from = installedFrom()
    val linkStyle = TextLinkStyles(
        SpanStyle(color = MaterialTheme.colorScheme.primary),
        focusedStyle = SpanStyle(background = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
    )

    ArrowsScroll()
    PageScaffold(
        topBar = {
            ScreenBar(
                stringResource(Res.string.about_title),
                onBack = onBack,
            ) { barActions ->
                TopAppBar(
                    title = { BarTitle(stringResource(Res.string.about_title)) },
                    actions = barActions,
                    navigationIcon = {
                        Tip(stringResource(Res.string.action_back)) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        val cueScroll = rememberScrollState()
        ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillMaxSize()) {
            val openUrl = rememberLinkOpener()
            FlowColumns(
                minWidth = COLUMN_WIDTH,
                modifier = Modifier.fillMaxSize().verticalScroll(cueScroll).padding(horizontal = Spacing.l, vertical = 20.dp),
                most = 3,
                gap = COLUMN_GAP,
                spacing = 12.dp,
            ) {
                part {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${stringResource(Res.string.app_name)} $version", style = MaterialTheme.typography.headlineSmall)
                        from?.let { Text(stringResource(it.label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                part { Text(stringResource(Res.string.about_author, AUTHOR), style = MaterialTheme.typography.titleMedium) }
                part { Text(stringResource(Res.string.about_body), style = MaterialTheme.typography.bodyLarge) }
                part {
                    Text(
                        buildAnnotatedString {
                            append(stringResource(Res.string.about_source))
                            append(" ")
                            withLink(LinkAnnotation.Url(SOURCE_URL, linkStyle) { openUrl(SOURCE_URL) }) { append(wrapping(SOURCE_URL)) }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                part(keptWithNext = true) { Text(stringResource(Res.string.about_privacy), style = MaterialTheme.typography.bodyMedium) }
                part { PageLink(stringResource(Res.string.about_teacher), TEACHER_URL, linkStyle, openUrl) }

                part(between = true) { HorizontalDivider() }
                part(keptWithNext = true) { Text(stringResource(Res.string.about_content_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() }) }
                part(keptWithNext = true) { Text(stringResource(Res.string.about_content_body), style = MaterialTheme.typography.bodyMedium) }
                part { PageLink(stringResource(Res.string.about_licensing), LICENSING_URL, linkStyle, openUrl) }

                part(between = true) { HorizontalDivider() }
                part(keptWithNext = true) { Text(stringResource(Res.string.about_ai_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() }) }
                part { Text(stringResource(Res.string.about_ai_body, AUTHOR), style = MaterialTheme.typography.bodyMedium) }

                part(between = true) { HorizontalDivider() }
                part(keptWithNext = true) { Text(stringResource(Res.string.about_credits), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() }) }
                CREDITS.forEach { credit ->
                    part {
                        Column {
                            Text(stringResource(credit.name), style = MaterialTheme.typography.bodyMedium)
                            val license = stringResource(credit.license)
                            Text(
                                buildAnnotatedString {
                                    append("$license · ")
                                    withLink(LinkAnnotation.Url(credit.url, linkStyle) { openUrl(credit.url) }) { append(wrapping(credit.url)) }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
