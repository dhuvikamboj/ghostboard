package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class SwipeTest {
    private val lex = Lexicon(
        Lexicon.parse(File("src/main/assets/words_en.txt").readText()),
        Lexicon.parsePairs(File("src/main/assets/pairs_en.txt").readText()),
    )

    // Staggered QWERTY, 100 px keys, like the real layout.
    private val keys: Map<Char, Swipe.P> = buildMap {
        listOf("qwertyuiop" to 0f, "asdfghjkl" to 50f, "zxcvbnm" to 150f).forEachIndexed { r, (row, off) ->
            row.forEachIndexed { c, ch -> put(ch, Swipe.P(off + c * 100f + 50f, r * 120f + 60f)) }
        }
    }

    /** A sloppy finger: corners cut, wobble, and the path starts and ends off-center. */
    private fun swipe(word: String, seed: Int): List<Swipe.P> {
        val rnd = Random(seed)
        val corners = word.map { keys.getValue(it) }.map { Swipe.P(it.x + rnd.nextInt(-30, 30), it.y + rnd.nextInt(-30, 30)) }
        return Swipe.resample(corners, 60).map { Swipe.P(it.x + rnd.nextInt(-12, 12), it.y + rnd.nextInt(-12, 12)) }
    }

    private fun decode(path: List<Swipe.P>, prev: String? = null) = Swipe.decode(path, keys, lex.vocab(), { lex.prior(it, prev) })

    @Test fun decodesSloppySwipes() {
        val words = listOf("hello", "the", "keyboard", "quick", "ghost", "privacy", "tomorrow", "about", "people", "thanks")
        val runs = words.flatMap { w -> (1..5).map { seed -> w to decode(swipe(w, seed)) } }
        val top1 = runs.count { (w, out) -> out.firstOrNull() == w }
        assertTrue("top-1 $top1/${runs.size}", top1 >= runs.size * 0.9)
        val lost = runs.filter { (w, out) -> w !in out }
        assertTrue("not even an alternative: $lost", lost.isEmpty())
    }

    @Test fun offersAlternatives() {
        val out = decode(swipe("for", 3))
        assertEquals("for", out[0])
        assertTrue(out.size > 1)
    }

    @Test fun contextPicksBetweenLookalikes() {
        // "to" and "too" draw the same line; after "want", "to" wins.
        assertEquals("to", decode(swipe("to", 1), prev = "want")[0])
    }

    @Test fun resampleKeepsEnds() {
        val r = Swipe.resample(listOf(Swipe.P(0f, 0f), Swipe.P(10f, 0f), Swipe.P(10f, 10f)), 5)
        assertEquals(Swipe.P(0f, 0f), r.first())
        assertEquals(Swipe.P(10f, 10f), r.last())
        assertEquals(Swipe.P(10f, 0f), r[2])
    }
}
