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

import Foundation

/**
 * What the Today widget shows, as the app last wrote it: a line for each study day from today on,
 * with its numbers and its words in the app's language. The widget can't open the learner's data,
 * so this file, in the folder the app and the widget share, is all it knows.
 */
struct TodaySnapshot: Codable {
    struct Day: Codable {
        /** When this study day starts, in seconds since 1970. */
        let from: Double
        let left: Int
        let label: String
        let shortLabel: String
        let goal: String
        let fraction: Double
        let streak: String
        let parts: String
        let spoken: String
    }

    /** The line that asks to open the app, while it isn't set up yet. There are no days then. */
    let setup: String?
    let study: String
    let days: [Day]

    // The same two names are in the app's Kotlin (IosWidget.kt) and the two .entitlements files.
    static let group = "group.app.ouilearn"
    static let file = "widget.json"

    static func read(_ data: Data) -> TodaySnapshot? {
        try? JSONDecoder().decode(TodaySnapshot.self, from: data)
    }

    static func saved() -> TodaySnapshot? {
        guard let folder = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: group),
              let data = try? Data(contentsOf: folder.appendingPathComponent(file)) else { return nil }
        return read(data)
    }

    /** The study day going on at `date`: the last one that has started. */
    func day(at date: Date) -> Day? {
        days.last { $0.from <= date.timeIntervalSince1970 } ?? days.first
    }
}
