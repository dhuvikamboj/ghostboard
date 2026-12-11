package dev.ghostboard

import android.content.Context
import org.json.JSONObject
import java.io.File

/** Text shortcuts (";addr" → your address), encrypted at rest with the same Keystore key as learned words. */
object Shortcuts {
    private fun file(ctx: Context) = File(ctx.noBackupFilesDir, "shortcuts.txt")

    fun load(ctx: Context): Map<String, String> = runCatching {
        val j = JSONObject(Vault.read(file(ctx)).ifEmpty { "{}" })
        j.keys().asSequence().associateWith { j.getString(it) }
    }.getOrDefault(emptyMap())

    fun save(ctx: Context, m: Map<String, String>) {
        if (m.isEmpty()) file(ctx).delete() else Vault.write(file(ctx), JSONObject(m).toString())
    }
}
