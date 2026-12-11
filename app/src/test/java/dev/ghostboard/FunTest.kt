package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FunTest {
    @Test fun redactsDetails() {
        val src = "Call me on +91 98765 43210 or mail priya.s@gmail.com. My name is Priya Sharma, PIN 4821."
        val r = Redact.apply(src)
        assertFalse(r.contains("98765")); assertFalse(r.contains("gmail")); assertFalse(r.contains("Priya")); assertFalse(r.contains("4821"))
        assertTrue(r.startsWith("Call me on ")); assertTrue(r.contains("My name is "))
        assertEquals(src.length, r.length)
    }

    @Test fun keepsOrdinaryWords() {
        assertEquals("Hello. See you Monday and send it to me", Redact.apply("Hello. See you Monday and send it to me"))
        assertEquals("Meet █████ at 5", Redact.apply("Meet Rahul at 5"))
        assertEquals("Mail █████████████████. Ask ████ in ██████.", Redact.apply("Mail priya.s@gmail.com. Ask John in London."))
    }

    @Test fun silly() {
        assertEquals("hElLo, WoRlD", Silly.mock("hello, world"))
        assertEquals("hewwo nyice uwu", Silly.uwu("hello nice"))
        assertEquals("👻 olleh", Silly.reverse("hello 👻"))
        assertEquals("¡ᴉɥ", Silly.upsideDown("hi!"))
    }

    @Test fun emojiWords() {
        assertEquals("🍕", EmojiWords.forWord("Pizza"))
        assertEquals("☕", EmojiWords.forWord("chai"))
        assertEquals(null, EmojiWords.forWord("the"))
    }
}
