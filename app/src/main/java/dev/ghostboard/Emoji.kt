package dev.ghostboard

/** Built-in emoji, grouped. Offline; no font or image downloads. */
object Emoji {
    private fun split(s: String) = s.split(' ').filter { it.isNotEmpty() }

    /**
     * Emoji search, offline: words Ghostboard knows (English, Hinglish, Pinglish), then Unicode names ("cat face").
     * ponytail: matches the first code point's name, so flags and skin tones are found by their base only.
     */
    fun search(q: String): List<String> {
        val w = q.trim().lowercase()
        if (w.isEmpty()) return emptyList()
        val named = GROUPS.flatMap { it.second }.distinct().filter { e ->
            (android.icu.lang.UCharacter.getName(e.codePointAt(0)) ?: "").lowercase().split(' ').any { it.startsWith(w) }
        }
        return (EmojiWords.starting(w) + named).distinct()
    }

    val GROUPS: List<Pair<String, List<String>>> = listOf(
        "😀" to split("😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😗 😚 😙 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 😌 😔 😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🥵 🥶 🥴 😵 🤯 🤠 🥳 😎 🤓 🧐 😕 😟 🙁 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 💩 🤡 👻 👽 🤖"),
        "👍" to split("👋 🤚 ✋ 🖖 👌 🤌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 👐 🤲 🤝 🙏 ✍️ 💪 🧠 👀 👁️ 👄 🫶 ❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💯 💢 💥 💫 💦 💨 💬 💭 💤"),
        "🐶" to split("🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐔 🐧 🐦 🐤 🦆 🦅 🦉 🦇 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐢 🐍 🦎 🐙 🦑 🦀 🐠 🐟 🐬 🐳 🦈 🐊 🐘 🦒 🐕 🐈 🌵 🌲 🌳 🌴 🌱 🌿 🍀 🍁 🍂 🌷 🌹 🌺 🌸 🌼 🌻 🌞 🌝 🌚 🌙 ⭐ 🌟 ✨ ⚡ 🔥 🌈 ☀️ ⛅ 🌧️ ⛈️ ❄️ ☃️ 🌊"),
        "🍕" to split("🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🫐 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🥑 🍆 🥔 🥕 🌽 🌶️ 🥒 🥬 🥦 🧄 🧅 🍄 🥜 🍞 🥐 🥖 🥨 🧀 🥚 🍳 🥞 🧇 🥓 🍗 🍖 🌭 🍔 🍟 🍕 🥪 🌮 🌯 🥗 🍝 🍜 🍲 🍛 🍣 🍱 🥟 🍤 🍙 🍚 🍰 🎂 🧁 🍮 🍭 🍬 🍫 🍿 🍩 🍪 ☕ 🍵 🧃 🥤 🧋 🍺 🍻 🥂 🍷 🍸 🍹"),
        "⚽" to split("⚽ 🏀 🏈 ⚾ 🎾 🏐 🏉 🎱 🏓 🏸 🏒 🏏 ⛳ 🏹 🎣 🥊 🥋 ⛸️ 🎿 🏂 🏋️ 🤸 🏊 🚴 🏆 🥇 🥈 🥉 🏅 🎖️ 🎫 🎪 🎭 🎨 🎬 🎤 🎧 🎼 🎹 🥁 🎷 🎺 🎸 🎻 🎲 ♟️ 🎯 🎳 🎮 🧩"),
        "🚗" to split("🚗 🚕 🚙 🚌 🏎️ 🚓 🚑 🚒 🚚 🚜 🛵 🏍️ 🚲 🛴 🚨 🚆 🚇 🚊 🚝 ✈️ 🛫 🛬 🚀 🛸 🚁 ⛵ 🚤 🚢 ⚓ ⛽ 🚦 🗺️ 🗽 🗼 🏰 🏯 🏟️ 🎡 🎢 ⛲ 🏖️ 🏝️ 🏜️ 🌋 ⛰️ 🏔️ 🏕️ 🏠 🏡 🏢 🏥 🏦 🏨 🏫 ⛪ 🕌 🛕 🌇 🌆 🌃 🌉"),
        "💡" to split("⌚ 📱 💻 ⌨️ 🖥️ 🖨️ 🖱️ 💾 💿 📷 📸 📹 🎥 📞 ☎️ 📺 📻 ⏰ ⏳ 🔋 🔌 💡 🔦 🕯️ 💸 💵 💰 💳 💎 🔧 🔨 🛠️ 🔩 ⚙️ 🔫 💣 🔪 🛡️ 🔮 💊 💉 🧬 🔬 🔭 🧹 🧺 🧻 🚽 🛁 🔑 🗝️ 🚪 🛋️ 🛏️ 🎁 🎈 🎉 🎊 ✉️ 📦 📝 📅 📌 📎 ✂️ 🔒 🔓"),
        "❤️" to split("✅ ☑️ ✔️ ❌ ❎ ➕ ➖ ➗ ✖️ ♾️ ❓ ❔ ❕ ❗ 〰️ ⚠️ 🚫 ⛔ 🔞 📵 ♻️ 🔱 ⚜️ 🔰 💲 💱 ©️ ®️ ™️ 🔝 🔜 🔙 🔚 🔛 🆗 🆕 🆒 🆓 🆙 🆘 ℹ️ 🔴 🟠 🟡 🟢 🔵 🟣 ⚫ ⚪ 🟤 🔺 🔻 🔸 🔹 🔶 🔷 ▶️ ⏸️ ⏹️ ⏺️ ⏭️ ⏮️ 🔀 🔁 🔂 ◀️ 🔼 🔽 ⬆️ ⬇️ ⬅️ ➡️ 🏁 🚩 🏳️ 🏴 🏳️‍🌈"),
        SYMBOLS to split("→ ← ↑ ↓ ↔ ⇒ ⇐ ⇔ ↗ ↘ ± × ÷ ≈ ≠ ≤ ≥ ∞ √ ∑ π ° µ ‰ ½ ¼ ¾ ² ³ € £ ¥ ₹ ₩ ₽ ₿ ¢ • … – — « » ‹ › “ ” ‘ ’ § ¶ † ‡ © ® ™ ✓ ✗ ★ ☆ ♠ ♣ ♥ ♦ ♪ ♫ ☐ ☑"),
        KAOMOJI to listOf(
            "¯\\_(ツ)_/¯", "(╯°□°)╯︵┻━┻", "┬─┬ノ(º_ºノ)", "( ͡° ͜ʖ ͡°)", "ಠ_ಠ", "(っ◔◡◔)っ", "ʕ•ᴥ•ʔ",
            "(•_•)", "( •_•)>⌐■-■", "(⌐■_■)", "(ᵔᴥᵔ)", "(◕‿◕)", "(✿◠‿◠)", "(ﾉ◕ヮ◕)ﾉ*:･ﾟ✧", "(づ｡◕‿‿◕｡)づ",
            "(￣▽￣)ノ", "(^_^)/", "(T_T)", "(;´༎ຶД༎ຶ`)", "(ಥ﹏ಥ)", "(╥﹏╥)", "(>_<)", "(¬_¬)", "(-_-)zzz",
            "(°ロ°)", "(⊙_⊙)", "(o_O)", "(・_・;)", "( ˘▽˘)っ♨", "♪~ ᕕ(ᐛ)ᕗ", "ᕦ(ò_óˇ)ᕤ", "(☞ﾟヮﾟ)☞",
            "☜(ﾟヮﾟ☜)", "(ง'̀-'́)ง", "(｡♥‿♥｡)", "♥‿♥", "(´｡• ᵕ •｡`)", "(˶ᵔ ᵕ ᵔ˶)", "(=^･ω･^=)", "U・ᴥ・U",
            "<(￣︶￣)>", "(￣ー￣)", "(*^▽^*)", "\\(^o^)/", "ヽ(°〇°)ﾉ", "(°ー°〃)", "(^_−)☆", "( ´ ▽ ` )b",
        ),
    )

    /** Tabs that hold text faces, shown three to a row and kept out of recents (they contain spaces). */
    const val KAOMOJI = "ツ"
    const val SYMBOLS = "π"
}
