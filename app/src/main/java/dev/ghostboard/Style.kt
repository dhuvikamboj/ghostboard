package dev.ghostboard

import android.content.Context
import java.io.File

/**
 * Reply in my style: a few messages you saved, the way you write. The model gets a description of the style
 * (lowercase, short, emoji, words you repeat), not the messages: shown examples, both test models copied them word for word.
 */
object Style {
    private fun file(c: Context) = File(c.noBackupFilesDir, "style.txt")
    fun load(c: Context): List<String> = runCatching { Vault.read(file(c)).lines().filter { it.isNotBlank() } }.getOrDefault(emptyList())
    fun save(c: Context, l: List<String>) { if (l.isEmpty()) file(c).delete() else Vault.write(file(c), l.joinToString("\n")) }
    fun wipe(c: Context) { file(c).delete() }

    private val STOP = setOf("the", "a", "an", "to", "and", "is", "it", "i", "you", "me", "my", "of", "in", "on", "for", "at",
        "be", "we", "so", "do", "no", "yes", "ok", "this", "that", "are", "was", "with", "but", "not", "can", "will", "just")

    private fun emoji(s: String) = s.codePoints().anyMatch { it >= 0x1F300 || it in 0x2600..0x27BF }

    /** " Write the way I text: …" for the end of a prompt, or "" with no samples. */
    fun describe(samples: List<String>): String {
        if (samples.isEmpty()) return ""
        val n = samples.size
        val traits = mutableListOf<String>()
        val lower = samples.count { s -> s.none { it.isUpperCase() } } * 2 > n
        val withEmoji = samples.count(::emoji) * 2 >= n
        if (lower) traits += "all lowercase"
        val words = samples.sumOf { it.split(Regex("\\s+")).count { w -> w.isNotBlank() } }.toFloat() / n
        traits += when { words <= 6 -> "very short (a few words each)"; words <= 15 -> "short"; else -> "in full sentences" }
        if (lower || withEmoji) traits += "casual"
        if (withEmoji) traits += "with an emoji"
        if (samples.none { it.trimEnd().endsWith('.') }) traits += "no full stops"
        // Words in two or more of your messages, like "bro" or "yaar".
        val fav = samples.flatMap { s -> s.lowercase().split(Regex("[^\\p{L}']+")).filter { it.length >= 2 && it !in STOP }.distinct() }
            .groupingBy { it }.eachCount().filter { it.value >= 2 }.keys.take(4)
        return " Write the way I text: " + traits.joinToString(", ") + "." +
            (if (fav.isNotEmpty()) " Words I often use: " + fav.joinToString(", ") + "." else "")
    }
}
