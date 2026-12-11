package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Test

class PunctTest {
    @Test fun fixes() {
        assertEquals("don’t", Punct.fix("don't"))
        assertEquals("wait…", Punct.fix("wait..."))
        assertEquals("—", Punct.fix("--"))
        assertEquals("“hi”", Punct.fix("\"hi\""))
        assertEquals("https://a.b/c--d", Punct.fix("https://a.b/c--d"))
    }
}
