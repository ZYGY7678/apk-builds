import il.ozerishi.Native;

/** Proves ozer.dll + onnxruntime.dll load on the desktop JVM and the JNI entry points answer. Run with -Djava.library.path=<dir with both dlls>. */
public class NativeSmoke {
    public static void main(String[] a) {
        System.out.println("asrError() = [" + Native.asrError() + "]");
        System.out.println("sepError() = [" + Native.sepError() + "]");
        long h = Native.asrLoad(a.length > 0 ? a[0] : "missing-dir", 1, false);
        System.out.println("asrLoad on missing models -> handle " + h + ", error: " + Native.asrError());
        if (h != 0) System.exit(2);
        System.out.println("NATIVE_OK");
    }
}
