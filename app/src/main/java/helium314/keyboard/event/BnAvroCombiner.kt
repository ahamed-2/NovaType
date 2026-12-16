// SPDX-License-Identifier: GPL-3.0-only

package helium314.keyboard.event

import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.common.Constants
import java.util.ArrayList

/**
 * NovaType Bangla phonetic combiner ("Avro-style" common sequences).
 *
 * The user types latin letters on the normal QWERTY layout and the composing buffer is
 * transliterated to Bengali script after every keystroke. This is an independent, small
 * rule engine written for NovaType. It follows the common Avro phonetic conventions for
 * consonants, vowel signs, frequent conjuncts, digits and punctuation, but it is not a
 * complete reimplementation of Avro Keyboard: word-level candidate selection and the
 * dictionary-driven spelling correction of the original engine are not included.
 *
 * Supported examples:
 *   amar -> আমার, tumi -> তুমি, bangla -> বাংলা, kotha -> কথা, pro -> প্র,
 *   kkh -> ক্ষ, gg -> জ্ঞ, 0-9 -> ০-৯, . -> ।
 *
 * Backtick (`) can be used to suppress a conjunct: k`t -> কত.
 */
class BnAvroCombiner : Combiner {

    private val composingText = StringBuilder()

    override fun processEvent(previousEvents: ArrayList<Event>?, event: Event): Event {
        val codePoint = event.codePoint

        // Shift does not affect composition
        if (event.keyCode == KeyCode.SHIFT) return event

        // Backspace inside composition -> remove last latin char and stay consumed
        if (event.keyCode == KeyCode.DELETE) {
            if (composingText.isNotEmpty()) {
                val cp = composingText.codePointBefore(composingText.length)
                composingText.delete(composingText.length - Character.charCount(cp), composingText.length)
                // Mirror the Khipro/Hangul behaviour: once the buffer is empty, leave the
                // composing state without letting DELETE remove committed editor text.
                if (composingText.isEmpty()) {
                    reset()
                    return Event.createHardwareKeypressEvent(0x20, Constants.CODE_SPACE, 0, event, event.isKeyRepeat)
                }
                return Event.createConsumedEvent(event)
            }
            // No composing state: let backspace delete previous editor contents.
            return event
        }

        // Commit composition on whitespace or any other functional key.
        val isValidCodePoint = codePoint != Integer.MAX_VALUE && Character.isValidCodePoint(codePoint)
        val isWhitespace = isValidCodePoint && Character.isWhitespace(codePoint)

        if (event.isFunctionalKeyEvent || isWhitespace) {
            return commitAndReset(event)
        }

        if (!isValidCodePoint) return Event.createConsumedEvent(event)

        composingText.append(Character.toChars(codePoint))
        return Event.createConsumedEvent(event)
    }

    override val combiningStateFeedback: CharSequence
        get() = BnAvroEngine.convert(composingText.toString())

    override fun reset() {
        composingText.setLength(0)
    }

    private fun commitAndReset(event: Event): Event {
        val converted = combiningStateFeedback
        reset()
        return Event.createSoftwareTextEvent(converted, KeyCode.MULTIPLE_CODE_POINTS, event)
    }
}

/**
 * Pure transliteration engine for [BnAvroCombiner]. Kept free of Android dependencies so
 * it can be exercised by plain JVM unit tests.
 */
object BnAvroEngine {

    private const val HASANTA = '\u09CD'
    private const val ZWNJ = '\u200C'

    private val BANGLA_DIGITS = charArrayOf(
        '\u09E6', '\u09E7', '\u09E8', '\u09E9', '\u09EA',
        '\u09EB', '\u09EC', '\u09ED', '\u09EE', '\u09EF'
    )

    private data class Vowel(val length: Int, val independent: String, val sign: String)

    fun convert(input: String): String {
        if (input.isEmpty()) return ""

        // Avro treats a few upper-case letters as meaningful (T/D/N/S/R/O/I/U/G/J/Z/Y),
        // everything else is case-insensitive.
        val text = StringBuilder(input.length)
        for (ch in input) text.append(normalizeCase(ch))
        val s = text.toString()

        val out = StringBuilder(s.length + 8)
        var i = 0
        var prevConsonant = false
        var joinBarrier = true
        var atStart = true

        fun appendConsonant(bangla: String) {
            if (prevConsonant && !joinBarrier) out.append(HASANTA)
            out.append(bangla)
            prevConsonant = true
            joinBarrier = false
            atStart = false
        }

        fun appendFola(banglaLetter: String) {
            if (prevConsonant && !joinBarrier) {
                out.append(HASANTA).append(banglaLetter)
                prevConsonant = true
                joinBarrier = false
            } else {
                appendConsonant(banglaLetter)
            }
            atStart = false
        }

        fun appendIndependentVowel(bangla: String) {
            out.append(bangla)
            prevConsonant = false
            joinBarrier = false
            atStart = false
        }

        fun appendSign(sign: String) {
            if (sign.isNotEmpty()) out.append(sign)
            // A vowel letter ends the consonant cluster, even when its sign is empty
            // (the inherent vowel). This lets "kotha" and "kormo" separate correctly.
            prevConsonant = false
            joinBarrier = false
            atStart = false
        }

        fun appendPlain(bangla: String) {
            out.append(bangla)
            prevConsonant = false
            joinBarrier = false
            atStart = false
        }

        while (i < s.length) {
            val c = s[i]

            if (c == '`') {
                // Explicitly suppress the next conjunct without ending the syllable.
                joinBarrier = true
                i++
                continue
            }

            if (c in '0'..'9') {
                appendPlain(BANGLA_DIGITS[c - '0'].toString())
                i++
                continue
            }

            if (c.isWhitespace()) {
                appendPlain(c.toString())
                i++
                continue
            }

            when (c) {
                '.' -> {
                    when {
                        matches(s, i, "..") -> { appendPlain("।।"); i += 2 }
                        matches(s, i, ".`") -> { appendPlain("."); i += 2 }
                        else -> { appendPlain("।"); i += 1 }
                    }
                    continue
                }
                ',' -> {
                    if (matches(s, i, ",,")) {
                        // Explicit hasanta without a conjunct.
                        out.append(HASANTA).append(ZWNJ)
                        prevConsonant = false
                        joinBarrier = true
                        atStart = false
                        i += 2
                    } else {
                        appendPlain(",")
                        i++
                    }
                    continue
                }
                ':' -> {
                    if (matches(s, i, ":`")) { appendPlain(":"); i += 2 }
                    else { appendPlain("ঃ"); i += 1 }
                    continue
                }
                '^' -> {
                    if (matches(s, i, "^`")) { appendPlain("^"); i += 2 }
                    else { appendPlain("ঁ"); i += 1 }
                    continue
                }
                '$' -> {
                    appendPlain("৳")
                    i++
                    continue
                }
            }

            val vowel = vowelAt(s, i)
            if (vowel != null) {
                if (prevConsonant) appendSign(vowel.sign) else appendIndependentVowel(vowel.independent)
                i += vowel.length
                continue
            }

            // ---- consonant rules ------------------------------------------------

            // Khiyo (ক্ষ) and jnya (জ্ঞ) shortcuts.
            if (matches(s, i, "kkh") || matches(s, i, "kx") || matches(s, i, "ksh")) {
                appendConsonant("ক্ষ")
                i += when {
                    matches(s, i, "kkh") -> 3
                    matches(s, i, "ksh") -> 3
                    else -> 2
                }
                continue
            }
            if (matches(s, i, "gg")) {
                appendConsonant("জ্ঞ")
                i += 2
                continue
            }

            // Avro uses upper-case N for the two nasal letters, while "ng" above is anusvara.
            if (matches(s, i, "Ng")) {
                appendConsonant("ঙ")
                i += 2
                continue
            }
            if (matches(s, i, "NG")) {
                appendConsonant("ঞ")
                i += 2
                continue
            }

            // Nasal ng: anusvara before consonants, ঙ্গ before a vowel, assimilated in
            // the common ঙ্ক/ঙ্খ/ঙ্গ/ঙ্ঘ/ঞ্চ/ঞ্জ groups.
            if (matches(s, i, "ng")) {
                when {
                    matches(s, i, "ngkh") -> { appendConsonant("ঙ্খ"); i += 4 }
                    matches(s, i, "ngk") -> { appendConsonant("ঙ্ক"); i += 3 }
                    matches(s, i, "nggh") -> { appendConsonant("ঙ্ঘ"); i += 4 }
                    matches(s, i, "ngg") -> { appendConsonant("ঙ্গ"); i += 3 }
                    matches(s, i, "ngh") -> { appendConsonant("ঙ্ঘ"); i += 3 }
                    matches(s, i, "ngm") -> { appendConsonant("ঙ্ম"); i += 3 }
                    matches(s, i, "ngch") -> { appendConsonant("ঞ্ছ"); i += 4 }
                    matches(s, i, "ngc") -> { appendConsonant("ঞ্চ"); i += 3 }
                    matches(s, i, "ngjh") -> { appendConsonant("ঞ্ঝ"); i += 4 }
                    matches(s, i, "ngj") -> { appendConsonant("ঞ্জ"); i += 3 }
                    matches(s, i, "ngr") -> {
                        appendPlain("ং")
                        appendConsonant("র")
                        i += 3
                    }
                    isVowelLetter(s.getOrNull(i + 2)) -> { appendConsonant("ঙ্গ"); i += 2 }
                    else -> { appendPlain("ং"); i += 2 }
                }
                continue
            }

            if (c == 'n') {
                when {
                    matches(s, i, "nchh") -> { appendConsonant("ঞ্ছ"); i += 4 }
                    matches(s, i, "nch") -> { appendConsonant("ঞ্ছ"); i += 3 }
                    matches(s, i, "nkh") -> { appendConsonant("ঙ্খ"); i += 3 }
                    matches(s, i, "nk") -> { appendConsonant("ঙ্ক"); i += 2 }
                    matches(s, i, "ngh") -> { appendConsonant("ঙ্ঘ"); i += 3 }
                    matches(s, i, "nc") -> { appendConsonant("ঞ্চ"); i += 2 }
                    matches(s, i, "njh") -> { appendConsonant("ঞ্ঝ"); i += 3 }
                    matches(s, i, "nj") -> { appendConsonant("ঞ্জ"); i += 2 }
                    matches(s, i, "nth") -> { appendConsonant("ন্থ"); i += 3 }
                    matches(s, i, "nt") -> { appendConsonant("ন্ত"); i += 2 }
                    matches(s, i, "ndh") -> { appendConsonant("ন্ধ"); i += 3 }
                    matches(s, i, "nd") -> { appendConsonant("ন্দ"); i += 2 }
                    matches(s, i, "nTh") -> { appendConsonant("ন্ঠ"); i += 3 }
                    matches(s, i, "nT") -> { appendConsonant("ন্ট"); i += 2 }
                    matches(s, i, "nDh") -> { appendConsonant("ন্ঢ"); i += 3 }
                    matches(s, i, "nD") -> { appendConsonant("ন্ড"); i += 2 }
                    matches(s, i, "nsh") -> { appendConsonant("ন্শ"); i += 3 }
                    matches(s, i, "ns") -> { appendConsonant("ন্স"); i += 2 }
                    matches(s, i, "nm") -> { appendConsonant("ন্ম"); i += 2 }
                    matches(s, i, "nn") -> { appendConsonant("ন্ন"); i += 2 }
                    else -> { appendConsonant("ন"); i += 1 }
                }
                continue
            }

            if (c == 'r') {
                if (matches(s, i, "Rh")) {
                    appendConsonant("ঢ়")
                    i += 2
                } else if (prevConsonant && !joinBarrier) {
                    appendFola("র")
                    i += 1
                } else {
                    appendConsonant("র")
                    i += 1
                }
                continue
            }

            if (c == 'R') {
                if (matches(s, i, "Rh")) { appendConsonant("ঢ়"); i += 2 }
                else { appendConsonant("ড়"); i += 1 }
                continue
            }

            if (c == 'y') {
                when {
                    prevConsonant && !joinBarrier -> appendFola("য")
                    atStart -> appendConsonant("ইয়")
                    else -> appendConsonant("য়")
                }
                i += 1
                continue
            }

            if (c == 'Y') {
                appendConsonant("য়")
                i += 1
                continue
            }

            if (c == 'w') {
                when {
                    prevConsonant && !joinBarrier -> appendFola("ব")
                    atStart && isVowelLetter(s.getOrNull(i + 1)) -> appendConsonant("ওয়")
                    else -> appendPlain("ও")
                }
                i += 1
                continue
            }

            if (c == 'Z') {
                // Explicit য-phala.
                out.append(HASANTA).append('য')
                prevConsonant = true
                joinBarrier = false
                atStart = false
                i += 1
                continue
            }

            if (c == 'x') {
                appendConsonant(if (atStart) "এক্স" else "ক্স")
                i += 1
                continue
            }

            if (c == 'q') {
                appendConsonant("ক")
                i += 1
                continue
            }

            if (c == 'J') {
                appendConsonant("জ়")
                i += 1
                continue
            }

            val digraph = when {
                matches(s, i, "kh") -> "খ"
                matches(s, i, "gh") -> "ঘ"
                matches(s, i, "chh") -> "ছ"
                matches(s, i, "ch") -> "ছ"
                matches(s, i, "jh") -> "ঝ"
                matches(s, i, "Th") -> "ঠ"
                matches(s, i, "th") -> "থ"
                matches(s, i, "Dh") -> "ঢ"
                matches(s, i, "dh") -> "ধ"
                matches(s, i, "ph") -> "ফ"
                matches(s, i, "bh") -> "ভ"
                matches(s, i, "Sh") -> "ষ"
                matches(s, i, "sh") -> "শ"
                else -> null
            }
            if (digraph != null) {
                appendConsonant(digraph)
                i += 2
                continue
            }

            val single = when (c) {
                'k' -> "ক"
                'g' -> "গ"
                'c' -> "চ"
                'j' -> "জ"
                'T' -> "ট"
                't' -> "ত"
                'D' -> "ড"
                'd' -> "দ"
                'N' -> "ণ"
                'p' -> "প"
                'f' -> "ফ"
                'b' -> "ব"
                'v' -> "ভ"
                'm' -> "ম"
                'l' -> "ল"
                'S' -> "ষ"
                's' -> "স"
                'h' -> "হ"
                'z' -> "য"
                else -> null
            }
            if (single != null) {
                appendConsonant(single)
                i += 1
                continue
            }

            // Anything else (ASCII punctuation, symbols) passes through.
            appendPlain(c.toString())
            i += 1
        }

        return out.toString()
    }

    private fun vowelAt(s: String, i: Int): Vowel? = when {
        matches(s, i, "rri") -> Vowel(3, "ঋ", "ৃ")
        matches(s, i, "oo") -> Vowel(2, "উ", "ু")
        matches(s, i, "ee") -> Vowel(2, "ঈ", "ী")
        matches(s, i, "OI") -> Vowel(2, "ঐ", "ৈ")
        matches(s, i, "OU") -> Vowel(2, "ঔ", "ৌ")
        else -> when (s[i]) {
            'a' -> Vowel(1, "আ", "া")
            'i' -> Vowel(1, "ই", "ি")
            'I' -> Vowel(1, "ঈ", "ী")
            'u' -> Vowel(1, "উ", "ু")
            'U' -> Vowel(1, "ঊ", "ূ")
            'e' -> Vowel(1, "এ", "ে")
            'o' -> Vowel(1, "অ", "")
            'O' -> Vowel(1, "ও", "ো")
            else -> null
        }
    }

    private fun isVowelLetter(c: Char?): Boolean = c != null && when (c) {
        'a', 'i', 'I', 'u', 'U', 'e', 'o', 'O' -> true
        else -> false
    }

    private fun matches(s: String, index: Int, token: String): Boolean =
        s.regionMatches(index, token, 0, token.length)

    /** Mirrors Avro's meaningful upper-case letters; other letters become lower case. */
    private fun normalizeCase(c: Char): Char = when (c) {
        'O', 'I', 'U', 'D', 'G', 'J', 'N', 'R', 'S', 'T', 'Y', 'Z' -> c
        'o', 'i', 'u', 'd', 'g', 'j', 'n', 'r', 's', 't', 'y', 'z' -> c
        'A' -> 'a'
        'E' -> 'e'
        else -> c.lowercaseChar()
    }
}
