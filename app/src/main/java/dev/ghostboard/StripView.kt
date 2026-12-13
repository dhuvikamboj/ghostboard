package dev.ghostboard

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ProgressBar
import android.widget.LinearLayout

internal fun GhostIme.drawStrip() {
    if (!stripReady()) return
    strip.removeAllViews()
    wordLabel = null
    val hit = hold
    strip.setBackgroundColor(if (hit != null) c.warn else c.bg)
    if (hit != null) {
        strip.addView(label("Looks like a ${hit.kind}.", 0xFFFFFFFF.toInt(), 1f))
        strip.addView(chip("Erase") { release(false) })
        strip.addView(chip("Send") { release(true) })
        return
    }
    val a = ask
    if (a != null) {
        strip.addView(label(if (a.hidden) "🔑" else "📝", c.accent, 0f).apply { textSize = 20f })
        strip.addView(label(if (word.isEmpty()) a.prompt else if (a.hidden) "•".repeat(word.length) else word.toString(),
            if (word.isEmpty()) c.dim else c.ink, 1f))
        strip.addView(chip("Cancel") { ask = null; word.clear(); drawStrip() })
        strip.addView(chip("OK", strong = true) { enter() })
        return
    }
    if (calcOpen || swOpen) {
        strip.addView(label(if (calcOpen) "🧮" else "⏱", c.accent, 0f).apply { textSize = 20f })
        if (calcOpen) {
            strip.addView(label(calcExpr.ifEmpty { "Tap numbers" }.toString(), if (calcExpr.isEmpty()) c.dim else c.ink, 1f))
            calcResult()?.takeIf { calcExpr.isNotEmpty() }?.let { r -> strip.addView(chip("= $r", strong = true) { calcOpen = false; insert(r); render(); autoShift() }) }
        } else strip.addView(label("Stopwatch", c.dim, 1f))
        return
    }
    val pa = pasteAsk
    if (pa != null) {
        strip.addView(label("📋", c.accent, 0f))
        strip.addView(label(pa.replace('\n', ' '), c.ink, 1f).apply { ellipsize = TextUtils.TruncateAt.END })
        strip.addView(chip("Cancel") { pasteAsk = null; drawStrip() })
        strip.addView(chip("Paste", strong = true) {
            pasteAsk = null; currentInputConnection?.performContextMenuAction(android.R.id.paste)
            if (burnArmed) h.postDelayed({ burn("Pasted once. The clipboard is wiped.") }, 300)
            drawStrip()
        })
        return
    }
    strip.addView(label(if (incognito) "🕶" else if (ghost) "👻" else "◯", c.accent, 0f).apply {
        textSize = 20f; ghostView = this
        contentDescription = modeSays() + ". Tap to change"
        setOnClickListener {
            val now = SystemClock.uptimeMillis()
            ghostTaps = ghostTaps.filter { now - it < 700 } + now
            if (ghostTaps.size >= 3) { ghostTaps = emptyList(); vanish() } else showModes()
        }
        setOnLongClickListener { showModes(); true }
    })
    // Something slow is running (the AI, sealing, opening…): a small spinner says so.
    if (aiRunning || fixBusy || jobs > 0) strip.addView(ProgressBar(this).apply {
        isIndeterminate = true; indeterminateTintList = ColorStateList.valueOf(c.accent)
        contentDescription = "Working"
    }, LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginStart = dp(8) })
    val msg = flash
    val text = when {
        word.isNotEmpty() -> if (blur && ghost) "•".repeat(word.length) else word.toString()
        msg != null -> msg
        tools -> toolHint()
        fixOffer != null -> "Fix:"
        prefs.counter && !sensitive -> counts() ?: modeShort()
        !prefs.seenTools -> TOOLS_HINT
        else -> modeShort()
    }
    val main = label(text, if (word.isEmpty()) c.dim else c.ink, 1f).apply {
        if (word.isNotEmpty()) { typeface = Typeface.DEFAULT_BOLD; textSize = 18f; minWidth = dp(72); wordLabel = this }
        if (text == TOOLS_HINT) { setTextColor(c.accent); setOnClickListener { tools = true; prefs.seenTools = true; render() } }
    }
    strip.addView(main)
    val box = row()
    val scroller = HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false; isFillViewport = true
        isHorizontalFadingEdgeEnabled = true; setFadingEdgeLength(dp(24))  // a hint that there is more to the side
        addView(box, FrameLayout.LayoutParams(-2, -1))
    }
    strip.addView(scroller, LinearLayout.LayoutParams(-2, -1))
    when {
        accents.isNotEmpty() -> accents.forEach { a -> box.addView(chip(a) { type(a) }) }
        stripActs != null -> {
            stripActs!!.forEach { (t, f) -> box.addView(chip(t) { f() }) }
            if (!aiRunning) box.addView(chip("") { stripActs = null; drawStrip() }.apply { Icons.show(this, "✕", 20); contentDescription = "Close" })
        }
        clipsOpen -> {
            pins.forEach { p -> box.addView(chip(Guard.mask(p).replace('\n', ' ').take(24)) { clipsOpen = false; insert(p) }.apply {
                Icons.lead(this, "📌"); setOnLongClickListener { togglePin(p); true }
            }) }
            clips.filter { it.text !in pins }.forEach { cl -> box.addView(chip(Guard.mask(cl.text).replace('\n', ' ').take(24)) { clipsOpen = false; insert(cl.text) }.apply {
                setOnLongClickListener { togglePin(cl.text); true }
            }) }
            box.addView(chip("Clear") { clips.clear(); clipsOpen = false; drawStrip() })
        }
        msg != null && word.isEmpty() -> {}
        tools && word.isEmpty() -> {}  // the strip shows what the open tab does instead of suggestions
        fixOffer != null && word.isEmpty() -> {
            box.addView(chip(fixOffer!!.second.take(60)) { applyFix() })
            box.addView(chip("") { fixOffer = null; drawStrip() }.apply { Icons.show(this, "✕", 20); contentDescription = "Dismiss the fix" })
        }
        blur && ghost && word.isNotEmpty() && !word.startsWith(";") -> {}  // suggestions would give the word away
        else -> {
            val alts = word.isEmpty() && swipeAlts.isNotEmpty()
            // Last suggestions until the worker's new ones arrive (a few ms), so the strip doesn't flicker.
            if (chipKey != chipKeyNow()) requestChips()
            chipList.forEach { (s, fix) -> box.addView(chip(s, strong = fix) { if (alts) replaceSwipe(s) else { endSwipe(); pick(s) } }) }
            val core = word.toString().trimEnd { !it.wordChar() }
            if (core.isNotEmpty() && auto && !sensitive) {
                translits[lang]?.get(core.lowercase())?.let { n -> box.addView(chip(n) { nativeWord(n) }) }
                EmojiWords.forWord(core)?.let { e -> box.addView(chip(e) { endSwipe(); pick(core); insert("$e "); useEmoji(e) }) }
            }
            if (word.isEmpty() && (clips.isNotEmpty() || pins.isNotEmpty())) box.addView(chip("") { clipsOpen = true; drawStrip() }.apply { Icons.show(this, "📋", 20); contentDescription = "Clipboard history" })
        }
    }
    // Chips get all the room that is left (so they scroll and the pencil stays on screen); the label gives way.
    if (box.childCount > 0) {
        box.gravity = Gravity.END
        scroller.layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
        main.layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(4) }
        main.maxWidth = dp(170); main.maxLines = 1; main.ellipsize = TextUtils.TruncateAt.END
        if (stripActs != null || clipsOpen || accents.isNotEmpty()) main.visibility = View.GONE
    }
    strip.addView(label("✎", if (tools) c.accent else c.dim, 0f).apply {
        textSize = 20f; contentDescription = "Editing tools"
        setOnClickListener { tools = !tools; calcOpen = false; swOpen = false; if (tools) prefs.seenTools = true; selecting = false; emoji = false; render(); if (!tools) autoShift() }
    })
}
