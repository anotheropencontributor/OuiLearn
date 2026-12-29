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

// The part of the frame that only iPhone Duo uses. It needs the SDK of iOS 27.1. Swift has no official way
// to ask for an SDK's version, so this goes by the compiler: Swift 6.4 came with Xcode 27. Built with
// Xcode 26, the app leaves all of this out.
#if compiler(>=6.4)
import OuiLearnKit
import SwiftUI
import UIKit

/** Tells [content] at which edge iOS stands the bars, or nil where they lie along the top and the foot. */
@available(iOS 27.1, *)
struct BarEdge<Content: View>: View {
    @Environment(\.toolbarVerticalEdge) private var edge
    @ViewBuilder let content: (HorizontalEdge?) -> Content

    var body: some View { content(edge) }
}

/**
 * A page's buttons in a bar at the side, as on iPhone Duo. Each asks for that bar, as iOS would lay one
 * whose view it doesn't know in a bar across the top. The one that leaves the page is placed as one to
 * cancel, which iOS keeps at the top and out of its menu. A button with a word instead of a symbol,
 * which is the one that saves, is a check mark here and stays out of the menu, too. The screen's own
 * menu becomes part of the one iOS keeps there.
 */
@available(iOS 27.1, *)
struct SideButtons: ToolbarContent {
    let leaving: (name: String, symbol: String)?
    let leave: () -> Void
    let items: [BarItem]

    private var words: [BarItem] { items.filter { $0.menu.isEmpty && $0.symbol.isEmpty } }
    private var symbols: [BarItem] { items.filter { $0.menu.isEmpty && !$0.symbol.isEmpty } }
    private var further: [BarItem] { items.flatMap(\.menu) }

    var body: some ToolbarContent {
        if let leaving {
            ToolbarItem(placement: .cancellationAction) {
                Button(leaving.name, systemImage: leaving.symbol, action: leave)
            }
            .axisBehavior(.verticalPreferred)
        }
        if !words.isEmpty {
            ToolbarItemGroup(placement: .topBarPinnedTrailing) {
                ForEach(words.indices, id: \.self) { i in BarButtonView(item: words[i], barsAtSide: true) }
            }
            .axisBehavior(.verticalPreferred)
        }
        if !symbols.isEmpty {
            ToolbarItemGroup(placement: .topBarTrailing) {
                ForEach(symbols.indices, id: \.self) { i in BarButtonView(item: symbols[i], barsAtSide: true) }
            }
            .axisBehavior(.verticalPreferred)
        }
        if !further.isEmpty {
            ToolbarOverflowMenu { MenuLines(items: further) }
        }
    }
}

/**
 * What a page's controller stands in. It tells the page where the phone bends, counted from the page
 * itself, so neither the bars nor a split screen matter to it.
 */
@available(iOS 27.1, *)
final class FoldingView: UIView {
    private let page: Page
    private var size = CGSize.zero

    init(_ page: Page, frame: CGRect) {
        self.page = page
        super.init(frame: frame)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("not from a storyboard") }

    // The page is placed by its frame, and iOS would leave out updateConstraints.
    override class var requiresConstraintBasedLayout: Bool { true }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window != nil { setNeedsUpdateConstraints() }
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        if bounds.size == size { return }
        size = bounds.size
        setNeedsUpdateConstraints()
    }

    /** iOS calls this again when a region that was read here changes, as it does while the phone is folded. */
    override func updateConstraints() {
        readFold()
        super.updateConstraints()
    }

    private func readFold() {
        // A page under others keeps what it knew, and reads again before it shows.
        guard let window, !bounds.isEmpty else { return }
        // What the window has counts, as a page that slides in may not be under the fold yet. The page
        // asks for itself too: that is what makes iOS call again.
        let fold = window.reservedRegions(kind: .division).first?.frame
        _ = reservedRegions(kind: .division)
        OuiLearnApp.shared.pages.phoneHalfOpen(now: fold != nil)
        guard let fold else {
            page.liesFlat()
            return
        }
        let across = fold.width > fold.height
        let room = window.bounds.inset(by: window.safeAreaInsets)
        let corner = restingCorner(in: window, room: room)
        page.bends(
            across: across,
            at: across ? fold.midY - corner.y : fold.midX - corner.x,
            // The keyboard makes the page shorter, but not what the fold divides.
            whole: across ? room.maxY - corner.y : bounds.width,
            strip: across ? fold.height : fold.width
        )
    }

    /**
     * Where the page's top left corner is in the window once the page has come to rest. A page of a
     * stack slides in from a side and a task from the foot, and the fold mustn't wander over them meanwhile.
     */
    private func restingCorner(in window: UIWindow, room: CGRect) -> CGPoint {
        let now = convert(bounds, to: window)
        let aside = now.minX < window.bounds.minX - 1 || now.maxX > window.bounds.maxX + 1
        let below = now.maxY > room.maxY + 1
        return CGPoint(x: aside ? room.minX : now.minX, y: below ? room.maxY - bounds.height : now.minY)
    }
}

/**
 * Tells the pages that this phone folds. A closed one has no fold to read, but it has a hinge, and
 * this hears of it as soon as the window shows. How far it is open doesn't matter here.
 */
@available(iOS 27.1, *)
@MainActor
func hinge(_ pages: Pages) -> UIHingeInteraction {
    UIHingeInteraction { interaction, update in
        if update.hinge == nil { return }
        pages.phoneFolds()
        interaction.isEnabled = false
    }
}
#endif
