package dev.ghostboard

/**
 * Writing-style scrubber: smooths out the habits that make your writing recognizable
 * (stylometry), one finished word at a time. Pure, unit-tested.
 */
object Scrub {
    private val CONTRACTIONS = mapOf(
        "don't" to "do not", "doesn't" to "does not", "didn't" to "did not", "can't" to "cannot",
        "couldn't" to "could not", "wouldn't" to "would not", "shouldn't" to "should not", "won't" to "will not",
        "isn't" to "is not", "aren't" to "are not", "wasn't" to "was not", "weren't" to "were not",
        "haven't" to "have not", "hasn't" to "has not", "hadn't" to "had not", "i'm" to "I am", "i've" to "I have",
        "i'll" to "I will", "i'd" to "I would", "you're" to "you are", "you've" to "you have", "you'll" to "you will",
        "we're" to "we are", "we've" to "we have", "they're" to "they are", "they've" to "they have",
        "it's" to "it is", "that's" to "that is", "what's" to "what is", "there's" to "there is", "let's" to "let us",
    )

    // British spellings give away where you're from; everything goes to one spelling.
    private val SPELLING = mapOf(
        "colour" to "color", "colours" to "colors", "favourite" to "favorite", "favourites" to "favorites",
        "honour" to "honor", "humour" to "humor", "neighbour" to "neighbor", "neighbours" to "neighbors",
        "behaviour" to "behavior", "labour" to "labor", "flavour" to "flavor", "centre" to "center",
        "theatre" to "theater", "metre" to "meter", "litre" to "liter", "realise" to "realize",
        "realised" to "realized", "organise" to "organize", "organised" to "organized", "apologise" to "apologize",
        "recognise" to "recognize", "analyse" to "analyze", "travelled" to "traveled", "travelling" to "traveling",
        "cancelled" to "canceled", "grey" to "gray", "defence" to "defense", "licence" to "license",
        "programme" to "program", "catalogue" to "catalog", "cheque" to "check", "mum" to "mom", "whilst" to "while",
    )

    private val SKIN_TONES = Regex("[🏻-🏿]")
    private val STRETCHED = Regex("(\\p{L})\\1{2,}")       // "soooo"
    private val REPEAT_PUNCT = Regex("([!?])[!?]+")       // "!!!", "?!?"
    private val DOTS = Regex("\\.{3,}|…")

    /** [isWord] decides between "so" and "soo" when undoing a stretched word. */
    fun word(w: String, isWord: (String) -> Boolean = { true }): String {
        var out = SKIN_TONES.replace(w, "")
        out = DOTS.replace(out, "...")
        out = REPEAT_PUNCT.replace(out) { it.groupValues[1] }
        val core = out.trimEnd { !it.isLetterOrDigit() && it != '\'' }
        val tail = out.substring(core.length)
        var c = core.replace('’', '\'')
        if (STRETCHED.containsMatchIn(c)) {
            val one = STRETCHED.replace(c) { it.groupValues[1] }
            val two = STRETCHED.replace(c) { it.groupValues[1].repeat(2) }
            c = if (isWord(one.lowercase())) one else if (isWord(two.lowercase())) two else one
        }
        val lower = c.lowercase()
        val swap = CONTRACTIONS[lower] ?: SPELLING[lower]
        if (swap != null) c = if (c.first().isUpperCase() && !swap.startsWith("I ")) swap.replaceFirstChar(Char::uppercase) else swap
        return c + tail
    }
}
