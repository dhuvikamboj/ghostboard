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

    @Test fun moreStyles() {
        assertEquals("ｈｉ！\u3000２", Silly.wide("hi! 2"))
        assertEquals("ⓗⓘ ⒽⒾ ⓪①⑨", Silly.bubble("hi HI 019"))
        assertEquals("ᵗⁱⁿʸ q²", Silly.tiny("Tiny q2"))
        assertEquals("🅾🅺!", Silly.blocks("ok!"))
        val g = Silly.glitch("ab c")
        assertEquals(g, Silly.glitch("ab c"))  // same text, same glitch
        assertEquals("ab c", g.filter { it.code !in 0x0300..0x036F })
    }

    @Test fun together() {
        fun d(y: Int, m: Int, day: Int) = java.time.LocalDate.of(y, m, day)
        assertEquals("3 years, 2 months, 5 days together ❤️", Love.together(d(2021, 3, 10), d(2024, 5, 15)))
        assertEquals("1 year together ❤️", Love.together(d(2023, 5, 15), d(2024, 5, 15)))
        assertEquals("Together from today ❤️", Love.together(d(2024, 5, 15), d(2024, 5, 15)))
        assertEquals("3 days together ❤️", Love.together(d(2024, 5, 12), d(2024, 5, 15)))
        assertEquals("362 days until our 1st anniversary ❤️", Love.anniversary(d(2024, 5, 12), d(2024, 5, 15)))
        assertEquals("Our first anniversary is 15 May 2025 ❤️", Love.anniversary(d(2024, 5, 15), d(2024, 5, 15)))
        assertEquals(5L, Love.daysToAnniversary(d(2020, 5, 20), d(2024, 5, 15)))
        assertEquals(0L, Love.daysToAnniversary(d(2020, 5, 15), d(2024, 5, 15)))
        assertEquals(364L, Love.daysToAnniversary(d(2020, 5, 14), d(2024, 5, 15)))  // just passed: next year
        assertEquals(0L, Love.daysToAnniversary(d(2020, 2, 29), d(2023, 2, 28)))   // leap-day couples celebrate on the 28th
        assertEquals("5 days until our 4th anniversary ❤️", Love.anniversary(d(2020, 5, 20), d(2024, 5, 15)))
        assertEquals("Happy 1st anniversary! 🎉", Love.anniversary(d(2023, 5, 15), d(2024, 5, 15)))
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd"),
            listOf(1, 2, 3, 4, 11, 12, 13, 21, 22).map(Love::ordinal))
    }

    @Test fun emojiWordSearch() {
        assertTrue("🐱" in EmojiWords.starting("ca"))
        assertTrue("🎂" in EmojiWords.starting("birth"))
        assertTrue(EmojiWords.starting("zzz").isEmpty())
    }
}
