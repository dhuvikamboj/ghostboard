package dev.ghostboard

import android.content.Context
import org.json.JSONArray
import java.io.File

/** Private notes, encrypted at rest with the Keystore key. They reach an app only when you tap one. */
object Notes {
    private fun file(ctx: Context) = File(ctx.noBackupFilesDir, "notes.txt")

    fun load(ctx: Context): List<String> = runCatching {
        val a = JSONArray(Vault.read(file(ctx)).ifEmpty { "[]" })
        List(a.length()) { a.getString(it) }
    }.getOrDefault(emptyList())

    fun save(ctx: Context, l: List<String>) {
        if (l.isEmpty()) file(ctx).delete() else Vault.write(file(ctx), JSONArray(l).toString())
    }
}
