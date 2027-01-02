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

/** The app, or the page that says why it can't open. */
struct ShellView: View {
    @EnvironmentObject private var shell: Shell

    var body: some View {
        if shell.opened {
            FrameView()
        } else {
            NotOpenController().ignoresSafeArea()
        }
    }
}

/** The shared page for a full device or a damaged database. It goes once the learner's data is open. */
private struct NotOpenController: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController { OuiLearnApp.shared.notOpenPage() }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

/** The app's frame: setup, or the tabs, with a task shown over them. */
private struct FrameView: View {
    @EnvironmentObject private var shell: Shell

    var body: some View {
        Group {
            if !shell.ready {
                Color("LaunchBackground").ignoresSafeArea()
            } else if !shell.onboarded, let setup = shell.setup {
                NavigationStack(path: $shell.setupPath) {
                    PageScreen(item: setup, place: .root)
                        .id(setup)
                        .navigationDestination(for: PageItem.self) { PageScreen(item: $0, place: .pushed) }
                }
            } else {
                TabsView()
            }
        }
        .fullScreenCover(isPresented: Binding(get: { shell.task != nil }, set: { if !$0 { shell.closeTask() } })) {
            TaskView()
        }
        .onAppear { OverlayWindow.show(shell.pages) }
    }
}

/** The five tabs: a tab bar on iPhone, a sidebar on a wide iPad window. */
private struct TabsView: View {
    @EnvironmentObject private var shell: Shell

    var body: some View {
        let selection = Binding(
            get: { shell.tab },
            set: { tab in if tab == shell.tab { shell.reselect(tab) } else { shell.tab = tab } }
        )
        TabView(selection: selection) {
            ForEach(shell.roots.indices, id: \.self) { i in
                Tab(shell.label(i), systemImage: shell.pages.tabSymbols[i], value: i, role: i == Int(shell.pages.searchTab) ? .search : nil) {
                    NavigationStack(path: $shell.paths[i]) {
                        PageScreen(item: shell.roots[i], place: .root)
                            .id(shell.roots[i])
                            .navigationDestination(for: PageItem.self) { PageScreen(item: $0, place: .pushed) }
                    }
                }
            }
        }
        .tabViewStyle(.sidebarAdaptable)
    }
}

/** A task over the tabs, with its own stack and a close button on its first page. */
private struct TaskView: View {
    @EnvironmentObject private var shell: Shell

    var body: some View {
        if let task = shell.task {
            NavigationStack(path: $shell.taskPath) {
                PageScreen(item: task, place: .task)
                    .id(task)
                    .navigationDestination(for: PageItem.self) { PageScreen(item: $0, place: .pushed) }
            }
        }
    }
}

/** Where a page sits, which decides its bar's leading button. */
enum Place {
    /** The first page of a tab or of setup: a back button only for a step of its own, such as a Settings folder. */
    case root
    /** Pushed on a stack: the system's back button and swipe, unless the screen has a step of its own first. */
    case pushed
    /** The first page of a task: a close button, which asks the screen first. */
    case task
}

/** One page: the shared screen, with its title and buttons in the navigation bar. */
struct PageScreen: View {
    @ObservedObject var item: PageItem
    let place: Place
    @EnvironmentObject private var shell: Shell
    @FocusState private var typing: Bool

    var body: some View {
#if compiler(>=6.4)
        if #available(iOS 27.1, *) {
            // Turned or folded, the page only hears of the other edge. It keeps its view, and what is typed in it.
            BarEdge { edge in screen(barsAtSide: edge != nil) }
                // On a page opened from a tab, what the page does comes before the way to the other tabs.
                .toolbarVerticalCompressionBehavior(place == .pushed ? .prefersToolbarItems : .automatic)
        } else {
            screen(barsAtSide: false)
        }
#else
        screen(barsAtSide: false)
#endif
    }

    @ViewBuilder
    private func screen(barsAtSide: Bool) -> some View {
        let shown = page(barsAtSide: barsAtSide)
        // Decided once per page, so the page's view is never rebuilt when the screen's search shows.
        if item.page.hasSearch {
            // French words typed on an English keyboard mustn't be corrected into English ones.
            shown.searchable(text: $item.searchText, placement: .navigationBarDrawer(displayMode: .always), prompt: item.searchPrompt)
                .searchFocused($typing)
                .onChange(of: item.searchAsks) { typing = true }
                // The search opens with the cursor in its field, and iOS hides the bar while there is one:
                // without its back button, leaving would take two taps.
                .searchPresentationToolbarBehavior(item.page.isSearch ? .avoidHidingContent : .automatic)
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)
        } else {
            shown
        }
    }

    private var ownBack: Bool { place == .pushed && item.holdsBack }

    /** The app's own button to leave the page. */
    private var leaving: (name: String, symbol: String)? {
        if place == .task { return (shell.closeLabel, "xmark") }
        return ownBack || (place == .root && item.hasBack) ? (shell.backLabel, "chevron.backward") : nil
    }

    private func page(barsAtSide: Bool) -> some View {
        // Inside the safe area: the shared screens leave room for the bars only from the insets they are given.
        PageController(item: item, closes: place == .task || ownBack || (place == .root && item.hasBack))
            .background {
                // Behind the bars and under the screen: its own colour, or that of the panel at its foot.
                GeometryReader { space in
                    VStack(spacing: 0) {
                        item.background
                        (item.foot ?? item.background).frame(height: space.safeAreaInsets.bottom)
                            // The panel ends where bars at the side begin, and so does the strip under it.
                            .padding(.leading, barsAtSide ? space.safeAreaInsets.leading : 0)
                            .padding(.trailing, barsAtSide ? space.safeAreaInsets.trailing : 0)
                    }
                    .background(item.background)
                    .ignoresSafeArea()
                }
            }
            .navigationTitle(item.title)
            .navigationBarTitleDisplayMode(.inline)
            // A screen with a step of its own before leaving takes the back button and the swipe.
            .navigationBarBackButtonHidden(ownBack)
            .toolbar {
#if compiler(>=6.4)
                if #available(iOS 27.1, *), barsAtSide {
                    SideButtons(leaving: leaving, leave: { item.page.goBack() }, items: item.buttons)
                } else {
                    TopButtons(task: place == .task, leaving: leaving, leave: { item.page.goBack() }, items: item.buttons)
                }
#else
                TopButtons(task: place == .task, leaving: leaving, leave: { item.page.goBack() }, items: item.buttons)
#endif
            }
    }
}

/** A page's buttons in a bar along the top. */
private struct TopButtons: ToolbarContent {
    let task: Bool
    let leaving: (name: String, symbol: String)?
    let leave: () -> Void
    let items: [BarItem]

    var body: some ToolbarContent {
        if let leaving {
            ToolbarItem(placement: task ? .cancellationAction : .topBarLeading) {
                Button { leave() } label: { Image(systemName: leaving.symbol) }
                    .accessibilityLabel(leaving.name)
            }
        }
        ToolbarItemGroup(placement: .topBarTrailing) {
            ForEach(items.indices, id: \.self) { i in BarButtonView(item: items[i], barsAtSide: false) }
        }
    }
}

/** A bar button's symbol. In a bar at the side it goes with its [name], which iOS shows when it moves the button to its own menu. */
private struct BarIcon: View {
    let symbol: String
    let name: String?

    var body: some View {
        if let name { Label(name, systemImage: symbol) } else { Image(systemName: symbol) }
    }
}

/** The lines of a menu in a bar. */
struct MenuLines: View {
    let items: [BarItem]

    var body: some View {
        ForEach(items.indices, id: \.self) { i in
            let entry = items[i]
            Button { entry.press() } label: {
                if entry.on {
                    // From version 27, iOS leaves symbols out of some menus, and this one says that the line is on.
                    Label(entry.label, systemImage: "checkmark").labelStyle(.titleAndIcon)
                } else if entry.symbol.isEmpty {
                    Text(entry.label)
                } else {
                    Label(entry.label, systemImage: entry.symbol)
                }
            }
            .disabled(!entry.enabled)
        }
    }
}

/** A screen's button in the navigation bar: an SF Symbol or a word, or a menu of further actions. */
struct BarButtonView: View {
    let item: BarItem
    let barsAtSide: Bool

    var body: some View {
        if !item.menu.isEmpty {
            Menu {
                MenuLines(items: item.menu)
            } label: {
                Image(systemName: item.symbol)
            }
            .accessibilityLabel(item.label)
        } else if item.symbol.isEmpty && barsAtSide {
            Button(item.label, systemImage: "checkmark") { item.press() }
                .disabled(!item.enabled)
        } else if item.symbol.isEmpty {
            Button(item.label) { item.press() }
                .disabled(!item.enabled)
        } else {
            // A switch that is on is filled where its symbol has a filled form, and tinted in any case.
            Button { item.press() } label: {
                BarIcon(symbol: item.symbol, name: barsAtSide ? item.label : nil)
                    .symbolVariant(item.on ? .fill : .none)
                    .foregroundStyle(item.on ? AnyShapeStyle(.tint) : AnyShapeStyle(.primary))
            }
                .accessibilityLabel(item.label)
                .accessibilityAddTraits(item.on ? .isSelected : [])
                .disabled(!item.enabled)
        }
    }
}

/**
 * A page's Compose view controller in SwiftUI. The page keeps one controller; SwiftUI can make more
 * than one holder for a page, so the holder that comes on screen takes the controller in.
 */
private struct PageController: UIViewControllerRepresentable {
    let item: PageItem
    /** Whether the bar has the app's own button to go back or close. */
    let closes: Bool

    func makeUIViewController(context: Context) -> PageHolder { PageHolder(item) }

    func updateUIViewController(_ holder: PageHolder, context: Context) { holder.closes = closes }
}

final class PageHolder: UIViewController {
    private let item: PageItem
    var closes = false

    init(_ item: PageItem) {
        self.item = item
        super.init(nibName: nil, bundle: nil)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("not from a storyboard") }

    override func loadView() {
        super.loadView()
        // As large as the plain view it stands in for, or the page would first be laid out in no room at all.
#if compiler(>=6.4)
        if #available(iOS 27.1, *) { view = FoldingView(item.page, frame: view.frame) }
#endif
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        adopt()
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        adopt()
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        // Now it is where it stays, and the fold is read once more.
        view.setNeedsUpdateConstraints()
        Keys.shared.toFront()
        item.appeared()
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        // Left with the cursor in its search field under other pages, a page can keep a stack from showing
        // that all of them have gone, as reported for iOS 26.
        if item.page.hasSearch { view.window?.endEditing(true) }
    }

    override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        Keys.shared.toFront()
    }

    /** VoiceOver's two-finger scrub does what the app's own button in the bar does; the system's needs no help. */
    override func accessibilityPerformEscape() -> Bool {
        guard closes else { return super.accessibilityPerformEscape() }
        item.page.goBack()
        return true
    }

    private func adopt() {
        let controller = item.page.controller
        if controller.parent === self { return }
        if controller.parent != nil {
            controller.willMove(toParent: nil)
            controller.view.removeFromSuperview()
            controller.removeFromParent()
        }
        addChild(controller)
        controller.view.frame = view.bounds
        controller.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(controller.view)
        controller.didMove(toParent: self)
    }
}

/**
 * The theme chosen in Settings, given to the app's windows. The pages draw themselves in it; the
 * bars, sheets, menus and alerts are iOS's own and take the window's look, and so does the status
 * bar. Without this they follow the device alone: dark words on a dark page when the app is set
 * to dark on a phone that is light.
 */
enum Look {
    private static var style = UIUserInterfaceStyle.unspecified
    private static var watching = false

    /** 0 follows the device, 1 is light, 2 dark, as `Pages.whenThemeChanges` hands them over. */
    static func show(_ theme: Int32) {
        style = theme == 1 ? .light : theme == 2 ? .dark : .unspecified
        watch()
        apply()
    }

    // The theme is known before the app has a window: the settings are read while iOS is still
    // making the first one. So each window takes the look as it appears, that first one too.
    private static func watch() {
        guard !watching else { return }
        watching = true
        for name in [UIWindow.didBecomeVisibleNotification, UIScene.didActivateNotification] {
            NotificationCenter.default.addObserver(forName: name, object: nil, queue: .main) { _ in apply() }
        }
    }

    static func apply() {
        for scene in UIApplication.shared.connectedScenes {
            guard let scene = scene as? UIWindowScene else { continue }
            for window in scene.windows { window.overrideUserInterfaceStyle = style }
        }
    }
}

/**
 * A window above the app for the tour and the confetti when the day's routine is done,
 * so they show over a task too. It takes touches only while the tour shows.
 */
final class OverlayWindow: UIWindow {
    private static var shown: OverlayWindow?
    private var touches = false

    static func show(_ pages: Pages) {
        // The window goes with its scene, which iOS can take away while the app runs on.
        if let scene = shown?.windowScene, UIApplication.shared.connectedScenes.contains(scene) { return }
        guard let scene = UIApplication.shared.connectedScenes.compactMap({ $0 as? UIWindowScene }).first
        else { return }
        let window = OverlayWindow(windowScene: scene)
        window.windowLevel = .normal + 1
        window.backgroundColor = .clear
        let controller = pages.overlay()
        controller.view.backgroundColor = .clear
        controller.view.accessibilityElementsHidden = true
        window.rootViewController = controller
#if compiler(>=6.4)
        if #available(iOS 27.1, *) { controller.view.addInteraction(hinge(pages)) }
#endif
        pages.onOverlayTouches = { [weak window] on in
            window?.touches = on.boolValue
            // All windows are siblings, and VoiceOver would go on to the pages under the tour's card.
            window?.accessibilityViewIsModal = on.boolValue
            controller.view.accessibilityElementsHidden = !on.boolValue
        }
        window.isHidden = false
        shown = window
    }

    override func hitTest(_ point: CGPoint, with event: UIEvent?) -> UIView? {
        touches ? super.hitTest(point, with: event) : nil
    }
}
