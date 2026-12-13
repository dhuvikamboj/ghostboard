package dev.ghostboard

import android.content.Context
import android.content.res.Configuration
import java.util.Calendar

/** Settings and privacy stats, shared by the keyboard and the app screen. */
class Prefs(private val ctx: Context) {
    private val p = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val s = ctx.getSharedPreferences("stats", Context.MODE_PRIVATE)

    var theme: String get() = p.getString("theme", "system")!!; set(v) = p.edit().putString("theme", v).apply()
    var layout: String get() = p.getString("layout", "qwerty")!!; set(v) = p.edit().putString("layout", v).apply()
    var haptics: Boolean get() = p.getBoolean("haptics", true); set(v) = p.edit().putBoolean("haptics", v).apply()
    var keyHeight: Int get() = p.getInt("keyHeight", 50); set(v) = p.edit().putInt("keyHeight", v).apply()
    /** Key look: rounded, square, bubble, outline or flat. */
    var keyStyle: String get() = p.getString("keyStyle", "rounded")!!; set(v) = p.edit().putString("keyStyle", v).apply()
    /** Key press glow and the ghost that blinks and bounces. */
    var lively: Boolean get() = p.getBoolean("lively", true); set(v) = p.edit().putBoolean("lively", v).apply()
    /** How hard autocorrect tries: off, gentle (one slip, contractions, "i") or normal (also two slips). */
    var correction: String get() = p.getString("correction", "normal")!!; set(v) = p.edit().putString("correction", v).apply()
    /** Word suggestions: completions while you type and the next word after a space. */
    var suggest: Boolean get() = p.getBoolean("suggest", true); set(v) = p.edit().putBoolean("suggest", v).apply()
    var autoCap: Boolean get() = p.getBoolean("autoCap", true); set(v) = p.edit().putBoolean("autoCap", v).apply()
    /** Two spaces in a row make ". ". */
    var dotSpace: Boolean get() = p.getBoolean("dotSpace", true); set(v) = p.edit().putBoolean("dotSpace", v).apply()
    /** A shortcut's name alone ("omw" + space) expands it, not only ";omw". */
    var plainShortcuts: Boolean get() = p.getBoolean("plainShortcuts", true); set(v) = p.edit().putBoolean("plainShortcuts", v).apply()
    /** Other words for the word the cursor is on, shown when you tap into a word. */
    var wordAlts: Boolean get() = p.getBoolean("wordAlts", true); set(v) = p.edit().putBoolean("wordAlts", v).apply()
    /** The skin tone (1-5, light to dark) applied to emoji that have one; 0 for the default yellow. */
    var skinTone: Int get() = p.getInt("skinTone", 0); set(v) = p.edit().putInt("skinTone", v).apply()
    /** Your avatar and your partner's, as [Avatar.encode] strings; empty until made. */
    var avatar: String get() = p.getString("avatar", "")!!; set(v) = p.edit().putString("avatar", v).apply()
    var partner: String get() = p.getString("partnerAvatar", "")!!; set(v) = p.edit().putString("partnerAvatar", v).apply()
    var swipeUp: Boolean get() = p.getBoolean("swipeUp", true); set(v) = p.edit().putBoolean("swipeUp", v).apply()
    var counter: Boolean get() = p.getBoolean("counter", false); set(v) = p.edit().putBoolean("counter", v).apply()
    /** The day you got together (epoch day), or -1. */
    var together: Long get() = p.getLong("together", -1); set(v) = p.edit().putLong("together", v).apply()
    var loveNotes: List<String>
        get() = p.getString("loveNotes", null)?.split('\n')?.filter { it.isNotBlank() } ?: Love.NOTES
        set(v) = p.edit().putString("loveNotes", v.joinToString("\n")).apply()
    /** Pet names autocorrect leaves alone. */
    var nicknames: List<String>
        get() = p.getString("nicknames", "")!!.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        set(v) = p.edit().putString("nicknames", v.joinToString("\n")).apply()
    var scramblePin: Boolean get() = p.getBoolean("scramblePin", true); set(v) = p.edit().putBoolean("scramblePin", v).apply()
    var splitKeys: Boolean get() = p.getBoolean("splitKeys", true); set(v) = p.edit().putBoolean("splitKeys", v).apply()
    var fixAsType: Boolean get() = p.getBoolean("fixAsType", false); set(v) = p.edit().putBoolean("fixAsType", v).apply()
    /** Incognito everywhere until this time (ms), or 0. */
    var incogUntil: Long get() = p.getLong("incogUntil", 0); set(v) = p.edit().putLong("incogUntil", v).apply()
    /** Your saved Ask instructions, shown as buttons in the AI tab. */
    var askSaved: List<String>
        get() = p.getString("askSaved", "")!!.split('\n').filter { it.isNotBlank() }
        set(v) = p.edit().putString("askSaved", v.joinToString("\n")).apply()
    var ghostDefault: Boolean get() = p.getBoolean("ghostDefault", true); set(v) = p.edit().putBoolean("ghostDefault", v).apply()
    var clipSeconds: Int get() = p.getInt("clipSeconds", 60); set(v) = p.edit().putInt("clipSeconds", v).apply()
    var seenTools: Boolean get() = p.getBoolean("seenTools", false); set(v) = p.edit().putBoolean("seenTools", v).apply()
    var shield: Boolean get() = p.getBoolean("shield", true); set(v) = p.edit().putBoolean("shield", v).apply()
    var scrub: Boolean get() = p.getBoolean("scrub", false); set(v) = p.edit().putBoolean("scrub", v).apply()
    var clipHistory: Boolean get() = p.getBoolean("clipHistory", true); set(v) = p.edit().putBoolean("clipHistory", v).apply()
    var cleanLinks: Boolean get() = p.getBoolean("cleanLinks", true); set(v) = p.edit().putBoolean("cleanLinks", v).apply()
    var hiddenChars: Boolean get() = p.getBoolean("hiddenChars", true); set(v) = p.edit().putBoolean("hiddenChars", v).apply()
    var blur: Boolean get() = p.getBoolean("blur", false); set(v) = p.edit().putBoolean("blur", v).apply()
    var forgetDays: Int get() = p.getInt("forgetDays", 0); set(v) = p.edit().putInt("forgetDays", v).apply()
    var numberRow: Boolean get() = p.getBoolean("numberRow", false); set(v) = p.edit().putBoolean("numberRow", v).apply()
    var keyPopup: Boolean get() = p.getBoolean("keyPopup", true); set(v) = p.edit().putBoolean("keyPopup", v).apply()
    var oneHand: String get() = p.getString("oneHand", "off")!!; set(v) = p.edit().putString("oneHand", v).apply()
    var smartPunct: Boolean get() = p.getBoolean("smartPunct", true); set(v) = p.edit().putBoolean("smartPunct", v).apply()
    var sounds: Boolean get() = p.getBoolean("sounds", false); set(v) = p.edit().putBoolean("sounds", v).apply()
    var lock: Boolean get() = p.getBoolean("lock", false); set(v) = p.edit().putBoolean("lock", v).apply()
    var accent: String get() = p.getString("accent", "blue")!!; set(v) = p.edit().putString("accent", v).apply()
    /** Languages the 🌐 key cycles through, and the one in use. */
    var langs: Set<String>
        get() = p.getStringSet("langs", null)?.takeIf { it.isNotEmpty() } ?: setOf("en")
        set(v) = p.edit().putStringSet("langs", v).apply()
    var lang: String get() = p.getString("lang", "en")!!.takeIf { it in langs } ?: langs.first(); set(v) = p.edit().putString("lang", v).apply()
    var recentEmoji: List<String>
        get() = p.getString("recentEmoji", "")!!.split(' ').filter { it.isNotEmpty() }
        set(v) = p.edit().putString("recentEmoji", v.take(24).joinToString(" ")).apply()

    // ---- per-app modes ----

    /** Modes you set by long-pressing the ghost, by package name. */
    fun appModes(): Map<String, String> = p.getStringSet("appModes", emptySet())!!
        .mapNotNull { it.split('=').takeIf { kv -> kv.size == 2 }?.let { kv -> kv[0] to kv[1] } }.toMap()

    fun setAppMode(pkg: String, mode: String?) {
        val m = appModes().toMutableMap()
        if (mode == null) m.remove(pkg) else m[pkg] = mode
        p.edit().putStringSet("appModes", m.map { "${it.key}=${it.value}" }.toSet()).apply()
    }

    /** ghost, live or incognito for this app: your choice first, then sensible defaults. */
    fun modeFor(pkg: String?): String {
        if (pkg == null) return if (ghostDefault) GHOST else LIVE
        appModes()[pkg]?.let { return it }
        return defaultMode(pkg) ?: if (ghostDefault) GHOST else LIVE
    }

    // ---- stats ----

    /** Adds to this week's and all-time counters. Kinds: keys, secrets, wipes, scrubbed, corrected. */
    fun count(kind: String, n: Int = 1) {
        if (n == 0) return
        val week = weekKey()
        val e = s.edit()
        if (s.getString("week", null) != week) {
            for (k in KINDS) e.putInt("last_$k", s.getInt("week_$k", 0)).putInt("week_$k", 0)
            e.putString("week", week)
            e.commit()
            return count(kind, n)
        }
        e.putInt("week_$kind", s.getInt("week_$kind", 0) + n).putInt("all_$kind", s.getInt("all_$kind", 0) + n).apply()
    }

    fun stat(scope: String, kind: String): Int =
        if (scope == "week" && s.getString("week", null) != weekKey()) 0 else s.getInt("${scope}_$kind", 0)

    fun resetStats() = s.edit().clear().apply()

    /** Adds per-letter counts: [hits] presses and [misses] letters deleted straight after being typed. */
    fun countKeys(hits: Map<Char, Int>, misses: Map<Char, Int>) {
        if (hits.isEmpty() && misses.isEmpty()) return
        val e = s.edit()
        for ((k, n) in hits) e.putInt("hk_$k", s.getInt("hk_$k", 0) + n)
        for ((k, n) in misses) e.putInt("hm_$k", s.getInt("hm_$k", 0) + n)
        e.apply()
    }

    /** All-time (presses, misses) for [k]. */
    fun keyStat(k: Char) = s.getInt("hk_$k", 0) to s.getInt("hm_$k", 0)

    private fun weekKey() = Calendar.getInstance().let { "${it.get(Calendar.YEAR)}-${it.get(Calendar.WEEK_OF_YEAR)}" }

    fun dark(): Boolean = when (theme) {
        "light" -> false
        "dark", "oled", "aurora", "sunset", "ocean", "neon" -> true
        else -> ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }

    companion object {
        const val GHOST = "ghost"
        const val LIVE = "live"
        const val INCOGNITO = "incognito"
        /** Accent colours: (on dark, on light). */
        val ACCENTS = linkedMapOf(
            "blue" to (0xFFA4BEFF.toInt() to 0xFF3D63DD.toInt()), "green" to (0xFF7BD88F.toInt() to 0xFF1E8E3E.toInt()),
            "pink" to (0xFFFF8FB8.toInt() to 0xFFC2185B.toInt()), "orange" to (0xFFFFB870.toInt() to 0xFFD9650B.toInt()),
            "purple" to (0xFFC9A4FF.toInt() to 0xFF7A3FD1.toInt()), "red" to (0xFFFF8A80.toInt() to 0xFFD32F2F.toInt()),
            "teal" to (0xFF64D8CB.toInt() to 0xFF00897B.toInt()), "gold" to (0xFFFFD54F.toInt() to 0xFFA67C00.toInt()),
            "grey" to (0xFFD0D3DA.toInt() to 0xFF4A4F5C.toInt()),
        )
        val KINDS = listOf("keys", "secrets", "wipes", "scrubbed", "corrected", "links", "hidden", "tkeys", "tdels", "tds", "sealed", "ai")

        private val BROWSERS_SOCIAL = setOf(
            "com.android.chrome", "org.mozilla.firefox", "com.brave.browser", "com.microsoft.emmx",
            "com.sec.android.app.sbrowser", "com.opera.browser", "com.duckduckgo.mobile.android",
            "com.instagram.android", "com.facebook.katana", "com.facebook.orca", "com.twitter.android",
            "com.zhiliaoapp.musically", "com.snapchat.android", "com.reddit.frontpage", "com.linkedin.android",
            "com.whatsapp", "org.telegram.messenger", "com.discord",
        )
        private val NOTES = setOf(
            "com.google.android.keep", "com.samsung.android.app.notes", "md.obsidian",
            "com.microsoft.office.onenote", "com.simplemobiletools.notes.pro", "net.cozic.joplin",
        )
        private val MONEY = setOf(
            "com.paypal.android.p2pmobile", "com.venmo", "com.squareup.cash", "com.revolut.revolut",
            "com.google.android.apps.nbu.paisa.user", "net.one97.paytm", "com.phonepe.app",
            "com.chase.sig.android", "com.wf.wellsfargomobile", "com.infonow.bofa", "com.monzo.android",
            "com.coinbase.android", "com.robinhood.android",
        )

        /** Built-in guesses: browsers and social apps get ghost, notes get live, money apps get incognito. */
        fun defaultMode(pkg: String): String? = when {
            pkg in MONEY || Regex("bank|wallet|finance|\\.pay").containsMatchIn(pkg) -> INCOGNITO
            pkg in BROWSERS_SOCIAL -> GHOST
            pkg in NOTES -> LIVE
            else -> null
        }
    }
}
