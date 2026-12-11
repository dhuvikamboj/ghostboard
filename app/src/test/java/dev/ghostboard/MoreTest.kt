package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Random

class MoreTest {
    @Test fun hiddenInk() {
        val t = Ink.hide("See you at the cafe", "meet at 7, बाहर 🙂")
        assertTrue(t.startsWith("See")); assertTrue(t.endsWith(" you at the cafe"))
        assertEquals("See you at the cafe", Ink.strip(t))
        assertEquals("meet at 7, बाहर 🙂", Ink.find("fwd: $t"))
        assertNull(Ink.find("See you at the cafe"))
        val box = Seal.seal("secret", "pw")
        assertEquals("secret", Seal.open(Seal.find(Ink.find(Ink.hide("hi", box))!!)!!, "pw"))
    }

    @Test fun phishing() {
        assertNotNull(Clean.phish("https://paypa1.com/login"))
        assertNotNull(Clean.phish("http://paypal.com-secure.io/x"))
        assertNotNull(Clean.phish("www.g00gle.com"))
        assertNotNull(Clean.phish("https://xn--pypal-4ve.com"))
        assertNotNull(Clean.phish("https://аpple.com"))  // Cyrillic а
        assertNotNull(Clean.phish("http://192.168.4.20/bank"))
        assertNull(Clean.phish("https://www.paypal.com/signin"))
        assertNull(Clean.phish("https://accounts.google.com"))
        assertNull(Clean.phish("https://example.com/paypal-guide"))
        assertEquals("paypa1.com/login", Clean.phishIn("log in at paypa1.com/login now")?.first)
        assertNull(Clean.phishIn("see you at 5. ok.bye"))
    }

    @Test fun expiringSeal() {
        val box = Seal.find(Seal.seal("bye", "pw", expires = 1000))!!
        assertEquals(1000L, Seal.expiry(box))
        assertEquals("bye", Seal.open(box, "pw", now = 999))
        assertNull(Seal.open(box, "pw", now = 1000))
        val forever = Seal.find(Seal.seal("hi", "pw"))!!
        assertEquals(0L, Seal.expiry(forever)); assertEquals("hi", Seal.open(forever, "pw"))
        // The expiry can't be edited: it's authenticated with the message.
        val b = java.util.Base64.getDecoder().decode(box); b[8] = (b[8] + 1).toByte()
        assertNull(Seal.open(java.util.Base64.getEncoder().encodeToString(b), "pw", now = 0))
    }

    @Test fun passphrase() {
        val p = Seal.passphrase(listOf("apple", "river", "stone"), 5)
        assertEquals(5, p.split('-').size); assertTrue(p.split('-').all { it in setOf("apple", "river", "stone") })
    }

    @Test fun dateMath() {
        val d = LocalDate.of(2026, 12, 11)  // a Friday
        assertEquals("Fri, 11 Dec 2026", Calc.date("today", d))
        assertEquals("Sun, 10 Jan 2027", Calc.date("today+30d", d))
        assertEquals("Fri, 25 Dec 2026", Calc.date("+2w", d))
        assertEquals("Wed, 11 Nov 2026", Calc.date("-1m", d))
        assertEquals("in 14 days (Fri)", Calc.date("dec25", d))
        assertEquals("in 14 days (Fri)", Calc.date("25december", d))
        assertEquals("tomorrow (Sat)", Calc.date("2026-12-12", d))
        assertEquals("in 51 days (Sun)", Calc.date("jan31", d))  // next year's
        assertEquals("10 days ago (Tue)", Calc.date("2026-12-01", d))
        assertNull(Calc.date("hello", d)); assertNull(Calc.date("feb30", d))
    }

    @Test fun dice() {
        val r = Random(1)
        assertTrue(Calc.roll("coin", r) in setOf("heads", "tails"))
        assertTrue(Calc.roll("d6", r)!!.toInt() in 1..6)
        assertTrue(Calc.roll("2d20", r)!!.matches(Regex("""\d+ \(\d+\+\d+\)""")))
        assertTrue(Calc.roll("pizza,dosa,biryani", r) in setOf("pizza", "dosa", "biryani"))
        assertNull(Calc.roll("1,2", r)); assertNull(Calc.roll("hello", r)); assertNull(Calc.roll("d1", r))
    }

    @Test fun morseAndBraille() {
        assertEquals("···· ·· / −·−·−−", Silly.morse("Hi !"))
        assertEquals("⠓⠊ ⠼⠁⠃", Silly.braille("Hi 12"))
        assertEquals("⠼⠁⠰⠁", Silly.braille("1a"))
    }
}
