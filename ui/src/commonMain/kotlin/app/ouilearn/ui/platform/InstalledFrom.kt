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

package app.ouilearn.ui.platform

import androidx.compose.runtime.Composable
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.about_from_apk
import app.ouilearn.ui.res.about_from_deb
import app.ouilearn.ui.res.about_from_dmg
import app.ouilearn.ui.res.about_from_fdroid
import app.ouilearn.ui.res.about_from_flatpak
import app.ouilearn.ui.res.about_from_google_play
import app.ouilearn.ui.res.about_from_microsoft_store
import app.ouilearn.ui.res.about_from_msi
import app.ouilearn.ui.res.about_from_portable
import app.ouilearn.ui.res.about_from_portable_voice
import app.ouilearn.ui.res.about_from_rpm
import org.jetbrains.compose.resources.StringResource

/**
 * The store or the package a copy of the app came from. [label] says it in About, and [english] in a bug
 * report, for the maintainer.
 */
enum class InstalledFrom(val label: StringResource, val english: String) {
    GooglePlay(Res.string.about_from_google_play, "Google Play"),
    FDroid(Res.string.about_from_fdroid, "F-Droid"),
    Apk(Res.string.about_from_apk, "APK"),
    MicrosoftStore(Res.string.about_from_microsoft_store, "Microsoft Store"),
    Msi(Res.string.about_from_msi, ".msi"),
    Portable(Res.string.about_from_portable, "portable .zip"),
    PortableVoice(Res.string.about_from_portable_voice, "portable .zip with a voice"),
    Dmg(Res.string.about_from_dmg, ".dmg"),
    Flatpak(Res.string.about_from_flatpak, "Flatpak"),
    Deb(Res.string.about_from_deb, ".deb"),
    Rpm(Res.string.about_from_rpm, ".rpm");

    /** Whether the learner has to look for a newer version themselves. A store does it for them. */
    val updatedByHand: Boolean
        get() = when (this) {
            GooglePlay, FDroid, MicrosoftStore -> false
            Apk, Msi, Portable, PortableVoice, Dmg, Flatpak, Deb, Rpm -> true
        }

    /** Whether it keeps progress in its own folder, which a newer version doesn't have. */
    val portable: Boolean get() = this == Portable || this == PortableVoice
}

/** Null when nothing says for certain where this copy came from, as in a test build. */
@Composable
expect fun installedFrom(): InstalledFrom?
