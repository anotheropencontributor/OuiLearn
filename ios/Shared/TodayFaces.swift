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

/** The shapes the Today widget comes in: three on the Home Screen and three on the Lock Screen. */
enum TodayFace {
    case small, medium, large, circular, rectangular, inline
}

/** The app's Classic colours, light and dark, as Android's widget has them. */
struct TodayColours {
    let background: Color
    let text: Color
    let secondary: Color
    let accent: Color
    let onAccent: Color
    let track: Color

    init(dark: Bool) {
        background = Self.colour(dark ? 0x1A1B21 : 0xFAF8FF)
        text = Self.colour(dark ? 0xE3E2E9 : 0x1A1B21)
        secondary = Self.colour(dark ? 0xC5C6D0 : 0x44464F)
        accent = Self.colour(dark ? 0xAFC6FF : 0x34569A)
        onAccent = Self.colour(dark ? 0x032D6A : 0xFFFFFF)
        track = Self.colour(dark ? 0x33353A : 0xE3E2E9)
    }

    private static func colour(_ rgb: UInt32) -> Color {
        Color(red: Double((rgb >> 16) & 0xFF) / 255, green: Double((rgb >> 8) & 0xFF) / 255, blue: Double(rgb & 0xFF) / 255)
    }
}

/**
 * The Today widget's content in one of its shapes, without the background the system gives it:
 * the cards left, the daily goal, the streak on the large one and a Study button where there is
 * room. The widget draws it, and so does the page the app's screenshot test photographs.
 */
struct TodayFaceView: View {
    let face: TodayFace
    /** The study day to show, or nil while the app isn't set up. */
    let day: TodaySnapshot.Day?
    let setup: String
    let study: String

    @Environment(\.colorScheme) private var scheme
    @Environment(\.widgetRenderingMode) private var rendering

    private var colours: TodayColours { TodayColours(dark: scheme == .dark) }

    var body: some View {
        switch face {
        case .small: small
        case .medium: medium
        case .large: large
        case .circular: circular
        case .rectangular: rectangular
        case .inline: Text(day?.spoken ?? setup)
        }
    }

    private var small: some View {
        VStack(alignment: .leading, spacing: 0) {
            if let day {
                count(day, label: day.shortLabel, size: 44)
                Spacer(minLength: 8)
                bar(day)
                    .accessibilityElement()
                    .accessibilityLabel(day.goal)
            } else {
                setupLine
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    }

    private var medium: some View {
        HStack(alignment: .center, spacing: 12) {
            if let day {
                VStack(alignment: .leading, spacing: 0) {
                    count(day, label: day.label, size: 44)
                    Spacer(minLength: 8)
                    goal(day)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                if day.left > 0 { studyButton(wide: false) }
            } else {
                setupLine
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            }
        }
    }

    private var large: some View {
        VStack(alignment: .leading, spacing: 0) {
            if let day {
                if !day.streak.isEmpty {
                    Text(day.streak)
                        .font(.footnote.weight(.medium))
                        .foregroundStyle(colours.secondary)
                        .padding(.bottom, 12)
                }
                count(day, label: day.label, size: 64)
                if !day.parts.isEmpty {
                    Text(day.parts)
                        .font(.footnote)
                        .foregroundStyle(colours.secondary)
                        .padding(.top, 6)
                }
                Spacer(minLength: 12)
                goal(day)
                if day.left > 0 {
                    studyButton(wide: true)
                        .padding(.top, 16)
                }
            } else {
                setupLine
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    }

    private var circular: some View {
        Gauge(value: day?.fraction ?? 0) {
            Text(day?.goal ?? setup)
        } currentValueLabel: {
            if let day, day.left > 0 {
                Text(String(day.left))
            } else {
                Image(systemName: day == nil ? "rectangle.on.rectangle.angled" : "checkmark")
            }
        }
        .gaugeStyle(.accessoryCircularCapacity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(day?.spoken ?? setup)
    }

    private var rectangular: some View {
        VStack(alignment: .leading, spacing: 3) {
            if let day {
                Text(day.left > 0 ? "\(day.left) \(day.shortLabel)" : day.label)
                    .font(.headline)
                    .widgetAccentable()
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                Text(day.goal)
                    .font(.caption)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                ProgressView(value: day.fraction)
                    .accessibilityHidden(true)
            } else {
                Text(setup)
                    .font(.caption)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /** The number of cards left over its label, or a check mark once the day is done. */
    private func count(_ day: TodaySnapshot.Day, label: String, size: CGFloat) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            if day.left > 0 {
                Text(String(day.left))
                    .font(.system(size: size, weight: .semibold, design: .serif))
                    .foregroundStyle(colours.accent)
                    .widgetAccentable()
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
            } else {
                Image(systemName: "checkmark.circle.fill")
                    .font(.system(size: size * 0.75))
                    .foregroundStyle(colours.accent)
                    .widgetAccentable()
                    .padding(.bottom, 6)
            }
            Text(label)
                .font(.subheadline.weight(.medium))
                .foregroundStyle(colours.text)
                .fixedSize(horizontal: false, vertical: true)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(day.spoken)
    }

    private func goal(_ day: TodaySnapshot.Day) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(day.goal)
                .font(.caption)
                .foregroundStyle(colours.secondary)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
            bar(day)
                .accessibilityHidden(true)
        }
    }

    /** Progress to the daily goal. A Home Screen in one tint keeps only how solid a colour is, so the track thins out there. */
    private func bar(_ day: TodaySnapshot.Day) -> some View {
        GeometryReader { space in
            ZStack(alignment: .leading) {
                Capsule()
                    .fill(rendering == .fullColor ? colours.track : Color.white.opacity(0.25))
                if day.fraction > 0 {
                    Capsule()
                        .fill(colours.accent)
                        .frame(width: max(space.size.height, space.size.width * day.fraction))
                        .widgetAccentable()
                }
            }
        }
        .frame(height: 6)
    }

    /** Opens a study session. Beside the count on the medium widget, across the foot of the large one. */
    private func studyButton(wide: Bool) -> some View {
        Link(destination: URL(string: "ouilearn://study")!) {
            Text(study)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(colours.onAccent)
                .lineLimit(1)
                .padding(.horizontal, 18)
                .frame(maxWidth: wide ? .infinity : nil, minHeight: 44)
                .background {
                    Capsule()
                        .fill(colours.accent)
                        .widgetAccentable()
                }
        }
    }

    private var setupLine: some View {
        Text(setup)
            .font(.subheadline.weight(.medium))
            .foregroundStyle(colours.text)
    }
}
