package dev.ghostboard

/** Blacks out personal details in text before you share it. Pure and offline. */
object Redact {
    private val patterns = listOf(
        Regex("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+"),                       // email
        Regex("https?://\\S+|www\\.\\S+"),                              // links
        Regex("@[A-Za-z0-9_](?:[A-Za-z0-9_.]*[A-Za-z0-9_])?"),        // handles
        Regex("\\+?\\d[\\d ()-]{5,}\\d"),                               // phone, card, account numbers
        Regex("\\b[A-Z]{5}\\d{4}[A-Z]\\b"),                             // India PAN
        Regex("\\b\\d{1,5}[A-Za-z]?,? (?:[A-Z][a-z]+ ){1,4}(?:Street|St|Road|Rd|Avenue|Ave|Lane|Ln|Drive|Dr|Nagar|Colony|Sector|Marg)\\b\\.?"),
        Regex("\\b\\d{4,}\\b"),                                         // other long numbers (PINs, OTPs, codes)
    )
    private val name = Regex("\\b[A-Z][a-z]+\\b")
    private val keep = ("I OK Mr Mrs Ms Dr God Monday Tuesday Wednesday Thursday Friday Saturday Sunday January February " +
        "March April May June July August September October November December English Hindi Punjabi").split(' ').toSet()

    /**
     * Replaces each match with █ of the same length. Names and places are capitalised words that aren't at the start
     * of a sentence (word frequency can't tell them apart: "john" is more common than "desk").
     * ponytail: heuristic; misses lowercase or sentence-initial names, and blacks out other capitalised words.
     */
    fun apply(text: String): String {
        val out = StringBuilder(text)
        fun black(r: IntRange) { for (i in r) if (!out[i].isWhitespace()) out.setCharAt(i, '█') }
        for (p in patterns) p.findAll(text).forEach { black(it.range) }
        for (m in name.findAll(text)) {
            val before = text.substring(0, m.range.first).trimEnd()
            val sentenceStart = before.isEmpty() || before.last() in ".!?\n:"
            if (sentenceStart || m.value in keep) continue
            black(m.range)
        }
        return out.toString()
    }
}
