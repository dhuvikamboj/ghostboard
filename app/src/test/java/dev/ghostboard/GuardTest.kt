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

    @Test fun ids() {
        assertEquals("Social Security number", Guard.scan("my ssn is 123-45-6789")?.kind)
        assertEquals("Aadhaar number", Guard.scan("aadhaar 2341 2341 2346")?.kind)
        assertNull(Guard.scan("234123412345"))                 // fails Verhoeff
        assertEquals("PAN number", Guard.scan("pan ABCDE1234F")?.kind)
        assertEquals("National Insurance number", Guard.scan("NI is AB123456C")?.kind)
    }

    @Test fun bankAndKeys() {
        assertEquals(Guard.Hit("bank account (IBAN)", 27), Guard.scan("send to GB82 WEST 1234 5698 7654 32"))
        assertEquals("bank account (IBAN)", Guard.scan("DE89370400440532013000")?.kind)
        assertNull(Guard.scan("DE89370400440532013001"))       // fails mod-97
        assertEquals("secret key", Guard.scan("key: sk-ant-api03-abcdefghijklmnopqrstuvwxyz")?.kind)
        assertEquals("secret key", Guard.scan("ghp_abcdefghijklmnopqrstuvwxyz0123456789")?.kind)
        assertEquals("secret key", Guard.scan("AKIAIOSFODNN7EXAMPLE")?.kind)
    }

    @Test fun addresses() {
        assertEquals(Guard.Hit("street address", 16), Guard.scan("I live at 221 Baker Street"))
        assertEquals("street address", Guard.scan("come to 12 Oak Tree Way")?.kind)
        assertNull(Guard.scan("I have 2 cats on the way"))
    }

    @Test fun masksSecretsInsideText() {
        assertEquals("card •••• •••• •••• 1111 thanks", Guard.mask("card 4111 1111 1111 1111 thanks"))
        assertEquals("code •••••• ok", Guard.mask("code 123456 ok"))
        assertEquals("see you at 5", Guard.mask("see you at 5"))
    }
}
