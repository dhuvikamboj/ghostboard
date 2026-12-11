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

    val STYLES = linkedMapOf<String, (String) -> String>(
        "mOcK" to ::mock, "uwu" to ::uwu, "ƎSᴚƎΛƎᴚ" to ::reverse, "uʍop ǝpᴉsdn" to ::upsideDown,
    )
}
