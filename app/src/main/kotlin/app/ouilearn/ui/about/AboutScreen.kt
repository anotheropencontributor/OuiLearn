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

package app.ouilearn.ui.about

import androidx.annotation.StringRes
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import app.ouilearn.R

private const val SOURCE_URL = "https://github.com/anotheropencontributor/OuiLearn"

private data class Credit(@StringRes val name: Int, @StringRes val license: Int, val url: String)

private val CREDITS = listOf(
    Credit(R.string.about_credit_lexique, R.string.licence_cc_by_sa, "http://www.lexique.org"),
    Credit(R.string.about_credit_wiktionary, R.string.licence_cc_by_sa, "https://kaikki.org/dictionary/French/"),
    Credit(R.string.about_credit_wikisource, R.string.licence_public_domain, "https://fr.wikisource.org"),
    Credit(R.string.about_credit_fsrs, R.string.licence_mit, "https://github.com/open-spaced-repetition/py-fsrs"),
    Credit(R.string.about_credit_jetpack, R.string.licence_apache, "https://developer.android.com/jetpack"),
    Credit(R.string.about_credit_icons, R.string.licence_apache, "https://fonts.google.com/icons"),
    Credit(R.string.about_credit_kotlin, R.string.licence_apache, "https://kotlinlang.org"),
    Credit(R.string.about_credit_sounds, R.string.licence_cc0, "https://creativecommons.org/publicdomain/zero/1.0/"),
)

private const val AUTHOR = "Adil Amarsi"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    val linkStyle = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.about_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
            val openUrl: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }
            Text("${stringResource(R.string.app_name)} $version", style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.about_author, AUTHOR), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyLarge)
            Text(
                buildAnnotatedString {
                    append(stringResource(R.string.about_source))
                    append(" ")
                    withLink(LinkAnnotation.Url(SOURCE_URL, linkStyle) { openUrl(SOURCE_URL) }) { append(SOURCE_URL) }
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(stringResource(R.string.about_privacy), style = MaterialTheme.typography.bodyMedium)

            HorizontalDivider()
            Text(stringResource(R.string.about_content_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.about_content_body), style = MaterialTheme.typography.bodyMedium)

            HorizontalDivider()
            Text(stringResource(R.string.about_ai_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.about_ai_body), style = MaterialTheme.typography.bodyMedium)

            HorizontalDivider()
            Text(stringResource(R.string.about_credits), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            CREDITS.forEach { credit ->
                Column {
                    Text(stringResource(credit.name), style = MaterialTheme.typography.bodyMedium)
                    val license = stringResource(credit.license)
                    Text(
                        buildAnnotatedString {
                            append("$license · ")
                            withLink(LinkAnnotation.Url(credit.url, linkStyle) { openUrl(credit.url) }) { append(credit.url) }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
