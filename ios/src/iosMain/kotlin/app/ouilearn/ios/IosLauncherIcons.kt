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

package app.ouilearn.ios

import app.ouilearn.ui.platform.LauncherIcon
import app.ouilearn.ui.platform.LauncherIcons
import platform.UIKit.UIApplication
import platform.UIKit.alternateIconName
import platform.UIKit.setAlternateIconName
import platform.UIKit.supportsAlternateIcons

/**
 * The app's icon on the Home Screen: the green one, or the earlier red one, which the app's bundle
 * holds as an alternate icon. iOS keeps the choice, so nothing is stored in the settings or in
 * backups. There is no wallpaper icon as on Android: iOS tints any icon itself when asked to.
 */
class IosLauncherIcons : LauncherIcons {
    override val available = listOf(LauncherIcon.Green, LauncherIcon.Original)

    override val tellsOfChange = true

    override fun current(): LauncherIcon =
        if (UIApplication.sharedApplication.alternateIconName == ORIGINAL) LauncherIcon.Original else LauncherIcon.Green

    override fun set(icon: LauncherIcon) {
        if (icon !in available || icon == current()) return
        val name = if (icon == LauncherIcon.Original) ORIGINAL else null
        UIApplication.sharedApplication.setAlternateIconName(name) { error ->
            if (error != null) println("OuiLearn: app icon: ${error.localizedDescription}")
        }
    }

    companion object {
        /** Null where iOS won't change an app's icon. */
        fun orNone(): IosLauncherIcons? = if (UIApplication.sharedApplication.supportsAlternateIcons) IosLauncherIcons() else null

        // The icon set's name in ios/App/Assets.xcassets, also listed in ios/project.yml.
        private const val ORIGINAL = "AppIconOriginal"
    }
}
