package dev.ghostboard

import android.content.ClipData
import android.os.PersistableBundle
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Ghost mode: the word you type lives only inside the keyboard. On space/enter it is committed
 * whole, after a random 40–220 ms delay, batched with any other finished words. The app never
 * sees per-key timing, so keystroke-dynamics fingerprinting has nothing to measure.
 */
class GhostIme : InputMethodService() {
    val h = Handler(Looper.getMainLooper())
    // Suggestions are worked out here, off the UI thread, so a key press only has to show the letter.
    val worker by lazy { Handler(HandlerThread("suggest").apply { start() }.looper) }
    var chipGen = 0
    var chipKey: String? = null                       // what chipList was worked out for
    var chipList: List<Pair<String, Boolean>> = emptyList()
    var wordLabel: TextView? = null                   // the strip's word, updated in place while typing
    val prefs by lazy { Prefs(this) }
    var c = DARK                   // colours of the current theme

    val word = StringBuilder()     // word being typed; never in the app until finished
    val pending = StringBuilder()  // finished words waiting for their jittered commit
    var ghost = true
    var incognito = false          // per-app mode: ghost, and remember nothing
    var privateTab = false         // the app asked for no learning (a private browser tab): incognito
    var stripActs: List<Pair<String, () -> Unit>>? = null  // one-off strip buttons, e.g. silly text styles
    var ghostTaps = emptyList<Long>()  // triple-tap the ghost to vanish
    var burnArmed = false          // a 🔥 copy is on the clipboard: wiped after one paste or a minute
    var burnText: String? = null; private var burnId = 0
    var delSwiped = false; private var delRepeated = false
    var shift = false
    var capsLock = false
    var symbols = false
    var symPage = 0                // 0: numbers and common symbols, 1: the rest (=\< to switch)
    var emoji = false              // emoji panel instead of keys
    var emojiTab = 0
    var sensitive = false          // password / number field: no guard, no correction, no learning
    var noLearn = false            // incognito: correct, but remember nothing
    var auto = false               // autocorrect allowed in this field
    var hold: Guard.Hit? = null
    var onRelease: () -> Unit = {}
    var flash: String? = null
    var lastSpaceAt = 0L
    var hiddenKeys = 0             // for the privacy report, saved when the field closes

    @Volatile var lex: Lexicon? = null  // loads off the main thread
    var prev: String? = null            // previous word, for prediction; null at sentence start
    var undo: Pair<String, String>? = null  // (what you typed, what autocorrect inserted)
    var skip: String? = null            // word the user reverted: don't correct it again
    var lastSwipe: String? = null       // text the last swipe inserted, word + space
    var swipePrev: String? = null       // prev before that swipe, to restore on replace
    var swipeAlts: List<String> = emptyList()
    var accents: List<String> = emptyList()  // long-press choices shown in the strip
    var clipsOpen = false
    var tools = false                   // editing toolbar instead of keys
    val TOOLS_HINT = "AI & privacy tools →"   // shown in the strip until the tools are first opened
    var toolTab = 0                     // tools panel tab: 0 AI, 1 Privacy, 2 Edit
    var selecting = false               // toolbar arrows extend the selection
    var blur = false                    // strip shows dots, not the word (shoulder-surfers)
    var shortcuts: Map<String, String> = emptyMap()
    /** Typing into the keyboard itself (a passphrase, a note): never sent to the app. */
    class Ask(val prompt: String, val hidden: Boolean, val then: (String) -> Unit)
    var ask: Ask? = null
    var notesOpen = false
    var lang = "en"
    val translits = HashMap<String, Map<String, String>>()  // romanized word -> native script, per language
    val lexes = HashMap<String, Lexicon>()   // loaded languages; lex is the one in use
    var picked: MutableSet<Clip>? = null   // clips ticked for 💬, while the picker is open
    var choices: List<String>? = null    // AI answers, shown in place of the keys; tap one to use it
    var pin: List<String>? = null          // a PIN field's digits, shuffled each time it opens
    var numPad = false; var phonePad = false  // number and phone fields get a big number pad
    var fixOffer: Pair<String, String>? = null  // fix as you type: (the sentence as typed, the AI's version)
    @Volatile var fixBusy = false
    var aiRunning = false
    /** Key height in dp: your setting, but short enough in landscape for the whole keyboard to fit. */
    val keyH: Int get() = resources.displayMetrics.let { m ->
        if (m.widthPixels > m.heightPixels) minOf(prefs.keyHeight, (m.heightPixels / m.density * 0.11f).toInt()) else prefs.keyHeight
    }
    var nicks = emptySet<String>()        // pet names autocorrect leaves alone
    var emojiQuery: String? = null         // the emoji search, shown as the first emoji tab
    var jobs = 0                           // slow jobs running (sealing, opening…): the strip spins while > 0
    var lastAsk: String? = null            // the Ask instruction behind the answers on screen, for ☆ Save
    var choiceRange: IntRange? = null      // the text an AI rewrite replaces, or null to insert at the cursor
    // The calculator keypad and the stopwatch, each shown in place of the keys.
    var calcOpen = false
    val calcExpr = StringBuilder()
    var swOpen = false
    var swRunning = false
    var swStartAt = 0L
    var swAccum = 0L
    val swLaps = ArrayList<Long>()
    var swText: TextView? = null
    fun swElapsed() = swAccum + if (swRunning) SystemClock.elapsedRealtime() - swStartAt else 0L
    val swTick = object : Runnable {
        override fun run() { swText?.text = Utils.stopwatch(swElapsed()); if (swRunning && swOpen) h.postDelayed(this, 40) }
    }
    fun calcResult() = Calc.eval(calcExpr.toString())?.let(Calc::fmt)
    var qrCode: Array<BooleanArray>? = null  // a QR code shown in place of the keys
    var reading: String? = null         // an opened secret message, shown in place of the keys
    var pasteAsk: String? = null        // clipboard preview (secrets masked) waiting for Paste
    var strokes = 0; private var dels = 0; private var activeMs = 0L; private var lastKeyAt = 0L

    // English keeps the original file names, so words learned before languages existed still load.
    fun store(id: String) = File(noBackupFilesDir, if (id == "en") "words.txt" else "words_$id.txt")
    fun pairStore(id: String) = File(noBackupFilesDir, if (id == "en") "pairs.txt" else "pairs_$id.txt")
    val indic get() = Langs.get(lang).indic

    /** Loads a language's word list plus what you taught it, off the main thread. */
    fun loadLex(id: String) {
        lexes[id]?.let { if (id == lang) lex = it; return }
        Thread {
            fun asset(name: String) = assets.open(name).bufferedReader().use { it.readText() }
            val def = Langs.get(id)
            val base = HashMap<String, Long>()
            for (f in def.words) Lexicon.parse(asset(f)).forEach { (k, v) -> base.merge(k, v, ::maxOf) }
            val l = Lexicon(base, def.pairs?.let { Lexicon.parsePairs(asset(it)) } ?: emptyMap())
            runCatching { l.restore(Vault.read(store(id)), Vault.read(pairStore(id))) }
            val tr = if (id == "hinglish" || id == "pinglish") runCatching {
                asset("translit_$id.txt").lineSequence().filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }
            }.getOrNull() else null
            prefs.forgetDays.takeIf { it > 0 }?.let(l::forget)
            h.post {
                l.rows = letterRows(id); lexes[id] = l
                tr?.let { translits[id] = it }
                if (id == lang) { lex = l; drawStrip() }
            }
        }.start()
    }

    fun letterRows(id: String) = (Langs.get(id).rows ?: LAYOUTS[prefs.layout] ?: LAYOUTS.getValue("qwerty"))
        .map { r -> r.filter { it != '⇧' && it != '⌫' && it != '\'' } }

    /** 🌐: next enabled language. */
    fun switchLang() {
        if (word.isNotEmpty()) finish("")
        flushNow(); save()
        val on = Langs.ALL.map { it.id }.filter { it in prefs.langs }
        lang = on[(on.indexOf(lang) + 1) % on.size]
        prefs.lang = lang
        lex = null; prev = null; undo = null; endSwipe(); shift = false; capsLock = false
        loadLex(lang)
        flash = Langs.get(lang).name
        render(); autoShift()
    }

    fun shifted(s: String) = Langs.SHIFTED[s] ?: s.uppercase()

    lateinit var root: LinearLayout
    lateinit var strip: LinearLayout
    fun stripReady() = ::strip.isInitialized
    lateinit var keys: SwipeLayer
    lateinit var hand: LinearLayout     // keys, plus the side column in one-handed mode

    // ---- clipboard: auto-clear and a private, memory-only history ----

    data class Clip(val text: String, val at: Long)
    val clips = ArrayList<Clip>()
    val pins by lazy { Pins.load(this).toMutableList() }

    fun togglePin(t: String) {
        if (!pins.remove(t)) { if (pins.size >= 20) return say("20 pins is the limit. Long-press one to unpin it."); pins.add(0, t) }
        Pins.save(this, pins)
        say(if (t in pins) "Pinned: it stays, encrypted, until you long-press it again." else "Unpinned.")
        clipsOpen = true; drawStrip()
    }
    val clip by lazy { getSystemService(ClipboardManager::class.java) }
    var clipSeq = 0
    var clearing = false
    val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (clearing) { clearing = false; return@OnPrimaryClipChangedListener }
        // Copying something else replaces the 🔥 copy. (Android may call this twice per copy, so compare the text.)
        if (burnArmed && runCatching { clip.primaryClip?.getItemAt(0)?.text?.toString() }.getOrNull() != burnText) burnArmed = false
        val pc0 = runCatching { clip.primaryClip }.getOrNull()
        val sensitiveClip = Build.VERSION.SDK_INT >= 33 &&
            pc0?.description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
        val raw0 = runCatching { pc0?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull().orEmpty()
        if (!sensitiveClip && raw0.isNotEmpty() && sanitizeClip(raw0)) return@OnPrimaryClipChangedListener
        if (raw0.isNotEmpty()) Clean.phishIn(raw0)?.let { (_, why) -> say("Careful with the link you copied: $why.") }
        val s = ++clipSeq
        val secs = prefs.clipSeconds
        if (secs > 0) h.postDelayed({
            if (s == clipSeq && clip.hasPrimaryClip()) { clearing = true; clip.clearPrimaryClip(); prefs.count("wipes") }
        }, secs * 1000L)
        if (prefs.clipHistory && !incognito && !burnArmed) runCatching {
            val pc = clip.primaryClip ?: return@runCatching
            val secret = Build.VERSION.SDK_INT >= 33 &&
                pc.description.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE) == true
            val t = pc.getItemAt(0)?.coerceToText(this)?.toString()?.trim().orEmpty()
            if (!secret && t.isNotEmpty() && Guard.scan(t) == null) {
                clips.removeAll { it.text == t }
                clips.add(0, Clip(t, SystemClock.uptimeMillis()))
                while (clips.size > 10) clips.removeAt(clips.size - 1)
                h.postDelayed(::expireClips, CLIP_TTL + 1000)
                drawStrip()
            }
        }
    }

    /**
     * Copied text with hidden watermark characters or tracking tags is replaced by a clean copy, so it pastes
     * clean in any app. True if the clip was replaced (the listener then runs again for the clean one).
     */
    fun sanitizeClip(raw: String): Boolean {
        // Hidden ink is invisible characters on purpose: keep it, and say it's there.
        // ponytail: other hidden characters in the same clip are kept too.
        if (Ink.find(raw) != null) { say("This text carries hidden ink. Tap the open lock in the toolbar to read it."); return false }
        var t = raw
        var hidden = 0
        if (prefs.hiddenChars) Clean.hidden(t).let { (x, n) -> t = x; hidden = n }
        val linked = if (prefs.cleanLinks) Clean.links(t) else t
        if (linked == raw) return false
        // ponytail: keeps the plain text only; a rich (HTML) clip loses its formatting when it gets cleaned.
        clip.setPrimaryClip(ClipData.newPlainText("", linked))
        if (hidden > 0) prefs.count("hidden", hidden)
        if (linked != t) prefs.count("links")
        flash = listOfNotNull(
            if (hidden > 0) "$hidden hidden character${if (hidden == 1) "" else "s"}" else null,
            if (linked != t) "tracking tags" else null,
        ).joinToString(" and ", prefix = "Removed ", postfix = " from what you copied.")
        drawStrip()
        return true
    }

    fun expireClips() {
        val now = SystemClock.uptimeMillis()
        if (clips.removeAll { now - it.at > CLIP_TTL }) drawStrip()
    }

    val flush = Runnable {
        if (pending.isNotEmpty()) { currentInputConnection?.commitText(pending.toString(), 1); pending.clear() }
    }
    val repeatDel = object : Runnable { override fun run() { delRepeated = true; del(); h.postDelayed(this, 50) } }

    fun deleteWords(n: Int) {
        var left = n
        if (word.isNotEmpty()) { word.clear(); if (!ghost) currentInputConnection?.setComposingText("", 1); left-- }
        flushNow(); undo = null; endSwipe(); prev = null
        val ic = currentInputConnection ?: return drawStrip()
        if (left > 0) {
            val t = ic.getTextBeforeCursor(2000, 0)?.toString().orEmpty()
            var i = t.length
            repeat(left) {
                while (i > 0 && t[i - 1].isWhitespace()) i--
                while (i > 0 && !t[i - 1].isWhitespace()) i--
            }
            ic.deleteSurroundingText(t.length - i, 0)
        }
        drawStrip(); autoShift()
    }

    override fun onCreate() {
        super.onCreate()
        lang = prefs.lang
        loadLex(lang)
        Thread { drawableGroups }.start()  // checks ~1900 emoji against the font once, off the main thread
        clip.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        clip.removePrimaryClipChangedListener(clipListener)
        save()
        Llm.stop(); Thread { Llm.free() }.start()
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode() = false

    // The model takes ~600 MB; give it back when Android asks.
    override fun onTrimMemory(level: Int) { super.onTrimMemory(level); if (level >= TRIM_MEMORY_UI_HIDDEN) Thread { Llm.free() }.start() }

    override fun onCreateInputView(): View {
        strip = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(6), 0, dp(6), 0) }
        keys = SwipeLayer()
        hand = row().apply { addView(keys) }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false  // key previews pop up over the row above
            setPadding(0, dp(2), 0, dp(8))  // no side padding: q and p reach the screen edge
            addView(strip, LinearLayout.LayoutParams(-1, dp(46)))
            addView(hand, LinearLayout.LayoutParams(-1, -2))
            // Android 15+ draws the IME under the nav bar; keep keys above it.
            setOnApplyWindowInsetsListener { v, ins ->
                val bottom = if (Build.VERSION.SDK_INT >= 30) ins.getInsets(WindowInsets.Type.navigationBars()).bottom
                else @Suppress("DEPRECATION") ins.systemWindowInsetBottom
                v.setPadding(0, dp(2), 0, dp(8) + bottom)
                ins
            }
        }
        applyTheme()
        return root
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        h.removeCallbacks(blink); if (prefs.lively) h.postDelayed(blink, 2500)
        // Screen-capture shield: recorders, screenshots and remote-support tools see a black box, not your keys.
        window.window?.let { w ->
            if (prefs.shield) w.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            else w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val v = info.inputType and InputType.TYPE_MASK_VARIATION
        sensitive = cls != InputType.TYPE_CLASS_TEXT ||
            v == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        val mode = prefs.modeFor(info.packageName)
        ghost = mode != Prefs.LIVE
        incognito = mode == Prefs.INCOGNITO
        // Private browser tabs (and any app that asks) get incognito: ghost, no learning, no clipboard history.
        if (System.currentTimeMillis() < prefs.incogUntil) { incognito = true; ghost = true }  // timed incognito, every app
        privateTab = info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        if (privateTab) { incognito = true; ghost = true }
        noLearn = sensitive || incognito
        auto = !sensitive && info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS == 0 &&
            v != InputType.TYPE_TEXT_VARIATION_URI &&
            v != InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS &&
            v != InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
        symbols = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE
        phonePad = cls == InputType.TYPE_CLASS_PHONE
        numPad = phonePad || cls == InputType.TYPE_CLASS_NUMBER
        pin = if (cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD && prefs.scramblePin)
            "0123456789".map { it.toString() }.shuffled(java.security.SecureRandom()) else null
        fixOffer = null; emojiQuery = null; chipKey = null; chipList = emptyList()
        nicks = prefs.nicknames.map { it.lowercase() }.toSet()
        word.clear(); pending.clear(); hold = null; flash = null; shift = false; capsLock = false
        emoji = false; tools = false; selecting = false; accents = emptyList(); clipsOpen = false
        ask = null; reading = null; pasteAsk = null; notesOpen = false; choices = null; choiceRange = null; picked = null
        stripActs = null
        blur = prefs.blur
        shortcuts = runCatching { Shortcuts.load(this) }.getOrDefault(emptyMap())
        prefs.forgetDays.takeIf { it > 0 }?.let { lex?.forget(it) }
        prev = null; undo = null; skip = null; endSwipe()
        if (prefs.lang != lang) { save(); lang = prefs.lang; lex = null }
        loadLex(lang)
        lex?.rows = letterRows(lang)
        applyTheme()
        autoShift()
    }

    override fun onFinishInputView(finishing: Boolean) {
        h.removeCallbacks(blink); h.removeCallbacks(swTick); calcOpen = false; swOpen = false  // a running stopwatch keeps its time

        flushNow()
        save()
        prefs.count("keys", hiddenKeys); hiddenKeys = 0
        // Typing speed: only totals are kept (keys, deletes, active tenths of a second), never what was typed.
        prefs.count("tkeys", strokes); prefs.count("tdels", dels); prefs.count("tds", (activeMs / 100).toInt())
        strokes = 0; dels = 0; activeMs = 0
        prefs.countKeys(keyHits, keyMiss); keyHits.clear(); keyMiss.clear()
        if (ask != null) { ask = null; word.clear() }
        reading = null; choices = null; choiceRange = null; Llm.stop()
        super.onFinishInputView(finishing)
    }

    // ---- typing ----

    // Per-letter counts for the key heatmap: presses, and letters deleted straight after. Never which words.
    val keyHits = HashMap<Char, Int>()
    val keyMiss = HashMap<Char, Int>()
    val countKeys get() = ask == null && !sensitive && !noLearn

    fun type(ch: String) {
        if (hold != null) return
        if (countKeys && ch.length == 1 && ch[0].lowercaseChar() in 'a'..'z') ch[0].lowercaseChar().let { keyHits[it] = (keyHits[it] ?: 0) + 1 }
        flash = null; stripActs = null; undo = null; accents = emptyList(); clipsOpen = false; pasteAsk = null; endSwipe()
        if (smartPair(ch)) return
        word.append(if ((shift || capsLock) && !symbols) shifted(ch) else ch)  // π stays π on the symbols page
        if (ghost && ask == null) hiddenKeys++
        stroke()
        if (shift && !capsLock) { shift = false; relabel() }
        update()
    }

    /**
     * Smart punctuation: ( [ { and " at the start of a word insert their pair with the cursor between;
     * typing the closer when it's already next to the cursor steps over it. True if the key was handled.
     */
    fun smartPair(ch: String): Boolean {
        if (!prefs.smartPunct || !auto || ask != null) return false
        val ic = currentInputConnection ?: return false
        val closer = if (ch == "\"") "”" else ch
        if (closer in Punct.CLOSE && ic.getTextAfterCursor(1, 0)?.toString() == closer) {
            if (word.isNotEmpty()) finish("")
            if (hold != null) return true
            flushNow(); sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT)
            return true
        }
        val close = Punct.OPEN[ch] ?: return false
        if (word.isNotEmpty()) return false
        flushNow(); undo = null; endSwipe()
        ic.commitText((if (ch == "\"") "“" else ch) + close, 1)
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
        return true
    }

    /** Built-in shortcuts: ;date, ;time and ;now. */
    fun builtin(k: String): String? {
        val now = Date()
        val d = DateFormat.getDateInstance(DateFormat.LONG).format(now)
        val t = android.text.format.DateFormat.getTimeFormat(this).format(now)
        val since = prefs.together.takeIf { it != -1L }?.let(java.time.LocalDate::ofEpochDay)
        return when (k) {
            "date" -> d; "time" -> t; "now" -> "$d, $t"
            "us" -> since?.let { Love.together(it, java.time.LocalDate.now()) }
            "anniv" -> since?.let { Love.anniversary(it, java.time.LocalDate.now()) }
            else -> null
        }
    }

    /** Counts a key for typing speed. Gaps over 2.5 s are pauses, not typing. */
    fun stroke() {
        if (sensitive || noLearn || ask != null) return
        val now = SystemClock.uptimeMillis()
        if (now - lastKeyAt < 2500) activeMs += now - lastKeyAt
        lastKeyAt = now; strokes++
    }

    var ghostView: View? = null

    /** Tapping into a word in the app offers other words for it. Our own typing moves the cursor too, so ignore that. */
    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candStart: Int, candEnd: Int) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candStart, candEnd)
        if (!prefs.wordAlts || !auto || sensitive || word.isNotEmpty() || ask != null || tools || emoji || hold != null) return
        if (newSelStart != newSelEnd || newSelStart == oldSelStart || SystemClock.uptimeMillis() - lastTouchAt < 700) return
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(30, 0)?.toString().orEmpty().takeLastWhile { it.isLetter() }
        val after = ic.getTextAfterCursor(30, 0)?.toString().orEmpty().takeWhile { it.isLetter() }
        val w = before + after
        val l = lex
        if (l == null || w.length < 2) { if (stripActs != null) { stripActs = null; drawStrip() }; return }
        val alts = l.alternatives(w, prev)
        stripActs = if (alts.isEmpty()) null else alts.map { a ->
            a to { ic.deleteSurroundingText(before.length, after.length); ic.commitText(a, 1); stripActs = null; drawStrip() }
        }
        drawStrip()
    }

    /** The ghost in the strip bounces a little as you type, and blinks now and then. */
    fun hop() {
        val g = ghostView ?: return
        if (!prefs.lively) return
        g.animate().cancel(); g.translationY = 0f
        g.animate().translationY(-dp(3).toFloat()).setDuration(60).withEndAction { g.animate().translationY(0f).setDuration(90).start() }.start()
    }

    val blink = object : Runnable {
        override fun run() {
            ghostView?.let { g -> g.animate().scaleY(0.15f).setDuration(70).withEndAction { g.animate().scaleY(1f).setDuration(110).start() }.start() }
            h.postDelayed(this, 3000L + (Math.random() * 4000).toLong())
        }
    }

    fun update() {
        hop()
        if (!ghost && ask == null) currentInputConnection?.setComposingText(word, 1)
        // Fast path while typing a word: change the word's text in place; suggestions follow from the worker.
        val wl = wordLabel
        if (wl != null && word.length > 1 && hold == null && ask == null && flash == null && stripActs == null && accents.isEmpty()) {
            wl.text = if (blur && ghost) "•".repeat(word.length) else word.toString()
            if (chipKey != chipKeyNow()) requestChips()
            return
        }
        drawStrip()
    }

    fun chipKeyNow() = "$lang|$word|$prev|$skip|$auto|$sensitive|${swipeAlts.joinToString(",")}|${lex != null}"

    /** Works out suggestions on the worker 30 ms after the last key (newest request wins), then shows them. */
    fun requestChips() {
        val key = chipKeyNow(); val g = ++chipGen
        val w = word.toString(); val p = prev; val alts = swipeAlts; val sk = skip
        worker.removeCallbacksAndMessages(null)
        worker.postDelayed({
            val r = runCatching { chips(w, p, alts, sk) }.getOrDefault(emptyList())
            h.post { if (g == chipGen) { chipKey = key; chipList = r; drawStrip() } }
        }, 30)
    }

    var delBurst = 0
    var lastDelAt = 0L

    /** Several quick deletes in a row: the ghost shakes its head. */
    fun shake() {
        val g = ghostView ?: return
        if (!prefs.lively) return
        val d = dp(4).toFloat()
        g.animate().cancel(); g.translationX = 0f
        g.animate().translationX(d).setDuration(40).withEndAction {
            g.animate().translationX(-d).setDuration(70).withEndAction { g.animate().translationX(0f).setDuration(40).start() }.start()
        }.start()
    }

    /** Sending a message: the ghost tilts and squints for a moment. */
    fun wink() {
        val g = ghostView ?: return
        if (!prefs.lively) return
        g.animate().cancel()
        g.animate().rotation(-16f).scaleY(0.8f).setDuration(80).withEndAction { g.animate().rotation(0f).scaleY(1f).setDuration(140).start() }.start()
    }

    fun del() {
        accents = emptyList()
        val nowMs = SystemClock.uptimeMillis()
        delBurst = if (nowMs - lastDelAt < 600) delBurst + 1 else 1
        lastDelAt = nowMs
        if (delBurst == 4) shake()
        if (ask == null && !sensitive && !noLearn) dels++
        when {
            hold != null -> return
            word.isNotEmpty() -> {
                if (countKeys) word.last().lowercaseChar().takeIf { it in 'a'..'z' }?.let { keyMiss[it] = (keyMiss[it] ?: 0) + 1 }
                word.setLength(word.length - 1); update()
            }
            ask != null -> return
            lastSwipe != null -> {  // backspace after a swipe deletes the whole word
                unsend(lastSwipe!!.length); prev = swipePrev; endSwipe(); drawStrip()
            }
            undo != null -> revert()
            pending.isNotEmpty() -> { pending.setLength(pending.length - 1); drawStrip() }
            else -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        }
        if (word.isEmpty()) autoShift()
    }

    /** Space, with double-tap for ". " */
    fun space() {
        if (ask != null) { word.append(' '); update(); return }
        stroke()
        val now = SystemClock.uptimeMillis()
        if (word.isEmpty() && auto && prefs.dotSpace && now - lastSpaceAt < 700) {
            val t = textBefore()
            if (t.length >= 2 && t.last() == ' ' && t[t.length - 2].isLetterOrDigit()) {
                unsend(1); undo = null; endSwipe(); send(". "); prev = null; lastSpaceAt = 0
                autoShift()
                return
            }
        }
        lastSpaceAt = now
        finish(" ")
    }

    fun ghostOnlyAsk() = ask != null  // answers to the keyboard's own questions are never expanded

    /** Finish the current word with [sep]. The leak guard may hold it until the user decides. */
    fun finish(sep: String, then: () -> Unit = {}) {
        if (hold != null) return
        accents = emptyList()
        val typed = word.toString()
        // ";addr" -> your saved text. Never corrected, learned or held by the guard: it's yours.
        val snip = if (typed.length > 1 && typed[0] == ';') typed.substring(1).lowercase().let { shortcuts[it] ?: builtin(it) }
            else if (prefs.plainShortcuts && !sensitive && !ghostOnlyAsk() && typed.length > 1) shortcuts[typed.lowercase()] else null
        if (snip != null) {
            skip = null
            val blanks = Prompt.blanks(snip)
            if (blanks.isEmpty()) { commitWord(typed, "", snip, sep, false); then(); return }
            send("")  // drops ";meet" (in live mode it's in the app as composing text)
            fillBlanks(snip, blanks, sep)
            return
        }
        val core = typed.trimEnd { !it.wordChar() }
        val tail = typed.substring(core.length)
        val fix = if (auto && prefs.correction != "off" && core.isNotEmpty() && typed != skip && core.lowercase() !in nicks)
            lex?.correct(core, prev, prefs.correction == "normal")?.takeIf { it != core } else null
        var w = (fix ?: core) + tail
        if (prefs.scrub && !sensitive && w.isNotEmpty()) {
            val l = lex
            val s = Scrub.word(w) { l?.known(it) ?: true }
            if (s != w) { w = s; prefs.count("scrubbed") }
        }
        if (prefs.smartPunct && auto) w = Punct.fix(w)
        if (prefs.cleanLinks && !sensitive && ("://" in w || "www." in w)) {
            val cl = Clean.links(w)
            if (cl != w) { w = cl; prefs.count("links") }
        }
        skip = null
        if (!sensitive && w.isNotEmpty()) {
            val hit = Guard.scan(if (ghost) textBefore() + w else textBefore())  // live: the word is already in the app
            if (hit != null) {
                hold = hit
                prefs.count("secrets")
                onRelease = { commitWord(typed, fix ?: core, w, sep, fix != null); then() }
                drawStrip()
                return
            }
        }
        commitWord(typed, fix ?: core, w, sep, fix != null)
        if (!sensitive && '.' in w) Clean.phishIn(w)?.let { (_, why) -> say("Careful with that link: $why.") }
        then()
    }

    /** A shortcut with {blanks}: asks for each one in the strip, then types the filled-in text. */
    fun fillBlanks(t: String, left: List<String>, sep: String) {
        if (left.isEmpty()) { send(t + sep); autoShift(); return }
        askFor(left[0].replaceFirstChar { it.uppercase() } + "? ⏎", hidden = false) { v ->
            fillBlanks(t.replace("{${left[0]}}", v), left.drop(1), sep)
        }
    }

    fun commitWord(typed: String, final: String, w: String, sep: String, corrected: Boolean) {
        if (final.isNotEmpty()) {
            if (!noLearn) lex?.learn(prev, final)
            val last = w.trimEnd { !it.wordChar() }.substringAfterLast(' ')
            prev = if (w.drop(w.trimEnd { !it.wordChar() }.length).any { it in ".!?।…" }) null else last.lowercase()
        }
        if (corrected) prefs.count("corrected")
        send(w + sep)
        if (final.isNotEmpty() && w.trimEnd().lastOrNull()?.let { it in ".!?" } == true) offerFix()
        undo = if (corrected) typed to (w + sep) else null
        autoShift()
    }

    /** Backspace right after an autocorrect: put back exactly what was typed. */
    fun revert() {
        val (typed, inserted) = undo ?: return
        undo = null
        unsend(inserted.length)
        word.append(typed)
        skip = typed
        update()
    }

    /** Take back the last [len] chars sent: unsent ones first, then what the app already has. */
    fun unsend(len: Int) {
        val k = minOf(len, pending.length)
        pending.setLength(pending.length - k)
        if (len > k) currentInputConnection?.deleteSurroundingText(len - k, 0)
    }

    /** What the app has before the cursor, plus what is still waiting to be sent. */
    fun textBefore(): String {
        val t = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        return if (ghost) t + pending else t
    }

    /** Turn shift on at the start of a sentence, if the field asks for it. */
    fun autoShift() {
        if (indic) { if (shift) { shift = false; relabel() }; return }  // Indic scripts have no capitals: shift is a second set of letters
        if (capsLock || symbols || emoji || tools || !::keys.isInitialized) return
        val f = currentInputEditorInfo?.inputType ?: return
        val t = textBefore()
        val want = when {
            word.isNotEmpty() -> false
            f and InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS != 0 -> true
            !prefs.autoCap -> false
            f and InputType.TYPE_TEXT_FLAG_CAP_WORDS != 0 -> t.isEmpty() || t.last().isWhitespace()
            f and InputType.TYPE_TEXT_FLAG_CAP_SENTENCES != 0 -> sentenceStart(t)
            else -> false
        }
        if (want != shift) { shift = want; relabel() }
    }

    // ---- swipe ----

    fun onSwipe(path: List<Swipe.P>, centers: Map<Char, Swipe.P>) {
        val l = lex ?: return
        if (hold != null) return
        if (word.isNotEmpty()) finish(" ")
        if (hold != null) return
        val found = Swipe.decode(path, centers, l.vocab(), { l.prior(it, prev) }).map {
            when { capsLock -> it.uppercase(); shift -> it.replaceFirstChar(Char::uppercase); else -> it }
        }
        if (shift && !capsLock) { shift = false; relabel() }
        if (found.isEmpty()) { flash = "No word matches that swipe."; drawStrip(); return }
        if (ghost) hiddenKeys += found[0].length
        commitSwipe(found[0], found.drop(1))
    }

    fun commitSwipe(w: String, alts: List<String>) {
        flash = null; undo = null
        swipePrev = prev
        word.append(w); skip = w
        finish(" ")
        lastSwipe = "$w "
        swipeAlts = alts
        drawStrip()
    }

    /** Tap an alternative: swap it in for the swiped word. */
    fun replaceSwipe(s: String) {
        val last = lastSwipe ?: return
        unsend(last.length)
        prev = swipePrev
        commitSwipe(s, (listOf(last.trim()) + swipeAlts - s).take(3))
    }

    fun endSwipe() { lastSwipe = null; swipeAlts = emptyList() }

    fun send(t: String) {
        word.clear()
        if (!ghost) { currentInputConnection?.commitText(t, 1); drawStrip(); return }
        if (t.isNotEmpty()) {
            pending.append(t)
            if (pending.length == t.length) h.postDelayed(flush, Random.nextLong(40, 220))
        }
        drawStrip()
    }

    fun flushNow() {
        h.removeCallbacks(flush)
        if (ghost) pending.append(word) else currentInputConnection?.finishComposingText()
        word.clear()
        flush.run()
    }

    fun enter() {
        val a = ask
        if (a != null) { ask = null; val p = word.toString(); word.clear(); drawStrip(); a.then(p); return }
        wink()
        enterWord()
    }

    fun enterWord() = finish("") {
        flushNow(); undo = null; prev = null; endSwipe()
        if (!sendDefaultEditorAction(true)) sendKeyChar('\n')
        autoShift()
    }

    /** Insert text that isn't a word: emoji, a pasted clip. */
    fun insert(t: String) {
        if (hold != null) return
        if (word.isNotEmpty()) finish("")
        if (hold != null) return
        undo = null; endSwipe()
        send(if (prefs.scrub) Scrub.word(t) else t)
    }

    fun release(keep: Boolean) {
        val hit = hold ?: return
        hold = null
        if (keep) { onRelease(); return }
        // Erase the secret: the word in the keyboard, then unsent words, then what the app already has.
        val n = hit.len - word.length
        word.clear()
        if (!ghost) currentInputConnection?.setComposingText("", 1)
        unsend(n)
        flash = "Erased the ${hit.kind}."
        drawStrip()
    }

    fun pick(s: String) {
        val cap = word.firstOrNull()?.isUpperCase() == true
        word.setLength(0)
        word.append(if (cap) s.replaceFirstChar(Char::uppercase) else s)
        skip = word.toString()
        finish(" ")
    }

    /** Hinglish/Pinglish: swap the typed word for its Devanagari/Gurmukhi spelling. Not learned. */
    fun nativeWord(n: String) {
        endSwipe(); word.setLength(0)
        if (!ghost) currentInputConnection?.setComposingText("", 1)
        prev = null
        insert("$n ")
    }

    /** What each mode means, in words: shown when you open the mode menu or pick a mode. */
    fun modeSays() = when {
        incognito -> "Incognito: learns nothing"
        ghost -> "Ghost: typing hidden"
        else -> "Live: normal typing"
    }

    /** Short status for the idle strip. */
    /** "12 words · 64 characters" for the whole field, including words ghost mode hasn't sent yet. */
    fun counts(): String? {
        val t = (fieldText()?.text?.toString() ?: return null) + pending + word
        if (t.isBlank()) return null
        val words = t.trim().split(Regex("\\s+")).size
        return "$words word${if (words == 1) "" else "s"} · ${t.codePointCount(0, t.length)} characters"
    }

    fun modeShort() = when {
        incognito && prefs.incogUntil > System.currentTimeMillis() -> "incognito until " + clock(prefs.incogUntil)
        incognito -> if (privateTab) "private tab: learning nothing" else "learning nothing"
        ghost -> "typing hidden"
        else -> "normal typing"
    }

    /** Tap (or long-press) the ghost: pick a mode for this app, in words, or hide the keyboard. */
    fun showModes() {
        flushNow(); undo = null; endSwipe()
        val now = if (incognito) Prefs.INCOGNITO else if (ghost) Prefs.GHOST else Prefs.LIVE
        fun opt(name: String, mode: String) = (if (mode == now) "✓ $name" else name) to { setMode(mode) }
        flash = ""  // the buttons need the whole strip; picking one explains it
        stripActs = listOf(
            opt("Ghost", Prefs.GHOST), opt("Live", Prefs.LIVE), opt("Incognito", Prefs.INCOGNITO),
            "Hide" to { vanish() },  // hides the keyboard and wipes the clipboard, like a triple tap
        )
        drawStrip()
    }

    /** Incognito in every app for [min] minutes; this app goes back to the mode it had. */
    fun timedIncognito(min: Int, pkg: String?, before: String?) {
        pkg?.let { prefs.setAppMode(it, before) }
        // ponytail: checked when a field opens, so a field open at the end stays incognito until you leave it.
        prefs.incogUntil = System.currentTimeMillis() + min * 60_000L
        stripActs = null
        say("Incognito everywhere until " + clock(prefs.incogUntil))
    }

    fun clock(ms: Long) = android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date(ms))

    /** Sets and remembers [mode] for the app you're typing in (or just for now, if Android doesn't say which app). */
    fun setMode(mode: String) {
        val pkg = currentInputEditorInfo?.packageName
        val before = pkg?.let { prefs.appModes()[it] }
        pkg?.let { prefs.setAppMode(it, mode) }
        prefs.incogUntil = 0
        ghost = mode != Prefs.LIVE
        incognito = mode == Prefs.INCOGNITO
        noLearn = sensitive || incognito
        stripActs = if (mode != Prefs.INCOGNITO) null
            else listOf("10 min" to { timedIncognito(10, pkg, before) }, "1 hour" to { timedIncognito(60, pkg, before) })
        flash = if (mode == Prefs.INCOGNITO) "Incognito for…" else modeSays()  // remembered per app, as the basics say
        tick(strip)
        drawStrip()
    }

    /** Long-press space: wiping can't be undone, so it asks first. */
    fun confirmWipe() {
        keys.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        flash = "Wipe all data?"  // the strip is short; the settings screen explains what goes
        stripActs = listOf("Yes, wipe" to { stripActs = null; panic() })
        drawStrip()
    }

    /**
     * Triple-tap the ghost: the keyboard disappears, the clipboard and its history are wiped, and unsent words are
     * dropped. Learned words stay (long-press space wipes those). The first two taps just open the mode menu.
     */
    fun vanish() {
        h.removeCallbacks(flush)
        word.clear(); pending.clear(); hold = null; undo = null; prev = null; endSwipe()
        currentInputConnection?.setComposingText("", 1)
        clearing = clip.hasPrimaryClip()
        if (clearing) clip.clearPrimaryClip()
        clips.clear(); burnArmed = false
        Llm.stop()
        ask = null; reading = null; choices = null; picked = null; notesOpen = false; tools = false; emoji = false
        flash = null; stripActs = null; pasteAsk = null
        render()
        requestHideSelf(0)
    }

    fun panic() {
        lexes.values.forEach(Lexicon::wipe)
        noBackupFilesDir.listFiles()?.filter { it.name.startsWith("words") || it.name.startsWith("pairs") }?.forEach { it.delete() }
        Notes.save(this, emptyList()); Docs.save(this, emptyList())
        pins.clear(); Pins.save(this, pins)
        Vault.shred()
        clearing = clip.hasPrimaryClip()
        if (clearing) clip.clearPrimaryClip()
        clips.clear(); prefs.recentEmoji = emptyList()
        Shortcuts.save(this, emptyMap()); shortcuts = emptyMap()
        prefs.askSaved = emptyList(); fixOffer = null
        prefs.together = -1; prefs.nicknames = emptyList(); prefs.loveNotes = Love.NOTES; nicks = emptySet()
        java.io.File(noBackupFilesDir, Love.KEY_FILE).delete()
        Style.wipe(this)
        h.removeCallbacks(flush)
        word.clear(); pending.clear(); hold = null; undo = null; prev = null; endSwipe()
        if (!ghost) currentInputConnection?.setComposingText("", 1)
        flash = "Wiped. Learned words, shortcuts, notes, pins, key, clipboard and history are gone."
        keys.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        drawStrip()
    }

    // ---- learning ----

    /** Strip chips: (text, isAutocorrect). Predictions when no word is typed, else correction + completions. */
    /** Runs on the worker thread: reads only its arguments, the lexicon (synchronized) and settings for this field. */
    fun chips(word: String, prev: String?, swipeAlts: List<String>, skip: String?): List<Pair<String, Boolean>> {
        if (ask != null) return emptyList()
        if (!sensitive) {
            val w = word
            val sum = if (w.length > 1 && w[0] == '=') Calc.eval(w.substring(1))?.let(Calc::fmt) else null
            val more = if (sum == null && w.length > 1 && w[0] == '=') w.substring(1).let { Calc.date(it) ?: Calc.roll(it) } else null
            (sum ?: more ?: Calc.convert(w))?.let { return listOf(it to false) }
        }
        val l = lex ?: return emptyList()
        if (word.startsWith(";") && !sensitive) return (shortcuts.keys + listOf("date", "time", "now")).distinct()
            .filter { it.startsWith(word.substring(1).lowercase()) }
            .sorted().take(3).map { ";$it" to false }
        if (!auto) return emptyList()
        if (word.isEmpty() && swipeAlts.isNotEmpty()) return swipeAlts.map { it to false }
        if (word.isEmpty()) return if (prefs.suggest) l.predict(prev).map { it to false } else emptyList()
        val typed = word
        val core = typed.trimEnd { !it.wordChar() }
        if (core != typed) return emptyList()
        val fix = if (prefs.correction != "off" && typed != skip && core.lowercase() !in nicks)
            l.correct(core, prev, prefs.correction == "normal")?.takeIf { it != core } else null
        val comp = if (prefs.suggest) l.complete(core, prev).filter { it != fix } else emptyList()
        return (listOfNotNull(fix?.let { it to true }) + comp.map { it to false }).take(3)
    }

    fun save() = lexes.forEach { (id, l) ->
        runCatching {
            if (l.user.isEmpty()) { store(id).delete(); pairStore(id).delete() }
            else { Vault.write(store(id), l.dumpUser()); Vault.write(pairStore(id), l.dumpPairs()) }
        }
    }

    // ---- views ----

    fun rows() = Langs.get(lang).rows ?: LAYOUTS[prefs.layout] ?: LAYOUTS.getValue("qwerty")

    fun applyTheme() {
        val base = THEMES[prefs.theme] ?: when (prefs.theme) { "oled" -> OLED; else -> if (prefs.dark()) DARK else LIGHT }
        val a = Prefs.ACCENTS[prefs.accent] ?: Prefs.ACCENTS.getValue("blue")
        // Gradient themes bring their own accent; the others use the one picked in the app.
        c = if (base.grad != null) base else base.copy(accent = if (base === LIGHT) a.second else a.first)
        if (::root.isInitialized) {
            if (c.grad != null) root.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, c.grad) else root.setBackgroundColor(c.bg)
        }
        render()
    }

    fun render() {
        if (!::keys.isInitialized) return
        keys.removeAllViews()
        layoutHand()
        if (emoji) { renderEmoji(); drawStrip(); return }
        if (qrCode != null) { renderQr(); drawStrip(); return }
        if (calcOpen) { renderCalc(); drawStrip(); return }
        if (swOpen) { renderStopwatch(); drawStrip(); return }
        if (reading != null) { renderReader(); drawStrip(); return }
        if (notesOpen) { renderNotes(); drawStrip(); return }
        if (choices != null) { renderChoices(); drawStrip(); return }
        if (picked != null) { renderPicker(); drawStrip(); return }
        if (tools) { renderTools(); drawStrip(); return }
        if (pin != null && symbols) { renderPin(); drawStrip(); return }
        if (numPad && symbols) { renderPad(); drawStrip(); return }
        val kh = keyH
        if (prefs.numberRow && !symbols) keys.addView(row().apply {
            for (d in "1234567890") addView(key(d.toString(), h = kh * 4 / 5) { type(d.toString()) })
        })
        val split = prefs.splitKeys && resources.configuration.screenWidthDp >= 600  // landscape phones, tablets
        for ((i, line) in (if (symbols) (if (symPage == 1) SYMS2 else SYMS) else rows()).withIndex()) {
            val r = row()
            if (i == 1 && !symbols && line.length == 9) r.setPadding(dp(18), 0, dp(18), 0)
            if (indic && !symbols && i < 2) r.setPadding(0, 0, 0, 0)
            val gap = if (split && line.length > 6) (line.length + 1) / 2 else -1
            for ((j, ch) in line.withIndex()) {
                if (j == gap) r.addView(View(this), LinearLayout.LayoutParams(0, 1, 2f))  // a gap between the thumbs' halves
                val s = ch.toString()
                r.addView(when (s) {
                    "⇧" -> key(if (capsLock) "⇪" else if (shift) "⬆" else "⇧", 1.5f, special = true,
                        desc = if (capsLock) "Caps lock on" else "Shift") { shiftTap() }.apply { tag = SHIFT }
                    "⌫" -> key("⌫", 1.5f, special = true, desc = "Delete", repeat = true) {}
                    "⇄" -> key(if (symPage == 0) "=\\<" else "?123", 1.5f, special = true,
                        desc = if (symPage == 0) "More symbols" else "Numbers and symbols") { symPage = 1 - symPage; render() }
                    else -> key(if ((shift || capsLock) && !symbols) shifted(s) else s, h = kh,
                        longPress = ALTS[ch]?.let { { longPress(it) } }) { type(s) }
                        .apply { if (!symbols && ch.wordChar() && ch != '\'') tag = s }
                })
            }
            keys.addView(r)
        }
        keys.addView(bottomRow(kh))
        drawStrip()
    }

    /** One-handed mode: keys squeeze to one side, with a column to switch sides or go back to full width. */
    fun layoutHand() {
        while (hand.childCount > 1) hand.removeViewAt(if (hand.getChildAt(0) === keys) 1 else 0)
        val side = prefs.oneHand
        if (side == "off") { keys.layoutParams = LinearLayout.LayoutParams(-1, -2); return }
        keys.layoutParams = LinearLayout.LayoutParams(0, -2, 0.84f)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            addView(sideButton(if (side == "left") "⇥" else "⇤", "Move keyboard to the other side") {
                prefs.oneHand = if (side == "left") "right" else "left"; render()
            })
            addView(sideButton("⤢", "Full width") { prefs.oneHand = "off"; render() })
        }
        if (side == "left") hand.addView(col, LinearLayout.LayoutParams(0, -1, 0.16f))
        else hand.addView(col, 0, LinearLayout.LayoutParams(0, -1, 0.16f))
    }

    fun sideButton(t: String, desc: String, on: () -> Unit) = TextView(this).apply {
        text = t; textSize = 22f; setTextColor(c.dim); gravity = Gravity.CENTER; contentDescription = desc
        background = pill(c.bg)
        layoutParams = LinearLayout.LayoutParams(-1, dp(64))
        setOnClickListener { tick(it); on() }
    }

    /** Editing toolbar: clipboard actions, cursor keys (that select while Select is on), undo and redo. */
    /** Asks for a passphrase in the strip. Keys type into the keyboard only; ⏎ or OK hands it to [then]. */
    fun askFor(prompt: String, hidden: Boolean = true, then: (String) -> Unit) {
        word.clear(); tools = false; emoji = false; symbols = false; shift = false; capsLock = false; pasteAsk = null
        notesOpen = false; reading = null; choices = null; picked = null; qrCode = null; calcOpen = false; swOpen = false
        ask = Ask(prompt, hidden, then)
        render()
    }

    fun say(msg: String) { flash = msg; drawStrip() }

    /** All of the field's text, or null if the app doesn't share it. */
    fun fieldText() = currentInputConnection?.getExtractedText(ExtractedTextRequest(), 0)

    /** The passphrase you and your partner share, if you set one in the app. Encrypted with the Keystore. */
    fun ourKey(): String? = runCatching { Vault.read(java.io.File(noBackupFilesDir, Love.KEY_FILE)) }.getOrNull()?.takeIf { it.isNotEmpty() }

    fun seal(ourKey: String? = null) {
        val sel = currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
        val msg = sel.ifEmpty { fieldText()?.text?.toString().orEmpty() }
        if (msg.isBlank()) return say("Type a message first, then tap Seal.")
        if (Seal.find(msg) != null) return say("That's already sealed.")
        if (ourKey != null) return sealWith(msg, sel, ourKey, 0L)
        askFor("Passphrase to seal with, then ⏎") { pw ->
            if (pw.isEmpty()) return@askFor say("Not sealed: the passphrase was empty.")
            askFor("Expires after 1h, 1d, 7d… (⏎ for never)", hidden = false) { e ->
                val secs = Regex("""(\d+)\s*([hdw])""").find(e.lowercase())?.let { m ->
                    m.groupValues[1].toLong() * when (m.groupValues[2]) { "h" -> 3600L; "d" -> 86_400L; else -> 604_800L }
                } ?: 0L
                sealWith(msg, sel, pw, if (secs > 0) System.currentTimeMillis() / 1000 + secs else 0L)
            }
        }
    }

    fun sealWith(msg: String, sel: String, pw: String, expires: Long) {
        jobs++; say("Sealing…")
        Thread {
            val box = Seal.seal(msg, pw, expires)
            h.post {
                jobs--
                val ic = currentInputConnection ?: return@post
                if (sel.isEmpty()) ic.setSelection(0, fieldText()?.text?.length ?: msg.length)
                ic.commitText(box, 1)
                prefs.count("sealed")
                say(when {
                    pw == ourKey() -> "Sealed with our key"
                    expires > 0 -> "Sealed until ${whenText(expires)}. Share the passphrase some other way."
                    else -> "Sealed. Share the passphrase some other way."
                })
            }
        }.start()
    }

    fun whenText(epoch: Long): String = java.text.SimpleDateFormat("EEE d MMM, HH:mm", java.util.Locale.getDefault())
        .format(java.util.Date(epoch * 1000))

    /** Opens a sealed message or hidden ink from the selection or the clipboard, inside the keyboard. */
    fun openSealed() {
        val sel = currentInputConnection?.getSelectedText(0)?.toString()
        val copied = runCatching { clip.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull()
        val src = listOfNotNull(sel, copied)
        val ink = src.firstNotNullOfOrNull(Ink::find)
        val box = ink?.let(Seal::find) ?: if (ink == null) src.firstNotNullOfOrNull(Seal::find) else null
        if (box == null) {
            if (ink != null) { flash = null; reading = "Hidden ink:\n\n$ink"; render(); return }
            return say("Copy a sealed message (🔒ghost:…) or text with hidden ink first.")
        }
        val exp = Seal.expiry(box)
        if (exp > 0 && System.currentTimeMillis() / 1000 >= exp) return say("This message expired ${whenText(exp)}. Ghostboard won't open it.")
        fun open(pw: String, fail: () -> Unit) {
            jobs++; say("Opening…")
            Thread {
                val text = Seal.open(box, pw)
                h.post {
                    jobs--
                    if (text == null) fail()
                    else {
                        flash = null
                        reading = (if (ink != null) "Hidden ink:\n\n" else "") + text + (if (exp > 0) "\n\n(Expires ${whenText(exp)}.)" else "")
                        render()
                    }
                }
            }.start()
        }
        val ask = { askFor("Passphrase to open, then ⏎") { pw -> open(pw) { say("Wrong passphrase, or the message was changed.") } } }
        // Sealed with our key? Opens without asking; anything else asks as before.
        ourKey()?.let { k -> open(k, ask) } ?: ask()
    }

    /** Our code: your message in letters only someone with our key can read. Shown as a choice, like AI answers. */
    fun codeWrite() {
        val k = ourKey() ?: return say("Set our key in Ghostboard's settings first.")
        val text = target() ?: return
        choices = listOf(Code.encode(text, k)); flash = "In our code. Tap it to use it."; tools = false; render()
    }

    fun codeRead() {
        val k = ourKey() ?: return say("Set our key in Ghostboard's settings first.")
        val src = currentInputConnection?.getSelectedText(0)?.toString()?.takeIf { it.isNotBlank() }
            ?: runCatching { clip.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull()
        if (src.isNullOrBlank()) return say("Copy a coded message first, then tap Decode.")
        flash = null; reading = "In plain words:\n\n" + Code.decode(src, k); render()
    }

    /** Hides a secret, optionally sealed, inside the message as invisible characters. */
    fun hideInk() {
        val sel = currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
        val cover = sel.ifEmpty { fieldText()?.text?.toString().orEmpty() }
        if (cover.isBlank()) return say("Type an ordinary message first; the secret hides inside it.")
        if (Ink.find(cover) != null) return say("That message already carries hidden ink.")
        askFor("Secret to hide, then ⏎", hidden = false) { secret ->
            if (secret.isBlank()) return@askFor say("Nothing hidden: the secret was empty.")
            askFor("Passphrase to lock it (⏎ for none)") { pw ->
                jobs++; say("Hiding…")
                Thread {
                    val payload = if (pw.isEmpty()) secret else Seal.seal(secret, pw)
                    h.post {
                        jobs--
                        val ic = currentInputConnection ?: return@post
                        if (sel.isEmpty()) ic.setSelection(0, fieldText()?.text?.length ?: cover.length)
                        ic.commitText(Ink.hide(cover, payload), 1)
                        say(if (pw.isEmpty()) "Hidden. Anyone with Ghostboard can read it: add a passphrase for real secrecy."
                            else "Hidden and locked. Share the passphrase some other way.")
                    }
                }.start()
            }
        }
    }

    /** An opened message stays in the keyboard: the app you're in never gets it. */
    /** Results of a utility, in place of the keys; tap one to insert it (or replace the text it worked on). */
    fun utilChoices(vararg list: String) { choices = list.toList(); flash = "Tap one to use it."; tools = false; render() }







    // ---- on-device AI: nothing leaves the phone ----

    @Volatile var aiNote: String? = null  // shown above the AI's answers, e.g. the tone verdict

    fun runAi(busy: String, asked: String? = null, show: (List<String>) -> Unit = { choices = it }, work: () -> List<String>?) {
        if (!Llm.installed(this)) return say("Load an AI model in Ghostboard's settings first.")
        aiNote = null
        lastAsk = asked
        aiRunning = true
        stripActs = listOf("Stop" to { Llm.stop() })  // keeps what's written so far
        say(busy)
        // Live preview: the answer shows in the strip as it's written.
        h.postDelayed(object : Runnable {
            override fun run() {
                if (!aiRunning) return
                Llm.partial().takeIf { it.isNotEmpty() }?.let { flash = it.replace('\n', ' '); drawStrip() }
                h.postDelayed(this, 150)
            }
        }, 300)
        Thread {
            val out = runCatching(work).getOrNull()
            h.post {
                aiRunning = false; stripActs = null
                if (!out.isNullOrEmpty()) prefs.count("ai")
                val note = aiNote
                when {
                    out == null && note != null -> { choiceRange = null; say(note) }
                    out.isNullOrEmpty() -> { choiceRange = null; say("The AI couldn't answer. Try shorter text.") }
                    else -> { flash = note; tools = false; show(out); render() }
                }
            }
        }.start()
    }

    /** The selection, or the whole message, and the range an answer replaces. Null (after saying why) if none. */
    fun target(max: Int = 1500): String? {
        if (sensitive) { say("The AI doesn't read password or number fields."); return null }
        val et = fieldText()
        val sel = currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
        val text = sel.ifEmpty { et?.text?.toString().orEmpty() }
        if (text.isBlank()) { say("Type or select some text first."); return null }
        if (text.length > max) { say("That's too long for the on-device AI. Select a part of it."); return null }
        choiceRange = if (sel.isNotEmpty() && et != null) (et.startOffset + minOf(et.selectionStart, et.selectionEnd)).let { it until it + sel.length }
            else if (et != null) 0 until text.length else null
        return text
    }

    /**
     * Free mode: you tell the AI what to do. With text selected (or in the field) it works on that; with an empty
     * field the instruction is the request ("a birthday wish for my sister") and the answer goes in at the cursor.
     */
    fun askAi(preset: String? = null) {
        if (sensitive) return say("The AI doesn't read password or number fields.")
        val et = fieldText()
        val sel = currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
        val text = sel.ifEmpty { et?.text?.toString().orEmpty() }
        if (text.length > 1500) return say("That's too long for the on-device AI. Select a part of it.")
        val range = when {
            et == null -> null
            sel.isNotEmpty() -> (et.startOffset + minOf(et.selectionStart, et.selectionEnd)).let { it until it + sel.length }
            text.isNotBlank() -> 0 until text.length
            else -> (et.startOffset + et.selectionEnd).let { it until it }
        }
        val prompt = if (text.isBlank()) "What should the AI write? ⏎" else if (sel.isEmpty()) "What should the AI do to your message? ⏎"
            else "What should the AI do to the selection? ⏎"
        fun go(instruction: String) {
            if (instruction.isBlank()) return say("Nothing asked.")
            choiceRange = range
            val (task, req) = Prompt.free(instruction, text.isNotBlank())
            runAi("Thinking…", asked = instruction) {
                Llm.chat(this, task, req ?: text, maxTokens = 300, raw = req != null, grammar = if (req == null) Prompt.lineFor(text) else "")?.let(::listOf)
            }
        }
        if (preset != null) go(preset) else askFor(prompt, hidden = false) { go(it) }
    }

    /** Fix as you type: after a sentence ends, the AI's corrected version waits in the strip. Off by default. */
    fun offerFix() {
        if (fixBusy || aiRunning || !prefs.fixAsType || sensitive || !auto || !Llm.installed(this)) return
        h.postDelayed({
            // After ghost mode's delay, so the sentence is in the app.
            val s = Prompt.lastSentence(currentInputConnection?.getTextBeforeCursor(600, 0)?.toString() ?: return@postDelayed)
            if (s.split(' ').size < 3 || fixBusy || aiRunning) return@postDelayed
            fixBusy = true; drawStrip()
            Thread {
                val f = runCatching { Llm.chat(this, Prompt.REWRITE.values.first(), s, maxTokens = 120, grammar = Prompt.LINE) }.getOrNull()
                h.post { fixBusy = false; if (!f.isNullOrBlank() && f.trim() != s) fixOffer = s to f.trim(); drawStrip() }
            }.start()
        }, 400)
    }

    fun applyFix() {
        val (orig, fixed) = fixOffer ?: return
        fixOffer = null
        flushNow()
        val et = fieldText()
        val i = et?.text?.toString()?.lastIndexOf(orig) ?: -1
        val ic = currentInputConnection
        if (et == null || ic == null || i < 0) return say("That sentence changed, so the fix was skipped.")
        val start = et.startOffset + i
        val cur = et.startOffset + et.selectionEnd
        ic.beginBatchEdit()
        ic.setSelection(start, start + orig.length)
        ic.commitText(fixed, 1)
        if (cur >= start + orig.length) (cur + fixed.length - orig.length).let { ic.setSelection(it, it) }
        ic.endBatchEdit()
        drawStrip()
    }

    /** Continue writing: one or two more sentences at the cursor, shown as a choice first. */
    fun continueWriting() {
        if (sensitive) return say("The AI doesn't read password or number fields.")
        val text = currentInputConnection?.getTextBeforeCursor(1500, 0)?.toString().orEmpty()
        if (text.isBlank()) return say("Start writing first; the AI carries on from the cursor.")
        val et = fieldText()
        choiceRange = et?.let { (it.startOffset + it.selectionEnd).let { c -> c until c } }
        val gap = if (text.last().isWhitespace()) "" else " "
        runAi("Writing…") { Llm.chat(this, Prompt.CONTINUE + myStyle(), text, maxTokens = 90, grammar = Prompt.LINE)?.let { listOf(gap + it) } }
    }

    /** 📄 TL;DR of what you copied, shown in the keyboard only. */
    /** Keeps your message and adds a warm line saying you miss them. */
    fun missYou() {
        val text = target() ?: return
        runAi("Writing…") {
            Llm.chat(this, Prompt.MISS_YOU, text, maxTokens = 40, grammar = Prompt.LINE)?.let { listOf(text.trimEnd() + " " + it) }
        }
    }

    /** A bullet list from a message, or sentences from a list. */
    fun bullets() {
        val text = target() ?: return
        val list = Prompt.isList(text)
        runAi("Writing…") {
            Llm.chat(this, if (list) Prompt.UNLIST else Prompt.BULLETS, text, maxTokens = 200,
                grammar = if (list) Prompt.LINE else Prompt.BULLET_LINES)?.let(::listOf)
        }
    }

    /** Lists each mistake with a short reason, in the keyboard, instead of silently rewriting. */
    fun proofread() {
        val text = target() ?: return
        choiceRange = null
        runAi("Checking…", show = { reading = "Proofread\n\n" + it[0] }) {
            Llm.chat(this, Prompt.PROOFREAD, text, maxTokens = 220, grammar = Prompt.PROOF_LINES)?.let { listOf(Prompt.proofread(it)) }
        }
    }

    fun summarize() = readCopied("TL;DR", Prompt.SUMMARY)
    /** Answers a question from the best-matching parts of your files and notes, and says which they were. */
    fun askFiles() {
        if (sensitive) return say("The AI doesn't read password or number fields.")
        if (Docs.load(this).isEmpty() && Notes.load(this).isEmpty()) return say("Add files or notes in Ghostboard's settings first.")
        askFor("Ask about your files ⏎", hidden = false) { q ->
            if (q.isBlank()) return@askFor say("Nothing asked.")
            runAi("Searching…", show = { reading = "Answer\n\n" + it[0] }) {
                val hits = Docs.search(q, Docs.pieces(this))
                if (hits.isEmpty()) { aiNote = "Nothing in your files matches that."; return@runAi null }
                val from = hits.map { it.source }.distinct().joinToString(", ")
                val excerpts = hits.joinToString("\n\n") { "[${it.source}] ${it.text}" }.take(2000)
                Llm.chat(this, Prompt.FILES, "Excerpts:\n$excerpts\n\nQuestion: $q", maxTokens = 200, raw = true)
                    ?.let { listOf("$it\n\nFrom: $from") }
            }
        }
    }

    /** The AI picks tools (up to three, one at a time), sees what each returns, then answers. Every step is listed. */
    fun agent() {
        if (sensitive) return say("The AI doesn't read password or number fields.")
        askFor("Ask anything ⏎", hidden = false) { q ->
            if (q.isBlank()) return@askFor say("Nothing asked.")
            runAi("Thinking…", show = { reading = "Answer\n\n" + it[0] }) {
                val steps = ArrayList<String>()
                for (round in 1..3) {
                    val context = "Question: $q" + if (steps.isEmpty()) "" else "\nSo far:\n" + steps.joinToString("\n")
                    val call = Llm.chat(this, Tools.PROMPT, context, maxTokens = 60, raw = true, grammar = Tools.GRAMMAR)?.let(Tools::parse)
                    if (call == null || call.tool == "answer") break
                    val out = Tools.run(call, { Docs.pieces(this) })
                    steps += "${call.tool}(${call.arg}): ${out ?: "no result"}"
                    if (out == null) break  // a tool that can't handle it: answer with what there is
                }
                val used = steps.joinToString("\n") { "• $it" }
                val ctx = "Question: $q" + if (steps.isEmpty()) "" else "\nTool results:\n" + steps.joinToString("\n")
                Llm.chat(this, Tools.ANSWER, ctx.take(2400), maxTokens = 200, raw = true)
                    ?.let { listOf(if (steps.isEmpty()) it else "$it\n\nSteps:\n$used") }
            }
        }
    }

    fun explain() = readCopied("What it means", Prompt.EXPLAIN)

    /** How the message you're writing may sound to the person who reads it. */
    fun toneCheck() {
        val text = target() ?: return
        runAi("Reading…", show = { reading = "How it sounds\n\n" + it[0] }) {
            Llm.chat(this, Prompt.TONE, text, maxTokens = 80, grammar = Prompt.LINE)?.let(::listOf)
        }
    }

    /** Reads what you copied to the AI and shows its answer in the keyboard only. */
    fun readCopied(title: String, task: String) {
        val copied = clips.firstOrNull()?.text
            ?: runCatching { clip.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull()
        if (copied.isNullOrBlank()) return say("Copy a message first, then tap this again.")
        runAi("Reading…", show = { reading = "$title\n\n" + it[0] }) {
            Llm.chat(this, task, copied.take(4000), maxTokens = 160, grammar = Prompt.LINE)?.let(::listOf)
        }
    }

    fun redact() {
        val ic = currentInputConnection ?: return
        if (ic.getSelectedText(0).isNullOrEmpty()) ic.setSelection(0, fieldText()?.text?.length ?: return)
        restyle(Redact::apply)
        say("Redacted. Undo restores it.")
    }

    fun rewrite(system: String) {
        val text = target() ?: return
        runAi("Thinking…") { Llm.chat(this, system, text, maxTokens = (text.length / 2).coerceIn(64, 400), grammar = Prompt.lineFor(text))?.let(::listOf) }
    }

    /** 💬: with several copies in the history, tick the messages to answer first; with one, go straight on. */
    fun suggestReplies() {
        if (!Llm.installed(this)) return say("Load an AI model in Ghostboard's settings first.")
        if (clips.size > 1) { tools = false; picked = mutableSetOf(clips[0]); render(); return }
        val copied = clips.firstOrNull()?.text
            ?: runCatching { clip.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull()
        if (copied.isNullOrBlank()) return say("Copy the messages you want to reply to, then tap Replies.")
        draftReply(listOf(copied))
    }

    /** Your saved style, described for the prompt ("" when none is saved). */
    fun myStyle() = Style.describe(Style.load(this))

    /** Asks what you want to say (optional), then drafts. With nothing to say and one message: 3 quick replies. */
    fun draftReply(msgs: List<String>) = askFor("What do you want to say? (optional) ⏎", hidden = false) { notes ->
        choiceRange = null
        runAi("Thinking…") {
            if (notes.isBlank() && msgs.size == 1)
                Llm.chat(this, Prompt.REPLIES + myStyle(), msgs[0].take(1000), temp = 0.5f, grammar = Prompt.THREE_LINES)?.let(Prompt::replies)
            else {
                // One greedy draft: a sampled second one at 0.7 contradicted the notes in testing.
                Llm.chat(this, Prompt.thread(notes) + myStyle(), Prompt.messages(msgs), maxTokens = 120, grammar = Prompt.LINE)?.let(::listOf)
            }
        }
    }



    // ---- burn after paste ----

    fun burnCopy() {
        val sel = currentInputConnection?.getSelectedText(0)?.toString()
        if (sel.isNullOrEmpty()) return say("Select the text to copy first.")
        burnArmed = true; burnText = sel
        val id = ++burnId
        clip.setPrimaryClip(ClipData.newPlainText("", sel).apply {
            description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        })
        h.postDelayed({ if (id == burnId) burn("A minute passed. The clipboard is wiped.") }, 60_000)
        say("Copied. Paste it once with the keyboard's Paste; it's wiped after that, or in a minute.")
    }

    fun burn(msg: String) {
        if (!burnArmed) return
        burnArmed = false
        clearing = clip.hasPrimaryClip()
        if (clearing) clip.clearPrimaryClip()
        say(msg)
    }

    val passWords by lazy {
        assets.open("words_en.txt").bufferedReader().lineSequence().take(8000)
            .map { it.substringBefore(' ').substringBefore('\t') }
            .filter { it.length in 4..7 && it.all { c -> c in 'a'..'z' } }.distinct().toList()
    }

    fun insertPassphrase() {
        val w = passWords
        currentInputConnection?.commitText(Seal.passphrase(w), 1)
        say("Inserted a 5-word passphrase (about ${(5 * Math.log(w.size.toDouble()) / Math.log(2.0)).toInt()} bits). No copy kept.")
    }

    fun insertPassword() {
        // Straight to the app: never in the word buffer, the lexicon, history or the clipboard.
        currentInputConnection?.commitText(Seal.password(), 1)
        say("Inserted a 20-character password. Ghostboard kept no copy.")
    }

    /** Replaces the selection with [f] of it and keeps it selected, so the button can be tapped again. */
    fun restyle(f: (String) -> String) {
        val ic = currentInputConnection ?: return
        val sel = ic.getSelectedText(0)?.toString()
        if (sel.isNullOrEmpty()) return say("Select some text first.")
        val et = fieldText()
        val next = f(sel)
        ic.commitText(next, 1)
        if (et != null) {
            val start = et.startOffset + minOf(et.selectionStart, et.selectionEnd)
            ic.setSelection(start, start + next.length)
        }
    }

    /** Shows what's on the clipboard, with secrets masked, before pasting it. */
    fun previewPaste() {
        val t = runCatching { clip.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull()
        if (t.isNullOrEmpty()) return say("The clipboard is empty.")
        pasteAsk = if (Seal.find(t) != null) t.take(2000) else Guard.mask(t.take(2000))  // sealed text is safe to show
        drawStrip()
    }




    /** Shift changes only relabel keys: rebuilding them would drop a tap already landing on the old views. */
    fun relabel() {
        if (!::keys.isInitialized || emoji || tools) return
        val up = shift || capsLock
        for (r in 0 until keys.childCount) {
            val row = keys.getChildAt(r) as? ViewGroup ?: continue
            for (k in 0 until row.childCount) {
                val v = row.getChildAt(k) as? TextView ?: continue
                when (val t = v.tag) {
                    SHIFT -> { Icons.show(v, if (capsLock) "⇪" else if (shift) "⬆" else "⇧"); v.contentDescription = if (capsLock) "Caps lock on" else "Shift" }
                    is String -> v.text = if (up) shifted(t) else t
                }
            }
        }
    }

    fun bottomRow(kh: Int) = row().apply {
        addView(key(if (symbols) "ABC" else "?123", 1.5f, special = true, h = kh) { symbols = !symbols; symPage = 0; render(); autoShift() })
        addView(key("☺", special = true, h = kh, desc = "Emoji") {
            emoji = true
            // Open on Recent once there is something in it (it sits after the search results, if any).
            emojiTab = if (prefs.recentEmoji.isNotEmpty()) (if (emojiQuery != null) 1 else 0) else emojiTab.coerceAtLeast(if (emojiQuery != null) 2 else 1)
            render()
        })
        if (prefs.langs.size > 1) addView(key(Langs.get(lang).key, special = true, h = kh,
            desc = "Language: ${Langs.get(lang).name}. Tap for the next one") { switchLang() })
        addView(key(",", h = kh) { type(",") })
        addView(spaceKey(kh))
        if (indic && !symbols) addView(key("।", h = kh, longPress = { longPress(".?!") }) { type("।") })
        else addView(key(".", h = kh) { type(".") })
        addView(key("⏎", 1.5f, fill = c.accent, h = kh, desc = "Enter") { enter() })
    }



    /** Swipe up on a letter: its long-press number or symbol (the hint drawn on the key). */
    fun swipeUp(ch: Char) { ALTS[ch]?.first()?.let { type(it.toString()) } }

    fun shiftTap() {
        when {
            capsLock -> { capsLock = false; shift = false }
            shift -> capsLock = true
            else -> shift = true
        }
        relabel()
    }

    /** One alternative types straight away; several show in the strip. */
    fun longPress(alts: String) {
        val list = splitChars(alts).map { if (shift || capsLock) shifted(it) else it }
        if (list.size == 1) type(list[0]) else { accents = list; drawStrip() }
    }

    /** Space: tap for space, double-tap for ". ", slide to move the cursor, long-press to wipe. */
    fun spaceKey(kh: Int) = key("space", 4f, h = kh, desc = "Space. Slide to move the cursor, long-press to wipe everything") {}.apply {
        var x0 = 0f; var moved = 0; var sliding = false; var longFired = false
        val lp = Runnable { longFired = true; confirmWipe() }
        setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    x0 = e.x; moved = 0; sliding = false; longFired = false
                    v.isPressed = true; tick(v); h.postDelayed(lp, 700)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!sliding && abs(e.x - x0) > dp(14)) {
                        sliding = true; h.removeCallbacks(lp); flushNow(); undo = null; endSwipe(); prev = null
                    }
                    if (sliding) {
                        val steps = ((e.x - x0) / dp(11)).toInt()
                        val d = steps - moved
                        repeat(abs(d)) { sendDownUpKeyEvents(if (d > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT) }
                        moved = steps
                    }
                }
                MotionEvent.ACTION_UP -> {
                    v.isPressed = false; h.removeCallbacks(lp)
                    if (!sliding && !longFired) space()
                    if (sliding) autoShift()
                }
                MotionEvent.ACTION_CANCEL -> { v.isPressed = false; h.removeCallbacks(lp) }
            }
            true
        }
    }


    val stickerCache = HashMap<String, android.graphics.Bitmap>()
    var stickersBusy = false




    val drawCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    /** Whether the phone's font can draw [e]. Newer emoji than the phone knows would show as empty boxes. */
    fun drawable(e: String) = drawCache.getOrPut(e) { glyphs.hasGlyph(e) }

    /** The emoji tabs with only what this phone can draw (symbols and kaomoji are plain text, so they all stay). */
    val drawableGroups by lazy {
        Emoji.GROUPS.map { (icon, list) -> icon to if (icon == Emoji.SYMBOLS || icon == Emoji.KAOMOJI) list else list.filter(::drawable) }
    }

    val toneCache = HashMap<String, Boolean>()
    val glyphs by lazy { Paint() }


    /** Pick a look for the card; the picture is made from the selection or the message, then inserted or copied. */
    fun cardStyles() {
        val text = target(600) ?: return
        stripActs = Cards.STYLES.map { st -> st.name to { stripActs = null; sendCard(text, st) } }
        drawStrip()
    }

    fun sendCard(text: String, st: Cards.Style) = shareImage { Cards.render(text, st) }

    /** Makes a picture off the main thread, then types it into the app if the app takes images, else copies it. */
    fun shareImage(make: () -> android.graphics.Bitmap) {
        say("Making the picture…")
        Thread {
            val uri = Cards.save(this, make())
            h.post {
                val ei = currentInputEditorInfo
                val types = ei?.contentMimeTypes?.toList()
                    ?: ei?.extras?.getStringArray("androidx.core.view.inputmethod.EditorInfoCompat.CONTENT_MIME_TYPES")?.toList().orEmpty()
                val takes = types.any { it == "image/png" || it == "image/*" }
                val info = android.view.inputmethod.InputContentInfo(uri, ClipDescription("Ghostboard card", arrayOf("image/png")))
                if (takes && currentInputConnection?.commitContent(info, android.view.inputmethod.InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null) == true)
                    say("Sent.")
                else {
                    clip.setPrimaryClip(ClipData.newUri(contentResolver, "Ghostboard card", uri))
                    say("This app won't take pictures from the keyboard, so it's copied. Paste it.")
                }
            }
        }.start()
    }


    /** Remembers an emoji for 🕘 Recent, except in incognito. */
    fun useEmoji(e: String) { if (!incognito) prefs.recentEmoji = listOf(e) + (prefs.recentEmoji - e) }


    fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; isBaselineAligned = false }

    val audio by lazy { getSystemService(AudioManager::class.java) }

    var lastTouchAt = 0L  // any key press, in every mode; stroke() skips incognito

    fun tick(v: View) {
        lastTouchAt = SystemClock.uptimeMillis()
        if (prefs.haptics) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (prefs.sounds) audio.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, -1f)  // the phone's own click
    }

    fun key(
        text: String, weight: Float = 1f, special: Boolean = false, fill: Int? = null, desc: String? = null,
        repeat: Boolean = false, h: Int = keyH, longPress: (() -> Unit)? = null, on: () -> Unit,
    ) = TextView(this).apply {
        this.text = text
        contentDescription = desc
        setTextColor(if (fill != null) c.onAccent else c.ink)
        textSize = if (text.length > 1 && text != "⌫") 15f else 22f
        gravity = Gravity.CENTER
        // The gap between keys is inside the key (an inset), not a margin: a tap in a gap still lands on a key
        // instead of nowhere, which is what dropped letters when typing fast.
        background = android.graphics.drawable.InsetDrawable(keyBg(fill ?: if (special) c.key2 else c.key, fill != null), dp(3), dp(4), dp(3), dp(4))
        layoutParams = LinearLayout.LayoutParams(0, dp(h) + dp(8), weight)
        if (Icons.has(text)) Icons.show(this, text)
        // Backspace: tap deletes a letter, hold repeats, slide left deletes whole words (one per ~40 dp; slide back to undo).
        if (repeat) setOnTouchListener(object : View.OnTouchListener {
            var x0 = 0f; var n = 0
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                val hh = this@GhostIme.h
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        x0 = e.rawX; n = 0; delSwiped = false; delRepeated = false
                        v.isPressed = true; tick(v); hh.postDelayed(repeatDel, 400)
                    }
                    MotionEvent.ACTION_MOVE -> if (!delRepeated) {
                        val k = ((x0 - e.rawX - dp(16)) / dp(40)).toInt().coerceAtLeast(0) + if (x0 - e.rawX > dp(16)) 1 else 0
                        if (k > 0) { delSwiped = true; hh.removeCallbacks(repeatDel) }
                        if (delSwiped && k != n) {
                            n = k; flash = if (n == 0) "Release to keep everything" else "Release to delete $n word${if (n > 1) "s" else ""}"
                            drawStrip()
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.isPressed = false; hh.removeCallbacks(repeatDel)
                        if (e.actionMasked == MotionEvent.ACTION_UP) {
                            if (delSwiped) { flash = null; if (n > 0) deleteWords(n) else drawStrip() }
                            else if (!delRepeated) del()
                        }
                    }
                }
                return true
            }
        }) else setOnClickListener { v -> tick(v); on() }
        // Letter and symbol keys: buzz on touch, type on lift even if the finger drifted off the key (a normal
        // click is lost then, which fast typing does often). CANCEL comes when a swipe takes over: nothing typed.
        if (!repeat && !special && fill == null && text.length == 1) {
            var longFired = false
            val lpRun = Runnable { longFired = true; keys.preview(null); longPress?.invoke() }
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        longFired = false; v.isPressed = true; tick(v)
                        if (prefs.lively) v.animate().scaleX(0.93f).scaleY(0.93f).setDuration(50).start()
                        if (prefs.keyPopup) keys.preview(v as TextView)
                        if (longPress != null) this@GhostIme.h.postDelayed(lpRun, android.view.ViewConfiguration.getLongPressTimeout().toLong())
                    }
                    MotionEvent.ACTION_UP -> {
                        v.isPressed = false; keys.preview(null); this@GhostIme.h.removeCallbacks(lpRun)
                        v.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
                        if (!longFired) on()
                    }
                    MotionEvent.ACTION_CANCEL -> { v.isPressed = false; keys.preview(null); this@GhostIme.h.removeCallbacks(lpRun); v.animate().scaleX(1f).scaleY(1f).setDuration(90).start() }
                }
                true
            }
        } else longPress?.let { lp -> setOnLongClickListener { lp(); true } }
    }

    fun label(t: String, color: Int, weight: Float) = TextView(this).apply {
        text = t; setTextColor(color); textSize = 15f
        isSingleLine = true; ellipsize = TextUtils.TruncateAt.START
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), 0, dp(8), 0)
        if (Icons.has(t)) Icons.show(this, t)
        layoutParams = LinearLayout.LayoutParams(if (weight > 0) 0 else -2, -1, weight)
    }

    /** [strong]: this chip is what space will insert (the autocorrection). */
    fun chip(t: String, strong: Boolean = false, on: () -> Unit) = TextView(this).apply {
        text = t; setTextColor(if (strong) c.onAccent else c.ink); textSize = 15f; gravity = Gravity.CENTER
        if (strong) typeface = Typeface.DEFAULT_BOLD
        isSingleLine = true
        setPadding(dp(14), 0, dp(14), 0)
        background = pill(if (strong) c.accent else c.key2)
        layoutParams = LinearLayout.LayoutParams(-2, dp(36)).apply { marginStart = dp(6); gravity = Gravity.CENTER_VERTICAL }
        setOnClickListener { on() }
    }

    /** A key's background in the chosen key style. [strong] keys (Enter) keep their fill in every style. */
    fun keyBg(color: Int, strong: Boolean): Drawable {
        val st = prefs.keyStyle
        val g = GradientDrawable().apply {
            cornerRadius = dp(when (st) { "square" -> 2; "bubble" -> 22; else -> 9 }).toFloat()
            when {
                st == "glass" && !strong -> {
                    // See-through, with a thin light edge. Already see-through colours (gradient themes) stay as they are.
                    setColor(if (color ushr 24 == 0xFF) (color and 0xFFFFFF) or 0x66000000 else color)
                    setStroke(dp(1), (c.ink and 0xFFFFFF) or 0x33000000)
                }
                strong || st == "rounded" || st == "square" || st == "bubble" -> setColor(color)
                st == "outline" -> { setColor(c.bg); setStroke(dp(1), c.dim) }
                else -> setColor(c.bg)  // flat
            }
        }
        return RippleDrawable(ColorStateList.valueOf(if (prefs.lively) (c.accent and 0xFFFFFF) or 0x66000000 else c.press), g, null)
    }

    fun pill(color: Int) = RippleDrawable(
        ColorStateList.valueOf(c.press),
        GradientDrawable().apply { setColor(color); cornerRadius = dp(9).toFloat() },
        null,
    )

    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    /** Key rows that also read swipes: a drag that starts on a letter becomes a gesture, with a trail. */
    inner class SwipeLayer : LinearLayout(this@GhostIme) {
        private val pts = ArrayList<Swipe.P>()
        private val trail = Path()
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(5).toFloat(); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        private var onLetter = false
        private var downCh: Char? = null   // the letter a drag started on, for swipe-up
        private val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT; textSize = dp(11).toFloat() }
        private var swiping = false
        private var shown: TextView? = null
        private val bubble = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = dp(30).toFloat() }

        /** Show (or, with null, hide) the bubble over a pressed key. Drawn here so it can rise over the row above. */
        fun preview(k: TextView?) { shown = k; invalidate() }

        init { orientation = VERTICAL; setWillNotDraw(false) }

        override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    pts.clear(); pts += Swipe.P(e.x, e.y); swiping = false
                    downCh = keyAt(e.x, e.y)?.first
                    onLetter = hold == null && ask == null && !indic && !emoji && !tools && downCh != null
                }
                // A second finger down means fast typing, not a swipe. Without this, when the first finger lifted,
                // the second one's moves looked like a long drag from the first key, and its letter was cancelled.
                MotionEvent.ACTION_POINTER_DOWN -> if (!swiping) onLetter = false
                MotionEvent.ACTION_MOVE -> if (onLetter) {
                    pts += Swipe.P(e.x, e.y)
                    if (hypot(e.x - pts[0].x, e.y - pts[0].y) > dp(26)) {
                        swiping = true; shown = null
                        trail.reset(); trail.moveTo(pts[0].x, pts[0].y)
                        for (p in pts.drop(1)) trail.lineTo(p.x, p.y)
                        invalidate()
                        return true  // the key under the finger gets CANCEL, so no tap or long-press fires
                    }
                }
            }
            return false
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (!swiping) return false
            when (e.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    for (i in 0 until e.historySize) add(e.getHistoricalX(i), e.getHistoricalY(i))
                    add(e.x, e.y)
                }
                MotionEvent.ACTION_UP -> {
                    add(e.x, e.y); swiping = false; invalidate()
                    // A short, straight drag up from a letter is swipe-up, not swipe typing.
                    // ponytail: a swiped word whose path is one straight line up (rare) types the symbol instead.
                    val f = pts.first(); val l = pts.last(); val up = f.y - l.y
                    val ch = downCh
                    if (ch != null && prefs.swipeUp && up > dp(30) && pts.all { abs(it.x - f.x) < dp(30) }) swipeUp(ch)
                    else onSwipe(pts.toList(), centers())
                }
                MotionEvent.ACTION_CANCEL -> { swiping = false; invalidate() }
            }
            return true
        }

        private fun add(x: Float, y: Float) { pts += Swipe.P(x, y); trail.lineTo(x, y); invalidate() }

        override fun dispatchDraw(cv: Canvas) {
            super.dispatchDraw(cv)
            if (swiping) cv.drawPath(trail, ink.apply { color = c.accent; alpha = 190 })
            if (prefs.swipeUp && !indic) {
                hint.color = c.dim
                for ((ch, row, v) in letterKeys()) ALTS[ch.lowercaseChar()]?.first()?.let {
                    cv.drawText(it.toString(), row.left + v.right - dp(5).toFloat(), row.top + v.top + dp(13).toFloat(), hint)
                }
            }
            val k = shown ?: return
            val row = k.parent as? View ?: return
            if (swiping || k.parent?.parent !== this) return
            val l = row.left + k.left.toFloat(); val t = row.top + k.top.toFloat()
            val r = RectF(l - dp(4), t - k.height - dp(10), l + k.width + dp(4), t - dp(4))
            bubble.color = c.key2; cv.drawRoundRect(r, dp(10).toFloat(), dp(10).toFloat(), bubble)
            glyph.color = c.ink
            cv.drawText(k.text.toString(), r.centerX(), r.centerY() - (glyph.descent() + glyph.ascent()) / 2, glyph)
        }

        private fun letterKeys() = sequence {
            for (r in 0 until childCount) {
                val row = getChildAt(r) as? ViewGroup ?: continue
                for (k in 0 until row.childCount) {
                    val v = row.getChildAt(k)
                    val ch = (v.tag as? String)?.singleOrNull() ?: continue
                    yield(Triple(ch, row, v))
                }
            }
        }

        private fun keyAt(x: Float, y: Float) = letterKeys().firstOrNull { (_, row, v) ->
            x >= row.left + v.left && x < row.left + v.right && y >= row.top + v.top && y < row.top + v.bottom
        }

        fun centers(): Map<Char, Swipe.P> = letterKeys().associate { (ch, row, v) ->
            ch to Swipe.P(row.left + v.left + v.width / 2f, row.top + v.top + v.height / 2f)
        }
    }

    data class Colors(
        val bg: Int, val key: Int, val key2: Int, val ink: Int, val dim: Int,
        val accent: Int, val onAccent: Int, val warn: Int, val press: Int,
        val grad: IntArray? = null,  // gradient themes paint this behind everything; their keys are see-through
    )

    companion object {
        const val SHIFT = "shift"
        const val CLIP_TTL = 5 * 60_000L

        val LAYOUTS = mapOf(
            "qwerty" to listOf("qwertyuiop", "asdfghjkl", "⇧zxcvbnm⌫"),
            "qwertz" to listOf("qwertzuiop", "asdfghjkl", "⇧yxcvbnm⌫"),
            "azerty" to listOf("azertyuiop", "qsdfghjklm", "⇧wxcvbn'⌫"),
        )
        // ⇄ is the key that switches between the two symbol pages.
        val SYMS = listOf("1234567890", "@#\$_&-+()/", "⇄*\"':;!?%⌫")
        val SYMS2 = listOf("~`|•√π÷×¶∆", "£€¥₹^°={}\\", "⇄©®™✓[]<>⌫")

        /** Long-press choices. The digits on the top row match Gboard's habit. */
        val ALTS: Map<Char, String> = mapOf(
            'q' to "1", 'w' to "2", 'e' to "3èéêëē", 'r' to "4", 't' to "5", 'y' to "6ýÿ", 'u' to "7ùúûü",
            'i' to "8ìíîï", 'o' to "9òóôöõø", 'p' to "0", 'a' to "@àáâäãåæ", 's' to "#ßśš", 'd' to "$", 'f' to "%",
            'g' to "&", 'h' to "-", 'j' to "+", 'k' to "(", 'l' to ")", 'z' to "*žź", 'x' to "\"", 'c' to "'çćč",
            'v' to ":", 'b' to ";", 'n' to "!ñń", 'm' to "?",
            // Symbols: long-press for their relatives.
            '$' to "₹€£¥¢", '-' to "–—_", '"' to "“”«»", '\'' to "‘’", '!' to "¡", '?' to "¿", '*' to "★†",
            '%' to "‰", '/' to "\\|", '(' to "[{<", ')' to "]}>", '+' to "±", '=' to "≠≈", '.' to "…",
        )

        fun splitChars(s: String) = s.map { it.toString() }

        fun sentenceStart(t: String): Boolean {
            val s = t.trimEnd()
            return s.isEmpty() || t.endsWith("\n") || (s.last() in ".!?" && t.length > s.length)
        }

        val DARK = Colors(0xFF0E0F12.toInt(), 0xFF24262C.toInt(), 0xFF33363E.toInt(), 0xFFEDEDF0.toInt(),
            0xFF8A8D96.toInt(), 0xFFA4BEFF.toInt(), 0xFF0E0F12.toInt(), 0xFFC9343A.toInt(), 0x40FFFFFF)
        val OLED = Colors(0xFF000000.toInt(), 0xFF151517.toInt(), 0xFF222226.toInt(), 0xFFEDEDF0.toInt(),
            0xFF7E818A.toInt(), 0xFFA4BEFF.toInt(), 0xFF000000.toInt(), 0xFFC9343A.toInt(), 0x40FFFFFF)
        private fun gradient(top: Int, mid: Int, bottom: Int, accent: Int) = Colors(0x00000000, 0x2EFFFFFF, 0x47FFFFFF, 0xFFF2F4FA.toInt(),
            0xFFB4BACB.toInt(), accent, 0xFF0B1220.toInt(), 0xFFC9343A.toInt(), 0x40FFFFFF, intArrayOf(top, mid, bottom))
        val THEMES = mapOf(
            "aurora" to gradient(0xFF0B1F3A.toInt(), 0xFF0F4C5C.toInt(), 0xFF2B1B5A.toInt(), 0xFF7CF5C8.toInt()),
            "sunset" to gradient(0xFF3A1230.toInt(), 0xFF8A2D4A.toInt(), 0xFFE0703A.toInt(), 0xFFFFD08A.toInt()),
            "ocean" to gradient(0xFF02131F.toInt(), 0xFF053B5C.toInt(), 0xFF0A6E8C.toInt(), 0xFF6FD3FF.toInt()),
            "neon" to gradient(0xFF0A0014.toInt(), 0xFF2A0A4A.toInt(), 0xFF004D5C.toInt(), 0xFFFF4FD8.toInt()),
        )
        val LIGHT = Colors(0xFFE9EBEF.toInt(), 0xFFFFFFFF.toInt(), 0xFFD3D7DF.toInt(), 0xFF15171C.toInt(),
            0xFF6B7080.toInt(), 0xFF3D63DD.toInt(), 0xFFFFFFFF.toInt(), 0xFFC9343A.toInt(), 0x22000000)
    }
}
