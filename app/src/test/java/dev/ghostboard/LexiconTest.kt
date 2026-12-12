package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LexiconTest {
    private val lex = Lexicon(
        Lexicon.parse(File("src/main/assets/words_en.txt").readText()),
        Lexicon.parsePairs(File("src/main/assets/pairs_en.txt").readText()),
    )

    @Test fun fixesCommonTypos() {
        assertEquals("the", lex.correct("teh"))
        assertTrue("the" in lex.alternatives("teh"))
        assertTrue("hello" !in lex.alternatives("hello"))
        // Gentle: one slip is still fixed, but words two slips away are left alone.
        assertEquals("because", lex.correct("becuase", null, twoSlips = true))
        assertEquals("hello", lex.correct("hrllo", null, twoSlips = false))
        assertEquals("definitely", lex.correct("definately", null, twoSlips = false))  // one slip
        assertEquals("because", lex.correct("bxcuase", null, twoSlips = true))        // two slips
        assertNull(lex.correct("bxcuase", null, twoSlips = false))
        assertEquals("receive", lex.correct("recieve"))
        assertEquals("because", lex.correct("becuase"))
        assertEquals("hello", lex.correct("hrllo"))       // r is next to e
        assertEquals("definitely", lex.correct("definately"))
    }

    @Test fun keepsCaseAndContractions() {
        assertEquals("The", lex.correct("Teh"))
        assertEquals("don't", lex.correct("dont"))
        assertEquals("I'm", lex.correct("im"))
        assertEquals("I", lex.correct("i"))
    }

    @Test fun leavesGoodWordsAlone() {
        assertNull(lex.correct("hello"))
        assertNull(lex.correct("ok"))
        assertNull(lex.correct("iPhone"))
        assertNull(lex.correct("abc123"))
    }

    @Test fun learnedWordsAreNotCorrected() {
        val l = Lexicon(mapOf("the" to 100L))
        assertEquals("the", l.correct("thw"))
        l.learn(null, "thw")
        assertNull(l.correct("thw"))
    }

    @Test fun completesAndPredicts() {
        assertTrue(lex.complete("tom", null).contains("tomorrow"))
        val l = Lexicon(mapOf("you" to 10L, "the" to 9L, "soon" to 1L))
        repeat(3) { l.learn("see", "you") }
        l.learn("you", "soon")
        assertEquals("you", l.predict("see")[0])
        assertEquals("soon", l.predict("you")[0])
    }

    @Test fun roundTripsUserData() {
        val l = Lexicon(emptyMap())
        l.learn("good", "morning")
        val r = Lexicon(emptyMap()).apply { restore(l.dumpUser(), l.dumpPairs()) }
        assertEquals(1, r.pairs["good"]?.get("morning"))
        assertEquals(1, r.user["morning"])
    }

    @Test fun bundledPairsPredictFromDayOne() {
        assertEquals("to", lex.predict("want")[0])
        assertEquals("you", lex.predict("thank")[0])
        assertEquals("I", lex.predict(null)[0])          // sentence start
        assertEquals("you", lex.complete("y", "see")[0])  // context steers completion
    }

    @Test fun yourHabitsBeatBundledPairs() {
        val l = Lexicon(mapOf("to" to 10L, "pizza" to 1L), mapOf("want" to listOf("to" to 500)))
        assertEquals("to", l.predict("want")[0])
        l.learn("want", "pizza")
        assertEquals("pizza", l.predict("want")[0])
    }

    @Test fun unusedWordsAreForgotten() {
        val l = Lexicon(mapOf("the" to 10L))
        l.learn("want", "zorblax", day = 100)
        l.learn(null, "quux", day = 160)
        l.forget(30, day = 170)
        assertTrue("zorblax" !in l.user && "quux" in l.user)
        assertTrue(l.pairs["want"] == null)               // its pairs go too
        val back = Lexicon(mapOf("the" to 10L)).apply { restore(l.dumpUser(), l.dumpPairs()) }
        assertEquals(160, back.seen["quux"])               // the day survives a save
    }
}
