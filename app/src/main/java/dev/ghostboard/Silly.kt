package dev.ghostboard

/** Joke text styles for the Aa button's long-press. */
object Silly {
    fun mock(s: String): String {
        var up = true
        return s.map { if (it.isLetter()) { up = !up; if (up) it.uppercaseChar() else it.lowercaseChar() } else it }.joinToString("")
    }

    fun uwu(s: String) = s.replace(Regex("[rl]"), "w").replace(Regex("[RL]"), "W")
        .replace(Regex("n([aeiou])"), "ny$1").replace(Regex("N([aeiou])"), "Ny$1")
        .trimEnd() + " uwu"

    /** Reverses by code point so emoji survive. */
    fun reverse(s: String): String {
        val cps = s.codePoints().toArray().reversedArray()
        return String(cps, 0, cps.size)
    }

    private const val FROM = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.,!?'\"()[]{}<>&_"
    private const val TO = "ɐqɔpǝɟƃɥᴉɾʞlɯuodbɹsʇnʌʍxʎz∀ꓭƆᗡƎℲ⅁HIᒋꓘ⅂WNOԀტᴚS⊥∩ΛMX⅄Z0ƖᄅƐㄣϛ9ㄥ86˙'¡¿,„)(][}{><⅋‾"
    private val flip = FROM.indices.associate { FROM[it] to TO[it] }

    fun upsideDown(s: String) = reverse(s.map { flip[it] ?: it }.joinToString(""))

    private val MORSE = ("a .- b -... c -.-. d -.. e . f ..-. g --. h .... i .. j .--- k -.- l .-.. m -- n -. o --- " +
        "p .--. q --.- r .-. s ... t - u ..- v ...- w .-- x -..- y -.-- z --.. 0 ----- 1 .---- 2 ..--- 3 ...-- " +
        "4 ....- 5 ..... 6 -.... 7 --... 8 ---.. 9 ----. . .-.-.- , --..-- ? ..--.. ! -.-.-- ' .----. / -..-. @ .--.-.")
        .split(' ').chunked(2).associate { (k, v) -> k[0] to v.replace('.', '·').replace('-', '−') }

    /** Morse with · and −, letters split by spaces and words by " / ". Characters it has no code for are dropped. */
    fun morse(s: String) = s.lowercase().trim().split(Regex("\\s+"))
        .joinToString(" / ") { w -> w.mapNotNull { MORSE[it] }.joinToString(" ") }

    private const val BRAILLE_AZ = "⠁⠃⠉⠙⠑⠋⠛⠓⠊⠚⠅⠇⠍⠝⠕⠏⠟⠗⠎⠞⠥⠧⠺⠭⠽⠵"
    private val BRAILLE_PUNCT = mapOf('.' to '⠲', ',' to '⠂', '?' to '⠦', '!' to '⠖', '\'' to '⠄', '-' to '⠤')

    /** Grade 1 (uncontracted) Braille: lowercase letters, punctuation, and digits after the number sign ⠼. */
    fun braille(s: String) = buildString {
        var num = false
        for (ch in s.lowercase()) {
            when (ch) {
                in 'a'..'z' -> { if (num && ch <= 'j') append('⠰'); num = false; append(BRAILLE_AZ[ch - 'a']) }
                in '0'..'9' -> { if (!num) append('⠼'); num = true; append(BRAILLE_AZ[if (ch == '0') 9 else ch - '1']) }
                else -> { num = false; append(BRAILLE_PUNCT[ch] ?: ch) }
            }
        }
    }

    val STYLES = linkedMapOf<String, (String) -> String>(
        "mOcK" to ::mock, "uwu" to ::uwu, "ƎSᴚƎΛƎᴚ" to ::reverse, "uʍop ǝpᴉsdn" to ::upsideDown,
        "·−· Morse" to ::morse, "⠃⠗⠇ Braille" to ::braille,
    )
}
