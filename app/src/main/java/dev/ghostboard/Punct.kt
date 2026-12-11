package dev.ghostboard

/** Smart punctuation for finished words: -- to —, ... to …, and curly quotes. Pure, unit-tested. */
object Punct {
    /** Typing one of these at the start of a word inserts the pair, cursor in between. */
    val OPEN = mapOf("(" to ")", "[" to "]", "{" to "}", "\"" to "”")
    const val CLOSE = ")]}”"

    fun fix(w: String): String {
        if ("://" in w || "www." in w) return w
        val s = w.replace("...", "…").replace("--", "—")
        return buildString {
            for ((i, ch) in s.withIndex()) append(when (ch) {
                '\'' -> if (i > 0 && s[i - 1].isLetterOrDigit()) '’' else '‘'
                '"' -> if (i == 0 || s[i - 1].isWhitespace() || s[i - 1] in "([{") '“' else '”'
                else -> ch
            })
        }
    }
}
