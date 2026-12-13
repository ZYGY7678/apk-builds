import com.chordsheet.app.BtcEngine;
import java.io.FileInputStream;
import java.util.List;

/** Runs the ORIGINAL BtcEngine.java (unchanged) on a plain desktop JVM with synthetic chords: C, Am, G (10 s each). */
public class BtcSmoke {
    static void note(float[] x, int from, int to, double hz) {
        for (int i = from; i < to; i++) {
            double t = i / 16000.0, v = 0;
            for (int h = 1; h <= 4; h++) v += Math.sin(2 * Math.PI * hz * h * t) / h;
            x[i] += (float) (0.12 * v);
        }
    }
    public static void main(String[] a) throws Exception {
        int sr = 16000, sec = 10;
        float[] x = new float[sr * sec * 3];
        double[][] chords = {{261.63, 329.63, 392.00}, {220.00, 261.63, 329.63}, {196.00, 246.94, 293.66}};
        for (int c = 0; c < 3; c++) for (double f : chords[c]) note(x, c * sr * sec, (c + 1) * sr * sec, f);
        BtcEngine e;
        try (FileInputStream in = new FileInputStream(a[0])) { e = BtcEngine.load(in); }
        long t0 = System.currentTimeMillis();
        List<BtcEngine.Seg> segs = e.detect(x, null);
        String[] N = {"C","Db","D","Eb","E","F","F#","G","Ab","A","Bb","B"};
        for (BtcEngine.Seg s : segs)
            System.out.printf("%.2f-%.2f  %s%n", s.start, s.end, s.idx >= 24 ? "N" : N[s.idx / 2] + (s.idx % 2 == 1 ? "m" : ""));
        System.out.println("ms: " + (System.currentTimeMillis() - t0));
    }
}
