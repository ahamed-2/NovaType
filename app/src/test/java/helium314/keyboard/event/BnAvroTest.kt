// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.event

import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.ArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class BnAvroTest {

    private fun convert(input: String) = BnAvroEngine.convert(input)

    @Test fun commonWords() {
        assertEquals("আমার", convert("amar"))
        assertEquals("তুমি", convert("tumi"))
        assertEquals("বাংলা", convert("bangla"))
        assertEquals("কথা", convert("kotha"))
        assertEquals("বাংলাদেশ", convert("Bangladesh"))
    }

    @Test fun conjunctsAndNasals() {
        assertEquals("প্র", convert("pro"))
        assertEquals("ক্ষ", convert("kkh"))
        assertEquals("ক্ষ", convert("ksh"))
        assertEquals("জ্ঞ", convert("gg"))
        assertEquals("কত", convert("k`t"))
        assertEquals("ক্যা", convert("kya"))
        assertEquals("বাং", convert("bang"))
        assertEquals("ঙ", convert("Ng"))
        assertEquals("ঞ", convert("NG"))
        assertEquals("ঙ্গা", convert("nga"))
    }

    @Test fun vowels() {
        assertEquals("আমি", convert("ami"))
        assertEquals("ঋ", convert("rri"))
        assertEquals("ঐ", convert("OI"))
        assertEquals("ঔ", convert("OU"))
    }

    @Test fun digitsAndPunctuation() {
        assertEquals("০১২৩৪৫৬৭৮৯", convert("0123456789"))
        assertEquals("আমি। তুমি", convert("ami. tumi"))
        assertEquals("।।", convert(".."))
        assertEquals("ঃ", convert(":"))
        assertEquals("ঁ", convert("^"))
        assertEquals("৳", convert("$"))
    }

    @Test fun symbolsPassThrough() {
        assertEquals("@#", convert("@#"))
        assertEquals("৳", convert("$"))
    }

    private fun type(combiner: BnAvroCombiner, text: String) {
        for (c in text) {
            combiner.processEvent(ArrayList(), Event.createEventForCodePointFromUnknownSource(c.code))
        }
    }

    private fun spaceEvent() = Event.createSoftwareKeypressEvent(' '.code, 0, 0, 0, false)

    private fun deleteEvent() = Event.createSoftwareKeypressEvent(KeyCode.DELETE, 0, 0, 0, false)

    @Test fun combinerCommitsOnSpace() {
        val combiner = BnAvroCombiner()
        type(combiner, "amar")
        assertEquals("আমার", combiner.combiningStateFeedback.toString())

        val commit = combiner.processEvent(ArrayList(), spaceEvent())
        assertEquals("আমার", commit.textToCommit.toString())
        assertEquals("", combiner.combiningStateFeedback.toString())
        assertEquals(' '.code, commit.nextEvent?.codePoint)
    }

    @Test fun combinerBackspaceEditsOnlyTheComposition() {
        val combiner = BnAvroCombiner()
        type(combiner, "kt")
        assertEquals("ক্ত", combiner.combiningStateFeedback.toString())

        val first = combiner.processEvent(ArrayList(), deleteEvent())
        assertTrue(first.isConsumed)
        assertEquals("ক", combiner.combiningStateFeedback.toString())

        val second = combiner.processEvent(ArrayList(), deleteEvent())
        assertEquals("", combiner.combiningStateFeedback.toString())
        assertEquals(KeyCode.DELETE, second.nextEvent?.keyCode)
    }
}
