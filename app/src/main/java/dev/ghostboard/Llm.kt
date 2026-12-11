package dev.ghostboard

import android.content.Context
import java.io.File

/** On-device language model (llama.cpp). The model file is picked by the user and lives in private storage. */
object Llm {
    private var loaded = false

    init { System.loadLibrary("ghostllm") }

    fun file(c: Context) = File(c.noBackupFilesDir, "model.gguf")
    fun installed(c: Context) = file(c).length() > 0

    @Synchronized fun ensure(c: Context): Boolean {
        if (!loaded) loaded = installed(c) &&
            nativeLoad(file(c).path, Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
        return loaded
    }

    @Synchronized fun free() { if (loaded) nativeFree(); loaded = false }

    /** Runs one chat turn. Blocks: call from a background thread. */
    @Synchronized fun chat(c: Context, instruction: String, text: String, maxTokens: Int = 160, temp: Float = 0f): String? {
        if (!ensure(c)) return null
        val out = nativeGenerate(Prompt.chatml(instruction, text).toByteArray(), maxTokens, temp) ?: return null
        return Prompt.clean(String(out, Charsets.UTF_8))
    }

    private external fun nativeLoad(path: String, threads: Int): Boolean
    private external fun nativeFree()
    private external fun nativeGenerate(prompt: ByteArray, maxTokens: Int, temp: Float): ByteArray?
    external fun stop()
}
