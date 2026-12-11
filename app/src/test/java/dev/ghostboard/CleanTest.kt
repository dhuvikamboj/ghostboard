package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Test

class CleanTest {
    @Test fun stripsTrackers() {
        assertEquals("see https://example.com/a?id=7 now",
            Clean.links("see https://example.com/a?utm_source=x&id=7&fbclid=abc now"))
        assertEquals("https://youtu.be/dQw4w9WgXcQ", Clean.links("https://youtu.be/dQw4w9WgXcQ?si=Zx9_k2"))
        assertEquals("www.shop.com/p#reviews", Clean.links("www.shop.com/p?gclid=1&utm_medium=cpc#reviews"))
    }

    @Test fun leavesRealParameters() {
        val u = "https://www.google.com/search?q=ghost+keyboard&hl=en"
        assertEquals(u, Clean.links(u))
        assertEquals("no links here", Clean.links("no links here"))
    }

    @Test fun removesInvisibleCharacters() {
        val (t, n) = Clean.hidden("con\u200Bfiden\u200Ctial\uFEFF memo")
        assertEquals("confidential memo", t)
        assertEquals(3, n)
    }

    @Test fun fixesLookalikesOnlyInLatinWords() {
        assertEquals("paypal" to 2, Clean.hidden("pаypаl"))       // Cyrillic а
        assertEquals("привет" to 0, Clean.hidden("привет"))       // real Russian stays
        assertEquals("hello" to 0, Clean.hidden("hello"))
    }
}
