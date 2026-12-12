package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class UtilsTest {
    private fun op(name: String) = Utils.LINE_OPS.first { it.first == name }.second

    @Test fun lineTools() {
        assertEquals("apple\nbanana\nCherry", op("Sort A–Z")("banana\nCherry\napple"))
        assertEquals("1. milk\n2. eggs", op("Number")("• milk\n\neggs"))
        assertEquals("• milk\n• eggs", op("Bullets")("1. milk\neggs"))
        assertEquals("a\nb", op("Dedupe")("a\nb\nA "))
        assertEquals("a b", op("Join")(" a \n\n b"))
        assertEquals("x\ny\nz", op("Split")("x, y;z"))
        assertEquals("c\nb\na", op("Reverse")("a\nb\nc"))
    }

    @Test fun stopwatchFormat() {
        assertEquals("00:00.00", Utils.stopwatch(0))
        assertEquals("01:23.45", Utils.stopwatch(83_450))
        assertEquals("1:02:03.45", Utils.stopwatch(3_723_450))
        assertEquals("00:00.00", Utils.stopwatch(-5))
    }

    @Test fun textStats() {
        val s = Utils.stats("Hello there. Hello again!\n\nNew para here.")
        assertTrue(s, s.startsWith("7 words"))
        assertTrue(s, "3 sentences · 2 paragraphs" in s)
        assertTrue(s, "hello ×2" in s)
    }

    @Test fun tipSplit() {
        assertEquals(listOf("1,240 + 10% = 1,364, 454.67 each for 3"), Utils.tip("1240 10 3"))
        assertEquals(5, Utils.tip("500")!!.size)
        assertEquals("500", Utils.tip("500")!![0])
        assertNull(Utils.tip("lots"))
    }

    @Test fun converter() {
        val km = Utils.convert("5 km")!!
        assertTrue(km.toString(), "3.10686 mi" in km && "5000 m" in km)
        assertTrue(Utils.convert("100c")!!.contains("212°F"))
        assertTrue(Utils.convert("1 GB")!!.contains("1000 MB"))
        assertTrue(Utils.convert("90 min")!!.contains("1.5 h"))
        assertNull(Utils.convert("5 bananas"))
        val m = Utils.money("100 usd to inr")!!
        assertEquals("USD", m.from); assertNull(m.rate)
        assertEquals("100 USD = 8,320 INR", Utils.money("100 usd inr at 83.2")!!.let { it.at(it.rate!!) })
    }

    @Test fun worldClock() {
        val now = ZonedDateTime.of(2026, 12, 12, 18, 30, 0, 0, ZoneId.of("Asia/Kolkata"))
        assertEquals(listOf("1:00 pm in London"), Utils.clock("london", now))
        assertEquals(20, Utils.clock("", now)!!.size)
        val c = Utils.clock("5pm PST", now)!!
        assertEquals("5:00 pm PST = 6:30 am tomorrow your time", c[0])
        assertTrue(c.toString(), c.any { it.endsWith("1:00 am tomorrow in London") })
        assertNull(Utils.clock("5pm narnia", now))
    }

    @Test fun colours() {
        assertEquals(listOf("#FF8800", "rgb(255, 136, 0)", "hsl(32, 100%, 50%)"), Utils.colorFormats(0xFF8800))
        assertEquals(0xFF8800, Utils.parseHex("#f80"))
        assertNull(Utils.parseHex("#zz0000"))
    }

    @Test fun randomTools() {
        val r = java.util.Random(1)
        repeat(50) { assertTrue(Utils.number("5-7", r)!!.toInt() in 5..7) }
        assertEquals(listOf("pizza", "dosa", "biryani"), Utils.items("pizza, dosa ,biryani"))
        assertEquals(listOf("a", "b"), Utils.items("• a\n• b"))
        assertEquals(setOf("a", "b", "c"), Utils.shuffle("a\nb\nc", r).split('\n').toSet())
    }
}
