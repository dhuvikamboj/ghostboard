package dev.ghostboard

/**
 * A QR code encoder: byte mode (UTF-8), error correction level M, versions 1–40. Follows the QR spec as laid out in
 * Project Nayuki's reference encoder. [encode] gives the modules, dark = true, without the quiet zone.
 */
object Qr {
    // Level M, indexed by version (0 unused).
    private val ECC_PER_BLOCK = intArrayOf(-1, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26,
        26, 26, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28)
    private val BLOCKS = intArrayOf(-1, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16, 17, 17, 18, 20,
        21, 23, 25, 26, 28, 29, 31, 33, 35, 37, 38, 40, 43, 45, 47, 49)

    /** Null if [text] is too long for a QR code (about 2,300 bytes). */
    fun encode(text: String): Array<BooleanArray>? {
        val data = text.toByteArray(Charsets.UTF_8)
        val ver = (1..40).firstOrNull { v -> 4 + (if (v < 10) 8 else 16) + data.size * 8 <= capacityBits(v) } ?: return null
        val cap = capacityBits(ver)
        val bits = ArrayList<Boolean>()
        fun put(v: Int, n: Int) { for (i in n - 1 downTo 0) bits += (v ushr i) and 1 == 1 }
        put(4, 4); put(data.size, if (ver < 10) 8 else 16)
        data.forEach { put(it.toInt() and 0xFF, 8) }
        put(0, minOf(4, cap - bits.size))
        put(0, (8 - bits.size % 8) % 8)
        var pad = 0xEC
        while (bits.size < cap) { put(pad, 8); pad = pad xor 0xEC xor 0x11 }
        val codewords = IntArray(bits.size / 8) { i -> (0 until 8).fold(0) { a, j -> (a shl 1) or if (bits[i * 8 + j]) 1 else 0 } }
        return Grid(ver).build(interleave(ver, codewords))
    }

    private fun rawModules(v: Int): Int {
        var r = (16 * v + 128) * v + 64
        if (v >= 2) {
            val n = v / 7 + 2
            r -= (25 * n - 10) * n - 55
            if (v >= 7) r -= 36
        }
        return r
    }

    private fun capacityBits(v: Int) = (rawModules(v) / 8 - ECC_PER_BLOCK[v] * BLOCKS[v]) * 8

    private fun interleave(v: Int, data: IntArray): IntArray {
        val nb = BLOCKS[v]; val ecc = ECC_PER_BLOCK[v]; val raw = rawModules(v) / 8
        val short = nb - raw % nb; val shortLen = raw / nb
        val div = rsDivisor(ecc)
        var k = 0
        val blocks = List(nb) { i ->
            val dat = data.copyOfRange(k, k + shortLen - ecc + if (i < short) 0 else 1).also { k += it.size }
            val b = (dat + rsRemainder(dat, div)).toMutableList()
            if (i < short) b.add(shortLen - ecc, -1)  // placeholder so every block is the same length
            b
        }
        val out = ArrayList<Int>()
        for (i in blocks[0].indices) for (j in blocks.indices) if (i != shortLen - ecc || j >= short) out += blocks[j][i]
        return out.toIntArray()
    }

    private fun mul(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) { z = (z shl 1) xor ((z ushr 7) * 0x11D); z = z xor (((y ushr i) and 1) * x) }
        return z
    }

    private fun rsDivisor(deg: Int): IntArray {
        val r = IntArray(deg); r[deg - 1] = 1
        var root = 1
        repeat(deg) {
            for (j in 0 until deg) { r[j] = mul(r[j], root); if (j + 1 < deg) r[j] = r[j] xor r[j + 1] }
            root = mul(root, 2)
        }
        return r
    }

    private fun rsRemainder(data: IntArray, div: IntArray): IntArray {
        val r = IntArray(div.size)
        for (b in data) {
            val f = b xor r[0]
            System.arraycopy(r, 1, r, 0, r.size - 1); r[r.size - 1] = 0
            for (i in r.indices) r[i] = r[i] xor mul(div[i], f)
        }
        return r
    }

    private class Grid(val ver: Int) {
        val n = ver * 4 + 17
        val m = Array(n) { BooleanArray(n) }
        val fn = Array(n) { BooleanArray(n) }
        fun set(x: Int, y: Int, d: Boolean) { m[y][x] = d; fn[y][x] = true }

        fun build(code: IntArray): Array<BooleanArray> {
            for (i in 0 until n) { set(6, i, i % 2 == 0); set(i, 6, i % 2 == 0) }
            for ((x, y) in listOf(3 to 3, n - 4 to 3, 3 to n - 4)) for (dy in -4..4) for (dx in -4..4) {
                val d = maxOf(Math.abs(dx), Math.abs(dy)); val xx = x + dx; val yy = y + dy
                if (xx in 0 until n && yy in 0 until n) set(xx, yy, d != 2 && d != 4)
            }
            val al = align(); val last = al.size - 1
            for (i in al.indices) for (j in al.indices) {
                if ((i == 0 && j == 0) || (i == 0 && j == last) || (i == last && j == 0)) continue
                for (dy in -2..2) for (dx in -2..2) set(al[i] + dx, al[j] + dy, maxOf(Math.abs(dx), Math.abs(dy)) != 1)
            }
            format(0)
            if (ver >= 7) {
                var r = ver
                repeat(12) { r = (r shl 1) xor ((r ushr 11) * 0x1F25) }
                val bits = (ver shl 12) or r
                for (i in 0 until 18) {
                    val b = (bits ushr i) and 1 == 1; val a = n - 11 + i % 3; val c = i / 3
                    set(a, c, b); set(c, a, b)
                }
            }
            // Data, in the zigzag column pairs from the bottom right.
            var i = 0; var right = n - 1
            while (right >= 1) {
                if (right == 6) right = 5
                for (v in 0 until n) for (j in 0..1) {
                    val x = right - j; val up = (right + 1) and 2 == 0; val y = if (up) n - 1 - v else v
                    if (!fn[y][x] && i < code.size * 8) { m[y][x] = (code[i ushr 3] ushr (7 - (i and 7))) and 1 == 1; i++ }
                }
                right -= 2
            }
            // Try every mask, keep the one with the lowest penalty.
            val best = (0..7).minBy { k -> mask(k); format(k); penalty().also { mask(k) } }
            mask(best); format(best)
            return m
        }

        fun align(): List<Int> {
            if (ver == 1) return emptyList()
            val c = ver / 7 + 2
            val step = (ver * 8 + c * 3 + 5) / (c * 4 - 4) * 2
            return listOf(6) + List(c - 1) { k -> n - 7 - (c - 2 - k) * step }
        }

        fun format(k: Int) {
            val data = 0 shl 3 or k  // level M's format bits are 00
            var r = data
            repeat(10) { r = (r shl 1) xor ((r ushr 9) * 0x537) }
            val bits = ((data shl 10) or r) xor 0x5412
            fun b(i: Int) = (bits ushr i) and 1 == 1
            for (i in 0..5) set(8, i, b(i))
            set(8, 7, b(6)); set(8, 8, b(7)); set(7, 8, b(8))
            for (i in 9 until 15) set(14 - i, 8, b(i))
            for (i in 0 until 8) set(n - 1 - i, 8, b(i))
            for (i in 8 until 15) set(8, n - 15 + i, b(i))
            set(8, n - 8, true)
        }

        fun mask(k: Int) {
            for (y in 0 until n) for (x in 0 until n) {
                if (fn[y][x]) continue
                val inv = when (k) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> (x / 3 + y / 2) % 2 == 0
                    5 -> x * y % 2 + x * y % 3 == 0
                    6 -> (x * y % 2 + x * y % 3) % 2 == 0
                    else -> ((x + y) % 2 + x * y % 3) % 2 == 0
                }
                if (inv) m[y][x] = !m[y][x]
            }
        }

        // ponytail: scores runs, 2x2 blocks and balance; skips the finder-lookalike rule. Any mask decodes; this only
        // picks a cleaner-looking one. Add rule 3 if scanners ever struggle.
        fun penalty(): Int {
            var p = 0
            for (a in 0 until n) for (vert in listOf(false, true)) {
                var run = 1
                for (b in 1 until n) {
                    val same = if (vert) m[b][a] == m[b - 1][a] else m[a][b] == m[a][b - 1]
                    if (same) { run++; if (run == 5) p += 3 else if (run > 5) p++ } else run = 1
                }
            }
            for (y in 0 until n - 1) for (x in 0 until n - 1)
                if (m[y][x] == m[y][x + 1] && m[y][x] == m[y + 1][x] && m[y][x] == m[y + 1][x + 1]) p += 3
            val dark = m.sumOf { r -> r.count { it } }
            val total = n * n
            p += ((Math.abs(dark * 20 - total * 10) + total - 1) / total - 1).coerceAtLeast(0) * 10
            return p
        }
    }
}
