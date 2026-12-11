package dev.ghostboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class SetupActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val pad = (20 * resources.displayMetrics.density).toInt()
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 3, pad, pad)
            addView(TextView(context).apply { text = "Ghostboard"; textSize = 32f })
            addView(TextView(context).apply {
                text = "A keyboard that hides how you type, not just what.\n\n" +
                    "• Ghost mode: words leave the keyboard whole, with jittered timing, so there is no keystroke rhythm to fingerprint. Tap the ghost to toggle.\n" +
                    "• Leak guard: warns before a card number, one-time code or password lands in a normal text field.\n" +
                    "• Clipboard self-destructs after 60 seconds.\n" +
                    "• Long-press space: wipe everything it learned.\n" +
                    "• No internet permission. Not one byte leaves your phone."
                textSize = 16f
                setPadding(0, pad, 0, pad)
            })
            addView(Button(context).apply {
                text = "1. Enable Ghostboard"
                setOnClickListener { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
            })
            addView(Button(context).apply {
                text = "2. Switch to Ghostboard"
                setOnClickListener { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }
            })
            addView(EditText(context).apply { hint = "Try it here" })
        })
    }
}
