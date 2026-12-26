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

import OuiLearnKit
import XCTest

@testable import OuiLearn

/**
 * The file the app leaves the Today widget, read back the way the widget reads it: nine study
 * days with their words once the app is set up, and only the line that asks to open it before.
 */
final class WidgetTests: XCTestCase {
    private func written(setUp: Bool) -> TodaySnapshot? {
        let made = expectation(description: "the widget's file is made")
        var snapshot: TodaySnapshot?
        WidgetCheck.shared.snapshot(setUp: setUp) { data in
            snapshot = data.flatMap(TodaySnapshot.read)
            made.fulfill()
        }
        // The first start installs the deck before anything is known of the cards.
        wait(for: [made], timeout: 240)
        return snapshot
    }

    func testTheComingDaysAreWrittenOnceTheAppIsSetUp() throws {
        let snapshot = try XCTUnwrap(written(setUp: true))
        XCTAssertNil(snapshot.setup)
        XCTAssertFalse(snapshot.study.isEmpty)
        XCTAssertEqual(snapshot.days.count, 9)
        let now = Date().timeIntervalSince1970
        XCTAssertLessThanOrEqual(snapshot.days[0].from, now)
        XCTAssertGreaterThan(snapshot.days[1].from, now)
        for (day, next) in zip(snapshot.days, snapshot.days.dropFirst()) {
            // A study day is 24 hours long, or an hour off when the clocks change.
            XCTAssertTrue((23.0...25.0).contains((next.from - day.from) / 3600), "\(next.from - day.from) seconds")
        }
        for day in snapshot.days {
            XCTAssertGreaterThanOrEqual(day.left, 0)
            XCTAssertTrue((0.0...1.0).contains(day.fraction))
            XCTAssertFalse(day.label.isEmpty)
            XCTAssertFalse(day.shortLabel.isEmpty)
            XCTAssertFalse(day.goal.isEmpty)
            XCTAssertFalse(day.spoken.isEmpty)
            if day.left > 0 { XCTAssertFalse(day.parts.isEmpty) }
        }
        XCTAssertEqual(snapshot.day(at: Date())?.from, snapshot.days[0].from)
        XCTAssertEqual(snapshot.day(at: Date(timeIntervalSince1970: snapshot.days[3].from + 60))?.from, snapshot.days[3].from)
        let today = snapshot.days[0]
        print("LAYOUTNOTE widget today: \(today.spoken) / \(today.goal) / \(today.parts) / tomorrow: \(snapshot.days[1].spoken)")
    }

    func testOnlyTheLineToOpenTheAppIsWrittenBeforeSetup() throws {
        let snapshot = try XCTUnwrap(written(setUp: false))
        XCTAssertTrue(snapshot.days.isEmpty)
        XCTAssertFalse((snapshot.setup ?? "").isEmpty)
        XCTAssertNil(snapshot.day(at: Date()))
    }
}
