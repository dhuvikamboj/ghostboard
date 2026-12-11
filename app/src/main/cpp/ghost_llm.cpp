// The only native code in Ghostboard: runs a local GGUF model with llama.cpp.
// No network code is linked in; the app still has no INTERNET permission.
#include <algorithm>
#include <atomic>
#include <mutex>
#include <string>
#include <vector>
#include "llama.h"

static llama_model *g_model = nullptr;
static llama_context *g_ctx = nullptr;
static std::atomic<bool> g_stop{false};
static std::mutex g_mu;
static std::string g_partial;  // the answer so far, for the live preview

static void unload() {
    if (g_ctx) llama_free(g_ctx);
    if (g_model) llama_model_free(g_model);
    g_ctx = nullptr;
    g_model = nullptr;
}

// Core, without JNI, so the same code can be run on a computer (see tools/prompt-test).
bool ghost_load(const char *path, int threads) {
    unload();
    llama_backend_init();
    auto mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(path, mp);
    if (!g_model) return false;
    auto cp = llama_context_default_params();
    cp.n_ctx = 2048;
    cp.n_batch = 512;
    cp.n_threads = cp.n_threads_batch = threads;
    g_ctx = llama_init_from_model(g_model, cp);
    if (!g_ctx) unload();
    return g_ctx != nullptr;
}

/**
 * Generates up to maxTokens after the prompt into out. A non-empty grammar (GBNF, root rule "root") limits what the
 * model can write, e.g. exactly three lines; it can stop the model rambling, not make it smarter.
 */
bool ghost_generate(const std::string &prompt, const std::string &grammar, int maxTokens, float temp, std::string &out) {
    if (!g_ctx) return false;
    g_stop = false;
    { std::lock_guard<std::mutex> l(g_mu); g_partial.clear(); }
    const llama_vocab *vocab = llama_model_get_vocab(g_model);

    int n = -llama_tokenize(vocab, prompt.data(), prompt.size(), nullptr, 0, true, true);
    std::vector<llama_token> toks(n);
    llama_tokenize(vocab, prompt.data(), prompt.size(), toks.data(), n, true, true);
    if (n + maxTokens > (int) llama_n_ctx(g_ctx)) return false;

    llama_memory_clear(llama_get_memory(g_ctx), true);
    auto sp = llama_sampler_chain_default_params();
    llama_sampler *smpl = llama_sampler_chain_init(sp);
    if (!grammar.empty()) {
        llama_sampler *g = llama_sampler_init_grammar(vocab, grammar.c_str(), "root");
        if (!g) { llama_sampler_free(smpl); return false; }
        llama_sampler_chain_add(smpl, g);
    }
    // Small models loop ("bhi bhi bhi…") without this; it only counts tokens the model wrote.
    llama_sampler_chain_add(smpl, llama_sampler_init_penalties(llama_vocab_n_tokens(vocab), 64, 1.1f, 0.0f, 0.0f));
    if (temp <= 0) {
        llama_sampler_chain_add(smpl, llama_sampler_init_greedy());
    } else {
        llama_sampler_chain_add(smpl, llama_sampler_init_top_p(0.9f, 1));
        llama_sampler_chain_add(smpl, llama_sampler_init_temp(temp));
        llama_sampler_chain_add(smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    }
    llama_batch_ext *batch = llama_batch_ext_init(g_ctx);
    out.clear();
    bool ok = true;
    llama_pos pos = 0;
    // Feed the prompt in chunks of n_batch, then one token at a time.
    for (int i = 0; i < n && ok; i += 512) {
        int m = std::min(512, n - i);
        llama_batch_ext_clear(batch);
        for (int j = 0; j < m; j++) {
            int idx = llama_batch_ext_add_token(batch, 0, toks[i + j]);
            llama_batch_ext_set_pos(batch, idx, &pos);
            pos++;
        }
        llama_batch_ext_set_output_logits(batch, m - 1, i + m == n);
        ok = llama_process(g_ctx, LLAMA_PROCESS_TYPE_DECODE, batch) == 0;
    }
    for (int k = 0; k < maxTokens && ok && !g_stop; k++) {
        llama_token t = llama_sampler_sample(smpl, g_ctx, -1);
        if (llama_vocab_is_eog(vocab, t)) break;
        char buf[256];
        int b = llama_token_to_piece(vocab, t, buf, sizeof buf, 0, false);
        if (b > 0) { out.append(buf, b); std::lock_guard<std::mutex> l(g_mu); g_partial = out; }
        llama_batch_ext_clear(batch);
        int idx = llama_batch_ext_add_token(batch, 0, t);
        llama_batch_ext_set_pos(batch, idx, &pos);
        pos++;
        llama_batch_ext_set_output_logits(batch, idx, true);
        ok = llama_process(g_ctx, LLAMA_PROCESS_TYPE_DECODE, batch) == 0;
    }
    llama_batch_ext_free(batch);
    llama_sampler_free(smpl);
    return ok;
}

void ghost_stop() { g_stop = true; }
std::string ghost_partial() { std::lock_guard<std::mutex> l(g_mu); return g_partial; }
void ghost_free() { unload(); }

#ifndef GHOST_NO_JNI
#include <jni.h>

extern "C" JNIEXPORT jboolean JNICALL
Java_dev_ghostboard_Llm_nativeLoad(JNIEnv *env, jobject, jstring path, jint threads) {
    const char *p = env->GetStringUTFChars(path, nullptr);
    bool ok = ghost_load(p, threads);
    env->ReleaseStringUTFChars(path, p);
    return ok;
}

extern "C" JNIEXPORT void JNICALL
Java_dev_ghostboard_Llm_nativeFree(JNIEnv *, jobject) { ghost_free(); }

extern "C" JNIEXPORT void JNICALL
Java_dev_ghostboard_Llm_stop(JNIEnv *, jobject) { ghost_stop(); }

static std::string bytes(JNIEnv *env, jbyteArray a) {
    if (!a) return {};
    std::string s(env->GetArrayLength(a), '\0');
    env->GetByteArrayRegion(a, 0, s.size(), reinterpret_cast<jbyte *>(&s[0]));
    return s;
}

// Takes and returns UTF-8 bytes (JNI's NewStringUTF can't take emoji); null on error.
extern "C" JNIEXPORT jbyteArray JNICALL
Java_dev_ghostboard_Llm_nativeGenerate(JNIEnv *env, jobject, jbyteArray prompt, jbyteArray grammar, jint maxTokens, jfloat temp) {
    std::string out;
    if (!ghost_generate(bytes(env, prompt), bytes(env, grammar), maxTokens, temp, out)) return nullptr;
    jbyteArray r = env->NewByteArray(out.size());
    env->SetByteArrayRegion(r, 0, out.size(), reinterpret_cast<const jbyte *>(out.data()));
    return r;
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_dev_ghostboard_Llm_nativePartial(JNIEnv *env, jobject) {
    std::string out = ghost_partial();
    jbyteArray r = env->NewByteArray(out.size());
    env->SetByteArrayRegion(r, 0, out.size(), reinterpret_cast<const jbyte *>(out.data()));
    return r;
}
#endif
