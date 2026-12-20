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

import XCTest

/**
 * Prints the screen into the test log, as `LAYOUTIMG name part total base64` lines after the
 * screen's accessibility tree: the CI log is where a run's pictures can be read.
 */
func printShot(of app: XCUIApplication, _ name: String) {
    var tree = ""
    var png = Data()
    whileBusy { tree = app.debugDescription }
    for _ in 1...2 where png.isEmpty {
        whileBusy { png = XCUIScreen.main.screenshot().pngRepresentation }
        if png.isEmpty { sleep(5) }
    }
    print("LAYOUTTREE \(name)\n\(tree)")
    guard !png.isEmpty else {
        print("LAYOUTNOTE \(name): the simulator gave no picture in time")
        return
    }
    let data = png.base64EncodedString()
    let size = 60_000
    let parts = (data.count + size - 1) / size
    var start = data.startIndex
    for part in 1...parts {
        let end = data.index(start, offsetBy: size, limitedBy: data.endIndex) ?? data.endIndex
        print("LAYOUTIMG \(name) \(part) \(parts) \(data[start..<end])")
        start = end
    }
}

/**
 * Says whether [element] shows within [timeout] seconds. While the app installs the deck at its
 * first start, a slow simulator can take longer than XCTest allows to read the screen, and XCTest
 * records that as a failure although the page is only late; here it means "not yet".
 */
func appears(_ element: XCUIElement, within timeout: TimeInterval) -> Bool {
    let end = Date().addingTimeInterval(timeout)
    var found = false
    repeat {
        whileBusy { found = element.waitForExistence(timeout: max(1, min(15, end.timeIntervalSinceNow))) }
    } while !found && Date() < end
    return found
}

/** Runs [body], expecting that XCTest may time out reading the screen of a busy simulator. */
private func whileBusy(_ body: () -> Void) {
    let options = XCTExpectedFailure.Options()
    options.isStrict = false
    options.issueMatcher = { issue in
        ["Timed out while evaluating UI query", "Timed out while requesting screenshot"].contains { issue.compactDescription.contains($0) }
    }
    XCTExpectFailure("A busy simulator can time out reading the screen", options: options, failingBlock: body)
}
