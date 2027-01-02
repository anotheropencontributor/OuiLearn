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

import AVFoundation
import OuiLearnKit
import XCTest

/** The end of a word reaches the speaker only if it knows the utterance iOS hands back. */
final class SpeechTests: XCTestCase {
    func testKnowsItsUtteranceAgain() {
        let word = AVSpeechUtterance(string: "chat")
        XCTAssertTrue(SpeechCheck.shared.same(one: word, other: word))
        XCTAssertFalse(SpeechCheck.shared.same(one: word, other: AVSpeechUtterance(string: "chat")), "the same word read again")
    }
}
