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

@testable import OuiLearn

/** Encrypted backups through CryptoKit, with the files the Kotlin tests read through Java. */
final class BackupCipherTests: XCTestCase {
    private let password = "correct horse battery staple"

    override func setUp() {
        OuiLearnApp.shared.useCipher(cipher: CryptoKitCipher())
    }

    private func fixture(_ name: String) throws -> Data {
        let url = try XCTUnwrap(Bundle(for: BackupCipherTests.self).url(forResource: name, withExtension: "ouilearn", subdirectory: "backups"))
        return try Data(contentsOf: url)
    }

    func testAnEncryptedBackupFromAndroidOpensWithItsPassword() throws {
        let plain = try fixture("0.4.0-alpha")
        let encrypted = try fixture("0.4.0-alpha-encrypted")
        XCTAssertTrue(BackupCheck.shared.sameBackup(plain: plain, encrypted: encrypted, password: password))
    }

    func testAWrongPasswordIsReportedAsWrong() throws {
        let encrypted = try fixture("0.4.0-alpha-encrypted")
        XCTAssertFalse(BackupCheck.shared.opens(file: encrypted, password: "Correct horse battery staple"))
        XCTAssertTrue(BackupCheck.shared.opens(file: encrypted, password: password))
    }

    func testABackupMadeHereOpensAgain() throws {
        let plain = try fixture("1.0.0-rc.17")
        let sealed = BackupCheck.shared.encrypt(file: plain, password: "mot de passe é")
        XCTAssertTrue(BackupCheck.shared.sameBackup(plain: plain, encrypted: sealed, password: "mot de passe é"))
        XCTAssertFalse(BackupCheck.shared.opens(file: sealed, password: "mot de passe e"))
    }
}
