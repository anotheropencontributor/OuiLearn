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
import UserNotifications
import XCTest

/**
 * The reminders the app hands iOS ahead of time, read from the app the tests run in without setting
 * any: one a day for the coming two weeks, each with its words and its time on the clock.
 */
final class ReminderTests: XCTestCase {
    func testRemindersAreMadeForTheComingDaysAtTheChosenTime() {
        let planned = expectation(description: "the reminders are made")
        var requests: [UNNotificationRequest] = []
        ReminderCheck.shared.planned(minutes: 19 * 60 + 5) { list in
            requests = list
            planned.fulfill()
        }
        // The first start installs the deck before anything is known of the cards.
        wait(for: [planned], timeout: 240)

        // Today's is left out once its time has passed, or while the day's routine isn't known yet.
        XCTAssertTrue((13...14).contains(requests.count), "\(requests.count) reminders")
        var last = Date()
        for request in requests {
            XCTAssertFalse(request.content.title.isEmpty)
            XCTAssertFalse(request.content.body.isEmpty)
            guard let trigger = request.trigger as? UNCalendarNotificationTrigger, let next = trigger.nextTriggerDate() else {
                XCTFail("a reminder with no time to come at")
                continue
            }
            XCTAssertFalse(trigger.repeats)
            XCTAssertEqual(trigger.dateComponents.hour, 19)
            XCTAssertEqual(trigger.dateComponents.minute, 5)
            XCTAssertGreaterThan(next, last)
            last = next
        }
        XCTAssertLessThan(last.timeIntervalSinceNow, 14 * 24 * 3600)
        print("LAYOUTNOTE first reminder: \(requests.first?.content.title ?? "") / \(requests.first?.content.body ?? "")")
    }
}
