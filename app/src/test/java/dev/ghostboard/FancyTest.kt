package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Test

class FancyTest {
    @Test fun cyclesThroughEveryStyleAndBack() {
        var s = "Hi 2"
        val seen = mutableListOf<String>()
        repeat(Fancy.STYLES.size) { s = Fancy.next(s); seen += s }
        assertEquals("𝐇𝐢 𝟐", seen[0])
        assertEquals("H̶i̶ 2̶", seen[5])
        assertEquals("ʜɪ 2", seen[6])
        assertEquals("hi 2", Fancy.next(s))
        seen.dropLast(1).forEach { assertEquals("Hi 2", Fancy.plain(it)) }
    }
}
