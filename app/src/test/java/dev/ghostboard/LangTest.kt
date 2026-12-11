package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LangTest {
    @Test fun indicRowsLineUpWithShiftRows() {
        for (l in Langs.ALL) {
            val r = l.rows ?: continue
            assertEquals(l.id, r.map { it.length }, l.shiftRows!!.map { it.length })
        }
        assertEquals("औ", Langs.SHIFTED["ौ"])
        assertEquals("ਸ਼", Langs.SHIFTED["ਸ"])  // ਸ਼ is one code point
    }

    @Test fun vowelSignsArePartOfWords() {
        assertTrue("की".all { it.wordChar() })
        assertEquals("नहीं", "नहीं,".trimEnd { !it.wordChar() })
    }

    @Test fun hindiCompletesAndCorrects() {
        val l = Lexicon(mapOf("नहीं" to 100L, "नहा" to 5L, "क्या" to 80L))
        assertEquals("नहीं", l.complete("नह", null).first())
        assertEquals("क्या", l.correct("क्यो"))
        l.learn(null, "हमारी")
        assertTrue(l.known("हमारी"))
    }

    @Test fun englishStillCorrects() = assertEquals("hello", Lexicon(mapOf("hello" to 100L, "2nd" to 5L)).correct("helo"))
}
