package com.offlineai.chat;

/** Thin JNI wrapper around llama.cpp. */
public final class Llama {
    static {
        System.loadLibrary("llamajni");
    }

    private Llama() {}

    public interface TokenCallback {
        /** UTF-8 bytes of complete characters only. */
        void onToken(byte[] utf8);
    }

    /** Returns a handle (pointer) or 0 on failure. */
    public static native long nativeLoad(String path, int nCtx, int nThreads);

    /**
     * Feeds text into the conversation and generates a reply, streaming it to cb.
     * Returns: 1 = reply ended normally, 0 = stopped / hit max length,
     * -1 = context is full (call nativeReset), -2 = tokenize error, -3 = decode error.
     */
    public static native int nativeGenerate(long h, byte[] utf8Text, int maxNew, TokenCallback cb);

    public static native void nativeStop(long h);

    public static native void nativeReset(long h);

    public static native void nativeFree(long h);
}