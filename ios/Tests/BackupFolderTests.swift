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
import XCTest

/** The last step of an automatic backup: the new file takes the place of the one in the folder. */
final class BackupFolderTests: XCTestCase {
    private var folder: URL!

    override func setUpWithError() throws {
        folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
    }

    override func tearDown() {
        try? FileManager.default.removeItem(at: folder)
    }

    private func names() throws -> [String] { try FileManager.default.contentsOfDirectory(atPath: folder.path).sorted() }

    func testANewBackupTakesTheEarlierOnesPlace() throws {
        let new = folder.appendingPathComponent("new")
        let kept = folder.appendingPathComponent("today.ouilearn")
        try Data("first".utf8).write(to: new)
        XCTAssertTrue(BackupCheck.shared.put(source: new.path, target: kept.path))
        XCTAssertEqual(try String(contentsOf: kept, encoding: .utf8), "first")
        try Data("second".utf8).write(to: new)
        XCTAssertTrue(BackupCheck.shared.put(source: new.path, target: kept.path))
        XCTAssertEqual(try String(contentsOf: kept, encoding: .utf8), "second")
        XCTAssertEqual(try names(), ["new", "today.ouilearn"])
    }

    func testACopyThatFailsKeepsTheEarlierBackup() throws {
        let kept = folder.appendingPathComponent("today.ouilearn")
        try Data("first".utf8).write(to: kept)
        XCTAssertFalse(BackupCheck.shared.put(source: folder.appendingPathComponent("missing").path, target: kept.path))
        XCTAssertEqual(try String(contentsOf: kept, encoding: .utf8), "first")
        XCTAssertEqual(try names(), ["today.ouilearn"])
    }
}
