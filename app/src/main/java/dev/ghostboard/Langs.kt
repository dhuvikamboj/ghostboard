package dev.ghostboard

/** Keyboard languages. Latin ones use the QWERTY/QWERTZ/AZERTY setting; Indic ones bring InScript-style keys. */
object Langs {
    class L(
        val id: String, val name: String, val key: String,
        val rows: List<String>?, val shiftRows: List<String>?,
        val words: List<String>, val pairs: String?,
    ) { val indic get() = rows != null }

    val ALL = listOf(
        L("en", "English", "EN", null, null, listOf("words_en.txt"), "pairs_en.txt"),
        L("hinglish", "Hinglish", "Hing", null, null, listOf("words_en.txt", "words_hinglish.txt"), "pairs_en.txt"),
        L("hi", "हिन्दी", "हि",
            listOf("ौैाीूबहगदजड", "ोे्िुपरकतचट", "⇧ॉंमनवलसय⌫"),
            listOf("औऐआईऊभङघधझढ", "ओएअइउफृखथछठ", "⇧ऑँणञऋःशष⌫"),
            listOf("words_hi.txt"), null),
        L("pa", "ਪੰਜਾਬੀ", "ਪੰ",
            listOf("ੌੈਾੀੂਬਹਗਦਜਡ", "ੋੇ੍ਿੁਪਰਕਤਚਟ", "⇧ੰਂਮਨਵਲਸਯ⌫"),
            listOf("ਔਐਆਈਊਭਙਘਧਝਢ", "ਓਏਅਇਉਫੜਖਥਛਠ", "⇧ੱਞਣਜ਼ਫ਼ਲ਼ਸ਼ਖ਼⌫"),
            emptyList(), null),
        L("pinglish", "Pinglish", "Ping", null, null, listOf("words_en.txt", "words_pinglish.txt"), "pairs_en.txt"),
    )

    fun get(id: String) = ALL.firstOrNull { it.id == id } ?: ALL[0]

    /** What shift turns an Indic key into: the key in the same place on the shifted rows. */
    val SHIFTED: Map<String, String> = buildMap {
        for (l in ALL) {
            val r = l.rows ?: continue
            val s = l.shiftRows!!
            for (i in r.indices) for (j in r[i].indices) if (r[i][j] !in "⇧⌫") put(r[i][j].toString(), s[i][j].toString())
        }
    }
}
