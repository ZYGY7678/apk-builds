#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <atomic>
#include <string>
#include <vector>

#include "llama.h"

#define TAG "LlamaJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static const int N_BATCH = 128;

struct Session {
    llama_model *   model   = nullptr;
    llama_context * ctx     = nullptr;
    llama_sampler * smpl    = nullptr;
    int             n_ctx   = 0;
    int             n_past  = 0;
    std::atomic<bool> stop{false};
};

static void log_cb(ggml_log_level level, const char * text, void *) {
    int prio = level == GGML_LOG_LEVEL_ERROR ? ANDROID_LOG_ERROR : ANDROID_LOG_INFO;
    __android_log_print(prio, TAG, "%s", text);
}

// Moves complete, valid UTF-8 characters from `pending` into `out`.
// An incomplete character at the end stays in `pending` until more bytes arrive.
// Invalid bytes are replaced with '?'.
static void drain_utf8(std::string & pending, std::string & out) {
    size_t i = 0;
    const size_t n = pending.size();
    while (i < n) {
        unsigned char c = (unsigned char) pending[i];
        size_t len = c < 0x80 ? 1 : (c >> 5) == 0x6 ? 2 : (c >> 4) == 0xE ? 3 : (c >> 3) == 0x1E ? 4 : 0;
        if (len == 0) { out += '?'; i++; continue; }
        if (i + len > n) break;
        bool ok = true;
        for (size_t k = 1; k < len; k++) {
            if (((unsigned char) pending[i + k] & 0xC0) != 0x80) { ok = false; break; }
        }
        if (!ok) { out += '?'; i++; continue; }
        out.append(pending, i, len);
        i += len;
    }
    pending.erase(0, i);
}

static bool emit(JNIEnv * env, jobject cb, jmethodID mid, const std::string & s) {
    if (s.empty()) return true;
    jbyteArray arr = env->NewByteArray((jsize) s.size());
    if (!arr) return false;
    env->SetByteArrayRegion(arr, 0, (jsize) s.size(), (const jbyte *) s.data());
    env->CallVoidMethod(cb, mid, arr);
    env->DeleteLocalRef(arr);
    if (env->ExceptionCheck()) { env->ExceptionClear(); return false; }
    return true;
}

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_offlineai_chat_Llama_nativeLoad(JNIEnv * env, jclass, jstring jpath, jint n_ctx, jint n_threads) {
    static bool backend_ready = false;
    if (!backend_ready) {
        llama_log_set(log_cb, nullptr);
        llama_backend_init();
        backend_ready = true;
    }

    const char * path = env->GetStringUTFChars(jpath, nullptr);
    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    mp.use_mmap     = true;
    mp.use_mlock    = false;
    llama_model * model = llama_load_model_from_file(path, mp);
    env->ReleaseStringUTFChars(jpath, path);
    if (!model) { LOGE("failed to load model"); return 0; }

    llama_context_params cp = llama_context_default_params();
    cp.n_ctx           = (uint32_t) n_ctx;
    cp.n_batch         = N_BATCH;
    cp.n_ubatch        = N_BATCH;
    cp.n_threads       = n_threads;
    cp.n_threads_batch = n_threads;
    llama_context * ctx = llama_new_context_with_model(model, cp);
    if (!ctx) { LOGE("failed to create context"); llama_free_model(model); return 0; }

    Session * s = new Session();
    s->model = model;
    s->ctx   = ctx;
    s->n_ctx = (int) llama_n_ctx(ctx);

    llama_sampler_chain_params sp = llama_sampler_chain_default_params();
    s->smpl = llama_sampler_chain_init(sp);
    llama_sampler_chain_add(s->smpl, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(s->smpl, llama_sampler_init_top_p(0.9f, 1));
    llama_sampler_chain_add(s->smpl, llama_sampler_init_temp(0.6f));
    llama_sampler_chain_add(s->smpl, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    LOGI("model loaded, n_ctx=%d threads=%d", s->n_ctx, (int) n_threads);
    return (jlong) s;
}

JNIEXPORT jint JNICALL
Java_com_offlineai_chat_Llama_nativeGenerate(JNIEnv * env, jclass, jlong h, jbyteArray jtext, jint max_new, jobject cb) {
    Session * s = (Session *) h;
    if (!s) return -3;
    s->stop = false;

    jsize tlen = env->GetArrayLength(jtext);
    std::string text((size_t) tlen, '\0');
    if (tlen > 0) env->GetByteArrayRegion(jtext, 0, tlen, (jbyte *) &text[0]);

    // 1) tokenize the new text (ChatML special tokens are parsed)
    std::vector<llama_token> toks(text.size() + 8);
    int n = llama_tokenize(s->model, text.c_str(), (int) text.size(), toks.data(), (int) toks.size(), false, true);
    if (n < 0) {
        toks.resize((size_t) -n);
        n = llama_tokenize(s->model, text.c_str(), (int) text.size(), toks.data(), (int) toks.size(), false, true);
    }
    if (n < 0) return -2;
    toks.resize((size_t) n);

    if (s->n_past + n + max_new > s->n_ctx) return -1;

    // 2) feed the prompt in chunks
    for (int i = 0; i < n; i += N_BATCH) {
        if (s->stop) return 0;
        int m = std::min(N_BATCH, n - i);
        llama_batch b = llama_batch_get_one(toks.data() + i, m);
        if (llama_decode(s->ctx, b) != 0) return -3;
        s->n_past += m;
    }

    // 3) generate
    jclass cls = env->GetObjectClass(cb);
    jmethodID mid = env->GetMethodID(cls, "onToken", "([B)V");
    if (!mid) { env->ExceptionClear(); return -3; }

    std::string pending, out;
    int produced = 0;
    int rc = 0;
    while (produced < max_new && !s->stop) {
        llama_token id = llama_sampler_sample(s->smpl, s->ctx, -1);
        bool eog = llama_token_is_eog(s->model, id);

        if (!eog) {
            char piece[256];
            int pl = llama_token_to_piece(s->model, id, piece, (int) sizeof(piece), 0, false);
            if (pl > 0) {
                pending.append(piece, (size_t) pl);
                out.clear();
                drain_utf8(pending, out);
                if (!emit(env, cb, mid, out)) { s->stop = true; }
            }
        }

        // keep the KV cache in sync (the end-of-turn token is stored too)
        llama_batch b = llama_batch_get_one(&id, 1);
        if (llama_decode(s->ctx, b) != 0) { rc = -3; break; }
        s->n_past++;
        produced++;

        if (eog) { rc = 1; break; }
    }
    return rc;
}

JNIEXPORT void JNICALL
Java_com_offlineai_chat_Llama_nativeStop(JNIEnv *, jclass, jlong h) {
    Session * s = (Session *) h;
    if (s) s->stop = true;
}

JNIEXPORT void JNICALL
Java_com_offlineai_chat_Llama_nativeReset(JNIEnv *, jclass, jlong h) {
    Session * s = (Session *) h;
    if (!s) return;
    llama_kv_cache_clear(s->ctx);
    llama_sampler_reset(s->smpl);
    s->n_past = 0;
}

JNIEXPORT void JNICALL
Java_com_offlineai_chat_Llama_nativeFree(JNIEnv *, jclass, jlong h) {
    Session * s = (Session *) h;
    if (!s) return;
    llama_sampler_free(s->smpl);
    llama_free(s->ctx);
    llama_free_model(s->model);
    delete s;
}

} // extern "C"