package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalcTest {
    private fun calc(s: String) = Calc.eval(s)?.let(Calc::fmt)

    @Test fun arithmetic() {
        assertEquals("51", calc("12*4+3"))
        assertEquals("20", calc("(2+3)x4"))
        assertEquals("-4", calc("-2^2"))
        assertEquals("30", calc("200*15%"))
        assertEquals("0.3333333333", calc("1/3"))
        assertEquals("0.3", calc("0.1+0.2"))
    }

    @Test fun notASum() {
        assertNull(calc(""))
        assertNull(calc("hello"))
        assertNull(calc("2+"))
        assertNull(calc("1/0"))
    }

    @Test fun units() {
        assertEquals("3.11 mi", Calc.convert("5km"))
        assertEquals("212°F", Calc.convert("100c"))
        assertEquals("1.83 m", Calc.convert("6ft"))
        assertNull(Calc.convert("5x"))
        assertNull(Calc.convert("km"))
    }

    @Test fun caseCycles() {
        assertEquals("Hello World", nextCase("hello world"))
        assertEquals("HELLO WORLD", nextCase("Hello World"))
        assertEquals("hello world", nextCase("HELLO WORLD"))
        assertEquals("hello wORLD".lowercase(), nextCase("hello wORLD"))
    }
}
