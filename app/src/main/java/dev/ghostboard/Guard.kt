package dev.ghostboard

/** Spots secrets about to be typed into a normal text field. Pure, no Android deps, unit-tested. */
object Guard {
    /** [len] = how many trailing chars of the scanned text belong to the secret (for "Erase"). */
    data class Hit(val kind: String, val len: Int)

    private val digitRun = Regex("[0-9][0-9 -]*$")

    fun scan(text: String): Hit? {
        // ponytail: leftmost trailing digit run only; "call 12 4111..." misses. Try every suffix if it matters.
        digitRun.find(text)?.value?.let { run ->
            val d = run.filter(Char::isDigit)
            if (d.length in 13..19 && luhn(d)) return Hit("card number", run.length)
        }
        val w = text.takeLastWhile { !it.isWhitespace() }
        if (w.length == 6 && w.all(Char::isDigit)) return Hit("one-time code", 6)
        if (w.length >= 10 && w.any(Char::isLowerCase) && w.any(Char::isUpperCase) &&
            w.any(Char::isDigit) && w.any { !it.isLetterOrDigit() }) return Hit("password", w.length)
        return null
    }

    fun luhn(d: String): Boolean = d.reversed().mapIndexed { i, c ->
        val n = c - '0'
        if (i % 2 == 1) (n * 2).let { if (it > 9) it - 9 else it } else n
    }.sum() % 10 == 0
}
