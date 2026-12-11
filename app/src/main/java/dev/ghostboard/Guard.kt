package dev.ghostboard

/** Spots secrets about to be typed into a normal text field. Pure, no Android deps, unit-tested. */
object Guard {
    /** [len] = how many trailing chars of the scanned text belong to the secret (for "Erase"). */
    data class Hit(val kind: String, val len: Int)

    private val digitRun = Regex("[0-9][0-9 -]*$")
    private val ssn = Regex("\\b\\d{3}-\\d{2}-\\d{4}$")
    private val iban = Regex("\\b[A-Za-z]{2}\\d{2}(?: ?[A-Za-z0-9]){11,30}$")
    private val pan = Regex("\\b[A-Z]{5}\\d{4}[A-Z]$")                 // India PAN
    private val nino = Regex("\\b[A-CEGHJ-PR-TW-Z]{2} ?\\d{2} ?\\d{2} ?\\d{2} ?[A-D]$")  // UK National Insurance
    // Capitalized on purpose: "2 cats on the way" must not look like "12 Oak Tree Way".
    private val address = Regex(
        "\\b\\d{1,5}\\s+(?:[A-Z][a-z]+\\s+){1,3}(?:Street|St|Avenue|Ave|Road|Rd|Boulevard|Blvd|Lane|Ln|Drive|Dr|Way|Court|Ct|Place|Pl|Terrace|Circle|Highway|Hwy)\\.?$",
    )
    private val keys = listOf(
        Regex("sk-[A-Za-z0-9_-]{20,}$"),                       // OpenAI / Anthropic style
        Regex("(?:ghp|gho|ghs|ghu|ghr)_[A-Za-z0-9]{30,}$"),    // GitHub
        Regex("github_pat_[A-Za-z0-9_]{30,}$"),
        Regex("AKIA[0-9A-Z]{16}$"),                            // AWS access key id
        Regex("AIza[0-9A-Za-z_-]{35}$"),                       // Google API key
        Regex("xox[abprs]-[A-Za-z0-9-]{10,}$"),                // Slack
        Regex("eyJ[A-Za-z0-9_-]{8,}\\.eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}$"),  // JWT
    )

    fun scan(text: String): Hit? {
        // ponytail: leftmost trailing digit run only; "call 12 4111..." misses. Try every suffix if it matters.
        digitRun.find(text)?.value?.let { run ->
            val d = run.filter(Char::isDigit)
            if (d.length in 13..19 && luhn(d)) return Hit("card number", run.length)
            if (d.length == 12 && verhoeff(d)) return Hit("Aadhaar number", run.trimStart().length)
        }
        ssn.find(text)?.let { return Hit("Social Security number", it.value.length) }
        keys.firstNotNullOfOrNull { it.find(text) }?.let { return Hit("secret key", it.value.length) }
        iban.find(text)?.let { if (ibanValid(it.value)) return Hit("bank account (IBAN)", it.value.length) }
        pan.find(text)?.let { return Hit("PAN number", it.value.length) }
        nino.find(text)?.let { return Hit("National Insurance number", it.value.length) }
        address.find(text)?.let { return Hit("street address", it.value.length) }
        val w = text.takeLastWhile { !it.isWhitespace() }
        if (w.length == 6 && w.all(Char::isDigit)) return Hit("one-time code", 6)
        if (w.length >= 10 && w.any(Char::isLowerCase) && w.any(Char::isUpperCase) &&
            w.any(Char::isDigit) && w.any { !it.isLetterOrDigit() }) return Hit("password", w.length)
        return null
    }

    /** [t] with every secret found in it masked, keeping the last 4 characters of long ones ("•••• 1111"). */
    fun mask(t: String): String {
        val out = StringBuilder(t)
        // ponytail: scans at every word end, O(words × patterns); fine for clipboard-sized text.
        for (end in 1..t.length) {
            if (end < t.length && !t[end].isWhitespace()) continue
            val hit = scan(t.substring(0, end)) ?: continue
            val start = end - hit.len
            for (k in start until if (hit.len > 8) end - 4 else end) if (out[k].isLetterOrDigit()) out[k] = '•'
        }
        return out.toString()
    }

    fun luhn(d: String): Boolean = d.reversed().mapIndexed { i, c ->
        val n = c - '0'
        if (i % 2 == 1) (n * 2).let { if (it > 9) it - 9 else it } else n
    }.sum() % 10 == 0

    /** ISO 13616 mod-97 check. */
    fun ibanValid(raw: String): Boolean {
        val s = raw.replace(" ", "").uppercase()
        if (s.length !in 15..34) return false
        var rem = 0
        for (c in s.substring(4) + s.substring(0, 4)) {
            val v = if (c.isDigit()) c - '0' else c - 'A' + 10
            rem = if (v >= 10) (rem * 100 + v) % 97 else (rem * 10 + v) % 97
        }
        return rem == 1
    }

    private val vD = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9), intArrayOf(1, 2, 3, 4, 0, 6, 7, 8, 9, 5),
        intArrayOf(2, 3, 4, 0, 1, 7, 8, 9, 5, 6), intArrayOf(3, 4, 0, 1, 2, 8, 9, 5, 6, 7),
        intArrayOf(4, 0, 1, 2, 3, 9, 5, 6, 7, 8), intArrayOf(5, 9, 8, 7, 6, 0, 4, 3, 2, 1),
        intArrayOf(6, 5, 9, 8, 7, 1, 0, 4, 3, 2), intArrayOf(7, 6, 5, 9, 8, 2, 1, 0, 4, 3),
        intArrayOf(8, 7, 6, 5, 9, 3, 2, 1, 0, 4), intArrayOf(9, 8, 7, 6, 5, 4, 3, 2, 1, 0),
    )
    private val vP = arrayOf(
        intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9), intArrayOf(1, 5, 7, 6, 2, 8, 3, 0, 9, 4),
        intArrayOf(5, 8, 0, 3, 7, 9, 6, 1, 4, 2), intArrayOf(8, 9, 1, 6, 0, 4, 3, 5, 2, 7),
        intArrayOf(9, 4, 5, 3, 1, 2, 6, 8, 7, 0), intArrayOf(4, 2, 8, 6, 5, 7, 3, 9, 0, 1),
        intArrayOf(2, 7, 9, 3, 8, 0, 6, 4, 1, 5), intArrayOf(7, 0, 4, 6, 9, 1, 3, 2, 5, 8),
    )

    /** Verhoeff checksum, used by Aadhaar. Aadhaar never starts with 0 or 1. */
    fun verhoeff(d: String): Boolean {
        if (d[0] == '0' || d[0] == '1') return false
        var c = 0
        d.reversed().forEachIndexed { i, ch -> c = vD[c][vP[i % 8][ch - '0']] }
        return c == 0
    }
}
