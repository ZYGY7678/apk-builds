import com.chordengine.CqtExtractor;
import java.io.*;
import java.nio.*;
import java.nio.file.*;

/** Desktop check: Java CQT vs librosa reference. Usage: CqtTest kernel.bin clip.f32 expected.f32 */
public class CqtTest {
    static float[] readF32(String p) throws IOException {
        ByteBuffer b = ByteBuffer.wrap(Files.readAllBytes(Paths.get(p))).order(ByteOrder.LITTLE_ENDIAN);
        float[] r = new float[b.remaining() / 4]; b.asFloatBuffer().get(r); return r;
    }
    public static void main(String[] a) throws Exception {
        CqtExtractor c = new CqtExtractor(new FileInputStream(a[0]));
        float[] pcm = readF32(a[1]), exp = readF32(a[2]);
        long t0 = System.nanoTime();
        float[][] out = c.compute(pcm, Runtime.getRuntime().availableProcessors());
        double ms = (System.nanoTime() - t0) / 1e6;
        int frames = exp.length / CqtExtractor.BINS; double sum = 0, max = 0;
        for (int t = 0; t < frames; t++) for (int k = 0; k < CqtExtractor.BINS; k++) {
            double d = Math.abs(out[t][k] - exp[t * CqtExtractor.BINS + k]); sum += d; max = Math.max(max, d);
        }
        System.out.printf("frames java=%d librosa=%d | mean |log diff|=%.4f max=%.3f | %.0f ms for %.1f s audio%n",
            out.length, frames, sum / (frames * CqtExtractor.BINS), max, ms, pcm.length / 22050.0);
    }
}