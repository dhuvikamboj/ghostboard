package dev.ghostboard

import kotlin.math.ln

/**
 * Offline autocorrect, completion and next-word prediction. Pure Kotlin, unit-tested.
 * Base word frequencies ship in the APK; everything learned from the user stays on the device.
 */
class Lexicon(base: Map<String, Long>, private val seed: Map<String, List<Pair<String, Int>>> = emptyMap()) {
    private val freq = base
    private val sorted = base.keys.sorted()
    private val top = base.entries.sortedByDescending { it.value }.take(20).map { it.key }
    /** Letters corrections may use: a-z, or the whole Unicode block of an Indic word list (letters and vowel signs). */
    private val alpha: List<Char> = base.keys.firstNotNullOfOrNull { w -> w.firstOrNull { it.code in 0x0900..0x0DFF } }
        ?.let { c -> val b = c.code and 0xFF80; (b..b + 0x7F).map(Int::toChar).filter { it.wordChar() && !it.isDigit() } }
        ?: ('a'..'z').toList()
    private val latin = alpha.none { it.code in 0x0900..0x0DFF }

    /** Letter rows of the active layout, for the adjacent-key typo bonus. */
    var rows: List<String> = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        set(v) { field = v; near = nearOf(v) }
    private var near = nearOf(rows)

    val user = HashMap<String, Int>()                    // word -> times typed
    val pairs = HashMap<String, HashMap<String, Int>>()  // previous word (or START) -> next word -> times
    val seen = HashMap<String, Int>()                    // word -> day it was last typed (days since 1970)

    fun known(w: String) = w in freq || w in user

    /** Every word swipe typing may produce. */
    fun vocab(): Sequence<String> = freq.keys.asSequence() + user.keys.asSequence().filter { it !in freq }

    /** How likely [w] is here, before looking at what was typed. */
    fun prior(w: String, prev: String?) = score(w, prev)

    private fun score(w: String, prev: String?): Double {
        val p = prev ?: START
        return ln(1.0 + (freq[w] ?: 0L)) +
            3 * ln(1.0 + (user[w] ?: 0)) +
            4 * ln(1.0 + (pairs[p]?.get(w) ?: 0)) +
            1.5 * ln(1.0 + (seed[p]?.firstOrNull { it.first == w }?.second ?: 0))
    }

    /** The word to replace [typed] with, or null to leave it alone. */
    fun correct(typed: String, prev: String? = null): String? {
        val w = typed.lowercase()
        CONTRACTIONS[w]?.let { return matchCase(typed, it) }
        if (w == "i") return "I"
        if (w.length < 3 || !w.all { it in alpha } || known(w)) return null
        if (typed.length > 1 && typed.drop(1).any(Char::isUpperCase) && !typed.all(Char::isUpperCase)) return null
        val near = edits1(w, alpha).filter(::known)
        // ponytail: edits2 brute force (~200k strings for long words). SymSpell-style delete index if it ever lags.
        val cands = near.ifEmpty {
            if (w.length < 5 || !latin) emptyList()  // ponytail: no edits2 for Indic scripts (~60 letters makes it slow)
            else buildSet { for (e in edits1(w, alpha)) for (e2 in edits1(e, alpha)) if (known(e2)) add(e2) }.toList()
        }
        val penalty = if (near.isEmpty()) 3.0 else 0.0
        return cands.maxByOrNull { score(it, prev) + keyBonus(w, it) - penalty }?.let { matchCase(typed, it) }
    }

    private fun keyBonus(typed: String, cand: String): Double {
        if (typed.length != cand.length) return 0.0
        val diff = typed.indices.filter { typed[it] != cand[it] }
        return if (diff.size == 1 && cand[diff[0]] in near[typed[diff[0]]].orEmpty()) 2.0 else 0.0
    }

    /** Words starting with [prefix], best first. */
    fun complete(prefix: String, prev: String?, n: Int = 3): List<String> {
        val p = prefix.lowercase()
        if (p.isEmpty()) return emptyList()
        val out = HashSet<String>()
        var i = sorted.binarySearch(p).let { if (it < 0) -it - 1 else it }
        while (i < sorted.size && sorted[i].startsWith(p)) out += sorted[i++]
        user.keys.filterTo(out) { it.startsWith(p) }
        out -= p
        return out.sortedByDescending { score(it, prev) }.take(n).map { matchCase(prefix, it) }
    }

    /** Likely next words after [prev] (null = sentence start): your own pairs, then bundled pairs, then common words. */
    fun predict(prev: String?, n: Int = 3): List<String> {
        val p = prev ?: START
        val learned = pairs[p]?.entries?.sortedByDescending { it.value }?.map { it.key }.orEmpty()
        val seeded = seed[p]?.map { it.first }.orEmpty()
        return (learned + seeded + top).distinct().filter { it != prev }.take(n).map(::fixI)
    }

    fun learn(prev: String?, word: String, day: Int = today()) {
        val w = word.lowercase()
        if (w.length < 2 || !w.all { (it.isLetter() || it.wordChar()) && !it.isDigit() }) return
        user.merge(w, 1, Int::plus)
        seen[w] = day
        pairs.getOrPut(prev ?: START) { HashMap() }.merge(w, 1, Int::plus)
    }

    fun wipe() { user.clear(); pairs.clear(); seen.clear() }

    /** Forget learned words not typed for more than [days] days, and the pairs they appear in. */
    fun forget(days: Int, day: Int = today()) {
        val old = user.keys.filter { day - (seen[it] ?: day) > days }.toSet()
        if (old.isEmpty()) return
        user -= old; seen -= old; pairs -= old
        pairs.values.forEach { it -= old }
        pairs.values.removeAll { it.isEmpty() }
    }

    fun dumpUser() = user.entries.joinToString("\n") { "${it.key}\t${it.value}\t${seen[it.key] ?: today()}" }
    fun dumpPairs() = pairs.entries.joinToString("\n") { (a, m) -> m.entries.joinToString("\n") { "$a\t${it.key}\t${it.value}" } }

    fun restore(userText: String, pairsText: String) {
        // Files saved before auto-forget have no day: count them as typed today.
        userText.lineSequence().map { it.split('\t') }.filter { it.size in 2..3 }
            .forEach { user[it[0]] = it[1].toIntOrNull() ?: 0; seen[it[0]] = it.getOrNull(2)?.toIntOrNull() ?: today() }
        pairsText.lineSequence().map { it.split('\t') }.filter { it.size == 3 }
            .forEach { pairs.getOrPut(it[0]) { HashMap() }[it[1]] = it[2].toIntOrNull() ?: 0 }
    }

    companion object {
        const val START = "^"

        fun today() = (System.currentTimeMillis() / 86_400_000L).toInt()

        /** Lines of "prev<TAB>next:count,next:count", best first. */
        fun parsePairs(text: String): Map<String, List<Pair<String, Int>>> = HashMap<String, List<Pair<String, Int>>>().apply {
            text.lineSequence().forEach { l ->
                val tab = l.indexOf('\t')
                if (tab > 0) put(l.substring(0, tab), l.substring(tab + 1).split(',').mapNotNull { e ->
                    val c = e.lastIndexOf(':')
                    if (c > 0) e.substring(0, c) to (e.substring(c + 1).toIntOrNull() ?: 0) else null
                })
            }
        }

        /** Lines of "word count". */
        fun parse(text: String): Map<String, Long> = HashMap<String, Long>().apply {
            text.lineSequence().forEach { l ->
                val sp = l.indexOf(' ')
                if (sp > 0) put(l.substring(0, sp), l.substring(sp + 1).toLongOrNull() ?: 0L)
            }
        }

        private val CONTRACTIONS = listOf(
            "im" to "i'm", "ive" to "i've", "dont" to "don't", "doesnt" to "doesn't", "didnt" to "didn't",
            "cant" to "can't", "couldnt" to "couldn't", "wouldnt" to "wouldn't", "shouldnt" to "shouldn't",
            "isnt" to "isn't", "wasnt" to "wasn't", "arent" to "aren't", "werent" to "weren't",
            "havent" to "haven't", "hasnt" to "hasn't", "hadnt" to "hadn't", "wont" to "won't",
            "youre" to "you're", "youve" to "you've", "youll" to "you'll", "theyre" to "they're",
            "theyve" to "they've", "theyll" to "they'll", "weve" to "we've", "thats" to "that's",
            "whats" to "what's", "theres" to "there's", "shes" to "she's", "lets" to "let's",
        ).toMap()

        /** Keys physically next to each other on a staggered layout, for fat-finger substitutions. */
        private fun nearOf(rows: List<String>): Map<Char, Set<Char>> = buildMap {
            for ((r, row) in rows.withIndex()) for ((c, ch) in row.withIndex()) {
                put(ch, buildSet {
                    row.getOrNull(c - 1)?.let(::add); row.getOrNull(c + 1)?.let(::add)
                    rows.getOrNull(r - 1)?.let { up -> up.getOrNull(c)?.let(::add); up.getOrNull(c + 1)?.let(::add) }
                    rows.getOrNull(r + 1)?.let { dn -> dn.getOrNull(c - 1)?.let(::add); dn.getOrNull(c)?.let(::add) }
                })
            }
        }

        private fun edits1(w: String, alpha: List<Char>): Set<String> = buildSet {
            for (i in 0..w.length) {
                val a = w.substring(0, i)
                val b = w.substring(i)
                if (b.isNotEmpty()) add(a + b.substring(1))
                if (b.length > 1) add(a + b[1] + b[0] + b.substring(2))
                for (c in alpha) {
                    if (b.isNotEmpty()) add(a + c + b.substring(1))
                    add(a + c + b)
                }
            }
        }

        private fun fixI(w: String) = if (w == "i" || w.startsWith("i'")) "I" + w.substring(1) else w

        private fun matchCase(typed: String, w: String) = when {
            typed.length > 1 && typed.all(Char::isUpperCase) -> w.uppercase()
            typed.firstOrNull()?.isUpperCase() == true -> fixI(w).replaceFirstChar(Char::uppercase)
            else -> fixI(w)
        }
    }
}

/** Part of a word: letters, digits, apostrophes, and the vowel signs of Indic scripts (ि, ੀ, ्...). */
fun Char.wordChar() = isLetterOrDigit() || this == '\'' ||
    category == CharCategory.NON_SPACING_MARK || category == CharCategory.COMBINING_SPACING_MARK
