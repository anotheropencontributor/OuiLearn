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

import AppIntents
import OuiLearnKit

// Actions for the Shortcuts app, Spotlight, Siri and the Action button. Their names are keys of
// Localizable.strings, and the spoken phrases are translated in AppShortcuts.strings; both files
// are written by tools/build_ios_strings.py from the app's own strings.

/** Opens OuiLearn on a study session. */
struct StudyIntent: AppIntent {
    static let title: LocalizedStringResource = "shortcut_study_long"
    static let openAppWhenRun = true

    @MainActor
    func perform() async throws -> some IntentResult {
        OuiLearnApp.shared.whenOpen { OuiLearnApp.shared.pages.follow(place: "study", text: nil) }
        return .result()
    }
}

/** Opens OuiLearn on a search for a word. */
struct LookUpIntent: AppIntent {
    static let title: LocalizedStringResource = "shortcut_lookup_long"
    static let openAppWhenRun = true

    @Parameter(title: "type_word")
    var word: String

    @MainActor
    func perform() async throws -> some IntentResult {
        let word = self.word
        OuiLearnApp.shared.whenOpen { OuiLearnApp.shared.pages.follow(place: "lookup", text: word) }
        return .result()
    }
}

struct OuiLearnShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(
            intent: StudyIntent(),
            phrases: ["Study with \(.applicationName)"],
            shortTitle: "shortcut_study",
            systemImageName: "rectangle.on.rectangle.angled"
        )
        AppShortcut(
            intent: LookUpIntent(),
            phrases: ["Look up a word in \(.applicationName)"],
            shortTitle: "shortcut_lookup",
            systemImageName: "magnifyingglass"
        )
    }
}
