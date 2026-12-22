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

import SwiftUI
import WidgetKit

struct TodayEntry: TimelineEntry {
    let date: Date
    let snapshot: TodaySnapshot?

    var day: TodaySnapshot.Day? { snapshot?.day(at: date) }
}

struct TodayProvider: TimelineProvider {
    func placeholder(in context: Context) -> TodayEntry {
        TodayEntry(date: Date(), snapshot: TodaySnapshot.saved())
    }

    func getSnapshot(in context: Context, completion: @escaping (TodayEntry) -> Void) {
        completion(TodayEntry(date: Date(), snapshot: TodaySnapshot.saved()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<TodayEntry>) -> Void) {
        let now = Date()
        let saved = TodaySnapshot.saved()
        // One entry for now and one at the start of each later study day, so the numbers turn over
        // without the app running. The app asks for a new timeline whenever it writes the file.
        let later = (saved?.days ?? []).map { Date(timeIntervalSince1970: $0.from) }.filter { $0 > now }
        let entries = ([now] + later).map { TodayEntry(date: $0, snapshot: saved) }
        completion(Timeline(entries: entries, policy: .never))
    }
}

struct TodayWidgetView: View {
    let entry: TodayEntry

    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        TodayFaceView(
            face: face,
            day: entry.day,
            // Before the app has ever been opened there is no file, and the line comes from the widget's own strings.
            setup: entry.snapshot?.setup ?? String(localized: "widget_setup"),
            study: entry.snapshot?.study ?? ""
        )
        .containerBackground(for: .widget) { TodayColours(dark: scheme == .dark).background }
        .widgetURL(URL(string: "ouilearn://today"))
    }

    private var face: TodayFace {
        switch family {
        case .systemMedium: return .medium
        case .systemLarge, .systemExtraLarge: return .large
        case .accessoryCircular: return .circular
        case .accessoryRectangular: return .rectangular
        case .accessoryInline: return .inline
        default: return .small
        }
    }
}

/** The Today widget: the cards left today, the daily goal, the streak, and a button into a study session. */
struct TodayWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "TodayWidget", provider: TodayProvider()) { entry in
            TodayWidgetView(entry: entry)
        }
        .configurationDisplayName(LocalizedStringKey("widget_name"))
        .description(LocalizedStringKey("widget_description"))
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge, .accessoryCircular, .accessoryRectangular, .accessoryInline])
    }
}

@main
struct OuiLearnWidgets: WidgetBundle {
    var body: some Widget {
        TodayWidget()
    }
}
