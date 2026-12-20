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

#if DEBUG
import OuiLearnKit
import SwiftUI

/**
 * Every shape of the Today widget on one page, filled from what the app would write for it. The
 * screenshot test opens it with -widgetPreview: a simulator in CI can't be asked to put a widget
 * on its Home Screen.
 */
struct WidgetPreview: View {
    @State private var ready: TodaySnapshot?
    @State private var before: TodaySnapshot?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                if let ready, let before {
                    Text("Today widget")
                        .font(.headline)
                        .accessibilityIdentifier("widget-preview")
                    HStack(spacing: 12) {
                        home(.small, ready, dark: false, width: 158, height: 158)
                        home(.small, ready, dark: true, width: 158, height: 158)
                    }
                    home(.medium, ready, dark: false, width: 338, height: 158)
                    home(.medium, ready, dark: true, width: 338, height: 158)
                    HStack(spacing: 12) {
                        lock(.circular, ready, width: 72, height: 72)
                        lock(.rectangular, ready, width: 160, height: 72)
                    }
                    lock(.inline, ready, width: 338, height: 28)
                    home(.large, ready, dark: false, width: 338, height: 354)
                    home(.large, ready, dark: true, width: 338, height: 354)
                    HStack(spacing: 12) {
                        home(.small, before, dark: false, width: 158, height: 158)
                        lock(.rectangular, before, width: 160, height: 72)
                    }
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .background(Color(.systemGroupedBackground))
        .onAppear {
            WidgetCheck.shared.snapshot(setUp: true) { data in
                DispatchQueue.main.async { ready = data.flatMap(TodaySnapshot.read) }
            }
            WidgetCheck.shared.snapshot(setUp: false) { data in
                DispatchQueue.main.async { before = data.flatMap(TodaySnapshot.read) }
            }
        }
    }

    private func face(_ shape: TodayFace, _ snapshot: TodaySnapshot) -> TodayFaceView {
        TodayFaceView(face: shape, day: snapshot.day(at: Date()), setup: snapshot.setup ?? "", study: snapshot.study)
    }

    /** A Home Screen widget, on the background and inside the margins the system gives one. */
    private func home(_ shape: TodayFace, _ snapshot: TodaySnapshot, dark: Bool, width: CGFloat, height: CGFloat) -> some View {
        face(shape, snapshot)
            .padding(16)
            .frame(width: width, height: height)
            .background(TodayColours(dark: dark).background)
            .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
            .environment(\.colorScheme, dark ? .dark : .light)
    }

    /** A Lock Screen widget: white on whatever the wallpaper is, here a dark grey. */
    private func lock(_ shape: TodayFace, _ snapshot: TodaySnapshot, width: CGFloat, height: CGFloat) -> some View {
        face(shape, snapshot)
            .foregroundStyle(.white)
            .tint(.white)
            .frame(width: width, height: height)
            .padding(8)
            .background(Color(white: 0.22))
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            .environment(\.colorScheme, .dark)
    }
}
#endif
