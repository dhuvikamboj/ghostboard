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

    /** Runs one chat turn: [task] as the system prompt, [text] as the user's message. Blocks: call off the main thread. */
    @Synchronized fun chat(
        c: Context, task: String, text: String, maxTokens: Int = 160, temp: Float = 0f, raw: Boolean = false, grammar: String = "",
    ): String? {
        if (!ensure(c)) return null
        val out = nativeGenerate(Prompt.chatml(task, text, raw).toByteArray(), grammar.toByteArray(), maxTokens, temp) ?: return null
        return Prompt.clean(String(out, Charsets.UTF_8))
    }

    private external fun nativeLoad(path: String, threads: Int): Boolean
    private external fun nativeFree()
    private external fun nativeGenerate(prompt: ByteArray, grammar: ByteArray, maxTokens: Int, temp: Float): ByteArray?
    external fun stop()

    /** What the answer in progress says so far (not synchronized: safe to call while [chat] runs). */
    fun partial(): String = Prompt.clean(String(nativePartial(), Charsets.UTF_8).trimEnd('\uFFFD'))
    private external fun nativePartial(): ByteArray
}
