package dev.ghostboard

import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/** The app screen: status, a place to try the keyboard, the privacy report, then settings in cards. */
class SetupActivity : Activity() {
    private val prefs by lazy { Prefs(this) }
    private lateinit var body: LinearLayout
    private val ACCENT get() = (Prefs.ACCENTS[prefs.accent] ?: Prefs.ACCENTS.getValue("blue")).first
    private var unlocked = false
    private var asking = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(12), dp(18), dp(32)) }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(BG)
            isVerticalScrollBarEnabled = false
            addView(body)
            // Android 15+ draws edge to edge: keep content clear of the status and navigation bars.
            setOnApplyWindowInsetsListener { v, ins ->
                @Suppress("DEPRECATION")
                v.setPadding(0, ins.systemWindowInsetTop, 0, ins.systemWindowInsetBottom)
                ins
            }
        })
    }

    override fun onResume() {
        super.onResume()
        // Locked: recents thumbnails and screenshots show nothing, and the content waits for your PIN.
        if (prefs.lock) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (prefs.lock && !unlocked) { body.removeAllViews(); if (!asking) unlock(); return }
        build()
    }

    // The keyboard picker is a dialog, so picking Ghostboard there doesn't resume this screen: refresh when it closes.
    private fun isCurrent() = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith(packageName) == true
    private var shownCurrent: Boolean? = null

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && shownCurrent != null && shownCurrent != isCurrent() && !(prefs.lock && !unlocked)) build()
    }

    override fun onStop() {
        super.onStop()
        if (!asking) unlocked = false  // lock again whenever the screen is left
    }

    private fun unlock() {
        @Suppress("DEPRECATION")
        val i = getSystemService(KeyguardManager::class.java)
            .createConfirmDeviceCredentialIntent("Ghostboard", "Unlock to see your notes, shortcuts and settings")
        if (i == null) { unlocked = true; build(); return }  // no screen lock set any more
        asking = true
        @Suppress("DEPRECATION") startActivityForResult(i, 1)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        asking = false
        if (requestCode == 3) return data?.data.let { if (resultCode == RESULT_OK && it != null) addDoc(it) }
        if (requestCode == 2) return data?.data.let { if (resultCode == RESULT_OK && it != null) importModel(it) }
        if (resultCode == RESULT_OK) unlocked = true else finish()
    }

    private var screen = "home"
    private var shownScreen = "home"

    private val MENU = listOf(
        Triple("looks", "Look and feel", "Theme, key style, size, sounds and feel"),
        Triple("typing", "Typing", "Autocorrect, suggestions, languages, shortcuts"),
        Triple("privacy", "Privacy", "Ghost mode, scrubbers, clipboard, per-app modes"),
        Triple("ai", "On-device AI", "The model and the files it can read"),
        Triple("you", "You and your partner", "Avatar, notes, together since"),
        Triple("activity", "Activity", "This week, milestones, typing map"),
        Triple("tricks", "Tricks", "Gestures and shortcuts worth knowing"),
    )

    private fun open(id: String) { screen = id; build() }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (screen != "home" && !(prefs.lock && !unlocked)) open("home") else @Suppress("DEPRECATION") super.onBackPressed() }

    private fun build() {
        val sv = body.parent as ScrollView
        val y = if (screen == shownScreen) sv.scrollY else 0  // after an edit stay put; a new screen starts at the top
        shownScreen = screen
        sv.post { sv.scrollTo(0, y) }
        body.removeAllViews()
        if (screen == "home") {
            hero()
            section("The basics").apply { tips(BASICS) }
            heading("Settings")
            card().apply { for ((id, title, sub) in MENU) item({ open(id) }) {
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(label(title, 16f, INK)); addView(label(sub, 13f, DIM))
                }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(label("\u203A", 22f, DIM))
            } }
        } else {
            body.addView(label("\u2039  Settings", 16f, ACCENT, bold = true).apply {
                setPadding(dp(4), dp(10), dp(12), dp(10)); contentDescription = "Back to settings"; setOnClickListener { open("home") }
            })
            body.addView(label(MENU.first { it.first == screen }.second, 28f, INK, bold = true).apply { setPadding(dp(4), dp(4), 0, dp(4)) })
            when (screen) {
                "looks" -> looks()
                "typing" -> { typing(); languages(); shortcuts() }
                "privacy" -> { privacy(); apps() }
                "ai" -> { ai(); files() }
                "you" -> { couples(); avatars(); notes() }
                "activity" -> { report(); milestones(); heatmap() }
                "tricks" -> section("Tricks").apply { tips(TIPS) }
            }
        }
        body.addView(label("No internet permission. Nothing you type leaves this phone.", 13f, DIM).apply {
            gravity = Gravity.CENTER; setPadding(dp(24), dp(28), dp(24), 0)
        })
    }


    private fun privacy() {
        section("Privacy").apply {
            toggle("Ghost mode by default", "Words reach apps whole, with scrambled timing", { prefs.ghostDefault }) { prefs.ghostDefault = it }
            toggle("Scrambled PIN pad", "PIN fields show the digits in a new order each time", { prefs.scramblePin }) { prefs.scramblePin = it }
            toggle("Screen-capture shield", "Recordings and screenshots see a black box", { prefs.shield }) { prefs.shield = it }
            toggle("Writing-style scrubber", "Evens out contractions, spellings, \"!!!\" and \"sooo\"", { prefs.scrub }) { prefs.scrub = it }
            toggle("Clean links", "Strips tracking tags like utm_ and fbclid from links you type or copy", { prefs.cleanLinks }) { prefs.cleanLinks = it }
            toggle("Remove hidden characters", "Invisible watermarks and look-alike letters in copied text", { prefs.hiddenChars }) { prefs.hiddenChars = it }
            toggle("Hide the word while typing", "The strip shows •••• so people nearby can't read it", { prefs.blur }) { prefs.blur = it }
            toggle("Clipboard history", "Last 10 copies, memory only, gone in 5 minutes", { prefs.clipHistory }) { prefs.clipHistory = it }
            choice("Clear clipboard after", listOf("Never" to 0, "30 s" to 30, "1 min" to 60, "5 min" to 300), prefs.clipSeconds) { prefs.clipSeconds = it }
            toggle("Lock this screen", "Needs your phone's PIN, pattern or fingerprint to open", { prefs.lock }) { on ->
                if (on && !getSystemService(KeyguardManager::class.java).isDeviceSecure) {
                    Toast.makeText(this@SetupActivity, "Set a screen lock in your phone's settings first.", Toast.LENGTH_LONG).show()
                    build()
                } else { prefs.lock = on; unlocked = true }
            }
            choice("Forget words you stop using after", listOf("Never" to 0, "30 days" to 30, "90 days" to 90), prefs.forgetDays) { prefs.forgetDays = it }
        }

    }

    private fun looks() {
        section("Keyboard").apply {
            choice("Theme", listOf("System" to "system", "Light" to "light", "Dark" to "dark", "Black" to "oled",
                "Aurora" to "aurora", "Sunset" to "sunset", "Ocean" to "ocean", "Neon" to "neon"), prefs.theme) { prefs.theme = it }
            choice("Layout", listOf("QWERTY" to "qwerty", "QWERTZ" to "qwertz", "AZERTY" to "azerty"), prefs.layout) { prefs.layout = it }
            swatches()
            choice("Key style", listOf("Rounded" to "rounded", "Glass" to "glass", "Square" to "square", "Bubble" to "bubble", "Outline" to "outline", "Flat" to "flat"),
                prefs.keyStyle) { prefs.keyStyle = it }
            toggle("Word and character count", "Shown in the strip while you type", { prefs.counter }) { prefs.counter = it }
            choice("One-handed", listOf("Off" to "off", "Left" to "left", "Right" to "right"), prefs.oneHand) { prefs.oneHand = it }
            slider()
            toggle("Number row", "1–0 above the letters", { prefs.numberRow }) { prefs.numberRow = it }
            toggle("Swipe up for numbers and symbols", "Swipe up on a letter for the small character on it", { prefs.swipeUp }) { prefs.swipeUp = it }
            toggle("Split keys", "In landscape and on tablets, a gap for two thumbs", { prefs.splitKeys }) { prefs.splitKeys = it }
            toggle("Lively keyboard", "Keys glow and pop when pressed; the ghost blinks and bounces as you type", { prefs.lively }) { prefs.lively = it }
            toggle("Key preview", "A bubble shows the key you press", { prefs.keyPopup }) { prefs.keyPopup = it }
            toggle("Vibrate on key press", null, { prefs.haptics }) { prefs.haptics = it }
            toggle("Key sounds", "The phone's own key click", { prefs.sounds }) { prefs.sounds = it }
        }
    }

    private fun typing() {
        section("Typing").apply {
            choice("Autocorrect", listOf("Off" to "off", "Gentle" to "gentle", "Normal" to "normal"), prefs.correction) { prefs.correction = it }
            toggle("Shortcuts without ;", "Typing a shortcut's name and space expands it, like omw", { prefs.plainShortcuts }) { prefs.plainShortcuts = it }
            toggle("Other words when you tap a word", "Tap into a word you typed to swap it for another", { prefs.wordAlts }) { prefs.wordAlts = it }
            toggle("Word suggestions", "Completions as you type, and the next word after a space", { prefs.suggest }) { prefs.suggest = it }
            toggle("Capitalise sentences", "Start each sentence with a capital letter", { prefs.autoCap }) { prefs.autoCap = it }
            toggle("Double space for full stop", "Tap space twice to end a sentence", { prefs.dotSpace }) { prefs.dotSpace = it }
            toggle("Smart punctuation", "-- to —, ... to …, curly quotes, and ( [ \" close themselves", { prefs.smartPunct }) { prefs.smartPunct = it }
        }

    }

    private fun languages() {
        section("Languages").apply {
            addView(label("Turn on more than one and a language key appears next to the emoji key. Tap it to switch.", 14f, DIM).apply {
                setPadding(dp(18), dp(16), dp(18), dp(8))
            })
            val desc = mapOf(
                "en" to "English", "hinglish" to "Hindi in English letters, mixed with English",
                "hi" to "Hindi in Devanagari, InScript keys", "pa" to "Punjabi in Gurmukhi, InScript keys. Learns as you type",
                "pinglish" to "Punjabi in English letters, mixed with English",
            )
            for (l in Langs.ALL) toggle(l.name, desc[l.id], { l.id in prefs.langs }) { on ->
                val next = if (on) prefs.langs + l.id else prefs.langs - l.id
                prefs.langs = next.ifEmpty { setOf("en") }
                build()
            }
        }

    }

    private fun LinearLayout.tips(list: List<Pair<String, String>>) {
        for ((icon, t) in list) item {
            addView(label(icon, 20f, ACCENT).apply { gravity = Gravity.CENTER; Icons.show(this, icon, 22, Icons.TIPS) }, LinearLayout.LayoutParams(dp(28), -2).apply { marginEnd = dp(14) })
            addView(label(t, 15f, INK), LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    // ---- top: status + try it ----

    private fun hero() {
        body.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(20), dp(4), dp(18))
            addView(label("", 40f, ACCENT).apply { Icons.show(this, "👻", 44); setPadding(0, 0, dp(14), 0) })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(label("Ghostboard", 28f, INK, bold = true))
                addView(label("Hides how you type, not just what.", 15f, DIM))
            })
        })

        val imm = getSystemService(InputMethodManager::class.java)
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = isCurrent().also { shownCurrent = it }
        if (enabled && current) {
            body.addView(label("●  Active keyboard", 14f, GOOD).apply {
                background = round(GOOD and 0x00FFFFFF or 0x22000000, 99)
                setPadding(dp(14), dp(7), dp(14), dp(7))
            }, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(14) })
        } else {
            card().apply {
                pad()
                addView(label("Two steps to start", 17f, INK, bold = true))
                addView(label("Ghostboard needs no permissions. Android just asks you to turn it on.", 14f, DIM).apply { setPadding(0, dp(4), 0, dp(12)) })
                addView(button(if (enabled) "✓  Enabled" else "1   Enable Ghostboard", !enabled) { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) })
                addView(button(if (current) "✓  Selected" else "2   Switch to Ghostboard", enabled && !current) { imm.showInputMethodPicker() })
            }
        }

        body.addView(EditText(this).apply {
            hint = "Try it here…"
            setTextColor(INK); setHintTextColor(DIM); textSize = 17f
            background = round(CARD2, 16)
            setPadding(dp(18), dp(16), dp(18), dp(16))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
    }

    // ---- privacy report ----

    private fun report() {
        heading("This week")
        val c = card().apply { pad() }
        c.addView(label("%,d".format(prefs.stat("week", "keys")), 44f, ACCENT, bold = true))
        c.addView(label("keystrokes hidden from apps", 15f, INK))
        c.addView(label("%,d all time".format(prefs.stat("all", "keys")), 13f, DIM).apply { setPadding(0, dp(2), 0, dp(16)) })
        val tiles = listOf(
            "secrets" to "secrets stopped", "wipes" to "clipboard wipes", "links" to "links cleaned",
            "hidden" to "hidden characters", "corrected" to "typos fixed", "scrubbed" to "words scrubbed",
        )
        for (pair in tiles.chunked(2)) c.addView(LinearLayout(this).apply {
            for ((k, name) in pair) addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = round(CARD2, 14)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                addView(label("%,d".format(prefs.stat("week", k)), 24f, INK, bold = true))
                addView(label(name, 13f, DIM))
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) })
        }, LinearLayout.LayoutParams(-1, -2).apply { marginStart = -dp(4); marginEnd = -dp(4) })
        // Typing speed, from totals only: keys, deletes and active time. Needs a little typing to mean anything.
        val k = prefs.stat("week", "tkeys"); val ds = prefs.stat("week", "tds")
        val speed = if (k >= 50 && ds > 0) listOf(
            "%d".format((k / 5.0 / (ds / 600.0)).toInt()) to "words per minute",
            "%d%%".format(((1 - prefs.stat("week", "tdels").toDouble() / k).coerceIn(0.0, 1.0) * 100).toInt()) to "keys not deleted",
        ) else listOf("–" to "words per minute", "–" to "keys not deleted")
        c.addView(LinearLayout(this).apply {
            for ((v, name) in speed) addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = round(CARD2, 14)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                addView(label(v, 24f, ACCENT, bold = true))
                addView(label(name, 13f, DIM))
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) })
        }, LinearLayout.LayoutParams(-1, -2).apply { marginStart = -dp(4); marginEnd = -dp(4) })
        c.addView(label("Reset", 14f, ACCENT).apply {
            setPadding(dp(4), dp(14), dp(4), 0)
            setOnClickListener { prefs.resetStats(); build() }
        })
    }

    /** Which letters you press most (colour) and how often you delete one straight away (%). Counts only. */
    /** Small offline milestones, from the all-time counters above. */
    private fun milestones() {
        val list = listOf(
            Triple("keys", 100, "100 keystrokes hidden"), Triple("secrets", 1, "First secret stopped"),
            Triple("sealed", 1, "First sealed message"), Triple("wipes", 1, "First clipboard wipe"),
            Triple("links", 10, "10 links cleaned"), Triple("ai", 10, "10 answers from on-device AI"),
            Triple("keys", 10_000, "10,000 keystrokes hidden"), Triple("keys", 100_000, "100,000 keystrokes hidden"),
        )
        val got = list.count { (k, goal) -> prefs.stat("all", k) >= goal }
        val c = section("Milestones · $got of ${list.size}")
        for ((k, goal, name) in list) {
            val n = prefs.stat("all", k)
            c.item {
                addView(label(if (n >= goal) "✓" else "○", 18f, if (n >= goal) ACCENT else DIM, bold = true).apply { gravity = Gravity.CENTER },
                    LinearLayout.LayoutParams(dp(28), -2).apply { marginEnd = dp(14) })
                addView(label(name, 15f, if (n >= goal) INK else DIM), LinearLayout.LayoutParams(0, -2, 1f))
                if (n < goal) addView(label("%,d / %,d".format(n, goal), 13f, DIM))
            }
        }
    }

    private fun heatmap() {
        val rows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        val stats = rows.joinToString("").associateWith { prefs.keyStat(it) }
        val max = stats.values.maxOf { it.first }
        if (max < 50) return  // not enough typing to say anything
        heading("Your keys")
        val c = card().apply { pad() }
        for (row in rows) c.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            for (k in row) {
                val (hits, miss) = stats.getValue(k)
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    background = round(ACCENT and 0x00FFFFFF or ((40 + 215 * hits / max) shl 24), 8)
                    addView(label(k.toString(), 16f, INK, bold = true).apply { gravity = Gravity.CENTER })
                    addView(label(if (hits >= 20) "${100 * miss / hits}%" else "", 10f, INK).apply { gravity = Gravity.CENTER })
                }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { if (row.length < 10) { val m = dp(14) * (10 - row.length); marginStart = m; marginEnd = m } })
        c.addView(label("Brighter keys get more presses. The % is how often that letter was deleted right after you typed it. " +
            "Only counts per letter are kept, never what you typed. Reset above clears this too.", 13f, DIM).apply { setPadding(dp(4), dp(14), dp(4), 0) })
    }

    // ---- text shortcuts ----

    // ---- for couples ----

    private fun couples() {
        val c = section("For the two of you")
        val today = java.time.LocalDate.now()
        val since = prefs.together.takeIf { it != -1L }?.let(java.time.LocalDate::ofEpochDay)
        val keyFile = java.io.File(noBackupFilesDir, Love.KEY_FILE)
        c.addView(label(
            if (since != null) Love.together(since, today) + "\n" + Love.anniversary(since, today)
            else "Pencil → the heart tab in the keyboard has sweeter rewrites, love notes, and one-tap sealing with a passphrase you share.",
            if (since != null) 16f else 14f, if (since != null) ACCENT else DIM).apply { setPadding(dp(18), dp(16), dp(18), dp(8)) })
        c.item({
            val d = since ?: today
            android.app.DatePickerDialog(this, { _, y, m, day ->
                prefs.together = java.time.LocalDate.of(y, m + 1, day).toEpochDay(); build()
            }, d.year, d.monthValue - 1, d.dayOfMonth).apply { datePicker.maxDate = System.currentTimeMillis() }.show()
        }) {
            addView(label(if (since == null) "+  Together since…" else "Together since ${Love.nice(since)}  (;us, ;anniv)", 16f, if (since == null) ACCENT else INK))
        }
        c.item({ editOurKey(keyFile) }) {
            addView(label(if (keyFile.exists()) "Our key is set (tap to change)" else "+  Set our key", 16f, if (keyFile.exists()) INK else ACCENT))
        }
        if (keyFile.exists()) c.item({ keyFile.delete(); build() }) { addView(label("Remove our key", 16f, DIM)) }
        c.item({ editLines("Love notes", "One per line", prefs.loveNotes) { prefs.loveNotes = it.ifEmpty { Love.NOTES } } }) {
            addView(label("Love notes: " + prefs.loveNotes.joinToString(" · "), 15f, INK).apply {
                maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            })
        }
        c.item({ editLines("Nicknames", "One per line. Autocorrect never changes these.", prefs.nicknames) { prefs.nicknames = it } }) {
            addView(label(if (prefs.nicknames.isEmpty()) "+  Nicknames autocorrect leaves alone" else "Nicknames: " + prefs.nicknames.joinToString(", "),
                15f, if (prefs.nicknames.isEmpty()) ACCENT else INK).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        }
    }

    /** Our key: a passphrase you agree on in person. Seal and Open in the heart tab use it without asking. */
    private fun editOurKey(f: java.io.File) {
        val pw = EditText(this).apply {
            hint = "Passphrase you both know"; setTextColor(INK); setHintTextColor(DIM)
            background = round(CARD2, 12); setPadding(dp(14), dp(12), dp(14), dp(12))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Our key")
            .setMessage("Agree on it in person, not in the chat you'll use it in. Kept encrypted on this phone.")
            .setView(LinearLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(pw, LinearLayout.LayoutParams(-1, -2)) })
            .setPositiveButton("Save") { _, _ -> pw.text.toString().takeIf { it.isNotBlank() }?.let { Vault.write(f, it) }; build() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun editLines(title: String, hint: String, now: List<String>, save: (List<String>) -> Unit) {
        val box = EditText(this).apply {
            this.hint = hint; setText(now.joinToString("\n")); setTextColor(INK); setHintTextColor(DIM)
            background = round(CARD2, 12); setPadding(dp(14), dp(12), dp(14), dp(12))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(title)
            .setView(LinearLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(box, LinearLayout.LayoutParams(-1, -2)) })
            .setPositiveButton("Save") { _, _ -> save(box.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }); build() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun shortcuts() {
        val c = section("Text shortcuts")
        val all = Shortcuts.load(this)
        c.addView(label("Type ; and a name, like ;addr, and press space to insert the saved text. Built in: ;date, ;time, ;now, ;us, ;anniv. Add blanks like {time} and the keyboard asks for them. Encrypted on this phone.", 14f, DIM).apply {
            setPadding(dp(18), dp(16), dp(18), dp(8))
        })
        for ((k, v) in all.toSortedMap()) c.item({ editShortcut(k, v) }) {
            addView(label(";$k", 16f, ACCENT, bold = true).apply { minWidth = dp(76) })
            addView(label(v.replace('\n', ' '), 15f, INK).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END },
                LinearLayout.LayoutParams(0, -2, 1f))
            addView(label("✕", 16f, DIM).apply { Icons.show(this, "✕", 20); contentDescription = "Remove"
                setPadding(dp(14), dp(8), dp(4), dp(8))
                contentDescription = "Delete ;$k"
                setOnClickListener { Shortcuts.save(this@SetupActivity, all - k); build() }
            })
        }
        c.item({ editShortcut(null, "") }) { addView(label("+  Add shortcut", 16f, ACCENT)) }
    }

    private fun editShortcut(old: String?, text: String) {
        fun field(h: String, v: String, multi: Boolean) = EditText(this).apply {
            hint = h; setText(v); setTextColor(INK); setHintTextColor(DIM)
            background = round(CARD2, 12); setPadding(dp(14), dp(12), dp(14), dp(12))
            inputType = InputType.TYPE_CLASS_TEXT or if (multi) InputType.TYPE_TEXT_FLAG_MULTI_LINE else InputType.TYPE_TEXT_VARIATION_FILTER
        }
        val name = field("Name, like addr", old.orEmpty(), false)
        val body = field("Text to insert", text, true)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0)
            addView(name, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            addView(body)
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(if (old == null) "New shortcut" else "Edit ;$old")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val k = name.text.toString().trim().removePrefix(";").lowercase().filter { it.isLetterOrDigit() }
                val v = body.text.toString()
                if (k.isNotEmpty() && v.isNotBlank()) {
                    Shortcuts.save(this, Shortcuts.load(this).toMutableMap().apply { old?.let(::remove); put(k, v) })
                }
                build()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ---- on-device AI ----

    private var copying = false
    @Volatile private var copyPct = -1                  // model copy progress, or -1 while the size is unknown
    private var copyBar: android.widget.ProgressBar? = null

    private fun ai() {
        val c = section("On-device AI")
        val f = Llm.file(this)
        c.addView(label(
            if (copying) "Copying the model… keep this screen open. It takes a minute or two."
            else if (f.length() > 0) "Model ready (${f.length() / 1_000_000} MB). In the keyboard, pencil → AI fixes or rewrites " +
                "your text, and Replies suggests replies to a message you copied. It runs on this phone: no internet, nothing is sent."
            else "Fix grammar, rewrite and suggest replies with a small language model that runs on this phone, " +
                "without internet. Download a .gguf model once (Qwen3.5-2B Q4_0, 1.2 GB, works best; Qwen3.5-0.8B Q4_0, 507 MB, " +
                "for smaller phones), then load it here.",
            14f, DIM).apply { setPadding(dp(18), dp(16), dp(18), dp(8)) })
        if (copying) {
            // How far the copy is; it spins until the size is known.
            copyBar = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100; isIndeterminate = copyPct < 0; progress = copyPct.coerceAtLeast(0)
                progressTintList = android.content.res.ColorStateList.valueOf(ACCENT)
                indeterminateTintList = progressTintList
            }
            c.addView(copyBar, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(18), 0, dp(18), dp(18)) })
            return
        }
        c.item({
            asking = true  // the file picker must not re-lock this screen
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 2)
        }) { addView(label(if (f.length() > 0) "Replace model…" else "+  Load model file…", 16f, ACCENT)) }
        if (f.length() == 0L) return
        c.toggle("Fix as you type", "After each sentence, the AI's corrected version waits in the strip. Uses more battery",
            { prefs.fixAsType }) { prefs.fixAsType = it }
        val style = Style.load(this)
        c.item({ editLines("Reply in my style", "A few messages the way you usually text, one per line. Kept encrypted.", style) { Style.save(this, it) } }) {
            addView(label(if (style.isEmpty()) "+  Teach replies your style" else "My style: ${style.size} example${if (style.size == 1) "" else "s"} (tap to edit)",
                16f, if (style.isEmpty()) ACCENT else INK))
        }
        c.item({ Llm.free(); f.delete(); build() }) { addView(label("Remove model", 16f, DIM)) }
    }

    /** Copies the picked file into private storage. The picker grants access to that one file: no permission needed. */
    private fun importModel(uri: android.net.Uri) {
        val total = runCatching {
            contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { if (it.moveToFirst()) it.getLong(0) else 0L }
        }.getOrNull() ?: 0L
        copying = true; copyPct = -1; build()
        Thread {
            val tmp = java.io.File(noBackupFilesDir, "model.part")
            val ok = runCatching {
                contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { o ->
                    val buf = ByteArray(1 shl 20); var done = 0L
                    while (true) {
                        val n = i.read(buf); if (n < 0) break
                        o.write(buf, 0, n); done += n
                        val p = if (total > 0) (done * 100 / total).toInt() else -1
                        if (p != copyPct) { copyPct = p; runOnUiThread { copyBar?.apply { isIndeterminate = p < 0; progress = p.coerceAtLeast(0) } } }
                    }
                } }
                val magic = tmp.inputStream().use { String(it.readNBytes(4)) }
                require(magic == "GGUF")
                Llm.free()
                tmp.renameTo(Llm.file(this))
            }.getOrDefault(false)
            if (!ok) tmp.delete()
            runOnUiThread {
                copying = false; build()
                Toast.makeText(this, if (ok) "Model loaded." else "That isn't a .gguf model file.", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    // ---- private notes ----

    private fun notes() {
        val c = section("Private notes")
        val all = Notes.load(this)
        c.addView(label("In the keyboard, pencil → Privacy → Notes lists these. Tap one to insert it. Encrypted on this phone.", 14f, DIM).apply {
            setPadding(dp(18), dp(16), dp(18), dp(8))
        })
        all.forEachIndexed { i, n ->
            c.item({ editNote(i, n) }) {
                addView(label(n.replace('\n', ' '), 15f, INK).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END },
                    LinearLayout.LayoutParams(0, -2, 1f))
                addView(label("✕", 16f, DIM).apply { Icons.show(this, "✕", 20); contentDescription = "Remove"
                    setPadding(dp(14), dp(8), dp(4), dp(8))
                    contentDescription = "Delete note"
                    setOnClickListener { Notes.save(this@SetupActivity, all.filterIndexed { j, _ -> j != i }); build() }
                })
            }
        }
        c.item({ editNote(-1, "") }) { addView(label("+  Add note", 16f, ACCENT)) }
    }

    private fun editNote(i: Int, text: String) {
        val f = EditText(this).apply {
            hint = "Note"; setText(text); setTextColor(INK); setHintTextColor(DIM); minLines = 3
            background = round(CARD2, 12); setPadding(dp(14), dp(12), dp(14), dp(12))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(if (i < 0) "New note" else "Edit note")
            .setView(LinearLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(f, LinearLayout.LayoutParams(-1, -2)) })
            .setPositiveButton("Save") { _, _ ->
                val t = f.text.toString().trim()
                val all = Notes.load(this).toMutableList()
                if (i >= 0) all.removeAt(i)
                if (t.isNotEmpty()) all.add(maxOf(i, 0).coerceAtMost(all.size), t)
                Notes.save(this, all); build()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ---- avatar ----

    private var editingPartner = false
    private val thumbPool by lazy { java.util.concurrent.Executors.newSingleThreadExecutor() }

    private fun thumb(a: Avatar) = android.graphics.Bitmap.createBitmap(160, 160, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
        android.graphics.Canvas(b).apply { translate(-25f, -10f); scale(0.3f, 0.3f); Peeps.draw(this, this@SetupActivity, a) }
    }

    private fun avatars() {
        val c = section("Avatar")
        fun load(partner: Boolean) = Avatar.decode(if (partner) prefs.partner else prefs.avatar)
        var av = load(editingPartner) ?: Avatar.random().also { if (editingPartner) prefs.partner = it.encode() else prefs.avatar = it.encode() }
        val preview = ImageView(this).apply { adjustViewBounds = true }
        val refresh = ArrayList<() -> Unit>()   // repaint the selection rings
        val rerender = ArrayList<Pair<String, () -> Unit>>()  // redraw the thumbnails: (strip title, redraw)
        /** After a change, every strip but [except] shows the new avatar (new hair on every face, and so on). */
        fun redraw(except: String? = null) = rerender.forEach { if (it.first != except) it.second() }
        fun changed() {
            if (editingPartner) prefs.partner = av.encode() else prefs.avatar = av.encode()
            val me = Avatar.decode(prefs.avatar) ?: av
            preview.setImageBitmap(Stickers.render(this, if (editingPartner) (Avatar.decode(prefs.partner) ?: av) else me, null, Stickers.POSES[0]))
            refresh.forEach { it() }
        }
        c.addView(label("Your cartoon self for stickers. In the keyboard, the emoji panel has a stickers tab with you in many moods. " +
            "Artwork: Open Peeps by Pablo Stanley (CC0).", 14f, DIM).apply { setPadding(dp(18), dp(16), dp(18), dp(8)) })
        c.item {
            for ((i, t) in listOf("Me", "Partner").withIndex()) addView(label(t, 15f, if ((i == 1) == editingPartner) BG else INK, bold = (i == 1) == editingPartner).apply {
                gravity = Gravity.CENTER; setPadding(dp(14), dp(10), dp(14), dp(10))
                background = round(if ((i == 1) == editingPartner) ACCENT else CARD2, 10)
                setOnClickListener { editingPartner = i == 1; build() }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
        c.item { addView(preview, LinearLayout.LayoutParams(dp(200), dp(200)).apply { gravity = Gravity.CENTER_HORIZONTAL }); gravity = Gravity.CENTER }

        /** A row of picture choices: [none] adds a "None" first, [variant] makes the avatar a thumbnail would show. */
        fun strip(title: String, count: Int, none: Boolean, get: () -> Int, set: (Int) -> Unit, variant: (Avatar, Int) -> Avatar) = c.item {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.NO_GRAVITY
            setPadding(dp(18), dp(12), dp(10), dp(12))
            addView(label(title, 16f, INK).apply { setPadding(0, 0, 0, dp(8)) })
            val row = LinearLayout(context)
            addView(HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; addView(row) })
            for (i in (if (none) -1 else 0) until count) {
                val iv = ImageView(context).apply {
                    contentDescription = "$title ${i + 1}"
                    setOnClickListener { set(i); changed(); redraw(title) }
                    if (i < 0) { setImageDrawable(null) }
                }
                if (i < 0) row.addView(label("None", 13f, INK).apply {
                    gravity = Gravity.CENTER; setOnClickListener { set(-1); changed(); redraw(title) }; tag = i
                }, LinearLayout.LayoutParams(dp(64), dp(64)).apply { setMargins(0, 0, dp(8), 0) })
                else row.addView(iv, LinearLayout.LayoutParams(dp(64), dp(64)).apply { setMargins(0, 0, dp(8), 0) })
                val v = row.getChildAt(row.childCount - 1)
                refresh += { v.background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(CARD2); if (get() == i) setStroke(dp(3), ACCENT) } }
                if (i >= 0) {
                    var ver = 0  // only the newest request for this thumbnail is drawn
                    val draw = { val v = ++ver; thumbPool.execute { if (v == ver) { val b = thumb(variant(av.copy(), i)); runOnUiThread { iv.setImageBitmap(b) } } } }
                    draw(); rerender += title to draw
                }
            }
        }
        strip("Hair", Avatar.HEADS, false, { av.head }, { av.head = it }) { a, i -> a.also { it.head = i } }
        strip("Face", Avatar.FACES, false, { av.face }, { av.face = it }) { a, i -> a.also { it.face = i } }
        strip("Beard", Avatar.BEARDS, true, { av.beard }, { av.beard = it }) { a, i -> a.also { it.beard = i } }
        strip("Glasses", Avatar.GLASSES, true, { av.glasses }, { av.glasses = it }) { a, i -> a.also { it.glasses = i } }
        strip("Mask", Avatar.MASKS, true, { av.mask }, { av.mask = it }) { a, i -> a.also { it.mask = i } }

        fun dots(title: String, colors: IntArray, get: () -> Int, set: (Int) -> Unit) = c.item {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.NO_GRAVITY
            setPadding(dp(18), dp(12), dp(10), dp(12))
            addView(label(title, 16f, INK).apply { setPadding(0, 0, 0, dp(8)) })
            val row = LinearLayout(context)
            addView(HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false; addView(row) })
            colors.forEachIndexed { i, col ->
                val v = View(context).apply { contentDescription = "$title ${i + 1}"; setOnClickListener { set(i); changed(); redraw() } }
                row.addView(v, LinearLayout.LayoutParams(dp(36), dp(36)).apply { setMargins(0, 0, dp(10), 0) })
                refresh += { v.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(col); if (get() == i) setStroke(dp(3), INK) else setStroke(1, LINE) } }
            }
        }
        dots("Skin", Avatar.SKIN, { av.skin }, { av.skin = it })
        dots("Hair colour", Avatar.HAIR, { av.hair }, { av.hair = it })
        dots("Clothes", Avatar.CLOTH, { av.cloth }, { av.cloth = it })
        c.item({ av = Avatar.random(); changed(); redraw() }) { addView(label("Randomise", 16f, ACCENT)) }
        changed()
    }

    // ---- files for the AI ----

    private fun files() {
        val c = section("Files for the AI")
        val all = Docs.load(this)
        c.addView(label("Give the AI text files (notes, a contract as .txt or .md, a CSV, code). In the keyboard, pencil → AI → Ask files " +
            "answers from them and your notes. Encrypted on this phone; nothing is sent anywhere.", 14f, DIM).apply { setPadding(dp(18), dp(16), dp(18), dp(8)) })
        all.forEachIndexed { i, d ->
            c.item({}) {
                addView(label("${d.name}  ·  ${d.text.length / 1000 + 1} KB", 15f, INK).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.MIDDLE },
                    LinearLayout.LayoutParams(0, -2, 1f))
                addView(label("✕", 16f, DIM).apply { Icons.show(this, "✕", 20)
                    setPadding(dp(14), dp(8), dp(4), dp(8)); contentDescription = "Remove file"
                    setOnClickListener { Docs.save(this@SetupActivity, all.filterIndexed { j, _ -> j != i }); build() }
                })
            }
        }
        if (all.size < Docs.MAX_FILES) c.item({
            asking = true  // opening the picker is not leaving the screen: don't lock again after it
            @Suppress("DEPRECATION") startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 3)
        }) { addView(label("+  Add file…", 16f, ACCENT)) }
    }

    private fun addDoc(uri: android.net.Uri) {
        Thread {
            val bytes = runCatching { contentResolver.openInputStream(uri)?.use { it.readNBytes(3_000_000) } }.getOrNull()
            val text = bytes?.let(Docs::decode)
            val name = runCatching { contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null } }.getOrNull() ?: "file"
            runOnUiThread {
                if (text == null) Toast.makeText(this, "That isn't a text file. PDFs and images aren't supported yet.", Toast.LENGTH_LONG).show()
                else { Docs.save(this, Docs.load(this) + Docs.Doc(name, text)); build() }
            }
        }.start()
    }

    // ---- per-app modes ----

    private fun apps() {
        val c = section("Per-app modes")
        val modes = prefs.appModes()
        c.addView(label("Tap the ghost in the keyboard to choose a mode for the app you're in. " +
            "Without a choice, browsers and social apps use Ghost, notes use Live, and banking uses Incognito.", 14f, DIM).apply {
            setPadding(dp(18), dp(16), dp(18), dp(if (modes.isEmpty()) 16 else 8))
        })
        for ((pkg, mode) in modes.entries.sortedBy { appName(it.key) }) c.item {
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(label(appName(pkg), 16f, INK))
                addView(label(pkg, 12f, DIM))
            }, LinearLayout.LayoutParams(0, -2, 1f))
            val order = listOf(Prefs.GHOST, Prefs.LIVE, Prefs.INCOGNITO)
            addView(pill(MODE_NAMES[mode] ?: mode) { prefs.setAppMode(pkg, order[(order.indexOf(mode) + 1) % order.size]); build() })
            addView(label("✕", 16f, DIM).apply { Icons.show(this, "✕", 20); contentDescription = "Remove"
                setPadding(dp(14), dp(8), dp(4), dp(8))
                contentDescription = "Forget ${appName(pkg)}"
                setOnClickListener { prefs.setAppMode(pkg, null); build() }
            })
        }
    }

    private fun appName(pkg: String) = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    // ---- building blocks ----

    private fun heading(t: String) = body.addView(label(t.uppercase(), 12f, DIM, bold = true).apply {
        letterSpacing = 0.1f; setPadding(dp(6), dp(26), 0, dp(10))
    })

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = round(CARD, 22)
        clipToOutline = true
        body.addView(this)
    }

    private fun section(t: String): LinearLayout { heading(t); return card() }

    private fun LinearLayout.pad() = setPadding(dp(20), dp(18), dp(20), dp(18))

    /** A row in a card, with a hairline above it unless it's the first. */
    private fun LinearLayout.item(onClick: (() -> Unit)? = null, fill: LinearLayout.() -> Unit): LinearLayout {
        if (childCount > 0) addView(View(context).apply { setBackgroundColor(LINE) }, LinearLayout.LayoutParams(-1, 1).apply { marginStart = dp(18) })
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(60)
            setPadding(dp(18), dp(12), dp(14), dp(12))
            if (onClick != null) {
                background = RippleDrawable(ColorStateList.valueOf(0x22FFFFFF), null, ColorDrawable(-1))
                setOnClickListener { onClick() }
            }
            fill()
        }
        addView(row)
        return row
    }

    @Suppress("UseSwitchCompatOrMaterialCode")
    private fun LinearLayout.toggle(title: String, sub: String?, get: () -> Boolean, set: (Boolean) -> Unit) {
        val sw = Switch(context).apply {
            isChecked = get()
            thumbTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(ACCENT, 0xFFB9BCC4.toInt()))
            trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(ACCENT and 0x00FFFFFF or 0x66000000, 0xFF3A3D45.toInt()))
            setOnCheckedChangeListener { _, v -> set(v) }
        }
        item({ sw.toggle() }) {
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(label(title, 16f, INK))
                if (sub != null) addView(label(sub, 13f, DIM).apply { setPadding(0, dp(2), dp(8), 0) })
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(sw)
        }
    }

    /** A title over a segmented control. */
    /** Accent colour: a row of swatches, the current one ringed. */
    private fun LinearLayout.swatches() = item {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.NO_GRAVITY
        setPadding(dp(18), dp(14), dp(18), dp(16))
        addView(label("Accent", 16f, INK).apply { setPadding(0, 0, 0, dp(10)) })
        addView(LinearLayout(context).apply {
            for ((name, cols) in Prefs.ACCENTS) addView(View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setColor(cols.first)
                    if (name == prefs.accent) setStroke(dp(3), INK)
                }
                contentDescription = "Accent: $name"
                setOnClickListener { prefs.accent = name; build() }
            }, LinearLayout.LayoutParams(0, dp(34), 1f).apply { setMargins(dp(4), 0, dp(4), 0) })
        })
    }

    private fun <T> LinearLayout.choice(title: String, options: List<Pair<String, T>>, current: T, set: (T) -> Unit) {
        item {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.NO_GRAVITY
            setPadding(dp(18), dp(14), dp(18), dp(16))
            addView(label(title, 16f, INK).apply { setPadding(0, 0, 0, dp(10)) })
            val seg = LinearLayout(context).apply { background = round(CARD2, 12); setPadding(dp(3), dp(3), dp(3), dp(3)) }
            fun paint(sel: T) {
                for (i in 0 until seg.childCount) {
                    val on = options[i].second == sel
                    (seg.getChildAt(i) as TextView).apply {
                        setTextColor(if (on) BG else INK)
                        typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                        background = if (on) round(ACCENT, 10) else null
                    }
                }
            }
            for ((name, value) in options) seg.addView(label(name, 14f, INK).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(9), 0, dp(9))
                setOnClickListener { set(value); paint(value) }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            paint(current)
            addView(seg, LinearLayout.LayoutParams(-1, -2))
        }
    }

    private fun LinearLayout.slider() {
        lateinit var value: TextView
        item {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.NO_GRAVITY
            setPadding(dp(18), dp(14), dp(18), dp(10))
            addView(LinearLayout(context).apply {
                addView(label("Key height", 16f, INK), LinearLayout.LayoutParams(0, -2, 1f))
                value = label("${prefs.keyHeight} dp", 15f, DIM)
                addView(value)
            })
            addView(SeekBar(context).apply {
                max = 24; progress = prefs.keyHeight - 40
                progressTintList = ColorStateList.valueOf(ACCENT); thumbTintList = ColorStateList.valueOf(ACCENT)
                progressBackgroundTintList = ColorStateList.valueOf(0xFF3A3D45.toInt())
                setPadding(0, dp(12), 0, dp(4))
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar, v: Int, user: Boolean) { prefs.keyHeight = v + 40; value.text = "${v + 40} dp" }
                    override fun onStartTrackingTouch(s: SeekBar) {}
                    override fun onStopTrackingTouch(s: SeekBar) {}
                })
            })
        }
    }

    private fun button(t: String, primary: Boolean, on: () -> Unit) = label(t, 16f, if (primary) BG else DIM, bold = primary).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = if (primary) round(ACCENT, 14) else round(CARD2, 14)
        setPadding(dp(18), dp(14), dp(18), dp(14))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }
        isEnabled = primary
        setOnClickListener { on() }
    }

    private fun pill(t: String, on: () -> Unit) = label(t, 13f, ACCENT, bold = true).apply {
        background = round(CARD2, 99)
        setPadding(dp(12), dp(6), dp(12), dp(6))
        contentDescription = "$t. Tap to change"
        setOnClickListener { on() }
    }

    private fun label(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun round(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private companion object {
        // Same palette as the keyboard's dark theme.
        const val BG = 0xFF0E0F12.toInt()
        const val CARD = 0xFF17181D.toInt()
        const val CARD2 = 0xFF24262C.toInt()
        const val LINE = 0xFF26282F.toInt()
        const val INK = 0xFFEDEDF0.toInt()
        const val DIM = 0xFF8A8D96.toInt()
        const val GOOD = 0xFF7BD88F.toInt()

        val MODE_NAMES = mapOf(Prefs.GHOST to "Ghost", Prefs.LIVE to "Live", Prefs.INCOGNITO to "Incognito")

        /** The three things to know, shown at the top. */
        val BASICS = listOf(
            "👻" to "Tap the ghost at the left of the keyboard's top strip to choose how apps see your typing: Ghost, Live or Incognito. Ghostboard remembers it for each app.",
            "✎" to "Tap the pencil at the right for tools. Tabs say what kind: AI, Privacy, Edit, a heart for your partner and a toolbox. The small row under them names the group, like Rewrite, Understand or Ask.",
            "🔥" to "Hold space to wipe everything learned, notes, pins and the encryption key. It asks before wiping.",
        )

        val TIPS = listOf(
            "✨" to "Ask the AI something you'll want again? Tap Save prompt and it becomes a button in the AI tab.",
            "💬" to "Copy a confusing message, then pencil → AI → Explain for what it means in plain words.",
            "🕶" to "Picked Incognito? Tap 10 min or 1 hour to make it every app's mode for a while.",
            "👻" to "Triple-tap the ghost to hide the keyboard and wipe the clipboard at once.",
            "〰" to "Swipe across letters to type a word. Backspace removes the whole word.",
            "↩" to "Backspace right after an autocorrect undoes it.",
            "␣" to "Double-tap space for a period. Slide on space to move the cursor.",
            "é" to "Long-press a letter for numbers, symbols and accents.",
            "⇪" to "Tap shift twice for caps lock.",
            "🔒" to "Pencil → Privacy → Seal encrypts your message with a passphrase, and can make it expire. Copy a sealed one and tap Open to read it.",
            "🖋" to "Pencil → Privacy → Hidden ink hides a secret inside an ordinary message as invisible characters.",
            "📌" to "Open the clipboard chip and long-press a clip to pin it for good.",
            "=" to "Type =12*4 or 5km to get the answer as a suggestion. Dates too: =today+30d, =dec25.",
            "🎲" to "Type =d6, =2d20, =coin or =pizza,dosa,biryani to roll, flip or pick one.",
            "𝓕" to "Select text, then pencil → Edit → Fancy for 𝐛𝐨𝐥𝐝, 𝓼𝓬𝓻𝓲𝓹𝓽, s̶t̶r̶i̶k̶e̶ and more. Tap again for the next style.",
            "📅" to "Type ;date, ;time or ;now and press space.",
        )
    }
}
