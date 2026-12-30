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

/** A page on one of the stacks, observed for its navigation bar. */
final class PageItem: ObservableObject, Hashable {
    let page: Page
    @Published private(set) var title = ""
    @Published private(set) var hasBack = false
    @Published private(set) var holdsBack = false
    @Published private(set) var buttons: [BarItem] = []
    @Published private(set) var searchPrompt = ""
    /** The screen's background, which also fills the space behind the bars and the home indicator. */
    @Published private(set) var background = Color("LaunchBackground")
    /** The colour of a panel at the foot of the screen, which the strip under the screen takes; nil without one. */
    @Published private(set) var foot: Color?
    /** Goes up each time the search field is to take the cursor. */
    @Published private(set) var searchAsks = 0
    private var onScreen = false
    @Published var searchText = "" { didSet { if searchText != page.searchQuery { page.typeInSearch(text: searchText) } } }

    init(_ page: Page) {
        self.page = page
        refresh()
        // The screen publishes its bar while Compose draws a frame; SwiftUI takes it on the next turn.
        page.onChange = { [weak self] in DispatchQueue.main.async { self?.refresh() } }
    }

    private func refresh() {
        title = page.title
        hasBack = page.hasBack
        holdsBack = page.holdsBack
        buttons = page.buttons
        searchPrompt = page.searchPrompt
        if page.backgroundColor != 0 { background = Self.color(page.backgroundColor) }
        foot = page.footColor != 0 ? Self.color(page.footColor) : nil
        if searchText != page.searchQuery { searchText = page.searchQuery }
        passSearchAsk()
    }

    /** The page has come on screen. A field takes the cursor only from then on. */
    func appeared() {
        onScreen = true
        // On the next turn, as in [init]: UIKit can say so while SwiftUI is still updating the page.
        DispatchQueue.main.async { [weak self] in self?.passSearchAsk() }
    }

    private func passSearchAsk() {
        if onScreen && page.takeSearchAsk() { searchAsks += 1 }
    }

    private static func color(_ value: Int32) -> Color {
        let argb = UInt32(truncatingIfNeeded: value)
        return Color(
            red: Double((argb >> 16) & 0xFF) / 255,
            green: Double((argb >> 8) & 0xFF) / 255,
            blue: Double(argb & 0xFF) / 255
        )
    }

    static func == (a: PageItem, b: PageItem) -> Bool { a === b }

    func hash(into hasher: inout Hasher) { hasher.combine(ObjectIdentifier(self)) }
}

/**
 * The app's navigation: a stack for each tab, setup before the tabs, and a task (a study session, a
 * drill, a card being written) shown over the tabs with its own stack. The shared screens ask for
 * pages through [PageHost]; SwiftUI's stacks change these lists when the learner goes back.
 */
final class Shell: NSObject, ObservableObject, PageHost {
    /** There once [opened] is true. */
    private(set) lazy var pages = OuiLearnApp.shared.pages

    /** Whether the learner's data is open. It isn't while the device is too full for that. */
    @Published private(set) var opened = false
    @Published private(set) var ready = false
    @Published private(set) var onboarded = false
    @Published var tab = 0 { didSet { if tab != oldValue { pages.stopMovingTiles() } } }
    /** The tab names, then the words for Close and Back. */
    @Published private(set) var labels: [String] = []
    /** The iPad menu bar's own menu: its name and its lines. */
    @Published private(set) var menuTitle = ""
    @Published private(set) var commands: [MenuCommand] = []
    @Published private(set) var roots: [PageItem] = []
    @Published var paths: [[PageItem]] = [] { didSet { release(oldValue.flatMap { $0 }, keeping: paths.flatMap { $0 }) } }
    @Published private(set) var setup: PageItem? { didSet { release([oldValue].compactMap { $0 }, keeping: [setup].compactMap { $0 }) } }
    @Published var setupPath: [PageItem] = [] { didSet { release(oldValue, keeping: setupPath) } }
    @Published private(set) var task: PageItem? { didSet { release([oldValue].compactMap { $0 }, keeping: [task].compactMap { $0 }) } }
    @Published var taskPath: [PageItem] = [] { didSet { release(oldValue, keeping: taskPath) } }
    /** The tab a task was opened from, where a page that replaces it goes. */
    private var taskTab = 0

    override init() {
        super.init()
        OuiLearnApp.shared.whenOpen { [weak self] in self?.attach() }
    }

    private func attach() {
        opened = true
        pages.attach(host: self)
        pages.whenThemeChanges { Look.show($0.int32Value) }
        loadLabels()
        pages.whenReady { [weak self] done in self?.start(onboarded: done.boolValue) }
    }

    private func start(onboarded: Bool) {
        roots = (0..<Int(pages.tabCount)).map { PageItem(pages.tab(index: Int32($0))) }
        paths = roots.map { _ in [] }
        if !onboarded { setup = PageItem(pages.setup()) }
        self.onboarded = onboarded
        ready = true
    }

    private func loadLabels() {
        pages.loadLabels { [weak self] words in self?.labels = words }
        pages.loadCommands { [weak self] title, lines in
            self?.menuTitle = title
            self?.commands = lines
        }
        // The actions under the app's icon, set again with each language as Android sets its own.
        pages.loadQuickActions { actions in
            UIApplication.shared.shortcutItems = actions.map {
                UIApplicationShortcutItem(
                    type: $0.place,
                    localizedTitle: $0.title,
                    localizedSubtitle: nil,
                    icon: UIApplicationShortcutIcon(systemImageName: $0.symbol),
                    userInfo: nil
                )
            }
        }
    }

    func label(_ index: Int) -> String { index < labels.count ? labels[index] : "" }

    var closeLabel: String { label(Int(pages.tabCount)) }
    var backLabel: String { label(Int(pages.tabCount) + 1) }

    /** Lets go of pages taken off a stack, once SwiftUI has finished taking them away. */
    private func release(_ old: [PageItem], keeping now: [PageItem]) {
        let kept = Set(now)
        let gone = old.filter { !kept.contains($0) }
        if gone.isEmpty { return }
        DispatchQueue.main.asyncAfter(deadline: .now() + 1) { gone.forEach { $0.page.dispose() } }
    }

    // MARK: Where a page is

    private enum Stack: Equatable {
        case tab(Int)
        case setup
        case task
    }

    /** The stack [page] is the front page of, or nil when it isn't in front of any. */
    private func front(_ page: Page) -> Stack? {
        if let task, (taskPath.last ?? task).page === page { return .task }
        if let setup, (setupPath.last ?? setup).page === page { return .setup }
        for i in roots.indices where (paths[i].last ?? roots[i]).page === page { return .tab(i) }
        return nil
    }

    // MARK: PageHost

    func open(from: Page, page: Page) {
        guard let stack = front(from) else {
            page.dispose()
            return
        }
        let item = PageItem(page)
        switch stack {
        case .task: taskPath.append(item)
        case .setup: setupPath.append(item)
        case .tab(let i):
            if page.isTask {
                taskTab = i
                taskPath = []
                task = item
            } else {
                paths[i].append(item)
            }
        }
    }

    func close(page: Page) -> Bool {
        switch front(page) {
        case .task:
            if taskPath.isEmpty { task = nil } else { taskPath.removeLast() }
            return true
        case .setup:
            if setupPath.isEmpty { return false }
            setupPath.removeLast()
            return true
        case .tab(let i):
            if paths[i].isEmpty { return false }
            paths[i].removeLast()
            return true
        case nil:
            return false
        }
    }

    func replace(page: Page, with: Page) {
        guard let stack = front(page) else {
            with.dispose()
            return
        }
        let item = PageItem(with)
        switch stack {
        case .task:
            if !taskPath.isEmpty {
                taskPath[taskPath.count - 1] = item
            } else if with.isTask {
                task = item
            } else {
                // A card just written opens on its page, on the tab it was written from.
                task = nil
                paths[taskTab].append(item)
            }
        case .setup:
            if setupPath.isEmpty { setup = item } else { setupPath[setupPath.count - 1] = item }
        case .tab(let i):
            if paths[i].isEmpty { with.dispose() } else { paths[i][paths[i].count - 1] = item }
        }
    }

    func showTab(index: Int32) {
        closeTask()
        tab = Int(index)
    }

    func showTabStart(index: Int32) {
        closeTask()
        paths[Int(index)] = []
        tab = Int(index)
    }

    func backTo(page: Page) -> Bool {
        guard let task else { return false }
        if task.page === page {
            taskPath = []
        } else if let i = taskPath.firstIndex(where: { $0.page === page }) {
            taskPath = Array(taskPath[...i])
        } else {
            return false
        }
        return true
    }

    func front() -> Page? {
        guard ready, onboarded else { return nil }
        if let task { return (taskPath.last ?? task).page }
        return (paths[tab].last ?? roots[tab]).page
    }

    func finishSetup() {
        setupPath = []
        setup = nil
        tab = 0
        onboarded = true
    }

    func restart() {
        task = nil
        taskPath = []
        let old = roots
        roots = (0..<Int(pages.tabCount)).map { PageItem(pages.tab(index: Int32($0))) }
        paths = roots.map { _ in [] }
        release(old, keeping: [])
        tab = 0
        setup = PageItem(pages.setup())
        onboarded = false
    }

    func languageChanged() {
        loadLabels()
    }

    /** The learner closed the task from outside the screens, such as with the system's dismiss. */
    func closeTask() {
        task = nil
        taskPath = []
    }

    /** A tap on the tab already shown: back to its first page, or to the top of that page. */
    func reselect(_ i: Int) {
        if paths[i].isEmpty {
            roots[i].page.reselect()
        } else {
            // With the cursor in a search field, a stack may not show that its pages have gone.
            UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
            paths[i] = []
        }
    }
}
