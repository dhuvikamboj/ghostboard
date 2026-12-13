package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocsTest {
    private val text = """
        The lease runs for twelve months from 1 March.

        Rent is 900 dollars a month, due on the first. Late payments add a 5 percent fee.

        Either side must give sixty days notice before ending the lease. Notice must be in writing.

        The tenant keeps the garden tidy and may not keep pets without the landlord's consent.
    """.trimIndent()

    @Test fun searchFindsTheRightPiece() {
        val pieces = Docs.chunks("lease.txt", text, size = 120)
        assertTrue(pieces.size >= 3)
        assertTrue("notice" in Docs.search("how much notice to end the lease?", pieces).first().text)
        assertTrue("pets" in Docs.search("can I keep a pet", pieces).first().text)  // pet vs pets
        assertTrue("Rent" in Docs.search("what is the rent", pieces).first().text)
    }

    @Test fun noSharedWordMeansNoAnswer() {
        assertTrue(Docs.search("quantum chromodynamics", Docs.chunks("a", text)).isEmpty())
        assertTrue(Docs.search("the and of", Docs.chunks("a", text)).isEmpty())  // only stop words
    }

    @Test fun chunksStayShortAndKeepTheSource() {
        val long = "word ".repeat(400)
        val c = Docs.chunks("big.md", long, size = 500)
        assertTrue(c.size >= 4 && c.all { it.text.length <= 500 && it.source == "big.md" })
    }

    @Test fun decodeRejectsBinary() {
        assertNotNull(Docs.decode("hello\nworld".toByteArray()))
        assertNull(Docs.decode(byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x00, 0x01, 0x02)))  // %PDF + NUL
        assertNull(Docs.decode(ByteArray(0)))
        assertEquals(Docs.MAX_CHARS, Docs.decode("x".repeat(Docs.MAX_CHARS + 50).toByteArray())!!.length)
    }
}
