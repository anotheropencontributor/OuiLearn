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
 * Photographs setup, the tour and each tab, printing the images into the test log as
 * `LAYOUTIMG name part total base64` lines (the CI log is where they can be read), with the
 * accessibility tree of each screen so the native bars can be checked too.
 */
final class ScreensTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() {
        continueAfterFailure = true
    }

    /** Setup from a fresh install, page by page, to Today. */
    func testSetup() {
        app.launchArguments = ["-freshStart"]
        app.launch()
        XCTAssertTrue(appears(button("Continue"), within: 180), "setup shows")
        sleep(2)
        shoot("setup-welcome")
        // Choosing a language redraws setup in place, and choosing the first one brings it back.
        // On a busy simulator the first tap can land before setup takes touches, so it is tried twice.
        press("Français (France)")
        if !button("Continuer").waitForExistence(timeout: 15) {
            print("LAYOUTNOTE setup was still English after the tap on Français (France); tapping again")
            press("Français (France)")
        }
        XCTAssertTrue(button("Continuer").waitForExistence(timeout: 15), "setup turns French in place")
        shoot("setup-welcome-fr")
        press("English")
        XCTAssertTrue(button("Continue").waitForExistence(timeout: 10), "setup turns English again")
        press("Continue")
        shoot("setup-level")
        if tap(labelStartingWith: "Not sure?") {
            shoot("setup-check")
            press("Next")
        }
        press("Try a first card")
        // The cards are put in place while setup is open, which can take a while on a first start.
        XCTAssertTrue(appears(button("Show answer"), within: 120), "the first card shows")
        shoot("setup-word")
        press("Show answer")
        shoot("setup-word-answer")
        XCTAssertTrue(tap(labelStartingWith: "Good"), "the answer can be given")
        // A stalled simulator can lose the tap. The answer then stays, and is given again.
        if !button("Go to Today").waitForExistence(timeout: 20) {
            print("LAYOUTNOTE setup was still on the word after the tap on Good; tapping again")
            _ = tap(labelStartingWith: "Good")
        }
        guard button("Go to Today").waitForExistence(timeout: 20) else {
            XCTFail("no pace after the word")
            return
        }
        shoot("setup-pace")
        press("Go to Today")

        for page in 1...8 {
            let done = button("Get started")
            // Each page after a missing one would only be waited for in vain.
            guard done.exists || button("Next").waitForExistence(timeout: 20) else {
                XCTFail("the tour stopped before page \(page)")
                return
            }
            shoot("tour\(page)")
            if done.exists {
                done.tap()
                break
            }
            press("Next")
        }
        sleep(2)
        shoot("after-setup")
    }

    /**
     * Starts the app past setup, on Today with cards to study. Any of these tests can be the first on a new
     * simulator, where the app installs the deck at its first start.
     */
    private func startPastSetup() {
        app.launchArguments = ["-screenshots"]
        app.launch()
        XCTAssertTrue(appears(app.tabBars.buttons.firstMatch, within: 180), "the tab bar shows")
        let study = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", "Study")).firstMatch
        XCTAssertTrue(appears(study, within: 180), "Today has cards to study")
        sleep(3)
    }

    /** Each tab, and the pages a learner opens from them. */
    func testTabs() {
        startPastSetup()
        let tabs = app.tabBars.buttons
        // At the app's first start the tiles come after the cards, once the texts are read.
        let text = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", "Short text")).firstMatch
        XCTAssertTrue(appears(text, within: 180), "Today has its tiles")
        shoot("today")

        // A page pushed on Today's stack, then back with the bar's back button.
        if tap(labelStartingWith: "Short text") {
            shoot("pushed")
            app.navigationBars.buttons.firstMatch.tap()
            sleep(2)
        } else {
            XCTFail("Today has no short text to open")
        }
        // A study session over the tabs, then closed with its close button.
        if tap(labelStartingWith: "Study") {
            shoot("task")
            // The ⋯ menu as a system menu, closed again by a tap beside it.
            let more = app.navigationBars.buttons["More options"]
            if more.waitForExistence(timeout: 5) {
                // The count of cards left is the bar's title, and has to be on it as words too.
                let titled = app.navigationBars.allElementsBoundByIndex.contains { bar in
                    !bar.identifier.isEmpty && bar.buttons["More options"].exists && bar.staticTexts[bar.identifier].exists
                }
                XCTAssertTrue(titled, "a session's bar shows the count of cards left")
                more.tap()
                sleep(2)
                shoot("task-menu")
                app.coordinate(withNormalizedOffset: CGVector(dx: 0.2, dy: 0.5)).tap()
                sleep(2)
                shoot("task-after-menu")
            }
            app.navigationBars.buttons.firstMatch.tap()
            sleep(2)
        }
        // A trainer, which also opens over the tabs.
        if tap(labelStartingWith: "Le or la?") {
            shoot("trainer")
            app.navigationBars.buttons.firstMatch.tap()
            sleep(2)
        } else {
            XCTFail("Today has no trainer to open")
        }

        for i in 1..<tabs.count {
            tabs.element(boundBy: i).tap()
            sleep(3)
            waitWhileLoading()
            shoot("tab\(i)")
            // Learn's (i): a system sheet, closed with its close button.
            let info = app.navigationBars.buttons["info.circle"]
            if i == 1 && info.exists {
                info.tap()
                sleep(2)
                shoot("sheet")
                let close = app.buttons.matching(NSPredicate(format: "label ==[c] %@", "close")).firstMatch
                if close.exists {
                    close.tap()
                } else {
                    // Without the button, dragged down from above its grabber.
                    print("LAYOUTNOTE the sheet has no close button")
                    app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.068))
                        .press(forDuration: 0.1, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.98)))
                }
                sleep(2)
                shoot("after-sheet")
            }
            // A long text from Reading's library in the reader, and its second page.
            if i == 1 {
                if tap(labelStartingWith: "Reading") {
                    openReading("Parure", title: "La Parure")
                } else {
                    XCTFail("Learn has no Reading to open")
                }
                openNextLesson()
            }
        }

        // The learner's notes, which Browse lists above the word lists.
        if tap(labelStartingWith: "My notes") {
            shoot("notes")
            XCTAssertEqual(app.searchFields.firstMatch.placeholderValue, "Search my notes", "the search over the notes says what it searches")
            app.navigationBars.buttons.firstMatch.tap()
            sleep(2)
        } else {
            XCTFail("Browse doesn't list My notes")
        }

        // Browse is the last tab, and its word list a page of its own. A scroll that starts on a word
        // moves the list and leaves the word's menu shut.
        _ = tap(labelStartingWith: "Words and expressions")
        waitWhileLoading()
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.7))
            .press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.3)))
        sleep(2)
        shoot("browse-scrolled")
        let menuItem = app.buttons["Copy the French"]
        XCTAssertFalse(menuItem.exists, "a scroll opened a word's menu")
        if menuItem.exists {
            app.coordinate(withNormalizedOffset: CGVector(dx: 0.08, dy: 0.06)).tap()
            sleep(2)
        }

        // A word found by searching the list, and its page.
        let search = app.searchFields.firstMatch
        if search.waitForExistence(timeout: 10) {
            search.tap()
            search.typeText("maison")
            sleep(2)
            skipKeyboardTips()
            waitWhileLoading()
            shoot("search")
            let row = app.descendants(matching: .any)
                .matching(NSPredicate(format: "label BEGINSWITH %@ AND elementType != %d", "maison", XCUIElement.ElementType.searchField.rawValue))
                .firstMatch
            if row.waitForExistence(timeout: 20) {
                // A long press gives the word's actions in a menu, and its first action opens the word's page.
                row.press(forDuration: 1.2)
                sleep(2)
                shoot("word-menu")
                press("Open full entry")
                sleep(1)
                shoot("word")
            } else {
                print("LAYOUTNOTE no row for maison")
            }
        } else {
            print("LAYOUTNOTE no search field")
        }
    }

    /** The keys of a keyboard, the links into the app, and its own look against the device's. */
    func testKeysAndLinks() {
        startPastSetup()
        let tabs = app.tabBars.buttons
        // From a page that Browse, the last tab, has opened.
        tabs.element(boundBy: tabs.count - 1).tap()
        sleep(2)
        XCTAssertTrue(tap(labelStartingWith: "Words and expressions"), "Browse opens its word list")
        waitWhileLoading()

        // With a keyboard: ⌘4 goes to Progress from wherever the app is, and ⌘/ lists the shortcuts.
        app.typeKey("4", modifierFlags: .command)
        sleep(2)
        shoot("keys-progress")
        app.typeKey("/", modifierFlags: .command)
        sleep(2)
        shoot("keys-list")
        let close = app.buttons["Close"]
        if close.waitForExistence(timeout: 5) { close.tap() } else { print("LAYOUTNOTE no shortcut list") }
        sleep(1)
        shoot("keys-after")

        // Links into the app, as its Shortcuts actions and the actions under its icon follow them:
        // a search for a word, then a study session over whatever shows.
        app.open(URL(string: "ouilearn://lookup?q=bonjour")!)
        sleep(3)
        waitWhileLoading()
        shoot("link-lookup")
        // Without a word, as under the app's icon: the search over that page, and back to it in one tap.
        // [app.open] would start the app anew, with Today under the search, so the running app gets this one.
        XCUIDevice.shared.system.open(URL(string: "ouilearn://lookup")!)
        XCTAssertTrue(app.navigationBars["Search"].waitForExistence(timeout: 10), "the search link opens the search")
        sleep(2)
        XCTAssertTrue(hasCursor(app.searchFields.firstMatch), "the search from a link has the cursor in its field")
        shoot("link-search")
        app.navigationBars.buttons.firstMatch.tap()
        XCTAssertTrue(app.navigationBars["Look up"].waitForExistence(timeout: 5), "back from the search shows the page it opened over")
        app.open(URL(string: "ouilearn://study")!)
        sleep(3)
        shoot("link-study")
        XCTAssertTrue(app.navigationBars.buttons["More options"].waitForExistence(timeout: 5), "the study link opens a session")
        app.navigationBars.buttons.firstMatch.tap()
        sleep(2)
        shoot("link-after")

        // The app's theme against the device's: set to the look the simulator doesn't have, the
        // bars iOS draws change with the page, at once and after the app starts anew, and the
        // first choice still names the device's own look.
        let deviceDark = UIScreen.main.traitCollection.userInterfaceStyle == .dark
        openSettings()
        if tap(labelStartingWith: "Appearance"), tap(labelStartingWith: "Theme"), tap(labelStartingWith: deviceDark ? "Light" : "Dark") {
            shoot("theme-other")
            app.terminate()
            app.launch()
            XCTAssertTrue(appears(tabs.firstMatch, within: 60), "the tab bar shows after a new start")
            sleep(3)
            shoot("theme-other-start")
            openSettings()
            // The theme is put back whatever the checks say: the tests after this one share its data.
            if tap(labelStartingWith: "Appearance"), tap(labelStartingWith: "Theme") {
                shoot("theme-choices")
                let device = deviceDark ? "Follow system (dark)" : "Follow system (light)"
                let named = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", device)).firstMatch
                XCTAssertTrue(named.exists, "the theme choice names the device's look, not the app's")
                XCTAssertTrue(tap(labelStartingWith: "Follow system"), "the theme is put back")
                shoot("theme-device")
            } else {
                XCTFail("the theme could not be put back")
            }
        } else {
            XCTFail("the theme choices could not be reached")
        }
    }

    /** Opens Settings from its tab. A stalled simulator can lose the tap, which is then given again. */
    private func openSettings() {
        let tab = app.tabBars.buttons.element(boundBy: 3)
        tab.tap()
        let row = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", "Appearance")).firstMatch
        if !row.waitForExistence(timeout: 10) {
            print("LAYOUTNOTE Settings didn't open after the tap on its tab; tapping again")
            tab.tap()
        }
        sleep(2)
    }

    /**
     * A card of the learner's own, started from the sheet of a tapped word: the sheet has to be gone
     * before the card's page can come up, and nothing else can open while one of them is stuck. The text
     * is all one made-up word, so a tap anywhere in it finds one that has no card yet.
     */
    func testCardFromWordSheet() {
        startPastSetup()
        app.tabBars.buttons.element(boundBy: 1).tap()
        sleep(2)
        guard tap(labelStartingWith: "Reading"), tap(labelStartingWith: "Add a text"), tap(labelStartingWith: "The text") else {
            XCTFail("no page to add a text")
            return
        }
        app.typeText(Array(repeating: "blorptique", count: 40).joined(separator: " ") + ".")
        sleep(1)
        shoot("own-text")
        press("Add to Reading")
        let words = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label CONTAINS[c] %@", "blorptique blorptique blorptique blorptique blorptique blorptique blorptique blorptique blorptique"))
        guard words.firstMatch.waitForExistence(timeout: 20),
              let text = words.allElementsBoundByIndex.max(by: { $0.frame.height < $1.frame.height }) else {
            XCTFail("the text of the learner's own doesn't show")
            return
        }
        text.coordinate(withNormalizedOffset: CGVector(dx: 0.3, dy: 0.5)).tap()
        sleep(2)
        shoot("word-sheet")
        press("Make it my own card")
        XCTAssertTrue(app.navigationBars["New card"].waitForExistence(timeout: 10), "the card's page takes the place of the word's sheet")
        shoot("card-from-sheet")
        app.navigationBars.buttons.firstMatch.tap()
        sleep(2)
        app.tabBars.buttons.element(boundBy: 0).tap()
        sleep(2)
        XCTAssertTrue(tap(labelStartingWith: "Study"), "Today still leads to a session")
        shoot("study-after-card")
        XCTAssertTrue(app.navigationBars.buttons["More options"].waitForExistence(timeout: 10), "a session opens after the card")
    }

    /** The Today widget in each of its shapes, light and dark, on the page the app has for this test. */
    func testWidget() {
        app.launchArguments = ["-widgetPreview"]
        app.launch()
        XCTAssertTrue(appears(app.staticTexts["widget-preview"], within: 240), "the widget page shows")
        sleep(1)
        shoot("widget")
        app.swipeUp()
        sleep(1)
        shoot("widget-large")
        app.swipeUp()
        sleep(1)
        shoot("widget-setup")
    }

    private func openReading(_ words: String, title: String) {
        // The list's search opens the one search, whose field is in the bar.
        for _ in 0..<10 where listSearch == nil { sleep(1) }
        guard let search = listSearch else {
            XCTFail("no search on the list of texts")
            return
        }
        search.tap()
        sleep(3)
        defer { leaveSearch() }
        let field = app.searchFields.firstMatch
        guard field.waitForExistence(timeout: 5) else {
            XCTFail("no search field for the texts")
            return
        }
        // The search opens with the cursor in its field, so typing takes no second tap.
        let ready = hasCursor(field)
        XCTAssertTrue(ready, "the search opens with the cursor in its field")
        if !ready {
            field.tap()
            sleep(1)
        }
        app.typeText(words)
        sleep(2)
        skipKeyboardTips()
        shoot("reading-search")
        // Return puts the keyboard away, so the texts found show.
        app.typeText("\n")
        sleep(2)
        // The first search reads every text and lesson, which takes a while on a busy simulator.
        waitWhileLoading()
        let card = app.descendants(matching: .any)
            .matching(NSPredicate(format: "label CONTAINS %@ AND elementType != %d", title, XCUIElement.ElementType.searchField.rawValue))
            .firstMatch
        guard card.waitForExistence(timeout: 10) else {
            print("LAYOUTNOTE no reading titled \(title)")
            shoot("reading-found")
            return
        }
        card.tap()
        sleep(3)
        shoot("reader")
        app.swipeLeft()
        sleep(2)
        shoot("reader-page2")
        // The translation switch in the bar shows that it is on.
        let english = app.navigationBars.buttons["translate"]
        if english.exists {
            english.tap()
            sleep(2)
            shoot("reader-english")
            english.tap()
            sleep(1)
        } else {
            print("LAYOUTNOTE no translation button")
        }
    }

    /** Whether typing goes to [field]. */
    private func hasCursor(_ field: XCUIElement) -> Bool {
        field.exists && (field.value(forKey: "hasKeyboardFocus") as? Bool ?? false)
    }

    /**
     * The search over the list of texts. The tab bar's last button and the back button of a page
     * opened from the search have the same name, so only a button under the bar and in the upper half counts.
     */
    private var listSearch: XCUIElement? {
        let bar = app.navigationBars.firstMatch
        let top = bar.exists ? bar.frame.maxY : 0
        return app.buttons.matching(NSPredicate(format: "label == %@", "Search")).allElementsBoundByIndex
            .first { $0.frame.minY >= top && $0.frame.midY < app.frame.midY }
    }

    /**
     * Goes back to the list of texts, from the search or from a text opened there: with the tab, or page
     * by page if that fails. While a search has words in it, its close button can stand in for the bar's
     * back button.
     */
    private func leaveSearch() {
        // The tab already shown takes away every page opened from it, the search and its words included.
        app.tabBars.buttons.element(boundBy: 1).tap()
        sleep(2)
        XCTAssertNotNil(listSearch, "a tap on the tab goes back to its first page from a text the search found")
        let close = app.buttons.matching(NSPredicate(format: "label ==[c] %@ OR label ==[c] %@", "close", "cancel")).firstMatch
        for _ in 0..<4 where listSearch == nil {
            let back = app.navigationBars.buttons.firstMatch
            if close.exists {
                close.tap()
            } else if back.exists {
                back.tap()
            }
            sleep(2)
        }
    }

    /** A new simulator's keyboard opens with a page of tips over it; its Continue button puts it away. */
    private func skipKeyboardTips() {
        let go = app.buttons["Continue"]
        if go.exists {
            go.tap()
            sleep(1)
        }
    }

    /**
     * Opens the lesson Learn suggests and starts its practice, where the bar's back button goes back
     * to the lesson's text first and leaves the lesson only from there.
     */
    private func openNextLesson() {
        guard tap(labelStartingWith: "Lessons") else { return }
        shoot("lessons")
        guard tap(labelStartingWith: "Start the lesson") else { return }
        shoot("lesson")
        scrollToPractice()
        if tap(labelStartingWith: "Practice (") {
            shoot("lesson-practice")
            app.navigationBars.buttons.firstMatch.tap()
            sleep(2)
            shoot("lesson-after-back")
            XCTAssertTrue(scrollToPractice(), "back from a lesson's practice returns to its text")
        }
        app.navigationBars.buttons.firstMatch.tap()
        sleep(2)
    }

    /**
     * Scrolls a lesson down to the button that starts its practice, and says whether it is there. A
     * lesson not practised yet has the button after its text only, and the page lays out what is on screen.
     */
    @discardableResult
    private func scrollToPractice() -> Bool {
        let practice = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", "Practice (")).firstMatch
        for _ in 0..<20 {
            if practice.exists && practice.isHittable { return true }
            app.swipeUp()
        }
        return practice.exists
    }

    /** The button labelled [label], or [label] and its key: the simulator can count a keyboard as attached. */
    private func button(_ label: String) -> XCUIElement {
        app.buttons.matching(NSPredicate(format: "label == %@ OR label BEGINSWITH %@", label, label + ", ")).firstMatch
    }

    /** Taps the button labelled [label] and waits for the screen to settle. */
    private func press(_ label: String) {
        let element = button(label)
        guard element.waitForExistence(timeout: 10) else {
            XCTFail("no button labelled \(label)")
            return
        }
        element.tap()
        sleep(2)
    }

    /** Waits up to half a minute for Browse's list to finish loading. */
    private func waitWhileLoading() {
        let loading = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", "Looking through")).firstMatch
        let gone = expectation(for: NSPredicate(format: "exists == false"), evaluatedWith: loading)
        _ = XCTWaiter.wait(for: [gone], timeout: 30)
    }

    /** Taps the first element whose label starts with [prefix]; false, noted in the log, if there is none. */
    private func tap(labelStartingWith prefix: String) -> Bool {
        let element = app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", prefix)).firstMatch
        guard element.waitForExistence(timeout: 10) else {
            print("LAYOUTNOTE nothing labelled \(prefix)")
            return false
        }
        element.tap()
        sleep(3)
        return true
    }

    private func shoot(_ name: String) {
        printShot(of: app, name)
    }
}
