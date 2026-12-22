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
import UserNotifications

/** Ways into the app from outside it: links, the actions under its icon, and backup files opened with it. */
enum Links {
    /** Follows `ouilearn://today`, `ouilearn://study`, `ouilearn://gender` or `ouilearn://lookup?q=chat`, or takes in a backup file. */
    static func open(_ url: URL) {
        if url.isFileURL {
            OuiLearnApp.shared.whenOpen { OuiLearnApp.shared.pages.openBackup(path: url.path) }
        } else if url.scheme == "ouilearn", let place = url.host {
            let text = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems?.first { $0.name == "q" }?.value
            OuiLearnApp.shared.whenOpen { OuiLearnApp.shared.pages.follow(place: place, text: text) }
        }
    }

    /** Does an action from under the app's icon, whose type is the place it opens. */
    @discardableResult
    static func run(_ action: UIApplicationShortcutItem) -> Bool {
        let place = action.type
        OuiLearnApp.shared.whenOpen { OuiLearnApp.shared.pages.follow(place: place, text: nil) }
        return true
    }
}

/**
 * Gives the app's window a delegate of its own, the only place iOS reports an action chosen under the
 * app's icon: SwiftUI has nothing for it.
 */
final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(
        _ application: UIApplication,
        willFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    /** A reminder was tapped: Today is what it opens, and nothing else may come up over it. */
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler done: @escaping () -> Void
    ) {
        OuiLearnApp.shared.whenOpen { OuiLearnApp.shared.pages.follow(place: "today", text: nil) }
        done()
    }

    func application(
        _ application: UIApplication,
        configurationForConnecting session: UISceneSession,
        options: UIScene.ConnectionOptions
    ) -> UISceneConfiguration {
        // An action that starts the app comes here; one chosen while the app runs comes to the delegate below.
        if let action = options.shortcutItem { Links.run(action) }
        let configuration = UISceneConfiguration(name: nil, sessionRole: session.role)
        configuration.delegateClass = SceneDelegate.self
        return configuration
    }
}

final class SceneDelegate: NSObject, UIWindowSceneDelegate {
    func windowScene(
        _ scene: UIWindowScene,
        performActionFor action: UIApplicationShortcutItem,
        completionHandler: @escaping (Bool) -> Void
    ) {
        completionHandler(Links.run(action))
    }
}
