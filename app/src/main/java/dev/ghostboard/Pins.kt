package dev.ghostboard

import android.content.Context
import org.json.JSONArray
import java.io.File

/** Pinned clipboard snippets, encrypted at rest with the Keystore key. Unlike history, they don't expire. */
object Pins {
    private fun file(ctx: Context) = File(ctx.noBackupFilesDir, "pins.txt")

    fun load(ctx: Context): List<String> = runCatching {
        val a = JSONArray(Vault.read(file(ctx)).ifEmpty { "[]" })
        List(a.length()) { a.getString(it) }
    }.getOrDefault(emptyList())

    fun save(ctx: Context, l: List<String>) {
        if (l.isEmpty()) file(ctx).delete() else Vault.write(file(ctx), JSONArray(l).toString())
    }
}
