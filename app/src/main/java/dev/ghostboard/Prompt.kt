package dev.ghostboard

/** Prompts for the on-device model, and cleanup of what it says. Pure Kotlin so it can be unit-tested. */
object Prompt {
    // Tuned on Qwen3.5-0.8B: instructions go in the user turn, rules only (worked examples get copied verbatim).
    private const val KEEP = "Keep the same meaning and point of view, and the same language and alphabet " +
        "(Hinglish stays in English letters). Output only the rewritten message."

    /** Toolbar label to instruction. */
    val REWRITE = linkedMapOf(
        "Fix" to "Correct the grammar and spelling of this text. Keep its language. Output only the corrected text.",
        "Formal" to "Rewrite my message to sound polite and professional. $KEEP",
        "Friendly" to "Rewrite my message to sound warm and friendly. $KEEP",
        "Shorter" to "Rewrite my message to be much shorter, keeping what matters. $KEEP",
    )

    const val REPLIES = "Write 3 short replies I could send back to this message: one saying yes, one saying no, " +
        "and one asking a question. Use the message's language and alphabet. One reply per line, no labels or quotes."

    const val TO_ENGLISH = "Translate this text to English. Output only the translation."
    const val TO_HINDI = "Translate this text to Hindi, written in Devanagari script. Output only the translation."
    const val SUMMARY = "Summarize this text in 2 or 3 short sentences. Output only the summary."
    // Tuned on Qwen3.5-0.8B: it can't pick from five tone labels (calls demands "neutral"), but answers yes/no.
    const val TONE = "Could this message come across as rude, cold or pushy to the person who receives it? Answer only yes or no."
    const val SOFTEN = "Rewrite my message to sound kind and respectful, keeping what I am asking for. " +
        "Keep the same language and alphabet. Output only the rewritten message."

    /** True if the model's answer starts with yes, false for no, null if it said neither. */
    fun tone(answer: String) = answer.trim().lowercase().let {
        when { it.startsWith("yes") -> true; it.startsWith("no") -> false; else -> null }
    }

    /**
     * One reply to several messages, oldest first, optionally saying what [notes] says.
     * ponytail: English replies are good; Qwen3.5-0.8B can't compose Hinglish ones (it echoes the messages).
     */
    fun thread(msgs: List<String>, notes: String) = buildString {
        append("Messages I received, oldest first:\n")
        msgs.forEachIndexed { i, m -> append(i + 1).append(". ").append(m.replace('\n', ' ').take(400)).append('\n') }
        append("\nWrite one reply I could send that answers all of them.")
        if (notes.isNotBlank()) append(" What I want to say: ").append(notes.trim().trimEnd('.')).append('.')
        append(" Use their language. Output only the reply.")
    }

    /** Qwen-style ChatML, with thinking turned off (the empty think block is what Qwen3.5's own template emits). */
    fun chatml(instruction: String, text: String) =
        "<|im_start|>system\nYou are a careful writing assistant.<|im_end|>\n" +
            "<|im_start|>user\n$instruction${if (text.isEmpty()) "" else "\n\n$text"}<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n"

    /** Drops stray think tags, a leading "Here is…:" line and wrapping quotes. */
    fun clean(s: String): String {
        var t = s.replace(Regex("(?s)<think>.*?</think>"), "").replace("<|im_end|>", "").trim()
        val first = t.lineSequence().firstOrNull().orEmpty()
        if ('\n' in t && first.endsWith(":") && first.length < 60) t = t.substringAfter('\n').trim()
        if (t.length > 1 && t.first() in "\"“'" && t.last() in "\"”'") t = t.substring(1, t.length - 1).trim()
        return t
    }

    /** Splits a replies answer into at most 3 lines, without bullets or numbers. */
    fun replies(s: String) = s.lines()
        .map { it.trim().replace(Regex("^([-*•]|\\d+[.)])\\s*"), "").trim().removeSurrounding("\"") }
        .filter { it.isNotEmpty() && !it.endsWith(":") }
        .distinct()
        .take(3)
}
