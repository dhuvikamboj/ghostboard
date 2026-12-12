package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class QrTest {
    val samples = listOf(
        "hi", "https://github.com/dhuvikamboj/ghostboard", "Meet me at 7 ❤️ नमस्ते",
        "x".repeat(300), "y".repeat(1200), (1..400).joinToString(" "),
    )

    @Test fun sizes() {
        assertEquals(21, Qr.encode("hi")!!.size)          // version 1
        assertEquals(25, Qr.encode("x".repeat(20))!!.size) // version 2 holds 26 bytes at M
        assertNull(Qr.encode("z".repeat(3000)))
    }

    // Writes each code as rows of 0/1 so a real QR reader can check it (scratch: qr-check.swift).
    @Test fun dump() {
        val dir = File("build/qr").apply { mkdirs() }
        samples.forEachIndexed { i, s ->
            File(dir, "$i.txt").writeText(Qr.encode(s)!!.joinToString("\n") { r -> r.joinToString("") { if (it) "1" else "0" } })
            File(dir, "$i.want").writeText(s)
        }
    }
}
