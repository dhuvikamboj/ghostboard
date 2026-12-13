package dev.ghostboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.ln

/**
 * Files you give the AI, kept encrypted like notes, and the search that picks which parts of them to show it.
 * The search is plain keyword ranking (BM25): no second model, nothing leaves the phone.
 */
object Docs {
    class Doc(val name: String, val text: String)
    /** One searchable piece of a source: where it came from and its text. */
    class Chunk(val source: String, val text: String)

    const val MAX_FILES = 30
    const val MAX_CHARS = 300_000

    private fun file(ctx: Context) = File(ctx.noBackupFilesDir, "docs.txt")

    fun load(ctx: Context): List<Doc> = runCatching {
        val a = JSONArray(Vault.read(file(ctx)).ifEmpty { "[]" })
        List(a.length()) { a.getJSONObject(it).let { o -> Doc(o.getString("n"), o.getString("t")) } }
    }.getOrDefault(emptyList())

    fun save(ctx: Context, l: List<Doc>) {
        if (l.isEmpty()) file(ctx).delete()
        else Vault.write(file(ctx), JSONArray(l.map { JSONObject().put("n", it.name).put("t", it.text) }).toString())
    }

    /** Text from a file's bytes, or null if it isn't text (a PDF, an image, a zip). */
    fun decode(bytes: ByteArray): String? {
        val s = String(bytes, Charsets.UTF_8)
        if (s.isBlank() || s.any { it == '\u0000' } || s.count { it == '�' } > s.length / 50) return null
        return s.take(MAX_CHARS)
    }

    /** Paragraphs packed into pieces of about [size] characters; a longer paragraph is cut at a space. */
    fun chunks(source: String, text: String, size: Int = 500): List<Chunk> {
        val out = ArrayList<Chunk>()
        val cur = StringBuilder()
        fun flush() { if (cur.isNotBlank()) out += Chunk(source, cur.toString().trim()); cur.setLength(0) }
        for (p in text.split(Regex("\n\\s*\n|\r\n\\s*\r\n"))) {
            var rest = p.trim()
            while (rest.length > size) {
                val cut = rest.lastIndexOf(' ', size).let { if (it < size / 2) size else it }
                flush(); out += Chunk(source, rest.take(cut).trim()); rest = rest.drop(cut).trim()
            }
            if (cur.length + rest.length > size) flush()
            if (rest.isNotEmpty()) cur.append(rest).append('\n')
        }
        flush()
        return out
    }

    private val STOP = ("the a an and or of to in on at is are was were be been it this that for with as by from i you he she we they " +
        "me my your what which who how do does did can could would should will about there their have has had not but if so than then").split(' ').toSet()

    fun words(s: String) = Regex("[\\p{L}\\p{N}]+").findAll(s.lowercase()).map { it.value }
        .filter { it.length > 1 && it !in STOP }.map { if (it.length > 3 && it.endsWith("s")) it.dropLast(1) else it }.toList()

    /** The [k] pieces that best match [question], best first. Pieces sharing no word with it are never returned. */
    fun search(question: String, pieces: List<Chunk>, k: Int = 3): List<Chunk> {
        val q = words(question).distinct()
        if (q.isEmpty() || pieces.isEmpty()) return emptyList()
        val docs = pieces.map { words(it.text) }
        val avg = docs.sumOf { it.size }.toDouble() / docs.size
        val n = docs.size
        val df = q.associateWith { w -> docs.count { w in it } }
        val scored = pieces.indices.map { i ->
            val d = docs[i]
            val s = q.sumOf { w ->
                val f = d.count { it == w }.toDouble()
                if (f == 0.0) 0.0 else ln(1 + (n - df.getValue(w) + 0.5) / (df.getValue(w) + 0.5)) * f * 2.5 / (f + 1.5 * (0.25 + 0.75 * d.size / avg))
            }
            i to s
        }
        return scored.filter { it.second > 0 }.sortedByDescending { it.second }.take(k).map { pieces[it.first] }
    }

    /** Everything searchable: your files and your notes. */
    fun pieces(ctx: Context): List<Chunk> =
        load(ctx).flatMap { chunks(it.name, it.text) } + Notes.load(ctx).flatMap { chunks("Notes", it) }
}
