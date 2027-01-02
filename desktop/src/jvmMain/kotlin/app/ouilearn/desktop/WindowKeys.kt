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

package app.ouilearn.desktop

import java.awt.KeyEventDispatcher
import java.awt.event.KeyEvent

/**
 * The keys that Java or the menu bar would miss, seen before either gets them.
 *
 * On Linux, Java names the number row of a French keyboard by what it writes without Shift, « & é " », and
 * never as digits, so nothing that asks for 1 to 9 finds it. The place of the key is the same on every
 * layout, and Java tells it only as part of a longer text.
 *
 * With several keyboards set up, Java on Linux also names every key after the first of them, whichever is in
 * use. On a French keyboard listed after a US one, Ctrl and A arrived as Ctrl and Q, and closed the app. What
 * the key writes is in the event too ([linuxCode]).
 *
 * On a Mac, Java names the letters by what they write, and every other key by what a US keyboard has at
 * its place, so on a French keyboard ⌘ and - arrived as ⌘ and =. With ⌘ these keys go by what they write.
 *
 * The menu bar takes one key for a larger text, Ctrl and =. Shift, the keypad, and keyboards with a + of
 * their own give others, which [onTextSize] gets here.
 */
internal class WindowKeys(
    private val linux: Boolean,
    private val mac: Boolean,
    private val quitKey: QuitKey = QuitKey(),
    private val onTextSize: (Int) -> Unit,
) : KeyEventDispatcher {
    /** What a key writes comes after it, and isn't for a text field when the key was used here. */
    private var used = false

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // AltGr is Ctrl and Alt on Windows, and does write.
        val alt = event.isAltDown || event.isAltGraphDown
        // Ctrl 4 opens a page, and Java still says that it writes a 4.
        if (event.id == KeyEvent.KEY_TYPED) return used || (!mac && event.isControlDown && !alt)
        if (mac) quitKey.see(event)
        if (linux) event.keyCode = linuxCode(event.keyCode, event.extendedKeyCode, placeOf(event))
        val command = if (mac) event.isMetaDown else event.isControlDown
        if (mac && command && !alt && !event.isControlDown && event.keyLocation != KeyEvent.KEY_LOCATION_NUMPAD) {
            event.keyCode = macCode(event.keyCode, event.keyChar)
        }
        val steps = if (command && !alt) textSteps(event) else null
        if (event.id == KeyEvent.KEY_PRESSED) {
            used = steps != null
            steps?.let(onTextSize)
        }
        if (steps != null) return true
        if (linux && !alt) digitAt(event.keyCode, placeOf(event), command)?.let { event.keyCode = it }
        return false
    }

    private fun textSteps(event: KeyEvent): Int? = when (event.keyCode) {
        KeyEvent.VK_ADD, KeyEvent.VK_PLUS -> 1
        KeyEvent.VK_EQUALS -> if (event.isShiftDown) 1 else null
        KeyEvent.VK_SUBTRACT -> -1
        KeyEvent.VK_NUMPAD0 -> 0
        // Windows calls the - of a French keyboard 6, after what it writes with Shift. On a Swiss one + is Shift and 1, and Ctrl 1 opens a page.
        else -> when {
            event.keyCode in KeyEvent.VK_0..KeyEvent.VK_9 && event.keyChar == '-' -> -1
            event.isShiftDown && event.keyChar == '+' -> 1
            else -> null
        }
    }

    companion object {
        private val PLACE = Regex("rawCode=(\\d+)")

        /** The number X11 gives the place of a key, whatever is printed on it. */
        fun placeOf(event: KeyEvent): Int = PLACE.find(event.paramString())?.groupValues?.get(1)?.toIntOrNull() ?: 0

        /** The digit whose place on the number row the key [code] is at, or null where it is one already or has its own use with Ctrl. */
        fun digitAt(code: Int, place: Int, command: Boolean): Int? = when {
            place !in FIRST_DIGIT..LAST_DIGIT || code in KeyEvent.VK_0..KeyEvent.VK_9 -> null
            // Ctrl and - makes the text smaller, and - is where 6 is on a French keyboard.
            command && code in TEXT_SIZE_KEYS -> null
            place == LAST_DIGIT -> KeyEvent.VK_0
            else -> KeyEvent.VK_1 + place - FIRST_DIGIT
        }

        /**
         * The code of the key at [place] on the keyboard in use, where [code] may be from another one. Java's [extended]
         * code goes by what the key writes, and is above all others for a letter that has no code, such as « é ».
         * Where the keyboard writes another alphabet, the places of a US keyboard count, or Ctrl and C wouldn't copy.
         */
        fun linuxCode(code: Int, extended: Int, place: Int): Int = when {
            extended == KeyEvent.VK_UNDEFINED || place !in WRITING_PLACES -> code
            extended < NO_CODE -> extended
            Character.UnicodeScript.of(extended - NO_CODE).let { it == Character.UnicodeScript.LATIN || it == Character.UnicodeScript.COMMON } -> KeyEvent.VK_UNDEFINED
            else -> US_LETTERS.firstNotNullOfOrNull { (first, letters) -> letters.getOrNull(place - first) }?.let { KeyEvent.VK_A + (it - 'A') } ?: KeyEvent.VK_UNDEFINED
        }

        /** What Java adds to a letter to make its extended code. */
        private const val NO_CODE = 0x01000000

        /** The places of the keys that write, from 1 to the key right of the last letter, and the one beside the left Shift. */
        private val WRITING_PLACES = (10..21) + (24..35) + (38..49) + (51..61) + 94

        /** The three rows of letters on a US keyboard, each with the place of its first. */
        private val US_LETTERS = listOf(24 to "QWERTYUIOP", 38 to "ASDFGHJKL", 52 to "ZXCVBNM")

        /** What a US keyboard writes with the keys of the app's shortcuts that aren't letters or digits, alone and with Shift. */
        private val US_KEYS = mapOf(
            KeyEvent.VK_MINUS to "-_",
            KeyEvent.VK_EQUALS to "=+",
            KeyEvent.VK_SLASH to "/?",
            KeyEvent.VK_COMMA to ",<",
            KeyEvent.VK_OPEN_BRACKET to "[{",
        )

        /**
         * The code of the key that writes [char], which a Mac's Java calls [code]. It is VK_UNDEFINED when the
         * key only has the place of a shortcut's key. Where the keyboard writes another alphabet, the places count.
         */
        fun macCode(code: Int, char: Char): Int {
            if (char == KeyEvent.CHAR_UNDEFINED || char.isISOControl()) return code
            if (char == '+') return if (code == KeyEvent.VK_EQUALS) code else KeyEvent.VK_PLUS
            US_KEYS.entries.firstOrNull { char == it.value.first() }?.let { return it.key }
            val writes = US_KEYS[code]
            return when {
                writes != null && char in writes -> code
                char.isLetter() && Character.UnicodeScript.of(char.code) != Character.UnicodeScript.LATIN -> code
                writes != null || (code in KeyEvent.VK_A..KeyEvent.VK_Z && !char.isLetter()) -> KeyEvent.VK_UNDEFINED
                else -> code
            }
        }

        /** The places of 1 and of 0, with the others between them. */
        private const val FIRST_DIGIT = 10
        private const val LAST_DIGIT = 19
        private val TEXT_SIZE_KEYS = setOf(KeyEvent.VK_MINUS, KeyEvent.VK_EQUALS, KeyEvent.VK_PLUS, KeyEvent.VK_SLASH)
    }
}

/**
 * Tells ⌘Q on a Mac from the Mac logging out or shutting down. The app is asked to quit in the same way
 * by all of them, and may only hold up the first. Java hands the key to the window just before that.
 */
internal class QuitKey(private val now: () -> Long = System::nanoTime) {
    private var pressed: Long? = null

    fun see(event: KeyEvent) {
        val others = event.isShiftDown || event.isControlDown || event.isAltDown || event.isAltGraphDown
        if (event.id == KeyEvent.KEY_PRESSED && event.keyCode == KeyEvent.VK_Q && event.isMetaDown && !others) pressed = now()
    }

    /** Whether the key was pressed a moment ago. It answers for one press once, so what asks next counts as the Mac. */
    fun asked(): Boolean {
        val at = pressed ?: return false
        pressed = null
        return now() - at < MOMENT
    }

    private companion object {
        const val MOMENT = 1_000_000_000L
    }
}
