package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SealTest {
    @Test fun roundTrip() {
        val box = Seal.seal("meet at 7 🌙", "correct horse")
        assertTrue(box.startsWith("🔒ghost:"))
        assertEquals("meet at 7 🌙", Seal.open(Seal.find("they said: $box ok")!!, "correct horse"))
    }

    @Test fun wrongPassphraseOrTamperingFails() {
        val b = Seal.find(Seal.seal("hi", "pw"))!!
        assertNull(Seal.open(b, "pW"))
        val flipped = b.substring(0, 50) + (if (b[50] == 'A') 'B' else 'A') + b.substring(51)
        assertNull(Seal.open(flipped, "pw"))
    }

    @Test fun sameMessageSealsDifferently() = assertNotEquals(Seal.seal("x", "p"), Seal.seal("x", "p"))

    @Test fun passwordsHaveEveryKind() = repeat(50) {
        val p = Seal.password()
        assertEquals(20, p.length)
        assertTrue(p.any(Char::isUpperCase) && p.any(Char::isLowerCase) && p.any(Char::isDigit) && p.any { !it.isLetterOrDigit() })
        assertTrue(p.none { it in "0O1lI" })
    }
}
