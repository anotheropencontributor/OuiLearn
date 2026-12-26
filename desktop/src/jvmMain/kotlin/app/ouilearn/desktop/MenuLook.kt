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

package app.ouilearn.desktop

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.awt.Component
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.BasicStroke
import javax.swing.AbstractButton
import javax.swing.BorderFactory
import javax.swing.Icon
import javax.swing.JComponent
import javax.swing.UIManager
import javax.swing.plaf.ColorUIResource
import javax.swing.plaf.ComponentUI
import javax.swing.plaf.FontUIResource
import javax.swing.plaf.basic.BasicCheckBoxMenuItemUI
import javax.swing.plaf.basic.BasicMenuItemUI
import kotlin.math.roundToInt

/**
 * The menu bar and its menus in the app's own colours on Linux and Windows. Java draws them grey and bold on
 * most Linux desktops, imitates GTK on GNOME, and keeps them light above a dark app everywhere. The menus read
 * these values when they are made, so [apply] comes first, and again with an update of those already there.
 */
internal object MenuLook {
    /** Uses the colours of [scheme], with everything [scale] times as big. */
    fun apply(scheme: ColorScheme, scale: Float) {
        fun px(size: Int) = (size * scale).roundToInt()
        val back = scheme.surfaceContainer.awt()
        val open = scheme.surfaceContainerHigh.awt()
        val text = scheme.onSurface.awt()
        val off = scheme.onSurface.copy(alpha = 0.5f).over(scheme.surfaceContainerHigh).awt()
        val chosen = scheme.secondaryContainer.awt()
        val chosenText = scheme.onSecondaryContainer.awt()
        // Windows' own menu font, at the size set there for text.
        val font = windowsFont() ?: FontUIResource(Font(Font.SANS_SERIF, Font.PLAIN, px(13)))
        val tick = Tick(px(14))

        UIManager.put("MenuBarUI", "javax.swing.plaf.basic.BasicMenuBarUI")
        UIManager.put("MenuUI", "javax.swing.plaf.basic.BasicMenuUI")
        UIManager.put("MenuItemUI", ItemLook::class.java.name)
        UIManager.put("CheckBoxMenuItemUI", TickedItemLook::class.java.name)
        UIManager.put("PopupMenuUI", "javax.swing.plaf.basic.BasicPopupMenuUI")
        UIManager.put("PopupMenuSeparatorUI", "javax.swing.plaf.basic.BasicPopupMenuSeparatorUI")

        UIManager.put("MenuBar.background", back)
        UIManager.put("MenuBar.foreground", text)
        UIManager.put("MenuBar.border", BorderFactory.createEmptyBorder(px(2), px(4), px(2), px(4)))
        UIManager.put("PopupMenu.background", open)
        UIManager.put("PopupMenu.foreground", text)
        UIManager.put(
            "PopupMenu.border",
            BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(scheme.outlineVariant.awt()), BorderFactory.createEmptyBorder(px(4), 0, px(4), 0)),
        )
        UIManager.put("PopupMenuSeparator.background", open)
        UIManager.put("Separator.foreground", scheme.outlineVariant.awt())
        UIManager.put("Separator.background", open)
        for (kind in listOf("Menu", "MenuItem", "CheckBoxMenuItem")) {
            UIManager.put("$kind.font", font)
            UIManager.put("$kind.acceleratorFont", font)
            UIManager.put("$kind.background", if (kind == "Menu") back else open)
            UIManager.put("$kind.foreground", text)
            UIManager.put("$kind.disabledForeground", off)
            UIManager.put("$kind.acceleratorForeground", scheme.onSurfaceVariant.awt())
            UIManager.put("$kind.selectionBackground", chosen)
            UIManager.put("$kind.selectionForeground", chosenText)
            UIManager.put("$kind.acceleratorSelectionForeground", chosenText)
            UIManager.put("$kind.border", if (kind == "Menu") BorderFactory.createEmptyBorder(px(4), px(8), px(4), px(8)) else BorderFactory.createEmptyBorder(px(5), 0, px(5), 0))
            UIManager.put("$kind.borderPainted", false)
            UIManager.put("$kind.opaque", true)
            UIManager.put("$kind.afterCheckIconGap", px(8))
            UIManager.put("$kind.checkIconOffset", 0)
            UIManager.put("$kind.arrowIcon", null)
        }
        // The first of these is the gap under a menu of the bar, which some of Java's looks leave.
        UIManager.put("Menu.menuPopupOffsetY", 0)
        UIManager.put("MenuItem.acceleratorDelimiter", "+")
        // A plain item gets the same one, which it never shows. Windows' own is taller, and would make its row so.
        UIManager.put("CheckBoxMenuItem.checkIcon", tick)
        UIManager.put("MenuItem.checkIcon", tick)
        UIManager.put(SHORTCUT_GAP, px(28))
    }

    private fun windowsFont(): Font? =
        if (System.getProperty("os.name").orEmpty().startsWith("Windows")) UIManager.getLookAndFeelDefaults().getFont("Menu.font") else null

    private const val SHORTCUT_GAP = "OuiLearn.shortcutGap"

    /** The room between a name and its keys, which Java's own menus leave at four pixels. */
    private fun shortcutGap() = UIManager.getInt(SHORTCUT_GAP)

    /** Makes the look of an item. Java finds it by its name in the table above, and calls [createUI]. */
    object ItemLook {
        @JvmStatic
        @Suppress("unused", "UNUSED_PARAMETER")
        fun createUI(component: JComponent): ComponentUI = object : BasicMenuItemUI() {
            override fun installDefaults() {
                super.installDefaults()
                defaultTextIconGap = shortcutGap()
            }
        }
    }

    /** [ItemLook] for an item that can be on. */
    object TickedItemLook {
        @JvmStatic
        @Suppress("unused", "UNUSED_PARAMETER")
        fun createUI(component: JComponent): ComponentUI = object : BasicCheckBoxMenuItemUI() {
            override fun installDefaults() {
                super.installDefaults()
                defaultTextIconGap = shortcutGap()
            }
        }
    }

    private fun Color.awt() = ColorUIResource(java.awt.Color(toArgb()))

    /** This colour as it looks on [ground], since Java's menus take no see-through ones. */
    private fun Color.over(ground: Color) = Color(
        red * alpha + ground.red * (1 - alpha),
        green * alpha + ground.green * (1 - alpha),
        blue * alpha + ground.blue * (1 - alpha),
    )

    /** A tick beside an item that is on, in the colour of its text. */
    private class Tick(private val size: Int) : Icon {
        override fun getIconWidth() = size

        override fun getIconHeight() = size

        override fun paintIcon(component: Component, graphics: Graphics, x: Int, y: Int) {
            val item = component as? AbstractButton ?: return
            if (!item.isSelected) return
            val g = graphics.create() as Graphics2D
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
            g.stroke = BasicStroke(size / 8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            g.draw(Path2D.Float().apply {
                moveTo(x + size * 0.15f, y + size * 0.55f)
                lineTo(x + size * 0.4f, y + size * 0.8f)
                lineTo(x + size * 0.85f, y + size * 0.25f)
            })
            g.dispose()
        }
    }
}
