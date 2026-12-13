package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolsTest {
    @Test fun parsesTheModelsJson() {
        val c = Tools.parse("""{"tool":"calc","arg":"4860/6*1.12"}""")!!
        assertEquals("calc", c.tool); assertEquals("4860/6*1.12", c.arg)
        assertEquals("", Tools.parse("""{"tool":"answer","arg":""}""")!!.arg)
        assertNull(Tools.parse("sure, I will calculate that"))
    }

    @Test fun toolsRun() {
        assertEquals("907.2", Tools.run(Tools.Call("calc", "4860/6*1.12")))
        assertNull(Tools.run(Tools.Call("calc", "hello")))
        assertNotNull(Tools.run(Tools.Call("convert", "5 km")))
        assertTrue(Tools.run(Tools.Call("date", "today+30d"))!!.isNotEmpty())
        assertTrue(Tools.run(Tools.Call("random", "d6"))!!.toInt() in 1..6)
        assertNotNull(Tools.run(Tools.Call("tip", "1240 10 3")))
        assertNull(Tools.run(Tools.Call("rm", "-rf")))  // unknown tools do nothing
    }

    @Test fun searchReadsTheGivenPieces() {
        val p = listOf(Docs.Chunk("lease.txt", "Rent is 900 dollars a month."), Docs.Chunk("lease.txt", "The garden must be tidy."))
        assertTrue("900" in Tools.run(Tools.Call("search", "how much rent"), { p })!!)
        assertNull(Tools.run(Tools.Call("search", "spaceship"), { p }))
    }

    @Test fun grammarListsEveryTool() {
        assertTrue(listOf("calc", "convert", "date", "clock", "tip", "random", "search", "answer").all { "\"$it\"" in Tools.GRAMMAR })
    }
}
