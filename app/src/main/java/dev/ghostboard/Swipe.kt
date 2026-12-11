package dev.ghostboard

import kotlin.math.hypot

/**
 * Swipe (gesture) typing decoder. Pure Kotlin, unit-tested.
 * Each candidate word's ideal path runs through its key centers. The finger's path is compared with
 * it point by point after both are resampled to the same length, and the result is mixed with word frequency.
 */
object Swipe {
    data class P(val x: Float, val y: Float)

    private const val N = 48

    fun decode(path: List<P>, keys: Map<Char, P>, words: Sequence<String>, prior: (String) -> Double, n: Int = 4): List<String> {
        if (path.size < 2 || keys.size < 2) return emptyList()
        val kw = keyWidth(keys)
        val user = resample(path, N)
        val starts = keys.filterValues { dist(it, path.first()) <= kw * 1.1f }.keys
        val ends = keys.filterValues { dist(it, path.last()) <= kw * 1.1f }.keys
        val scored = ArrayList<Pair<String, Double>>()
        // ponytail: linear scan of the vocabulary (~30k) per swipe, a few ms. Index by (first, last) letter if it lags.
        for (w in words) {
            if (w.length < 2 || w[0] !in starts || w.last() !in ends) continue
            val centers = ArrayList<P>(w.length)
            var ok = true
            for ((i, c) in w.withIndex()) {
                if (i > 0 && c == w[i - 1]) continue  // "hello" swipes like "helo"
                val k = keys[c]
                if (k == null) { ok = false; break }
                centers += k
            }
            if (!ok || !inOrder(user, centers, kw)) continue
            val ideal = resample(centers, N)
            val shape = user.indices.sumOf { dist(user[it], ideal[it]).toDouble() } / N / kw
            scored += w to (0.35 * prior(w) - 6 * shape)
        }
        return scored.sortedByDescending { it.second }.take(n).map { it.first }
    }

    /** Every key of the word passes near the path, in order. */
    private fun inOrder(user: List<P>, centers: List<P>, kw: Float): Boolean {
        var j = 0
        for (c in centers) {
            while (j < user.size && dist(user[j], c) > kw) j++
            if (j == user.size) return false
        }
        return true
    }

    fun resample(pts: List<P>, n: Int): List<P> {
        val seg = (1 until pts.size).map { dist(pts[it - 1], pts[it]) }
        val total = seg.sum()
        if (total == 0f) return List(n) { pts[0] }
        val out = ArrayList<P>(n)
        var i = 0
        var walked = 0f
        for (k in 0 until n) {
            val target = total * k / (n - 1)
            while (i < seg.size - 1 && walked + seg[i] < target) { walked += seg[i]; i++ }
            val t = if (seg[i] == 0f) 0f else ((target - walked) / seg[i]).coerceIn(0f, 1f)
            val a = pts[i]
            val b = pts[i + 1]
            out += P(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
        }
        return out
    }

    private fun keyWidth(keys: Map<Char, P>): Float {
        val v = keys.values.toList()
        return v.minOf { a -> v.filter { it !== a }.minOf { dist(a, it) } }.coerceAtLeast(1f)
    }

    private fun dist(a: P, b: P) = hypot(a.x - b.x, a.y - b.y)
}
