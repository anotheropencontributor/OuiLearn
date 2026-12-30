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

package app.ouilearn

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.now
import app.ouilearn.ui.platform.LauncherIcon
import app.ouilearn.ui.platform.LauncherIcons

/**
 * Switches the home-screen icon between the activity aliases in AndroidManifest.xml. The system keeps
 * which alias is enabled, across updates, so nothing is stored in the app's settings or backups.
 */
class AndroidLauncherIcons(private val context: Context) : LauncherIcons {
    // The names of the aliases in AndroidManifest.xml. They are component names, not classes.
    private val aliases = mapOf(
        LauncherIcon.Green to "app.ouilearn.MainActivity",
        LauncherIcon.Original to "app.ouilearn.IconOriginal",
        LauncherIcon.Wallpaper to "app.ouilearn.IconWallpaper",
    )

    /** The wallpaper icon takes the system's colours, which Android has from version 12. */
    override val available: List<LauncherIcon> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) LauncherIcon.entries else listOf(LauncherIcon.Green, LauncherIcon.Original)

    override fun current(): LauncherIcon = available.firstOrNull { enabled(it) } ?: LauncherIcon.Green

    override fun set(icon: LauncherIcon) {
        if (icon !in available || icon == current()) return
        val packages = context.packageManager
        // The new icon goes on before the others go off, so the app always has one to be opened with.
        packages.setComponentEnabledSetting(component(icon), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        for (other in LauncherIcon.entries) {
            if (other != icon) {
                packages.setComponentEnabledSetting(component(other), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }
        // The long-press shortcuts belong to the icon they were published under, and Android drops them
        // with it. Publishing them again puts them under the new one without waiting for the next start.
        Shortcuts.publish(AppLanguage.now(context))
    }

    private fun enabled(icon: LauncherIcon): Boolean =
        when (context.packageManager.getComponentEnabledSetting(component(icon))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == LauncherIcon.Green // as the manifest has it
            else -> false
        }

    private fun component(icon: LauncherIcon) = ComponentName(context.packageName, aliases.getValue(icon))
}
