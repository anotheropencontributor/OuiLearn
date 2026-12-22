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

import UIKit
import XCTest

/**
 * The layout check: the main pages in French, in Québec French in the dark at a large text size,
 * and in English on an iPad held sideways. Each page is printed into the log, and in the first two
 * runs iOS's own accessibility audit of it is listed beside it (`LAYOUTAUDIT`): text that is cut
 * off or doesn't follow the text size, controls with no name or too small to hit, and weak
 * contrast. The pages are reached with ⌘ keys and the app's links, which are the same in every
 * language.
 *
 * A test can't turn a simulator dark or change its text size, so the workflow does that with
 * `xcrun simctl ui` before the run that needs it, and runs each test by name. Each run's first
 * line in the log (`LAYOUTNOTE`) says which look and text size it really had.
 */
final class LayoutTests: XCTestCase {
    private let app = XCUIApplication()

    /** The last ⌘ key changed nothing. */
    private var deaf = false

    override func setUp() {
        continueAfterFailure = true
    }

    override func tearDown() {
        // Asking an iPhone that is already upright can time out.
        if XCUIDevice.shared.orientation != .portrait { XCUIDevice.shared.orientation = .portrait }
    }

    func testFrench() throws {
        try XCTSkipUnless(UIDevice.current.userInterfaceIdiom == .phone, "on an iPhone only")
        show("fr", language: "fr", region: "fr_FR", audit: true)
    }

    func testQuebecFrenchDarkLargeText() throws {
        try XCTSkipUnless(UIDevice.current.userInterfaceIdiom == .phone, "on an iPhone only")
        show("qc", language: "fr-CA", region: "fr_CA", audit: true)
    }

    func testPadSideways() throws {
        try XCTSkipUnless(UIDevice.current.userInterfaceIdiom == .pad, "on an iPad only")
        XCUIDevice.shared.orientation = .landscapeLeft
        show("pad", language: "en", region: "en_GB", audit: false, panels: true)
    }

    private func show(_ name: String, language: String, region: String, audit: Bool, panels: Bool = false) {
        let dark = UIScreen.main.traitCollection.userInterfaceStyle == .dark
        print("LAYOUTNOTE \(name): \(dark ? "dark" : "light"), text size \(UIApplication.shared.preferredContentSizeCategory.rawValue)")
        app.launchArguments = ["-screenshots", "-AppleLanguages", "(\(language))", "-AppleLocale", region]
        app.launch()
        // The first page waits for the deck, which a new simulator installs at the first start.
        XCTAssertTrue(appears(app.navigationBars.firstMatch, within: 180), "the first page shows")
        sleep(5)
        page("\(name)-today", audit: audit)
        for (key, tab) in [("2", "learn"), ("3", "browse"), ("4", "progress"), ("5", "settings")] {
            press(key)
            page("\(name)-\(tab)", audit: audit)
        }
        if panels { readingPages(name) }

        follow("ouilearn://study")
        page("\(name)-study", audit: audit)
        // The session opened over a page that had the keyboard's keys before it.
        let buttons = all(.button).count
        app.typeKey(" ", modifierFlags: [])
        sleep(2)
        XCTAssertNotEqual(all(.button).count, buttons, "Space shows the answer and its buttons: the keys reach the page in front")
        page("\(name)-answer", audit: audit)
        app.buttons["xmark"].firstMatch.tap()
        sleep(2)

        follow("ouilearn://lookup?q=maison")
        waitForResults()
        page("\(name)-lookup", audit: false)
        follow("ouilearn://gender")
        page("\(name)-gender", audit: audit)
        app.terminate()
    }

    /**
     * A text and a lesson, which on an iPad held sideways have their overview in a panel beside
     * them. No link opens them, so they are opened from Learn by what it shows in the English run and
     * left with the bar's back button. One that isn't found is noted and skipped.
     */
    private func readingPages(_ name: String) {
        press("2")
        if tap("Reading", atStart: true), tap("Petites annonces") {
            page("\(name)-text", audit: false)
            back()
        }
        if tap("Lessons", atStart: true), tap("Start the lesson") {
            page("\(name)-lesson", audit: false)
            back()
        }
    }

    /**
     * Taps the smallest thing on screen whose name holds [label], or starts with it. It is found in
     * one reading of the page, as [all] does, and tapped where it is drawn.
     */
    private func tap(_ label: String, atStart: Bool = false) -> Bool {
        var found: XCUIElementSnapshot?
        func walk(_ node: XCUIElementSnapshot) {
            let named = atStart ? node.label.hasPrefix(label) : node.label.contains(label)
            let smaller = found.map { node.frame.width * node.frame.height < $0.frame.width * $0.frame.height } ?? true
            if named && !node.frame.isEmpty && smaller { found = node }
            node.children.forEach(walk)
        }
        if let tree = try? app.snapshot() { walk(tree) }
        guard let target = found else {
            print("LAYOUTNOTE nothing named \(label) to open")
            return false
        }
        app.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: target.frame.midX, dy: target.frame.midY)).tap()
        sleep(3)
        return true
    }

    /** Leaves a page. An iPad's bar has the sidebar's button before the one that goes back. */
    private func back() {
        let back = app.navigationBars.buttons["BackButton"].firstMatch
        (back.exists ? back : app.navigationBars.buttons.firstMatch).tap()
        sleep(2)
    }

    /**
     * Everything of one kind on screen, from one reading of it. A query for each part fails the test
     * when a page changes between two of them, and can time out on an iPad's longer lists.
     */
    private func all(_ type: XCUIElement.ElementType) -> [XCUIElementSnapshot] {
        guard let tree = try? app.snapshot() else { return [] }
        var found: [XCUIElementSnapshot] = []
        func walk(_ node: XCUIElementSnapshot) {
            if node.elementType == type { found.append(node) }
            node.children.forEach(walk)
        }
        walk(tree)
        return found
    }

    /** The titles in the navigation bars showing, which change with every page that opens or closes. */
    private var bars: String {
        all(.navigationBar).map { $0.identifier }.joined(separator: " | ")
    }

    /**
     * ⌘ and a number goes to a tab. A key pressed just after the start can be lost, so it is pressed until
     * the page changes, and an iPhone's tab is tapped if it never does. A run that hears none of three
     * presses can stay like that for minutes, so the next key is then tried once. The tab bar has Browse (3)
     * last.
     */
    private func press(_ key: String) {
        let before = bars
        var arrived = false
        for attempt in 1...(deaf ? 1 : 3) where !arrived {
            app.typeKey(key, modifierFlags: .command)
            arrived = changed(from: before)
            if !arrived { print("LAYOUTNOTE ⌘\(key) changed nothing, attempt \(attempt)") }
        }
        deaf = !arrived
        if !arrived, let place = ["1": 0, "2": 1, "3": 4, "4": 2, "5": 3][key] {
            let tab = app.tabBars.buttons.element(boundBy: place)
            if tab.exists { tab.tap() }
        }
        sleep(2)
    }

    /** Opens a link in the running app, as a widget or a shortcut does, or by starting the app with it if that fails. */
    private func follow(_ link: String) {
        let url = URL(string: link)!
        let before = bars
        if !opened(from: before, { XCUIDevice.shared.system.open(url) }) {
            print("LAYOUTNOTE \(link) didn't open in the running app; starting the app with it")
            _ = opened(from: before, { app.open(url) })
        }
        sleep(3)
    }

    /**
     * Runs [open] and says whether the page changed. A busy simulator can time out while it hands a
     * link to the app, which XCTest records as a failure of the test although the app never saw the
     * link. That one failure is expected here, so the link is tried the other way instead; a link
     * that opens nothing still shows in the pictures and the notes.
     */
    private func opened(from before: String, _ open: () -> Void) -> Bool {
        let options = XCTExpectedFailure.Options()
        options.isStrict = false
        options.issueMatcher = { $0.compactDescription.contains("default app for a URL") }
        XCTExpectFailure("The simulator can time out handing a link to the app", options: options, failingBlock: open)
        return changed(from: before)
    }

    private func changed(from titles: String) -> Bool {
        let end = Date().addingTimeInterval(8)
        while Date() < end {
            let now = bars
            // No bar at all is a reading that failed, not a page.
            if !now.isEmpty && now != titles { return true }
            usleep(300_000)
        }
        return false
    }

    /** The word list counts its results once they are found: "9 results", « 9 résultats ». */
    private func waitForResults() {
        let space = "[ \u{00A0}\u{202F}]"
        let count = "^[0-9]([0-9,.]|\(space))*\(space)(results?|résultats?)$"
        let end = Date().addingTimeInterval(45)
        while Date() < end {
            if all(.staticText).contains(where: { $0.label.range(of: count, options: .regularExpression) != nil }) { return }
            sleep(1)
        }
        print("LAYOUTNOTE the list of results didn't load in time")
    }

    private func page(_ name: String, audit: Bool) {
        printShot(of: app, name)
        guard audit else { return }
        do {
            try app.performAccessibilityAudit { issue in
                var element = "no element"
                if let found = issue.element {
                    element = "type \(found.elementType.rawValue) “\(found.label)” id “\(found.identifier)” at \(found.frame)"
                }
                print("LAYOUTAUDIT \(name) | \(self.kind(issue.auditType)) | \(issue.compactDescription) | \(issue.detailedDescription) | \(element)")
                // Listed for reading, not failed on: the audit also reports what iOS draws itself.
                return true
            }
        } catch {
            print("LAYOUTAUDIT \(name) | the audit didn't run: \(error)")
        }
    }

    private func kind(_ type: XCUIAccessibilityAuditType) -> String {
        switch type {
        case .contrast: return "contrast"
        case .elementDetection: return "element detection"
        case .hitRegion: return "hit region"
        case .sufficientElementDescription: return "description"
        case .dynamicType: return "text size"
        case .textClipped: return "text cut off"
        case .trait: return "trait"
        default: return "other \(type.rawValue)"
        }
    }
}
