package dev.ghostboard


/** PIN fields: the digits in a new random order each time, so smudges and onlookers don't give the PIN away. */
internal fun GhostIme.renderPin() {
    val kh = keyH
    val d = pin ?: return
    for (r in 0 until 3) keys.addView(row().apply { for (k in d.subList(r * 3, r * 3 + 3)) addView(key(k, h = kh) { type(k) }) })
    keys.addView(row().apply {
        addView(key("⌫", special = true, desc = "Delete", repeat = true, h = kh) {})
        addView(key(d[9], h = kh) { type(d[9]) })
        addView(key("⏎", fill = c.accent, h = kh, desc = "Enter") { enter() })
    })
}

/** Phone and number fields: a 3x4 pad with wide keys. ?123 opens the full symbols for anything else. */
internal fun GhostIme.renderPad() {
    val kh = keyH
    fun k(t: String, alts: String? = null) = key(t, h = kh, longPress = alts?.let { { longPress(it) } }) { type(t) }.apply { textSize = 26f }
    val side = listOf(
        key("⌫", special = true, desc = "Delete", repeat = true, h = kh) {},
        if (phonePad) k("+", "-()") else k("-"),
        key("?123", special = true, h = kh, desc = "All symbols") { numPad = false; render() },
        key("⏎", fill = c.accent, h = kh, desc = "Enter") { enter() },
    )
    val last = if (phonePad) listOf("*", "0", "#") else listOf(",", "0", ".")
    listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), last).forEachIndexed { i, r ->
        keys.addView(row().apply { r.forEach { addView(k(it, if (it == "0" && phonePad) "+" else null)) }; addView(side[i]) })
    }
}
