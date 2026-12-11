package dev.ghostboard

/** Text hygiene for what you type and paste: tracking tags in links, and invisible or look-alike characters. */
object Clean {
    private val URL = Regex("""(?i)\b(?:https?://|www\.)[^\s<>"]+""")

    // Query keys that exist to track who shared a link and where it was clicked.
    private val TRACKERS = Regex(
        "(?i)^(utm_\\w+|fbclid|gclid|gclsrc|dclid|gbraid|wbraid|msclkid|mc_eid|mc_cid|igshid|igsh|si|" +
            "ref_src|ref_url|s_cid|_hsenc|_hsmi|mkt_tok|yclid|twclid|ttclid|li_fat_id|oly_\\w+|vero_\\w+|" +
            "spm|scm|share_id|sharer_id|feature|_branch_match_id|rcm|trk|trkCampaign|sc_cid|cmpid)$",
    )

    /** Links in [t] with tracking parameters removed. Everything else is left exactly as it was. */
    fun links(t: String): String = URL.replace(t) { m -> link(m.value) }

    private fun link(u: String): String {
        val q = u.indexOf('?')
        if (q < 0) return u
        val hash = u.indexOf('#', q).let { if (it < 0) u.length else it }
        val kept = u.substring(q + 1, hash).split('&')
            .filter { it.isNotEmpty() && !TRACKERS.matches(it.substringBefore('=')) }
        return u.substring(0, q) + (if (kept.isEmpty()) "" else "?" + kept.joinToString("&")) + u.substring(hash)
    }

    // Zero-width and other invisible characters: used to watermark text so a leak can be traced to who copied it.
    private val INVISIBLE = Regex("[\u200B-\u200F\u2060-\u2064\u206A-\u206F\uFEFF\u180E\u00AD\u034F\u061C]|[\\x{E0000}-\\x{E007F}]")

    // Cyrillic and Greek letters that look exactly like Latin ones.
    private val LOOKALIKE = mapOf(
        'а' to 'a', 'е' to 'e', 'о' to 'o', 'р' to 'p', 'с' to 'c', 'у' to 'y', 'х' to 'x', 'і' to 'i', 'ј' to 'j', 'ѕ' to 's',
        'А' to 'A', 'В' to 'B', 'Е' to 'E', 'К' to 'K', 'М' to 'M', 'Н' to 'H', 'О' to 'O', 'Р' to 'P', 'С' to 'C', 'Т' to 'T', 'Х' to 'X',
        'ο' to 'o', 'α' to 'a', 'Α' to 'A', 'Β' to 'B', 'Ε' to 'E', 'Ζ' to 'Z', 'Η' to 'H', 'Ι' to 'I', 'Κ' to 'K', 'Μ' to 'M',
        'Ν' to 'N', 'Ο' to 'O', 'Ρ' to 'P', 'Τ' to 'T', 'Υ' to 'Y', 'Χ' to 'X',
    )

    /** [t] without hidden characters, and with look-alike letters fixed inside otherwise-Latin words; plus how many were changed. */
    fun hidden(t: String): Pair<String, Int> {
        var n = 0
        val visible = INVISIBLE.replace(t) { n++; "" }
        // Only words that also contain Latin letters: real Russian or Greek text is left alone.
        val fixed = Regex("\\p{L}+").replace(visible) { m ->
            val w = m.value
            if (w.none { it in 'a'..'z' || it in 'A'..'Z' } || w.none { it in LOOKALIKE }) w
            else w.map { c -> LOOKALIKE[c]?.also { n++ } ?: c }.joinToString("")
        }
        return fixed to n
    }
}
