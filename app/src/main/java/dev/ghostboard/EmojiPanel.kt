package dev.ghostboard

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

internal fun GhostIme.renderEmoji() {
    val kh = keyH
    val recent = prefs.recentEmoji
    val found = emojiQuery?.let { q -> listOf("🔍" to Emoji.search(q).filter(::drawable).ifEmpty { listOf("🤷") }) }.orEmpty()
    // 🕘 Recent is always there (right after a search), so the other tabs don't move once you use an emoji.
    val groups = found + listOf("🕘" to recent) + drawableGroups + listOf(Emoji.STICKERS to emptyList())
    emojiTab = emojiTab.coerceIn(0, groups.size - 1)
    keys.addView(HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false
        post { (getChildAt(0) as? ViewGroup)?.getChildAt(emojiTab)?.let { scrollTo(it.left - dp(48), 0) } }
        addView(row().apply {
            groups.forEachIndexed { i, (icon, _) ->
                addView(TextView(context).apply {
                    text = icon; textSize = 20f; gravity = Gravity.CENTER; setTextColor(c.ink)
                    if (Icons.has(icon)) Icons.show(this, icon, 24)
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                    if (i == emojiTab) background = pill(c.key2)
                    setOnClickListener { emojiTab = i; render() }
                })
            }
        })
    })
    val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    if (groups[emojiTab].first == Emoji.STICKERS) fillStickers(grid)
    else if (groups[emojiTab].second.isEmpty()) grid.addView(label("Emoji you use show up here.", c.dim, 0f).apply {
        gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(-1, dp(96))
    })
    val faces = groups[emojiTab].first == Emoji.KAOMOJI
    val cols = if (faces) 3 else 8
    groups[emojiTab].second.chunked(cols).forEach { line ->
        grid.addView(row().apply {
            line.forEach { e ->
                addView(TextView(context).apply {
                    text = e; textSize = if (faces) 15f else if (groups[emojiTab].first == Emoji.SYMBOLS) 20f else 26f
                    gravity = Gravity.CENTER; setTextColor(c.ink); isSingleLine = true
                    background = pill(c.bg)
                    layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
                    setOnClickListener {
                        // The grid isn't redrawn here, so Recent doesn't reorder under your finger.
                        val out = if (!faces && prefs.skinTone > 0) toned(e, prefs.skinTone) else e
                        tick(it); insert(out); if (!faces) useEmoji(out)
                    }
                    if (!faces && toned(e, 1) != e) setOnLongClickListener {
                        // Hold a hand or person for its skin tones. The one you pick is used from then on.
                        stripActs = listOf(e to { prefs.skinTone = 0; insert(e); useEmoji(e); stripActs = null; drawStrip() }) +
                            (1..5).map { n -> toned(e, n).let { t -> t to { prefs.skinTone = n; insert(t); useEmoji(t); stripActs = null; drawStrip() } } }
                        drawStrip(); true
                    }
                })
            }
            repeat(cols - line.size) { addView(View(context), LinearLayout.LayoutParams(0, 1, 1f)) }
        })
    }
    keys.addView(ScrollView(this).apply { addView(grid) }, LinearLayout.LayoutParams(-1, dp(3 * (kh + 8) - 44)))
    keys.addView(row().apply {
        addView(key("ABC", 1.5f, special = true, h = kh) { emoji = false; emojiQuery = null; render(); autoShift() })
        addView(key("🔍", special = true, h = kh, desc = "Search emoji") {
            askFor("Search emoji, like cat or party ⏎", hidden = false) { q ->
                emojiQuery = q.takeIf { it.isNotBlank() }; emojiTab = 0; emoji = true; render()
            }
        })
        addView(spaceKey(kh))
        addView(key("⌫", 1.5f, special = true, h = kh, desc = "Delete", repeat = true) {})
    })
}

/** Your avatar's stickers, tap one to send it. Small copies are kept; the full picture is made when you send. */
internal fun GhostIme.fillStickers(grid: LinearLayout) {
    fun note(t: String) = grid.addView(label(t, c.dim, 0f).apply { gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(-1, dp(96)) })
    val me = Avatar.decode(prefs.avatar) ?: return note("Make your avatar first: Ghostboard app → Avatar.")
    val partner = Avatar.decode(prefs.partner)
    val poses = Stickers.POSES.filter { !it.couple || partner != null }
    fun key(p: Stickers.Pose) = "${me.encode()}|${partner?.encode()}|${p.id}"
    if (poses.any { key(it) !in stickerCache }) {
        if (stickerCache.size > 80) stickerCache.clear()
        if (!stickersBusy) {
            stickersBusy = true
            Thread {
                for (p in poses) if (key(p) !in stickerCache) {
                    val full = Stickers.render(this, me, partner, p)
                    stickerCache[key(p)] = android.graphics.Bitmap.createScaledBitmap(full, 192, 192, true); full.recycle()
                }
                h.post { stickersBusy = false; if (emoji) render() }
            }.start()
        }
        return note("Making stickers…")
    }
    grid.addView(label("Pick one for my message", c.accent, 0f).apply {
        gravity = Gravity.CENTER; background = pill(c.key2); layoutParams = LinearLayout.LayoutParams(-1, dp(40)).apply { setMargins(dp(6), dp(4), dp(6), dp(4)) }
        setOnClickListener { suggestSticker(me, partner, poses) }
    })
    poses.chunked(4).forEach { line ->
        grid.addView(row().apply {
            line.forEach { p ->
                addView(android.widget.ImageView(context).apply {
                    setImageBitmap(stickerCache[key(p)]); contentDescription = p.caption
                    setPadding(dp(3), dp(3), dp(3), dp(3))
                    layoutParams = LinearLayout.LayoutParams(0, dp(84), 1f)
                    setOnClickListener { tick(it); sendSticker(p, me, partner) }
                })
            }
            repeat(4 - line.size) { addView(View(context), LinearLayout.LayoutParams(0, 1, 1f)) }
        })
    }
}

/** The on-device AI reads your message and picks the sticker that fits; you confirm with one tap. */
internal fun GhostIme.suggestSticker(me: Avatar, partner: Avatar?, poses: List<Stickers.Pose>) {
    val text = target(400) ?: return
    val task = "Pick the sticker that best fits the feeling of the message. Stickers: " +
        poses.joinToString(", ") { "${it.id} (${it.caption})" } + ". Reply with the sticker id only."
    runAi("Picking…", show = { r ->
        poses.firstOrNull { it.id == r[0] }?.let { p ->
            stripActs = listOf("Send \u201C${p.caption}\u201D" to { stripActs = null; sendSticker(p, me, partner) }, "Cancel" to { stripActs = null; drawStrip() })
        }
    }) {
        Llm.chat(this, task, text, maxTokens = 8, grammar = "root ::= " + poses.joinToString(" | ") { "\"${it.id}\"" } + "\n")?.let(::listOf)
    }
}

internal fun GhostIme.sendSticker(p: Stickers.Pose, me: Avatar, partner: Avatar?) {
    if (sensitive) return say("Stickers aren't sent into password or number fields.")
    shareImage { Stickers.render(this, me, partner, p) }
}

/** [e] in skin tone [n] (1-5) if the phone's font has that, else [e]. Only single-character emoji take a tone. */
internal fun GhostIme.toned(e: String, n: Int): String {
    val base = e.replace("\uFE0F", "")
    if (base.codePointCount(0, base.length) != 1) return e
    val t = base + String(Character.toChars(0x1F3FA + n))
    return if (toneCache.getOrPut(base) { glyphs.hasGlyph(t) }) t else e
}
