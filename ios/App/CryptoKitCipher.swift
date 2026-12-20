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

import CryptoKit
import Foundation
import OuiLearnKit

/**
 * AES-GCM from CryptoKit for encrypted backups, the cipher Android and the desktop take from Java.
 * The Kotlin side passes a 256-bit key and a 12-byte nonce; [open] returns nil when the tag doesn't
 * match, which Kotlin reports as a wrong password.
 */
final class CryptoKitCipher: NSObject, BackupCipher {
    func seal(key: Data, nonce: Data, aad: Data, plain: Data) -> Data {
        // Only a key or nonce of the wrong size throws, and the Kotlin side never makes one.
        let box = try! AES.GCM.seal(plain, using: SymmetricKey(data: key), nonce: AES.GCM.Nonce(data: nonce), authenticating: aad)
        return box.ciphertext + box.tag
    }

    func open(key: Data, nonce: Data, aad: Data, sealed: Data) -> Data? {
        let tagSize = 16
        guard sealed.count >= tagSize,
              let nonce = try? AES.GCM.Nonce(data: nonce),
              let box = try? AES.GCM.SealedBox(nonce: nonce, ciphertext: sealed.dropLast(tagSize), tag: sealed.suffix(tagSize))
        else { return nil }
        return try? AES.GCM.open(box, using: SymmetricKey(data: key), authenticating: aad)
    }
}
