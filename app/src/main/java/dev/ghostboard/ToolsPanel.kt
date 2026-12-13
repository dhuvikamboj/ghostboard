package dev.ghostboard

import android.app.KeyguardManager
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.random.Random

internal fun GhostIme.renderTools() {
    val kh = keyH
    fun act(f: () -> Unit) { flushNow(); undo = null; endSwipe(); prev = null; stripActs = null; f() }
    fun menu(id: Int) = act { currentInputConnection?.performContextMenuAction(id) }
    fun press(code: Int, meta: Int = 0) = act {
        val ic = currentInputConnection ?: return@act
        val m = meta or if (selecting && meta == 0) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0
        val t = SystemClock.uptimeMillis()
        ic.sendKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0, m))
        ic.sendKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0, m))
    }
    // The panel is exactly as tall as the letter keys (4 rows), so opening it or switching tabs never moves anything.
    val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    fun stretch(r: LinearLayout) = r.apply { for (i in 0 until childCount) getChildAt(i).layoutParams.height = -1 }
        .also { body.addView(it, LinearLayout.LayoutParams(-1, 0, 1f)) }
    // A tile: an icon (when there is one) over a word. [desc] is the longer TalkBack description.
    fun tile(icon: String?, name: String, desc: String, on: () -> Unit) = key(name, special = true, desc = desc) { act(on) }
        .apply { textSize = 13f; if (icon != null) Icons.top(this, icon); (layoutParams as LinearLayout.LayoutParams).height = -1 }

    // Two layers: the tabs on top say what kind of tool, the small row under them names the group, then the tiles.
    fun grouped(layout: List<Pair<String, List<String>>>, tiles: List<TextView>, extra: Map<String, List<TextView>> = emptyMap()) {
        toolGroup = toolGroup.coerceIn(0, layout.size - 1)
        body.addView(row().apply {
            layout.forEachIndexed { i, (name, _) ->
                addView(key(name, fill = if (toolGroup == i) c.key2 else null, h = kh * 2 / 5, desc = "$name tools") { toolGroup = i; render() }
                    .apply { textSize = 13f; if (toolGroup == i) { setTextColor(c.accent); typeface = Typeface.DEFAULT_BOLD } })
            }
        }, LinearLayout.LayoutParams(-1, -2))
        val byName = tiles.associateBy { it.text.toString() }
        val shown = layout[toolGroup].second.mapNotNull(byName::get) + extra[layout[toolGroup].first].orEmpty()
        shown.forEach { it.setCompoundDrawablesRelative(null, null, null, null) }  // words only: some tiles had an icon and most didn't
        shown.chunked(if (shown.size in 5..6) 3 else 4).forEach { r -> stretch(row().apply { r.forEach(::addView) }) }
    }

    keys.addView(row().apply {
        listOf("AI", "Privacy", "Edit", "❤️", "🧰").forEachIndexed { i, name ->
            addView(key(name, fill = if (toolTab == i) c.accent else null, special = true, h = kh * 3 / 5) { toolTab = i; toolGroup = 0; render() })
        }
    })
    when (toolTab) {
        0 -> {
            val (fix, formal, friendly, shorter) = Prompt.REWRITE.values.toList()
            val ask = listOf(
                tile("✨", "Fix", "Fix grammar and spelling") { rewrite(fix) },
                tile(null, "Proofread", "List each mistake with a short reason") { proofread() },
                tile(null, "Formal", "Rewrite to sound polite and professional") { rewrite(formal) },
                tile(null, "Friendly", "Rewrite to sound warm and friendly") { rewrite(friendly) },
                tile(null, "Shorter", "Rewrite to be shorter") { rewrite(shorter) },
                tile(null, "Emoji-ify", "Add fitting emoji to your message") { rewrite(Prompt.EMOJIFY) },
                tile(null, "Bullets", "Turn into a bullet list, or a list into sentences") { bullets() },
                tile("✎", "Ask", "Tell the AI what to do with your text, or what to write") { askAi() },
                tile(null, "Ask files", "Answer a question from your files and notes") { askFiles() },
                tile(null, "Agent", "Ask anything: the AI picks tools like calc, dates, clocks and your files") { agent() },
                tile("💬", "Replies", "Suggest replies to the message you copied") { suggestReplies() },
                tile("✍", "Continue", "Write the next sentence or two") { continueWriting() },
                tile("📄", "Summary", "Summarize the text you copied") { summarize() },
                tile(null, "Explain", "Explain the message you copied in plain words") { explain() },
                tile(null, "Tone", "How your message sounds to the reader") { toneCheck() },
            )
            // Your saved Ask instructions sit with Ask. Long-press one to remove it.
            val saved = prefs.askSaved.take(5).map { p ->
                key(p.take(22), special = true, desc = "Ask: $p. Long-press to remove",
                    longPress = { prefs.askSaved = prefs.askSaved - p; render() }) { tools = false; askAi(p) }
                    .apply { textSize = 12f; maxLines = 2; Icons.lead(this, "★", 14); (layoutParams as LinearLayout.LayoutParams).height = -1 }
            }
            grouped(listOf(
                "Rewrite" to listOf("Fix", "Formal", "Friendly", "Shorter", "Emoji-ify", "Bullets", "Continue"),
                "Understand" to listOf("Proofread", "Tone", "Summary", "Explain", "Replies"),
                "Ask" to listOf("Ask", "Ask files", "Agent"),
            ), ask, mapOf("Ask" to saved))
        }
        1 -> grouped(listOf(
            "Protect" to listOf("Seal", "Open seal", "Redact", "Hidden ink"),
            "Secrets" to listOf("Paste once", "Password", "Passphrase", "Notes", "Clips"),
        ), listOf(
            tile("🔒", "Seal", "Encrypt this message with a passphrase") { seal() },
            tile("🔓", "Open seal", "Open a sealed message you copied") { openSealed() },
            tile("█", "Redact", "Black out names, numbers, emails and addresses") { redact() },
            tile("🖋", "Hidden ink", "Hide a secret inside this message") { hideInk() },
            tile("🔥", "Paste once", "Copy the selection so it can be pasted only once") { burnCopy() },
            tile("📝", "Notes", "Private notes, kept on this phone") { openNotes() },
            tile("🎲", "Password", "Insert a strong password") { insertPassword() },
            tile("🔑", "Passphrase", "Insert a passphrase of random words") { insertPassphrase() },
            tile("📋", "Clips", "Your recent copies and pins") {
                when {
                    clips.isEmpty() && pins.isEmpty() -> say(if (prefs.clipHistory) "Nothing copied in the last 5 minutes, and no pins yet."
                        else "Clipboard history is off in Ghostboard's settings.")
                    else -> { tools = false; clipsOpen = true; render() }
                }
            },
        ))
        3 -> {
            val (sweeter, flirty, apology) = Prompt.LOVE.values.toList()
            grouped(listOf(
                "Write" to listOf("Sweeter", "Flirty", "Apology", "Miss you", "Notes", "Together"),
                "Secret" to listOf("Seal", "Open", "Code", "Decode"),
            ), listOf(
                tile(null, "Sweeter", "Rewrite to sound sweeter") { rewrite(sweeter) },
                tile(null, "Flirty", "Rewrite to sound playful and flirty") { rewrite(flirty) },
                tile(null, "Apology", "Make an apology sound sincere") { rewrite(apology) },
                tile(null, "Miss you", "Add a line saying you miss them") { missYou() },
                tile("💬", "Notes", "Quick love notes to send") { loveNotes() },
                tile("🔒", "Seal", "Seal with our key, in one tap") {
                    ourKey()?.let { seal(it) } ?: say("Set our key in Ghostboard's settings first.")
                },
                tile("🔓", "Open", "Open a sealed message you copied") { openSealed() },
                tile(null, "Code", "Write in our secret code") { codeWrite() },
                tile(null, "Decode", "Read a coded message you copied") { codeRead() },
                tile(null, "Together", "How long you've been together") {
                    builtin("us")?.let(::insert) ?: say("Set your date in Ghostboard's settings first.")
                },
            ))
        }
        4 -> grouped(listOf(
            "Calculate" to listOf("Calc", "Keypad", "Convert", "Tip", "Clock", "Stopwatch", "Colour", "Random"),
            "Text" to listOf("Find", "Lines", "Stats"),
            "Extras" to listOf("QR code", "Card", "Settings"),
        ), listOf(
            tile(null, "Calc", "Work out a sum, a date or a dice roll") {
                askFor("Sum like 12*4+3, or today+30d, d6 ⏎", hidden = false) { q ->
                    val w = q.trim()
                    val r = Calc.eval(w)?.let(Calc::fmt) ?: Calc.date(w) ?: Calc.roll(w)
                    if (r == null) say("That isn't a sum.") else utilChoices(r)
                }
            },
            tile(null, "Convert", "Convert units, or money at a rate you give") {
                askFor("5 km, 100 c, 1 GB, or 100 usd to inr at 83 ⏎", hidden = false) { q ->
                    val m = Utils.money(q)
                    when {
                        m != null && m.rate != null -> utilChoices(m.at(m.rate))
                        m != null -> say("No internet here, so add a rate: 100 usd to inr at 83")
                        else -> Utils.convert(q)?.let { utilChoices(*it.toTypedArray()) } ?: say("I don't know that unit.")
                    }
                }
            },
            tile(null, "Tip", "Split a bill with a tip") {
                askFor("Bill, tip %, people: 1240 10 3 ⏎", hidden = false) { q ->
                    Utils.tip(q)?.let { utilChoices(*it.toTypedArray()) } ?: say("Type the bill first, like 1240 10 3.")
                }
            },
            tile(null, "Clock", "Time in another city, or turn 5pm IST into your time") {
                askFor("City, or 5pm IST ⏎ (blank for all cities)", hidden = false) { q ->
                    Utils.clock(q, java.time.ZonedDateTime.now())?.let { utilChoices(*it.toTypedArray()) } ?: say("Try a city or a time like 5pm IST.")
                }
            },
            tile(null, "Colour", "Hex, rgb and hsl of a colour") {
                askFor("Hex like #ff8800, or ⏎ for a random colour", hidden = false) { q ->
                    val c = if (q.isBlank()) java.util.Random().nextInt(0x1000000) else Utils.parseHex(q)
                    if (c == null) say("That isn't a hex colour.") else utilChoices(*Utils.colorFormats(c).toTypedArray())
                }
            },
            tile(null, "QR code", "Show the selection or copied text as a QR code") {
                val t = currentInputConnection?.getSelectedText(0)?.toString()?.takeIf { it.isNotBlank() }
                    ?: runCatching { clip.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull()
                val q = t?.let { if (Seal.find(it) != null || Guard.mask(it) != it) null else Qr.encode(it) }
                when {
                    t.isNullOrBlank() -> say("Select or copy some text first.")
                    Guard.mask(t) != t -> say("That looks like a secret, so no QR code.")
                    q == null -> say("That's too long for a QR code.")
                    else -> { qrCode = q; render() }
                }
            },
            tile(null, "Settings", "Flip common settings without leaving the keyboard") { quickSettings() },
            tile(null, "Card", "Turn your message into a picture") { cardStyles() },
            tile(null, "Keypad", "A calculator keypad") { calcExpr.setLength(0); calcOpen = true; tools = false; render() },
            tile(null, "Stopwatch", "Time something, then type the time") { swOpen = true; tools = false; render() },
            tile(null, "Find", "Find and replace in the selection or message") {
                askFor("Find ⏎", hidden = false) { f ->
                    if (f.isEmpty()) return@askFor say("Nothing to find.")
                    askFor("Replace with ⏎", hidden = false) { r ->
                        val t = target(100_000) ?: return@askFor
                        val n = Regex(Regex.escape(f), RegexOption.IGNORE_CASE).findAll(t).count()
                        if (n == 0) say("Couldn't find \"$f\".") else { utilChoices(t.replace(f, r, ignoreCase = true)); flash = "Replaced $n. Tap to apply." }
                    }
                }
            },
            tile(null, "Lines", "Sort, number, dedupe, join or split lines") {
                val t = target(100_000) ?: return@tile
                stripActs = Utils.LINE_OPS.map { (n, f) -> n to { stripActs = null; utilChoices(f(t)) } }; drawStrip()
            },
            tile(null, "Stats", "Words, reading time and most-used words") {
                val t = target(100_000) ?: return@tile
                reading = Utils.stats(t); render()
            },
            tile(null, "Random", "A random number, or one pick from a list") {
                askFor("1-100, or a list like pizza, dosa, biryani ⏎", hidden = false) { q ->
                    val items = Utils.items(q)
                    val r = if (items.size > 1 && items.any { o -> o.any(Char::isLetter) }) items.random() else Utils.number(q)
                    if (r == null) say("That range doesn't work.") else utilChoices(r)
                }
            },
        ))
        else -> {
            val ctrl = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
            stretch(row().apply {
                addView(key("Select all", special = true) { menu(android.R.id.selectAll) })
                addView(key(if (selecting) "Selecting" else "Select", fill = if (selecting) c.accent else null,
                    desc = "Arrows extend the selection") { selecting = !selecting; render() })
                addView(key("Copy", special = true) { menu(android.R.id.copy); selecting = false; render() })
                addView(key("Cut", special = true) { menu(android.R.id.cut); selecting = false; render() })
                addView(key("Paste", special = true) { previewPaste() })
            })
            stretch(row().apply {
                addView(key("Home") { press(KeyEvent.KEYCODE_MOVE_HOME) })
                addView(key("◀", desc = "Left") { press(KeyEvent.KEYCODE_DPAD_LEFT) })
                addView(key("▲", desc = "Up") { press(KeyEvent.KEYCODE_DPAD_UP) })
                addView(key("▼", desc = "Down") { press(KeyEvent.KEYCODE_DPAD_DOWN) })
                addView(key("▶", desc = "Right") { press(KeyEvent.KEYCODE_DPAD_RIGHT) })
                addView(key("End") { press(KeyEvent.KEYCODE_MOVE_END) })
            })
            stretch(row().apply {
                addView(key("Undo", special = true) { press(KeyEvent.KEYCODE_Z, ctrl) })
                addView(key("Redo", special = true) { press(KeyEvent.KEYCODE_Z, ctrl or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON) })
                addView(key("Aa case", special = true, desc = "Change case of the selection") { act { restyle(::nextCase) } })
                addView(key("Fancy", special = true, desc = "Fancy letters: bold, italic, script and more") { act { restyle(Fancy::next) } })
                addView(key("Styles", special = true, desc = "Silly styles: upside down, Morse, Braille and more") {
                    act {
                        if (currentInputConnection?.getSelectedText(0).isNullOrEmpty()) say("Select some text first, then tap Styles.")
                        else { stripActs = Silly.STYLES.map { (n, f) -> n to { restyle(f) } }; drawStrip() }
                    }
                })
            })
        }
    }
    keys.addView(body, LinearLayout.LayoutParams(-1, dp(4 * (kh + 8) - (kh * 3 / 5 + 8) - (kh + 8))))
    keys.addView(row().apply {
        addView(key("ABC", 1.5f, special = true, h = kh) { tools = false; selecting = false; symbols = false; render(); autoShift() })
        addView(key(if (prefs.oneHand == "off") "◧" else "▭", 1.5f, special = true, h = kh,
            desc = if (prefs.oneHand == "off") "One-handed" else "Full width") {
            prefs.oneHand = if (prefs.oneHand == "off") "right" else "off"; render()
        })
        addView(spaceKey(kh))
        addView(key("⌫", 1.5f, special = true, h = kh, desc = "Delete", repeat = true) {})
    })
}

internal fun GhostIme.toolHint() = when (toolTab) {
    0 -> if (Llm.installed(this)) "Works on your selection or whole message" else "Load an AI model in the Ghostboard app first"
    1 -> "Lock, hide or clean what you send"
    4 -> "Calculate, convert, scan, count, pick"
    3 -> if (ourKey() == null) "For the two of you. Set our key in the app" else "For the two of you. Seal uses our key"
    else -> "Select text, then copy, cut or restyle it"
}

/**
 * The tools panel, in three labelled tabs so nothing is a guess: AI, Privacy and Edit. Every button says what it
 * does in words, and a hint line says what it works on.
 */
/** What the open tools tab works on, shown in the strip. */
/** One-tap love notes in the strip; edit them in the app. */
internal fun GhostIme.loveNotes() {
    tools = false; flash = ""
    stripActs = prefs.loveNotes.map { n -> n.take(28) to { stripActs = null; insert(n) } }
    render()
}

/** Quick settings: chips that flip common settings without leaving the keyboard. */
internal fun GhostIme.quickSettings() {
    fun flip(label: String, on: Boolean, set: (Boolean) -> Unit) = "$label: ${if (on) "on" else "off"}" to { set(!on); quickSettings() }
    val themes = listOf("system", "light", "dark", "oled", "aurora", "sunset", "ocean", "neon")
    val levels = listOf("off", "gentle", "normal")
    stripActs = listOf(
        "Autocorrect: ${prefs.correction}" to { prefs.correction = levels[(levels.indexOf(prefs.correction) + 1) % 3]; chipKey = ""; quickSettings() },
        flip("Suggestions", prefs.suggest) { prefs.suggest = it; chipKey = "" },
        flip("Haptics", prefs.haptics) { prefs.haptics = it },
        flip("Sounds", prefs.sounds) { prefs.sounds = it },
        flip("Key preview", prefs.keyPopup) { prefs.keyPopup = it },
        flip("Number row", prefs.numberRow) { prefs.numberRow = it; render() },
        "Theme: ${prefs.theme}" to { prefs.theme = themes[(themes.indexOf(prefs.theme) + 1) % themes.size]; applyTheme(); quickSettings() },
    )
    drawStrip()
}

internal fun GhostIme.renderCalc() {
    val kh = keyH; val rh = kh * 7 / 10
    fun k(t: String, op: Boolean = false) = key(t, special = op, h = rh, desc = when (t) { "÷" -> "Divide"; "×" -> "Times"; "-" -> "Minus"; else -> null }) {
        calcExpr.append(t); drawStrip()
    }
    fun r(vararg v: TextView) = keys.addView(row().apply { v.forEach(::addView) })
    r(k("7"), k("8"), k("9"), k("÷", true), key("⌫", special = true, h = rh, desc = "Delete. Hold to clear",
        longPress = { calcExpr.setLength(0); drawStrip() }) { if (calcExpr.isNotEmpty()) calcExpr.setLength(calcExpr.length - 1); drawStrip() })
    r(k("4"), k("5"), k("6"), k("×", true), k("(", true))
    r(k("1"), k("2"), k("3"), k("-", true), k(")", true))
    r(k("0"), k("."), k("%", true), k("+", true), key("=", fill = c.accent, h = rh, desc = "Equals") {
        calcResult()?.let { calcExpr.setLength(0); calcExpr.append(it) }; drawStrip()
    })
    keys.addView(row().apply {
        addView(key("ABC", 1.5f, special = true, h = kh) { calcOpen = false; render(); autoShift() })
        addView(key("Insert", 3f, special = true, h = kh, desc = "Type the result") {
            val res = calcResult() ?: return@key say("Type a sum first.")
            calcOpen = false; insert(res); render(); autoShift()
        })
    })
}

internal fun GhostIme.renderStopwatch() {
    val kh = keyH
    keys.addView(LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        addView(TextView(context).apply {
            swText = this; text = Utils.stopwatch(swElapsed()); setTextColor(c.ink); textSize = 44f
            typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER
        })
        addView(TextView(context).apply {
            setTextColor(c.dim); textSize = 14f; gravity = Gravity.CENTER; minLines = 3
            text = swLaps.withIndex().toList().takeLast(3).joinToString("\n") { (i, t) -> "Lap ${i + 1}  ${Utils.stopwatch(t)}" }
        })
    }, LinearLayout.LayoutParams(-1, dp(2 * (kh + 8))))
    keys.addView(row().apply {
        addView(key("Reset", special = true, h = kh) {
            swRunning = false; swAccum = 0; swLaps.clear(); h.removeCallbacks(swTick); render()
        })
        addView(key(if (swRunning) "Stop" else "Start", 1.5f, fill = c.accent, h = kh) {
            if (swRunning) { swAccum += SystemClock.elapsedRealtime() - swStartAt; swRunning = false }
            else { swStartAt = SystemClock.elapsedRealtime(); swRunning = true }
            render()
        })
        addView(key("Lap", special = true, h = kh, desc = "Mark a lap") { if (swRunning) { swLaps += swElapsed(); render() } })
    })
    keys.addView(row().apply {
        addView(key("ABC", 1.5f, special = true, h = kh) { swOpen = false; h.removeCallbacks(swTick); render(); autoShift() })
        addView(key("Insert", 3f, special = true, h = kh, desc = "Type the time") { swOpen = false; insert(Utils.stopwatch(swElapsed())); render(); autoShift() })
    })
    h.removeCallbacks(swTick); if (swRunning) h.post(swTick)
}

internal fun GhostIme.renderQr() {
    val q = qrCode ?: return
    keys.addView(object : View(this) {
        override fun onDraw(cv: Canvas) {
            val side = minOf(width, height); val cell = side / (q.size + 8f)  // 4 modules of white margin each side
            val x0 = (width - side) / 2f; val y0 = (height - side) / 2f
            val p = Paint().apply { color = 0xFFFFFFFF.toInt() }
            cv.drawRect(x0, y0, x0 + side, y0 + side, p); p.color = 0xFF000000.toInt()
            for (y in q.indices) for (x in q.indices) if (q[y][x])
                cv.drawRect(x0 + (x + 4) * cell, y0 + (y + 4) * cell, x0 + (x + 5) * cell, y0 + (y + 5) * cell, p)
        }
    }, LinearLayout.LayoutParams(-1, dp(3 * (keyH + 8))))
    keys.addView(row().apply { addView(key("Done", special = true, h = keyH) { qrCode = null; render(); autoShift() }) })
}

internal fun GhostIme.renderReader() {
    keys.addView(ScrollView(this).apply {
        addView(TextView(context).apply {
            text = reading; setTextColor(c.ink); textSize = 17f; setTextIsSelectable(false)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        })
    }, LinearLayout.LayoutParams(-1, dp(3 * (keyH + 8))))
    keys.addView(row().apply {
        addView(key("Done", special = true, h = keyH) { reading = null; render(); autoShift() })
    })
}

/** Private notes: tap one to insert it. Writing one happens in the keyboard, so no app sees the draft. */
internal fun GhostIme.renderNotes() {
    val kh = keyH
    val notes = Notes.load(this)
    val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    if (notes.isEmpty()) list.addView(TextView(this).apply {
        text = "No notes yet. Tap + New note. Notes are encrypted and reach an app only when you tap one."
        setTextColor(c.dim); textSize = 15f; setPadding(dp(16), dp(16), dp(16), dp(16))
    })
    notes.forEachIndexed { i, n ->
        list.addView(row().apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(context).apply {
                text = n; setTextColor(c.ink); textSize = 15f; maxLines = 2; ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(14), dp(10), dp(14), dp(10)); background = pill(c.key)
                setOnClickListener { tick(it); flushNow(); currentInputConnection?.commitText(n, 1); notesOpen = false; render() }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            addView(TextView(context).apply {
                setTextColor(c.dim); Icons.show(this, "✕", 20); contentDescription = "Delete note"; setPadding(dp(14), dp(10), dp(10), dp(10))
                contentDescription = "Delete note"
                setOnClickListener { Notes.save(this@renderNotes, notes.filterIndexed { j, _ -> j != i }); render() }
            })
        })
    }
    keys.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, dp(3 * (kh + 8))))
    keys.addView(row().apply {
        addView(key("ABC", 1.5f, special = true, h = kh) { notesOpen = false; symbols = false; render(); autoShift() })
        addView(key("+ New note", 3f, special = true, h = kh) {
            askFor("Write a note, then ⏎", hidden = false) { t ->
                if (t.isNotBlank()) { Notes.save(this@renderNotes, Notes.load(this@renderNotes) + t.trim()); flash = "Saved to notes." }
                notesOpen = true; render()
            }
        })
    })
}

internal fun GhostIme.openNotes() {
    if (getSystemService(KeyguardManager::class.java).isDeviceLocked) return say("Unlock your phone to see notes.")
    tools = false; notesOpen = true; render()
}

/** Copied messages, oldest first, to tick. Only the in-memory history: nothing is read from the chat itself. */
internal fun GhostIme.renderPicker() {
    val kh = keyH
    val sel = picked ?: return
    val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    for (cl in clips.reversed()) list.addView(TextView(this).apply {
        val on = cl in sel
        text = cl.text.replace('\n', ' ')
        setTextColor(c.ink); textSize = 15f; maxLines = 3; ellipsize = TextUtils.TruncateAt.END
        setPadding(dp(14), dp(10), dp(14), dp(10)); background = pill(if (on) c.accent else c.key)
        if (on) setTextColor(c.onAccent)
        Icons.lead(this, if (on) "☑" else "☐", 20)
        setOnClickListener { tick(it); if (!sel.remove(cl)) sel.add(cl); render() }
    }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
    keys.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, dp(3 * (kh + 8))))
    keys.addView(row().apply {
        addView(key("Cancel", special = true, h = kh) { picked = null; render(); autoShift() })
        addView(key(if (sel.isEmpty()) "Tick messages" else "Reply to ${sel.size}", 2f, special = true, h = kh) {
            if (sel.isEmpty()) return@key
            val msgs = clips.reversed().filter { it in sel }.map { it.text }
            picked = null
            draftReply(msgs)
        })
    })
}

/** AI answers stay in the keyboard until you tap one, so the app never sees a version you didn't pick. */
internal fun GhostIme.renderChoices() {
    val kh = keyH
    val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    for (t in choices.orEmpty()) list.addView(TextView(this).apply {
        text = t; setTextColor(c.ink); textSize = 15f
        setPadding(dp(14), dp(10), dp(14), dp(10)); background = pill(c.key)
        setOnClickListener {
            tick(it); flushNow()
            val ic = currentInputConnection
            choiceRange?.let { r -> ic?.setSelection(r.first, r.last + 1) }
            ic?.commitText(t, 1)
            choices = null; choiceRange = null; flash = null; render()
        }
    }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
    keys.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, dp(3 * (kh + 8))))
    keys.addView(row().apply {
        addView(key("Cancel", special = true, h = kh) { choices = null; choiceRange = null; flash = null; render(); autoShift() })
        lastAsk?.takeIf { it !in prefs.askSaved }?.let { a ->
            addView(key("Save prompt", special = true, h = kh) {
                prefs.askSaved = (prefs.askSaved + a).takeLast(4); lastAsk = null
                flash = "Saved as a button in the AI tab"; render()
            })
        }
    })
}
