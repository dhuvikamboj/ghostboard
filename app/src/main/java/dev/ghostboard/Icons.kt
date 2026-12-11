package dev.ghostboard

import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.widget.TextView

/**
 * Material icons (Apache 2.0, Material Icons Round) for the symbols used as key and button labels.
 * Views keep their symbol as the label in code; [show] swaps it for the vector icon, tinted with the text colour.
 */
object Icons {
    private val MAP = mapOf(
        "⌫" to R.drawable.ic_backspace, "⏎" to R.drawable.ic_keyboard_return, "☺" to R.drawable.ic_emoji_emotions,
        "⇧" to R.drawable.ic_shift, "⬆" to R.drawable.ic_shift_on, "⇪" to R.drawable.ic_keyboard_capslock,
        "▲" to R.drawable.ic_keyboard_arrow_up, "▼" to R.drawable.ic_keyboard_arrow_down,
        "◀" to R.drawable.ic_keyboard_arrow_left, "▶" to R.drawable.ic_keyboard_arrow_right,
        "𝓕" to R.drawable.ic_text_format, "🎲" to R.drawable.ic_password, "📝" to R.drawable.ic_sticky_note_2,
        "🔑" to R.drawable.ic_key, "🔒" to R.drawable.ic_lock, "🔓" to R.drawable.ic_lock_open,
        "💬" to R.drawable.ic_quickreply, "█" to R.drawable.ic_hide_source, "🔥" to R.drawable.ic_local_fire_department,
        "📄" to R.drawable.ic_summarize, "◧" to R.drawable.ic_vertical_split, "▭" to R.drawable.ic_fullscreen,
        "✎" to R.drawable.ic_edit, "✕" to R.drawable.ic_close, "📋" to R.drawable.ic_content_paste,
        "🖋" to R.drawable.ic_history_edu, "✍" to R.drawable.ic_edit_note, "📌" to R.drawable.ic_push_pin,
        "👻" to R.drawable.ic_ghost, "◯" to R.drawable.ic_visibility, "🕶" to R.drawable.ic_visibility_off,
    )

    /** Icons for the settings screen's tips only ("=" is a real key elsewhere). */
    val TIPS = MAP + mapOf(
        "〰" to R.drawable.ic_gesture, "↩" to R.drawable.ic_undo, "␣" to R.drawable.ic_space_bar,
        "=" to R.drawable.ic_calculate, "📅" to R.drawable.ic_event,
    )

    /** Shows [symbol] on [v] as its icon ([sizeDp] square, centred), or as text if it has none. */
    fun show(v: TextView, symbol: String, sizeDp: Int = 24, map: Map<String, Int> = MAP) {
        val res = map[symbol] ?: run { v.text = symbol; v.foreground = null; return }
        val px = (sizeDp * v.resources.displayMetrics.density).toInt()
        val d = v.context.getDrawable(res)!!.mutate().apply { setTint(v.currentTextColor) }
        v.text = ""
        v.setHorizontallyScrolling(false)  // a centred single-line TextView scrolls sideways, carrying the icon off-view
        v.foreground = LayerDrawable(arrayOf(d)).apply { setLayerSize(0, px, px); setLayerGravity(0, Gravity.CENTER) }
        v.minWidth = px + v.paddingLeft + v.paddingRight
    }

    fun has(symbol: String) = symbol in MAP

    /** Puts [symbol]'s icon before [v]'s text. */
    fun lead(v: TextView, symbol: String, sizeDp: Int = 16) {
        val px = (sizeDp * v.resources.displayMetrics.density).toInt()
        val d = v.context.getDrawable(MAP.getValue(symbol))!!.mutate().apply { setTint(v.currentTextColor); setBounds(0, 0, px, px) }
        v.setCompoundDrawablesRelative(d, null, null, null)
        v.compoundDrawablePadding = px / 3
    }
}
