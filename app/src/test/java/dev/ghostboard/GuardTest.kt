package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GuardTest {
    @Test fun cards() {
        assertEquals("card number", Guard.scan("pay to 4111111111111111")?.kind)
        assertEquals(Guard.Hit("card number", 19), Guard.scan("it's 4111 1111 1111 1111"))
        assertEquals("card number", Guard.scan("5500-0000-0000-0004")?.kind)
        assertNull(Guard.scan("4111111111111112")) // fails Luhn
    }

    @Test fun otp() {
        assertEquals(Guard.Hit("one-time code", 6), Guard.scan("the code is 492817"))
        assertNull(Guard.scan("back in 2026"))
    }

    @Test fun password() {
        assertEquals("password", Guard.scan("mine is Hunter2!secret")?.kind)
        assertNull(Guard.scan("Hello World! How are you"))
    }

    @Test fun normalText() {
        assertNull(Guard.scan("see you at 7 tomorrow"))
        assertNull(Guard.scan(""))
    }
}
