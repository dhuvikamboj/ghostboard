package dev.ghostboard

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/** Setup, privacy report, settings and per-app modes, in one scrolling screen. */
class SetupActivity : Activity() {
    private val prefs by lazy { Prefs(this) }
    private lateinit var body: LinearLayout
    private val pad by lazy { (20 * resources.displayMetrics.density).toInt() }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad * 2, pad, pad * 2) }
        setContentView(ScrollView(this).apply {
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
        build()
    }

    private fun build() {
        body.removeAllViews()
        text("Ghostboard", 32f, bold = true)
        text("A keyboard that hides how you type, not just what.", 16f)
        body.addView(EditText(this).apply {
            hint = "Try it here"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        })

        // ---- setup ----
        val imm = getSystemService(InputMethodManager::class.java)
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith(packageName) == true
        if (!enabled || !current) {
            heading("Set up")
            button("1. Enable Ghostboard" + if (enabled) " ✓" else "") { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
            button("2. Switch to Ghostboard" + if (current) " ✓" else "") { imm.showInputMethodPicker() }
        }

        // ---- privacy report ----
        heading("Privacy report")
        val rows = listOf(
            "keys" to "keystrokes hidden from apps",
            "secrets" to "secrets stopped by the leak guard",
            "wipes" to "clipboard auto-wipes",
            "corrected" to "typos fixed, offline",
            "scrubbed" to "words scrubbed of style",
        )
        for ((k, label) in rows) {
            text("%,d  %s  ·  %,d all time".format(prefs.stat("week", k), label, prefs.stat("all", k)), 16f)
        }
        text("This week. Counted on this phone only.", 13f, dim = true)
        button("Reset report") { prefs.resetStats(); build() }

        // ---- settings ----
        heading("Privacy")
        switch("Ghost mode by default", "Words reach apps whole, with scrambled timing.", prefs.ghostDefault) { prefs.ghostDefault = it }
        switch("Screen-capture shield", "Screen recorders and screenshots see a black box instead of your keys.", prefs.shield) { prefs.shield = it }
        switch("Writing-style scrubber", "Evens out habits that identify you: contractions, British spellings, \"!!!\", \"sooo\", emoji skin tones.", prefs.scrub) { prefs.scrub = it }
        switch("Clipboard history", "Last 10 copies, in memory only, gone after 5 minutes. Off in incognito.", prefs.clipHistory) { prefs.clipHistory = it }
        text("Clear the clipboard after", 16f)
        radio(listOf("Never" to 0, "30 s" to 30, "1 min" to 60, "5 min" to 300), prefs.clipSeconds) { prefs.clipSeconds = it }

        heading("Look and feel")
        text("Theme", 16f)
        radio(listOf("System" to "system", "Light" to "light", "Dark" to "dark", "Black" to "oled"), prefs.theme) { prefs.theme = it }
        text("Layout", 16f)
        radio(listOf("QWERTY" to "qwerty", "QWERTZ" to "qwertz", "AZERTY" to "azerty"), prefs.layout) { prefs.layout = it }
        val hLabel = text("Key height: ${prefs.keyHeight} dp", 16f)
        body.addView(SeekBar(this).apply {
            max = 24; progress = prefs.keyHeight - 40
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, v: Int, user: Boolean) { prefs.keyHeight = v + 40; hLabel.text = "Key height: ${v + 40} dp" }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        })
        switch("Vibrate on key press", null, prefs.haptics) { prefs.haptics = it }

        // ---- per-app ----
        heading("Per-app modes")
        text("Long-press the ghost in the keyboard to set this app to Ghost, Live or Incognito. " +
            "Built in: browsers and social apps use Ghost, notes apps use Live, banking and payment apps use Incognito.", 15f, dim = true)
        val modes = prefs.appModes()
        if (modes.isEmpty()) text("No apps set yet.", 15f)
        for ((pkg, mode) in modes.toSortedMap()) {
            body.addView(LinearLayout(this).apply {
                addView(TextView(context).apply { text = "$pkg\n$mode"; textSize = 15f }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(Button(context).apply { text = "Remove"; setOnClickListener { prefs.setAppMode(pkg, null); build() } })
            })
        }

        // ---- help + test ----
        heading("Tricks")
        text("• Swipe across letters to type a word. Backspace deletes the whole swiped word.\n" +
            "• Backspace right after an autocorrect undoes it.\n" +
            "• Double-tap space for a period. Slide on space to move the cursor.\n" +
            "• Long-press a letter for its number, symbol or accents. Tap shift twice for caps lock.\n" +
            "• Long-press space to wipe everything learned (the encryption key is destroyed too).\n" +
            "• Tap the ghost to switch ghost and live for this field.", 15f)
    }

    private fun text(t: String, size: Float, bold: Boolean = false, dim: Boolean = false) = TextView(this).apply {
        text = t; textSize = size
        if (bold) typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (dim) 0xFF9A9DA6.toInt() else 0xFFEDEDF0.toInt())
        setPadding(0, pad / 4, 0, pad / 4)
        body.addView(this)
    }

    private fun heading(t: String) = text(t, 20f, bold = true).apply { setPadding(0, pad, 0, pad / 3) }

    private fun button(t: String, on: () -> Unit) = body.addView(Button(this).apply { text = t; setOnClickListener { on() } })

    @Suppress("UseSwitchCompatOrMaterialCode")
    private fun switch(t: String, sub: String?, on: Boolean, set: (Boolean) -> Unit) {
        body.addView(Switch(this).apply {
            text = t; textSize = 16f; isChecked = on
            setOnCheckedChangeListener { _: CompoundButton, v: Boolean -> set(v) }
        })
        if (sub != null) text(sub, 13f, dim = true)
    }

    private fun <T> radio(options: List<Pair<String, T>>, current: T, set: (T) -> Unit) {
        body.addView(RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            options.forEachIndexed { i, (label, value) ->
                addView(RadioButton(context).apply { id = View.generateViewId(); text = label; isChecked = value == current; tag = i })
            }
            setOnCheckedChangeListener { g, id -> set(options[g.findViewById<View>(id).tag as Int].second) }
        })
    }
}
