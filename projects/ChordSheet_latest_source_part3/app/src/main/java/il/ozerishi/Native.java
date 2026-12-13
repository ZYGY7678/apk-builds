package il.ozerishi;

/** זיהוי דיבור בספרייה הנייטיבית (asr_jni.cpp, מעל ONNX Runtime). */
public final class Native {
    private Native() {}

    static {
        // מתחת לאנדרואיד 6 המקשר לא מוצא תלויות בתיקיית הספריות של האפליקציה,
        // לכן טוענים קודם את onnxruntime ורק אחר כך את הספרייה שלנו.
        System.loadLibrary("onnxruntime");
        System.loadLibrary("ozer");
    }

    /** טוען encoder/decoder/joiner .int8.onnx מהתיקייה. lowMem = מצב טלפון חלש (פחות אופטימיזציות וזיכרון). מחזיר מזהה, או 0 בשגיאה (ראו asrError). */
    public static native long asrLoad(String dir, int threads, boolean lowMem);

    public static native boolean asrReset(long handle);

    /** מוסיף n דגימות 16kHz; finished=true מסיים את הזרם. false = שגיאה. */
    public static native boolean asrAccept(long handle, short[] pcm, int n, boolean finished);

    public static native int[] asrTokens(long handle);

    /** {חלונות, ms encoder, ms פענוח, ms חלון מקסימלי, ms מאפיינים, דגימות} */
    public static native long[] asrStats(long handle);

    public static native String asrError();

    public static native void asrFree(long handle);

    // ---------- הפרדת קול (Spleeter, separator.cpp) ----------

    /** טוען את שני המודלים (vocals, accompaniment). מחזיר מזהה, או 0 בשגיאה (ראו sepError). */
    public static native long sepOpen(String vocalsModel, String accompanimentModel, int threads);

    /** חוסם עד הסוף. pcmIn = int16 סטריאו משולב ב-44100Hz, wavOut = WAV של הקול בלבד. */
    public static native boolean sepRun(long handle, String pcmIn, long frames, String wavOut);

    /** התקדמות 0..1 (בטוח לקריאה מחוט אחר בזמן sepRun). */
    public static native float sepProgress(long handle);

    public static native void sepCancel(long handle);

    public static native String sepError();

    public static native void sepFree(long handle);
}
