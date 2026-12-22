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
import SwiftUI
import UIKit
import WidgetKit

/** The iPhone and iPad app: the shared screens in a native frame, started once with the learner's data. */
@main
struct OuiLearnMain: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var delegate
    @StateObject private var shell: Shell

    init() {
        #if DEBUG
        if CommandLine.arguments.contains("-freshStart") { Self.forgetEverything() }
        #endif
        OuiLearnApp.shared.start(cipher: CryptoKitCipher())
        OuiLearnApp.shared.whenWidgetChanges { WidgetCenter.shared.reloadAllTimelines() }
        #if DEBUG
        if CommandLine.arguments.contains("-screenshots") {
            OuiLearnApp.shared.whenOpen { OuiLearnApp.shared.pages.skipSetupForScreenshots() }
        }
        #endif
        // Made on first use, which comes after the lines above.
        _shell = StateObject(wrappedValue: Shell())
    }

    #if DEBUG
    /** Back to a fresh install for the screenshot test: no learner data and no language choice. */
    private static func forgetEverything() {
        if let support = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first {
            try? FileManager.default.removeItem(at: support.appendingPathComponent("OuiLearn"))
        }
        if let id = Bundle.main.bundleIdentifier { UserDefaults.standard.removePersistentDomain(forName: id) }
    }
    #endif

    @ViewBuilder
    private var content: some View {
        #if DEBUG
        if CommandLine.arguments.contains("-widgetPreview") {
            WidgetPreview()
        } else {
            shellView
        }
        #else
        shellView
        #endif
    }

    private var shellView: some View {
        ShellView()
            .environmentObject(shell)
            .onOpenURL { Links.open($0) }
    }

    var body: some Scene {
        WindowGroup {
            content
        }
        // The iPad's menu bar, and the same keys with ⌘ on any keyboard: the pages, search and the list of shortcuts.
        .commands {
            CommandMenu(shell.menuTitle) {
                ForEach(shell.commands, id: \.action) { command in
                    if let key = command.key.first {
                        Button(command.label) { shell.pages.runCommand(action: command.action) }
                            .keyboardShortcut(KeyEquivalent(key), modifiers: .command)
                    }
                }
            }
        }
    }
}
