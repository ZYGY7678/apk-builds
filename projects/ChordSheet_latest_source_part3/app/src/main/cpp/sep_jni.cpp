#include <jni.h>
#include <atomic>
#include <string>
#include "separator.h"

namespace {

struct SepHandle {
    sep::Sep* s = nullptr;
    std::atomic<float> progress{0.f};
    std::atomic<bool> cancel{false};
};

std::string g_sepError;

std::string JStr(JNIEnv* env, jstring s) {
    const char* c = env->GetStringUTFChars(s, nullptr);
    std::string out(c ? c : "");
    if (c) env->ReleaseStringUTFChars(s, c);
    return out;
}

SepHandle* From(jlong h) { return reinterpret_cast<SepHandle*>(static_cast<intptr_t>(h)); }

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_il_ozerishi_Native_sepOpen(JNIEnv* env, jclass, jstring jvoc, jstring jacc, jint threads) {
    g_sepError.clear();
    std::string err;
    sep::Sep* s = sep::Open(JStr(env, jvoc), JStr(env, jacc), threads, &err);
    if (!s) { g_sepError = err; return 0; }
    SepHandle* h = new SepHandle();
    h->s = s;
    return static_cast<jlong>(reinterpret_cast<intptr_t>(h));
}

JNIEXPORT jboolean JNICALL
Java_il_ozerishi_Native_sepRun(JNIEnv* env, jclass, jlong handle, jstring jin, jlong frames, jstring jout) {
    g_sepError.clear();
    SepHandle* h = From(handle);
    if (!h) { g_sepError = "no handle"; return JNI_FALSE; }
    h->progress.store(0.f);
    h->cancel.store(false);
    std::string err;
    const bool ok = sep::Run(h->s, JStr(env, jin), static_cast<int64_t>(frames), JStr(env, jout),
                             &h->progress, &h->cancel, &err);
    if (!ok) g_sepError = err;
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_il_ozerishi_Native_sepProgress(JNIEnv*, jclass, jlong handle) {
    SepHandle* h = From(handle);
    return h ? h->progress.load() : 0.f;
}

JNIEXPORT void JNICALL
Java_il_ozerishi_Native_sepCancel(JNIEnv*, jclass, jlong handle) {
    SepHandle* h = From(handle);
    if (h) h->cancel.store(true);
}

JNIEXPORT jstring JNICALL
Java_il_ozerishi_Native_sepError(JNIEnv* env, jclass) {
    return env->NewStringUTF(g_sepError.c_str());
}

JNIEXPORT void JNICALL
Java_il_ozerishi_Native_sepFree(JNIEnv*, jclass, jlong handle) {
    SepHandle* h = From(handle);
    if (!h) return;
    sep::Close(h->s);
    delete h;
}

}  // extern "C"
