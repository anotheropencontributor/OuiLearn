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

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.ouilearn.ios

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.ComposeUIViewController
import app.ouilearn.ui.components.NativeAlert
import app.ouilearn.ui.components.NativeAlerts
import app.ouilearn.ui.components.NativeSheet
import app.ouilearn.ui.components.NativeSheets
import platform.UIKit.NSLayoutConstraint
import platform.UIKit.UIAction
import platform.UIKit.UIAdaptivePresentationControllerDelegateProtocol
import platform.UIKit.UIAlertAction
import platform.UIKit.UIAlertActionStyleCancel
import platform.UIKit.UIAlertActionStyleDefault
import platform.UIKit.UIAlertActionStyleDestructive
import platform.UIKit.UIAlertController
import platform.UIKit.UIAlertControllerStyleAlert
import platform.UIKit.UIButton
import platform.UIKit.UIButtonTypeClose
import platform.UIKit.UIControlEventTouchUpInside
import platform.UIKit.UIModalPresentationPageSheet
import platform.UIKit.UIPresentationController
import platform.UIKit.UISheetPresentationControllerDetent
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.UIKit.UIViewController
import platform.UIKit.addChildViewController
import platform.UIKit.didMoveToParentViewController
import platform.UIKit.presentationController
import platform.UIKit.sheetPresentationController
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSObject
import platform.darwin.dispatch_after
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time

/**
 * Sheets as iOS shows them, over [page]: the grabber, half and full heights, the page behind
 * scaling back on iPhone, a swipe down to dismiss and a close button. The content is still the
 * shared screen's.
 */
internal class IosSheets(private val page: Page) : NativeSheets {
    private val open = mutableListOf<Sheet>()

    /**
     * Closes the page's sheets at once, telling each screen as the close button would, and then goes on with
     * [then], once. UIKit may never say that a sheet has gone, such as one it was still bringing up, so
     * [then] doesn't wait for longer than [LONGEST_CLOSING].
     */
    fun closeAll(then: () -> Unit) {
        val sheets = open.toList().asReversed()
        if (sheets.isEmpty()) return then()
        var left = sheets.size
        var done = false
        fun goOn() {
            if (done) return
            done = true
            then()
        }
        sheets.forEach { sheet -> sheet.close(animated = false) { if (--left == 0) goOn() } }
        dispatch_after(dispatch_time(DISPATCH_TIME_NOW, LONGEST_CLOSING), dispatch_get_main_queue()) { goOn() }
    }

    override fun present(fullHeight: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit): NativeSheet {
        // The shared content sits in a plain controller, so the close button can lie over it:
        // Compose puts its own views on top of anything added to its controller's view.
        val shared = ComposeUIViewController { content() }
        val controller = UIViewController(nibName = null, bundle = null)
        controller.addChildViewController(shared)
        shared.view.setFrame(controller.view.bounds)
        shared.view.autoresizingMask = UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight
        controller.view.addSubview(shared.view)
        shared.didMoveToParentViewController(controller)
        controller.modalPresentationStyle = UIModalPresentationPageSheet
        controller.sheetPresentationController?.apply {
            detents = if (fullHeight) {
                listOf(UISheetPresentationControllerDetent.largeDetent())
            } else {
                listOf(UISheetPresentationControllerDetent.mediumDetent(), UISheetPresentationControllerDetent.largeDetent())
            }
            prefersGrabberVisible = true
        }
        lateinit var sheet: Sheet
        sheet = Sheet(controller, onDismiss) { open -= sheet }
        open += sheet
        // The presentation controller holds its delegate weakly; the sheet keeps it.
        controller.presentationController?.delegate = sheet.watcher
        // A close button as well as the swipe down: the content scrolls, so a drag on it moves the
        // text rather than the sheet, and at full height there is no page left to tap beside it.
        val close = UIButton.buttonWithType(UIButtonTypeClose)
        close.addAction(UIAction.actionWithHandler { sheet.close() }, forControlEvents = UIControlEventTouchUpInside)
        close.translatesAutoresizingMaskIntoConstraints = false
        controller.view.addSubview(close)
        sheet.button = close
        NSLayoutConstraint.activateConstraints(
            listOf(
                close.trailingAnchor.constraintEqualToAnchor(controller.view.trailingAnchor, constant = -14.0),
                close.topAnchor.constraintEqualToAnchor(controller.view.topAnchor, constant = 12.0),
            ),
        )
        front(page.controller).presentViewController(controller, animated = true) { Keys.toFront() }
        return sheet
    }

    private class Sheet(
        private val controller: UIViewController,
        private val onDismiss: () -> Unit,
        private val onGone: () -> Unit,
    ) : NativeSheet {
        private var gone = false
        var button: UIButton? = null

        /** The close button: the system only reports a dismissal the learner swiped, so this one is told here. */
        fun close(animated: Boolean = true, then: () -> Unit = {}) {
            if (gone) return then()
            finish()
            val under = controller.presentingViewController
            under?.dismissViewControllerAnimated(animated) {
                Keys.toFront()
                then()
            }
            onDismiss()
            if (under == null) then()
        }

        val watcher: UIAdaptivePresentationControllerDelegateProtocol = object : NSObject(), UIAdaptivePresentationControllerDelegateProtocol {
            override fun presentationControllerDidDismiss(presentationController: UIPresentationController) {
                finish()
                onDismiss()
                Keys.toFront()
            }
        }

        // The button's action holds this sheet, and the sheet its controller: letting the button go
        // lets the controller go.
        private fun finish() {
            gone = true
            button?.removeFromSuperview()
            button = null
            onGone()
        }

        override fun dismiss() {
            if (gone) return
            finish()
            controller.presentingViewController?.dismissViewControllerAnimated(true) { Keys.toFront() }
        }
    }
}

/** In nanoseconds. A sheet taken away without its slide is gone in far less. */
private const val LONGEST_CLOSING = 1_000_000_000L

/** The controller in front of [controller]: what it presents, and what that presents, and so on. */
private fun front(controller: UIViewController): UIViewController {
    var top = controller
    while (true) top = top.presentedViewController ?: return top
}

/** Confirmations as iOS alerts over [page], with a removing answer in red where it is one. */
internal class IosAlerts(private val page: Page) : NativeAlerts {
    private val open = mutableListOf<() -> Unit>()

    /** Takes the page's alerts away at once, each answered with its cancel. */
    fun cancelAll() = open.toList().forEach { it() }

    override fun present(
        title: String,
        text: String,
        confirm: String,
        cancel: String,
        destructive: Boolean,
        onConfirm: () -> Unit,
        onCancel: () -> Unit,
    ): NativeAlert {
        val alert = UIAlertController.alertControllerWithTitle(title, text, UIAlertControllerStyleAlert)
        var answered = false
        lateinit var cancelNow: () -> Unit
        fun answer(then: () -> Unit) {
            answered = true
            open -= cancelNow
            then()
        }
        cancelNow = {
            alert.presentingViewController?.dismissViewControllerAnimated(false, completion = null)
            answer(onCancel)
        }
        open += cancelNow
        alert.addAction(UIAlertAction.actionWithTitle(cancel, UIAlertActionStyleCancel) { answer(onCancel) })
        val yes = UIAlertAction.actionWithTitle(confirm, if (destructive) UIAlertActionStyleDestructive else UIAlertActionStyleDefault) { answer(onConfirm) }
        alert.addAction(yes)
        if (!destructive) alert.preferredAction = yes
        front(page.controller).presentViewController(alert, animated = true, completion = null)
        return object : NativeAlert {
            override fun dismiss() {
                if (answered) return
                answer { }
                alert.presentingViewController?.dismissViewControllerAnimated(true, completion = null)
            }
        }
    }
}
