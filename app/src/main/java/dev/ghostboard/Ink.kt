package dev.ghostboard

/**
 * Hidden ink: a secret carried inside ordinary text as invisible characters, 2 bits each, between two U+2063
 * markers, placed after the cover text's first word. Pure, unit-tested.
 * ponytail: some apps strip zero-width characters; then the ink is simply lost (the cover text still arrives).
 */
object Ink {
    private const val MARK = '⁣'
    private const val DIGITS = "​‌‍⁢"  // 00 01 10 11
    private val FIND = Regex("$MARK([$DIGITS]+)$MARK")

    /** [cover] with [secret] hidden in it. */
    fun hide(cover: String, secret: String): String {
        val ink = buildString {
            append(MARK)
            for (b in secret.toByteArray()) for (shift in intArrayOf(6, 4, 2, 0)) append(DIGITS[(b.toInt() shr shift) and 3])
            append(MARK)
        }
        val at = cover.indexOf(' ').let { if (it < 0) cover.length else it }
        return cover.substring(0, at) + ink + cover.substring(at)
    }

    /** The hidden secret in [text], or null. */
    fun find(text: String): String? {
        val d = FIND.find(text)?.groupValues?.get(1) ?: return null
        if (d.length % 4 != 0) return null
        val bytes = ByteArray(d.length / 4) { i ->
            (0 until 4).fold(0) { acc, k -> (acc shl 2) or DIGITS.indexOf(d[i * 4 + k]) }.toByte()
        }
        return String(bytes)
    }

    /** [text] without its ink. */
    fun strip(text: String) = FIND.replace(text, "")
}
