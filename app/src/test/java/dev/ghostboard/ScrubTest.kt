package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrubTest {
    private val known = setOf("so", "cool", "good", "please")

    @Test fun habits() {
        assertEquals("do not", Scrub.word("don't"))
        assertEquals("Do not", Scrub.word("Don't"))
        assertEquals("I am", Scrub.word("i'm"))
        assertEquals("color", Scrub.word("colour"))
        assertEquals("Realize", Scrub.word("Realise"))
        assertEquals("wow!", Scrub.word("wow!!!"))
        assertEquals("what?", Scrub.word("what?!?"))
        assertEquals("wait...", Scrub.word("wait…"))
        assertEquals("hmm...", Scrub.word("hmm....."))
    }

    @Test fun stretchedWords() {
        assertEquals("so", Scrub.word("soooo") { it in known })
        assertEquals("good", Scrub.word("goooood") { it in known })
        assertEquals("please!", Scrub.word("pleeeease!") { it in known })
    }

    @Test fun skinTonesRemoved() {
        assertEquals("👍", Scrub.word("👍🏽"))
    }

    @Test fun plainWordsUntouched() {
        assertEquals("hello,", Scrub.word("hello,"))
        assertEquals("Ghostboard", Scrub.word("Ghostboard"))
    }
}
