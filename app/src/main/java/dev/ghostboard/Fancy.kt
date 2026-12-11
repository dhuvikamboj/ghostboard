package dev.ghostboard

/** 𝐁𝐨𝐥𝐝, 𝑰𝒕𝒂𝒍𝒊𝒄, 𝓢𝓬𝓻𝓲𝓹𝓽, 𝗦𝗮𝗻𝘀, 𝙼𝚘𝚗𝚘, s̶t̶r̶i̶k̶e̶ and ꜱᴍᴀʟʟ ᴄᴀᴘꜱ from Unicode, for the toolbar's 𝓕 button. Pure, unit-tested. */
object Fancy {
    /** (first capital, first small letter, first digit or -1) for the math-alphabet styles. */
    private val MATH = linkedMapOf(
        "bold" to intArrayOf(0x1D400, 0x1D41A, 0x1D7CE),
        "italic" to intArrayOf(0x1D468, 0x1D482, -1),
        "script" to intArrayOf(0x1D4D0, 0x1D4EA, -1),
        "sans" to intArrayOf(0x1D5D4, 0x1D5EE, 0x1D7EC),
        "mono" to intArrayOf(0x1D670, 0x1D68A, 0x1D7F6),
    )
    private const val SMALL = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ"
    private const val STRIKE = '\u0336'
    val STYLES = MATH.keys.toList() + listOf("strike", "small")

    fun plain(s: String): String = buildString {
        s.codePoints().forEach { cp ->
            if (cp == STRIKE.code) return@forEach
            val m = MATH.values.firstNotNullOfOrNull { (a, l, d) ->
                when (cp) {
                    in a..a + 25 -> 'A' + (cp - a)
                    in l..l + 25 -> 'a' + (cp - l)
                    in (if (d < 0) IntRange.EMPTY else d..d + 9) -> '0' + (cp - d)
                    else -> null
                }
            }
            val i = SMALL.indexOf(cp.toChar()).takeIf { cp < 0x10000 && it >= 0 && cp.toChar() != 'x' }
            when {
                m != null -> append(m)
                i != null -> append('a' + i)
                else -> appendCodePoint(cp)
            }
        }
    }

    fun style(s: String, st: String): String = buildString {
        for (ch in s) {
            val m = MATH[st]
            when {
                m != null && ch in 'A'..'Z' -> appendCodePoint(m[0] + (ch - 'A'))
                m != null && ch in 'a'..'z' -> appendCodePoint(m[1] + (ch - 'a'))
                m != null && ch in '0'..'9' && m[2] >= 0 -> appendCodePoint(m[2] + (ch - '0'))
                st == "strike" && !ch.isWhitespace() -> append(ch).append(STRIKE)
                st == "small" && ch.lowercaseChar() in 'a'..'z' -> append(SMALL[ch.lowercaseChar() - 'a'])
                else -> append(ch)
            }
        }
    }

    /** plain -> bold -> italic -> ... -> small caps -> plain. */
    fun next(s: String): String {
        val p = plain(s)
        val cur = if (p == s) -1 else STYLES.indexOfFirst { style(p, it) == s }
        return if (cur == STYLES.lastIndex) p else style(p, STYLES[cur + 1])
    }
}
