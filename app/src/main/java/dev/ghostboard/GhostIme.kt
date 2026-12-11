package dev.ghostboard

import android.content.ClipboardManager
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File
import kotlin.random.Random

/**
 * Ghost mode: the word you type lives only inside the keyboard. On space/enter it is committed
 * whole, after a random 40–220 ms delay, batched with any other finished words. The app never
 * sees per-key timing, so keystroke-dynamics fingerprinting has nothing to measure.
 */
class GhostIme : InputMethodService() {
    private val h = Handler(Looper.getMainLooper())
    private val word = StringBuilder()     // word being typed; never in the app until finished
    private val pending = StringBuilder()  // finished words waiting for their jittered commit
    private var ghost = true
    private var shift = false
    private var symbols = false
    private var sensitive = false          // password / number / incognito field: no learning, no guard
    private var hold: Guard.Hit? = null
    private var onRelease: () -> Unit = {}
    private var flash: String? = null

    // ponytail: plain-text word counts in app-private no-backup storage. Encrypt with Keystore if threat model needs it.
    private val words = HashMap<String, Int>()
    private val store by lazy { File(noBackupFilesDir, "words.txt") }

    private lateinit var strip: LinearLayout
    private lateinit var keys: LinearLayout

    private val clip by lazy { getSystemService(ClipboardManager::class.java) }
    private var clipSeq = 0
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        val s = ++clipSeq
        h.postDelayed({ if (s == clipSeq && clip.hasPrimaryClip()) clip.clearPrimaryClip() }, 60_000)
    }

    private val flush = Runnable {
        if (pending.isNotEmpty()) { currentInputConnection?.commitText(pending.toString(), 1); pending.clear() }
    }
    private val repeatDel = object : Runnable { override fun run() { del(); h.postDelayed(this, 50) } }

    override fun onCreate() {
        super.onCreate()
        runCatching {
            store.forEachLine { l -> l.split('\t').takeIf { it.size == 2 }?.let { words[it[0]] = it[1].toIntOrNull() ?: 0 } }
        }
        clip.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        clip.removePrimaryClipChangedListener(clipListener)
        save()
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onCreateInputView(): View {
        strip = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(6), 0, dp(6), 0) }
        keys = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
            setPadding(dp(3), dp(2), dp(3), dp(8))
            addView(strip, LinearLayout.LayoutParams(-1, dp(46)))
            addView(keys)
            // Android 15+ draws the IME under the nav bar; keep keys above it.
            setOnApplyWindowInsetsListener { v, ins ->
                val bottom = if (android.os.Build.VERSION.SDK_INT >= 30)
                    ins.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom
                else @Suppress("DEPRECATION") ins.systemWindowInsetBottom
                v.setPadding(dp(3), dp(2), dp(3), dp(8) + bottom)
                ins
            }
        }.also { render() }
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val v = info.inputType and InputType.TYPE_MASK_VARIATION
        sensitive = cls != InputType.TYPE_CLASS_TEXT ||
            v == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        symbols = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE
        word.clear(); pending.clear(); hold = null; flash = null; shift = false
        render()
    }

    override fun onFinishInputView(finishing: Boolean) {
        flushNow()
        save()
        super.onFinishInputView(finishing)
    }

    // ---- typing ----

    private fun type(c: String) {
        if (hold != null) return
        flash = null
        word.append(if (shift) c.uppercase() else c)
        if (shift) { shift = false; render() } else update()
    }

    private fun update() {
        if (!ghost) currentInputConnection?.setComposingText(word, 1)
        drawStrip()
    }

    private fun del() {
        when {
            hold != null -> return
            word.isNotEmpty() -> { word.setLength(word.length - 1); update() }
            pending.isNotEmpty() -> { pending.setLength(pending.length - 1); drawStrip() }
            else -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        }
    }

    /** Finish the current word with [sep]. The leak guard may hold it until the user decides. */
    private fun finish(sep: String, then: () -> Unit = {}) {
        if (hold != null) return
        val w = word.toString()
        if (!sensitive && w.isNotEmpty()) {
            val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
            val hit = Guard.scan(if (ghost) before + pending + w else before)
            if (hit != null) {
                hold = hit
                onRelease = { send(w + sep); then() }
                drawStrip()
                return
            }
            learn(w)
        }
        send(w + sep)
        then()
    }

    private fun send(t: String) {
        word.clear()
        if (!ghost) { currentInputConnection?.commitText(t, 1); drawStrip(); return }
        if (t.isNotEmpty()) {
            pending.append(t)
            if (pending.length == t.length) h.postDelayed(flush, Random.nextLong(40, 220))
        }
        drawStrip()
    }

    private fun flushNow() {
        h.removeCallbacks(flush)
        if (ghost) pending.append(word) else currentInputConnection?.finishComposingText()
        word.clear()
        flush.run()
    }

    private fun enter() = finish("") { flushNow(); if (!sendDefaultEditorAction(true)) sendKeyChar('\n') }

    private fun release(keep: Boolean) {
        val hit = hold ?: return
        hold = null
        if (keep) { onRelease(); return }
        // Erase the secret: the word in the keyboard, then unsent words, then what the app already has.
        var n = hit.len - word.length
        word.clear()
        if (!ghost) currentInputConnection?.setComposingText("", 1)
        val k = minOf(n, pending.length)
        pending.setLength(pending.length - k)
        n -= k
        if (n > 0) currentInputConnection?.deleteSurroundingText(n, 0)
        flash = "Erased the ${hit.kind}."
        drawStrip()
    }

    private fun pick(s: String) {
        val cap = word.firstOrNull()?.isUpperCase() == true
        word.setLength(0)
        word.append(if (cap) s.replaceFirstChar(Char::uppercase) else s)
        finish(" ")
    }

    private fun toggleGhost() {
        flushNow()
        ghost = !ghost
        flash = if (ghost) "Ghost on: words leave whole, timing scrambled." else "Live: letters appear as you type."
        drawStrip()
    }

    private fun panic() {
        words.clear(); store.delete()
        if (clip.hasPrimaryClip()) clip.clearPrimaryClip()
        h.removeCallbacks(flush)
        word.clear(); pending.clear(); hold = null
        if (!ghost) currentInputConnection?.setComposingText("", 1)
        flash = "Wiped. Learned words and clipboard are gone."
        keys.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        drawStrip()
    }

    // ---- learning ----

    private fun learn(w: String) {
        val k = w.trimEnd { !it.isLetter() }.lowercase()
        if (k.length >= 3 && k.all(Char::isLetter)) words[k] = (words[k] ?: 0) + 1
    }

    private fun suggestions(): List<String> {
        if (word.isEmpty() || sensitive) return emptyList()
        val p = word.toString().lowercase()
        return words.entries.asSequence().filter { it.key.startsWith(p) && it.key != p }
            .sortedByDescending { it.value }.take(3).map { it.key }.toList()
    }

    private fun save() = runCatching {
        if (words.isEmpty()) store.delete()
        else store.writeText(words.entries.joinToString("\n") { "${it.key}\t${it.value}" })
    }

    // ---- views ----

    private fun render() {
        if (!::keys.isInitialized) return
        keys.removeAllViews()
        for ((i, line) in (if (symbols) SYMS else LETTERS).withIndex()) {
            val r = row()
            if (i == 1 && !symbols) r.setPadding(dp(18), 0, dp(18), 0)
            for (ch in line) {
                val s = ch.toString()
                r.addView(when (s) {
                    "⇧" -> key(if (shift) "⬆" else "⇧", 1.5f, special = true, desc = "Shift") { shift = !shift; render() }
                    "⌫" -> key("⌫", 1.5f, special = true, desc = "Delete", repeat = true) {}
                    else -> key(if (shift) s.uppercase() else s) { type(s) }
                })
            }
            keys.addView(r)
        }
        keys.addView(row().apply {
            addView(key(if (symbols) "ABC" else "?123", 1.5f, special = true) { symbols = !symbols; render() })
            addView(key(",") { type(",") })
            addView(key("space", 5f, desc = "Space. Long-press to wipe", longPress = ::panic) { finish(" ") })
            addView(key(".") { type(".") })
            addView(key("⏎", 1.5f, fill = ACCENT, desc = "Enter") { enter() })
        })
        drawStrip()
    }

    private fun drawStrip() {
        if (!::strip.isInitialized) return
        strip.removeAllViews()
        val hit = hold
        strip.setBackgroundColor(if (hit != null) WARN else BG)
        if (hit != null) {
            strip.addView(label("Looks like a ${hit.kind}.", INK, 1f))
            strip.addView(chip("Erase") { release(false) })
            strip.addView(chip("Send") { release(true) })
            return
        }
        strip.addView(label(if (ghost) "👻" else "◯", ACCENT, 0f).apply {
            textSize = 20f
            contentDescription = if (ghost) "Ghost mode on. Tap to switch to live" else "Live mode. Tap for ghost mode"
            setOnClickListener { toggleGhost() }
        })
        val msg = flash
        val text = when {
            word.isNotEmpty() -> word.toString()
            msg != null -> msg
            else -> if (ghost) "ghost mode" else "live mode"
        }
        strip.addView(label(text, if (word.isEmpty()) DIM else INK, 1f).apply {
            if (word.isNotEmpty()) { typeface = Typeface.DEFAULT_BOLD; textSize = 18f }
        })
        suggestions().forEach { s -> strip.addView(chip(s) { pick(s) }) }
    }

    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

    private fun key(
        text: String, weight: Float = 1f, special: Boolean = false, fill: Int? = null, desc: String? = null,
        repeat: Boolean = false, longPress: (() -> Unit)? = null, on: () -> Unit,
    ) = TextView(this).apply {
        this.text = text
        contentDescription = desc
        setTextColor(if (fill != null) BG else INK)
        textSize = if (text.length > 1 && text != "⌫") 15f else 22f
        gravity = Gravity.CENTER
        background = pill(fill ?: if (special) KEY2 else KEY)
        layoutParams = LinearLayout.LayoutParams(0, dp(50), weight).apply { setMargins(dp(3), dp(4), dp(3), dp(4)) }
        if (repeat) setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true; v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    del(); h.postDelayed(repeatDel, 400)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { v.isPressed = false; h.removeCallbacks(repeatDel) }
            }
            true
        } else setOnClickListener { v -> v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); on() }
        longPress?.let { lp -> setOnLongClickListener { lp(); true } }
    }

    private fun label(t: String, color: Int, weight: Float) = TextView(this).apply {
        text = t; setTextColor(color); textSize = 15f
        isSingleLine = true; ellipsize = TextUtils.TruncateAt.START
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), 0, dp(8), 0)
        layoutParams = LinearLayout.LayoutParams(if (weight > 0) 0 else -2, -1, weight)
    }

    private fun chip(t: String, on: () -> Unit) = TextView(this).apply {
        text = t; setTextColor(INK); textSize = 15f; gravity = Gravity.CENTER
        setPadding(dp(14), 0, dp(14), 0)
        background = pill(KEY2)
        layoutParams = LinearLayout.LayoutParams(-2, dp(36)).apply { marginStart = dp(6) }
        setOnClickListener { on() }
    }

    private fun pill(color: Int) = RippleDrawable(
        ColorStateList.valueOf(PRESS),
        GradientDrawable().apply { setColor(color); cornerRadius = dp(9).toFloat() },
        null,
    )

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private companion object {
        val LETTERS = listOf("qwertyuiop", "asdfghjkl", "⇧zxcvbnm⌫")
        val SYMS = listOf("1234567890", "@#\$_&-+()/", "=*\"':;!?⌫")
        const val BG = 0xFF0E0F12.toInt()
        const val KEY = 0xFF24262C.toInt()
        const val KEY2 = 0xFF33363E.toInt()
        const val INK = 0xFFEDEDF0.toInt()
        const val DIM = 0xFF8A8D96.toInt()
        const val ACCENT = 0xFFA4BEFF.toInt()
        const val WARN = 0xFFC9343A.toInt()
        const val PRESS = 0x40FFFFFF
    }
}
