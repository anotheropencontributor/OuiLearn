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

import app.ouilearn.ui.platform.appWindow
import platform.Foundation.NSStringFromClass
import platform.UIKit.UIView
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.dispatch_after
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time

/**
 * Who hears a keyboard's keys. Compose takes them through one view of its own in each page and
 * sheet, which has to be the window's first responder, and it takes that place only while nothing
 * else has it. Left alone, the page that came first keeps the keys of everything opened over it:
 * Space in a study session opened from Today went to Today, and the number keys under an open sheet
 * would grade the card behind it. So each time a page or a sheet has come or gone, the keys are
 * handed to what is now in front.
 */
object Keys {
    /**
     * Once what just appeared or went has settled, and again a little later: a page that closes is
     * still in the window when UIKit says it has gone.
     */
    fun toFront() {
        dispatch_async(dispatch_get_main_queue()) { hand() }
        dispatch_after(dispatch_time(DISPATCH_TIME_NOW, AFTER_CLOSING), dispatch_get_main_queue()) { hand() }
    }

    private fun hand() {
        val window = appWindow() ?: return
        val page = inFront(window)?.view ?: return
        val keys = listener(page) ?: return
        val holder = responder(window)
        if (holder == keys) return
        // A text field in front keeps its keyboard.
        if (holder != null && !isListener(holder) && holder.isDescendantOfView(page)) return
        keys.becomeFirstResponder()
    }

    private fun inFront(window: UIWindow): UIViewController? {
        var top = window.rootViewController ?: return null
        while (true) {
            val next = top.presentedViewController ?: return top
            if (next.beingDismissed || next.viewIfLoaded?.window == null) return top
            top = next
        }
    }

    private fun responder(view: UIView): UIView? {
        if (view.isFirstResponder) return view
        for (child in view.subviews) responder(child as UIView)?.let { return it }
        return null
    }

    /** The one on top, where a page has more than one. */
    private fun listener(view: UIView): UIView? {
        for (child in view.subviews.asReversed()) listener(child as UIView)?.let { return it }
        return view.takeIf { isListener(it) }
    }

    // Compose's view for keys has no public name. This is its class in Compose Multiplatform 1.13,
    // to which the runtime adds a number. If a later version renames it, nothing is found and the
    // keys stay where Compose put them.
    private fun isListener(view: UIView): Boolean =
        view.`class`()?.let { NSStringFromClass(it) }?.contains(LISTENER) == true

    private const val LISTENER = ".OverlayInputView"
    private const val AFTER_CLOSING = 600_000_000L
}
