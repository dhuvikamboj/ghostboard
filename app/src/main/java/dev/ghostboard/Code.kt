package dev.ghostboard

import java.security.MessageDigest

/**
 * Our code: letters and digits shifted by a stream drawn from your shared key, so a message still looks like words
 * ("meet me" -> "qhbx zr") but reads as nonsense without the key. Spaces, punctuation, emoji and other scripts stay.
 * ponytail: a keyed Vigenère with no nonce: the same message gives the same code, so it's a fun secret language,
 * not encryption. Seal is for real secrets.
 */
object Code {
    fun encode(t: String, key: String) = shift(t, key, 1)
    fun decode(t: String, key: String) = shift(t, key, -1)

    private fun shift(t: String, key: String, dir: Int): String {
        val blocks = HashMap<Int, ByteArray>()
        fun k(i: Int) = blocks.getOrPut(i / 32) { MessageDigest.getInstance("SHA-256").digest("$key:${i / 32}".toByteArray()) }[i % 32].toInt() and 0xFF
        var n = 0
        return buildString {
            for (ch in t) {
                val (base, size) = when (ch) { in 'a'..'z' -> 'a' to 26; in 'A'..'Z' -> 'A' to 26; in '0'..'9' -> '0' to 10; else -> null to 0 }
                if (base == null) { append(ch); continue }
                append(base + (((ch - base) + dir * (k(n++) % size)) % size + size) % size)
            }
        }
    }
}
